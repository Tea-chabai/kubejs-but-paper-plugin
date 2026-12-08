package net.kubecraft.craftengine;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Logger;

/** Publishes only a complete, plugin-owned pack. Staging is outside the CraftEngine resource scanner. */
final class GeneratedPack {
    private static final String MANIFEST = ".kubecraft-generated";

    @FunctionalInterface
    interface Generator { void write(Path stage) throws IOException; }

    static boolean publish(Path target, Logger logger, Generator generator) throws IOException {
        target = target.toAbsolutePath().normalize();
        Path resources = target.getParent();
        if (resources == null || !resources.endsWith("resources") || Files.isSymbolicLink(resources)) {
            throw new IOException("CraftEngine output must be a direct child of its resources directory");
        }
        Files.createDirectories(resources);
        Path work = Files.createTempDirectory(resources.getParent(), ".kubecraft-stage-");
        Path stage = Files.createDirectory(work.resolve("pack"));
        Path backup = work.resolve("previous");
        boolean keepBackup = false;
        try {
            generator.write(stage);
            String candidate = manifest(stage);
            if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
                String current = manifest(target);
                Path stamp = target.resolve(MANIFEST);
                if (Files.exists(stamp, LinkOption.NOFOLLOW_LINKS)) {
                    if (!current.equals(Files.readString(stamp))) {
                        backupExisting(target, resources, logger, "generated pack has manual changes");
                    } else if (candidate.equals(current)) {
                        return false;
                    }
                } else if (candidate.equals(current)) {
                    // Adopt a pack written by an older plugin version without touching it.
                    Files.writeString(stamp, candidate);
                    return false;
                } else if (!current.isEmpty()) {
                    backupExisting(target, resources, logger, "existing pack was not marked as generated");
                }
            }
            Files.writeString(stage.resolve(MANIFEST), candidate);
            if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
                Files.move(target, backup, StandardCopyOption.ATOMIC_MOVE);
                keepBackup = true;
            }
            try {
                Files.move(stage, target, StandardCopyOption.ATOMIC_MOVE);
                keepBackup = false;
            } catch (IOException publishFailure) {
                if (keepBackup) {
                    try {
                        Files.move(backup, target, StandardCopyOption.ATOMIC_MOVE);
                        keepBackup = false;
                    } catch (IOException restoreFailure) {
                        publishFailure.addSuppressed(restoreFailure);
                        throw new IOException("Could not restore previous pack; it is preserved at " + backup, publishFailure);
                    }
                }
                throw publishFailure;
            }
            return true;
        } finally {
            if (!keepBackup) {
                try (var files = Files.walk(work)) {
                    for (Path path : files.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
                } catch (IOException e) {
                    logger.warning("Could not clean pack staging directory " + work + ": " + e.getMessage());
                }
            }
        }
    }

    /** Moves an existing pack out of CraftEngine's scanner instead of refusing to upgrade. */
    private static void backupExisting(Path target, Path resources, Logger logger, String reason) throws IOException {
        Path base = resources.getParent();
        if (base == null) {
            base = resources;
        }
        Path backup = base.resolve(target.getFileName() + ".bak-" + System.currentTimeMillis());
        Files.move(target, backup, StandardCopyOption.ATOMIC_MOVE);
        logger.warning("KubeJS: " + reason + "; previous pack moved to " + backup);
    }

    private static String manifest(Path root) throws IOException {
        if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Pack path is not a regular directory: " + root);
        }
        Map<String, String> hashes = new TreeMap<>();
        try (var files = Files.walk(root)) {
            for (Path path : files.toList()) {
                if (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) continue;
                if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
                    throw new IOException("Pack contains a link or a non-regular file: " + path);
                }
                String entry = root.relativize(path).toString().replace('\\', '/');
                if (entry.equals(MANIFEST)) continue;
                try (InputStream in = Files.newInputStream(path);
                     DigestInputStream digest = new DigestInputStream(in, sha256())) {
                    digest.transferTo(java.io.OutputStream.nullOutputStream());
                    hashes.put(entry, HexFormat.of().formatHex(digest.getMessageDigest().digest()));
                }
            }
        }
        StringBuilder result = new StringBuilder();
        hashes.forEach((path, hash) -> result.append(hash).append(' ').append(path).append('\n'));
        return result.toString();
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
