package net.kubecraft.util;

import java.util.Locale;
import java.util.regex.Pattern;

/** Namespaced id helpers shared by the content loader and the CraftEngine bridge. */
public final class Ids {

    private static final Pattern NAMESPACE = Pattern.compile("[a-z0-9_.-]+");
    private static final Pattern PATH = Pattern.compile("[a-z0-9_./-]+");

    private Ids() {
    }

    /**
     * Normalises a raw id into {@code namespace:path}.
     *
     * @throws IllegalArgumentException when the id is empty or contains illegal characters
     */
    public static String normalize(String raw, String defaultNamespace) {
        if (raw == null) {
            throw new IllegalArgumentException("id must not be null");
        }
        String trimmed = raw.trim().toLowerCase(Locale.ROOT);
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        int colon = trimmed.indexOf(':');
        String namespace;
        String path;
        if (colon < 0) {
            namespace = defaultNamespace.toLowerCase(Locale.ROOT);
            path = trimmed;
        } else {
            namespace = trimmed.substring(0, colon);
            path = trimmed.substring(colon + 1);
            if (path.indexOf(':') >= 0) {
                throw new IllegalArgumentException("id must contain at most one ':' : " + raw);
            }
        }
        if (!NAMESPACE.matcher(namespace).matches()) {
            throw new IllegalArgumentException("illegal namespace in id: " + raw);
        }
        if (!PATH.matcher(path).matches()) {
            throw new IllegalArgumentException("illegal path in id: " + raw);
        }
        return namespace + ":" + path;
    }

    public static String namespace(String id) {
        int colon = id.indexOf(':');
        return colon < 0 ? "minecraft" : id.substring(0, colon);
    }

    public static String path(String id) {
        int colon = id.indexOf(':');
        return colon < 0 ? id : id.substring(colon + 1);
    }

    /** Turns {@code kubecraft:ruby} into a safe file name ({@code kubecraft_ruby}). */
    public static String toFileName(String id) {
        return id.replace(':', '_').replace('/', '_');
    }
}