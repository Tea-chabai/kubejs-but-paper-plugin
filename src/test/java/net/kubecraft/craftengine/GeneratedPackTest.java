package net.kubecraft.craftengine;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.logging.Logger;

public final class GeneratedPackTest {
    public static void main(String[] args) throws IOException {
        Path workspace = Files.createTempDirectory(Path.of("build"), "pack-test-");
        try {
            Logger logger = Logger.getAnonymousLogger();
            Path target = workspace.resolve("resources/example");
            check(GeneratedPack.publish(target, logger, p -> write(p, "v1")), "first publish");
            check(!GeneratedPack.publish(target, logger, p -> write(p, "v1")), "unchanged");
            reject(() -> GeneratedPack.publish(target, logger, p -> {write(p, "partial"); throw new IOException("synthetic generation error");}));
            check(Files.readString(target.resolve("resourcepack/item.json")).equals("v1"), "old pack intact");
            check(GeneratedPack.publish(target, logger, p -> write(p, "v2")), "replacement");
            check(Files.readString(target.resolve("resourcepack/item.json")).equals("v2"), "new pack active");
            Files.writeString(target.resolve("manual.yml"), "manual content");
            reject(() -> GeneratedPack.publish(target, logger, p -> write(p, "v3")));
            check(Files.readString(target.resolve("manual.yml")).equals("manual content"), "manual file intact");
            Path foreign = workspace.resolve("resources/foreign");
            write(foreign, "foreign");
            reject(() -> GeneratedPack.publish(foreign, logger, p -> write(p, "v3")));
            check(Files.readString(foreign.resolve("resourcepack/item.json")).equals("foreign"), "foreign pack intact");
            check(GeneratedPack.publish(foreign, logger, p -> write(p, "foreign")), "identical legacy adoption");
            check(!GeneratedPack.publish(foreign, logger, p -> write(p, "foreign")), "adoption stable");
            System.out.println("GeneratedPack regression checks passed");
        } finally {
            try (var files = Files.walk(workspace)) {
                for (Path p : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
            }
        }
    }
    private static void write(Path path, String value) throws IOException {
        Files.createDirectories(path.resolve("resourcepack"));
        Files.writeString(path.resolve("resourcepack/item.json"), value);
    }
    private static void check(boolean value, String name) {
        if (!value) throw new AssertionError(name);
    }
    @FunctionalInterface private interface Attempt { void run() throws IOException; }
    private static void reject(Attempt action) throws IOException {
        try { action.run(); } catch (IOException expected) { return; }
        throw new AssertionError("Expected publication to fail");
    }
}
