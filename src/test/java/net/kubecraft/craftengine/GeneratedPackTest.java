package net.kubecraft.craftengine;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.logging.Logger;
import java.util.stream.Stream;

public final class GeneratedPackTest {
    public static void main(String[] args) throws IOException {
        Path workspace = Files.createTempDirectory(Path.of("build"), "pack-test-");
        try {
            Logger logger = Logger.getAnonymousLogger();
            Path target = workspace.resolve("resources/example");
            check(GeneratedPack.publish(target, logger, p -> write(p, "v1")), "first publish");
            check(!GeneratedPack.publish(target, logger, p -> write(p, "v1")), "unchanged");
            reject(() -> GeneratedPack.publish(target, logger, p -> {
                write(p, "partial");
                throw new IOException("synthetic generation error");
            }));
            check(Files.readString(target.resolve("resourcepack/item.json")).equals("v1"), "old pack intact");
            check(GeneratedPack.publish(target, logger, p -> write(p, "v2")), "replacement");
            check(Files.readString(target.resolve("resourcepack/item.json")).equals("v2"), "new pack active");

            // A hand-edited pack is backed up (never silently lost) and replaced.
            Files.writeString(target.resolve("manual.yml"), "manual content");
            check(GeneratedPack.publish(target, logger, p -> write(p, "v3")), "manual edit backed up");
            check(Files.readString(target.resolve("resourcepack/item.json")).equals("v3"), "manual edit replaced");
            Path backup = findBackup(workspace.resolve("resources"), "example.bak-");
            check(backup != null && Files.exists(backup.resolve("manual.yml")), "manual file preserved in backup");

            // A foreign pack is backed up instead of blocking the upgrade.
            Path foreign = workspace.resolve("resources/foreign");
            write(foreign, "foreign");
            check(GeneratedPack.publish(foreign, logger, p -> write(p, "v3")), "foreign pack backed up");
            check(Files.readString(foreign.resolve("resourcepack/item.json")).equals("v3"), "foreign pack replaced");
            check(findBackup(workspace.resolve("resources"), "foreign.bak-") != null, "foreign backup created");
            check(GeneratedPack.publish(foreign, logger, p -> write(p, "foreign")), "legacy adoption after backup");
            check(!GeneratedPack.publish(foreign, logger, p -> write(p, "foreign")), "adoption stable");
            System.out.println("GeneratedPack regression checks passed");
        } finally {
            try (var files = Files.walk(workspace)) {
                for (Path p : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
            }
        }
    }

    private static Path findBackup(Path resources, String prefix) throws IOException {
        try (Stream<Path> list = Files.list(resources.getParent() == null ? resources : resources.getParent())) {
            return list.filter(p -> p.getFileName().toString().startsWith(prefix)).findFirst().orElse(null);
        }
    }

    private static void write(Path path, String value) throws IOException {
        Files.createDirectories(path.resolve("resourcepack"));
        Files.writeString(path.resolve("resourcepack/item.json"), value);
    }

    private static void check(boolean value, String name) {
        if (!value) throw new AssertionError(name);
    }

    @FunctionalInterface
    private interface Attempt {
        void run() throws IOException;
    }

    private static void reject(Attempt action) throws IOException {
        try {
            action.run();
        } catch (IOException expected) {
            return;
        }
        throw new AssertionError("Expected publication to fail");
    }
}