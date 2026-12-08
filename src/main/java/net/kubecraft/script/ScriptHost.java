package net.kubecraft.script;

import net.kubecraft.KubeCraftPlugin;
import org.mozilla.javascript.BaseFunction;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.Undefined;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Rhino based scripting host. Scripts live in {@code plugins/KubeCraft/scripts/*.js} and
 * register handlers through the KubeJS-like globals (ItemEvents, EntityEvents, ...).
 */
public final class ScriptHost {

    private static final String PRELUDE = """
            var console = {
              info: function (m) { __log('INFO', String(m)); },
              warn: function (m) { __log('WARN', String(m)); },
              error: function (m) { __log('ERROR', String(m)); }
            };
            var BlockEvents = {
              broken: function (fn) { __register('block.broken', null, fn); },
              placed: function (fn) { __register('block.placed', null, fn); },
              rightClicked: function (a, b) { if (typeof a === 'function') __register('block.rightClicked', null, a); else __register('block.rightClicked', a, b); },
              leftClicked: function (fn) { __register('block.leftClicked', null, fn); }
            };
            var ItemEvents = {
              rightClicked: function (a, b) { if (typeof a === 'function') __register('item.rightClicked', null, a); else __register('item.rightClicked', a, b); },
              leftClicked: function (a, b) { if (typeof a === 'function') __register('item.leftClicked', null, a); else __register('item.leftClicked', a, b); },
              crafted: function (fn) { __register('item.crafted', null, fn); },
              smelted: function (fn) { __register('item.smelted', null, fn); },
              pickedUp: function (fn) { __register('item.pickedUp', null, fn); },
              dropped: function (fn) { __register('item.dropped', null, fn); }
            };
            var PlayerEvents = {
              tick: function (fn) { __register('player.tick', null, fn); },
              lethalDamage: function (fn) { __register('player.lethalDamage', null, fn); },
              joined: function (fn) { __register('player.joined', null, fn); },
              death: function (fn) { __register('player.death', null, fn); },
              respawn: function (fn) { __register('player.respawn', null, fn); },
              chat: function (fn) { __register('player.chat', null, fn); }
            };
            var EntityEvents = {
              hurt: function (fn) { __register('entity.hurt', null, fn); },
              death: function (fn) { __register('entity.death', null, fn); }
            };
            var ServerEvents = {
              loaded: function (fn) { __register('server.loaded', null, fn); }
            };
            """;

    private final KubeCraftPlugin plugin;
    private final File scriptsDir;
    private final KubeCraftHelper helper;
    private final Map<String, List<Handler>> handlers = new ConcurrentHashMap<>();
    private volatile Scriptable scope;
    private volatile int loadedScripts;

    public ScriptHost(KubeCraftPlugin plugin) {
        this.plugin = plugin;
        this.scriptsDir = new File(plugin.getDataFolder(), "scripts");
        this.helper = new KubeCraftHelper(plugin);
    }

    public KubeCraftHelper helper() {
        return this.helper;
    }

    public boolean hasHandlers(String event) {
        List<Handler> list = this.handlers.get(event);
        return list != null && !list.isEmpty();
    }

    public int handlerCount() {
        return this.handlers.values().stream().mapToInt(List::size).sum();
    }

    public int loadedScripts() {
        return this.loadedScripts;
    }

    public File scriptsDir() {
        return this.scriptsDir;
    }

    /** Clears and reloads every script file. */
    public void reload() {
        this.handlers.clear();
        this.loadedScripts = 0;
        if (!this.scriptsDir.isDirectory() && !this.scriptsDir.mkdirs()) {
            this.plugin.getLogger().warning("Cannot create scripts directory " + this.scriptsDir.getAbsolutePath());
            return;
        }
        List<File> ordered = new ArrayList<>();
        try (var paths = java.nio.file.Files.walk(this.scriptsDir.toPath())) {
            paths.filter(path -> path.toString().toLowerCase().endsWith(".js"))
                    .forEach(path -> ordered.add(path.toFile()));
        } catch (IOException e) {
            this.plugin.getLogger().log(Level.WARNING, "Could not scan the scripts directory", e);
        }
        ordered.sort((a, b) -> a.getAbsolutePath().compareToIgnoreCase(b.getAbsolutePath()));

        Context cx = Context.enter();
        try {
            // Interpretive mode avoids bytecode generation issues on modern JVMs.
            cx.setOptimizationLevel(-1);
            Scriptable newScope = cx.initStandardObjects();
            ScriptableObject.putProperty(newScope, "__register", new RegisterFunction(this));
            ScriptableObject.putProperty(newScope, "__log", new LogFunction(this.plugin.getLogger()));
            ScriptableObject.putProperty(newScope, "KubeCraft", Context.javaToJS(this.helper, newScope));
            cx.evaluateString(newScope, PRELUDE, "kubecraft-prelude.js", 1, null);

            for (File file : ordered) {
                try {
                    String script = Files.readString(file.toPath(), StandardCharsets.UTF_8);
                    if (isLegacyHaloScript(file, script)) {
                        try (var replacement = this.plugin.getResource("scripts/halo_lifesave.js")) {
                            if (replacement == null) throw new IOException("Missing built-in halo script");
                            script = new String(replacement.readAllBytes(), StandardCharsets.UTF_8);
                        }
                    }
                    cx.evaluateString(newScope, script, file.getName(), 1, null);
                    this.loadedScripts++;
                } catch (IOException | RuntimeException e) {
                    this.plugin.getLogger().log(Level.WARNING, "Script error in " + file.getName(), e);
                }
            }
            this.scope = newScope;
        } catch (RuntimeException e) {
            this.plugin.getLogger().log(Level.SEVERE, "Could not initialise the script engine", e);
        } finally {
            Context.exit();
        }
        this.plugin.getLogger().info("Loaded " + this.loadedScripts + " script(s), " + handlerCount() + " handler(s)");
    }

    // Use the fixed script for byte-equivalent stock installs without overwriting administrator files.
    private boolean isLegacyHaloScript(File file, String script) {
        String path = this.scriptsDir.toPath().relativize(file.toPath()).toString().replace('\\', '/');
        if (!path.equals("halo_lifesave.js") && !path.equals("halos/lifesave.js")) return false;
        try {
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            String sha = java.util.HexFormat.of().formatHex(digest.digest(
                    script.replace("\r\n", "\n").stripTrailing().getBytes(StandardCharsets.UTF_8)));
            return sha.equals("fe4a351393f4e118fb695d13e0489eb9593a2aa1c4bdcd70a46be33f7910cffb")
                    || sha.equals("e128cf4f6d532dad86c2945d29c1aa9d2f526ad3b2b9cd2f43df8f68a5ed1cda");
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    void register(String event, String filter, Function function) {
        if (event == null || function == null) {
            return;
        }
        this.handlers.computeIfAbsent(event, key -> new ArrayList<>()).add(new Handler(filter, function));
    }

    /** Runs every handler registered for {@code event}; a non-null filter must match the event filter. */
    public void dispatch(String event, String filter, Object payload) {
        List<Handler> list = this.handlers.get(event);
        if (list == null || list.isEmpty() || this.scope == null) {
            return;
        }
        Context cx = Context.enter();
        try {
            cx.setOptimizationLevel(-1);
            for (Handler handler : List.copyOf(list)) {
                if (handler.filter != null && !handler.filter.equals(filter)) {
                    continue;
                }
                try {
                    handler.function.call(cx, this.scope, this.scope, new Object[]{payload});
                } catch (RuntimeException e) {
                    this.plugin.getLogger().log(Level.WARNING, "Script handler failed for event " + event, e);
                }
            }
        } finally {
            Context.exit();
        }
    }

    private record Handler(String filter, Function function) {
    }

    private static final class RegisterFunction extends BaseFunction {
        private final ScriptHost host;

        RegisterFunction(ScriptHost host) {
            this.host = host;
        }

        @Override
        public Object call(Context cx, Scriptable scope, Scriptable thisObj, Object[] args) {
            if (args.length < 2) {
                return Undefined.instance;
            }
            String event = Context.toString(args[0]);
            String filter = null;
            Function function;
            if (args.length >= 3) {
                if (args[1] != null && !Undefined.instance.equals(args[1])) {
                    filter = Context.toString(args[1]);
                }
                function = args[2] instanceof Function f ? f : null;
            } else {
                function = args[1] instanceof Function f ? f : null;
            }
            this.host.register(event, filter, function);
            return Undefined.instance;
        }
    }

    private static final class LogFunction extends BaseFunction {
        private final java.util.logging.Logger logger;

        LogFunction(java.util.logging.Logger logger) {
            this.logger = logger;
        }

        @Override
        public Object call(Context cx, Scriptable scope, Scriptable thisObj, Object[] args) {
            if (args.length >= 2) {
                String level = Context.toString(args[0]);
                String message = Context.toString(args[1]);
                Level parsed = switch (level) {
                    case "WARN" -> Level.WARNING;
                    case "ERROR" -> Level.SEVERE;
                    default -> Level.INFO;
                };
                this.logger.log(parsed, "[script] " + message);
            }
            return Undefined.instance;
        }
    }
}