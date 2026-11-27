package net.multyfora.easyponders.ponder;

import net.multyfora.easyponders.EasyPonders;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

public final class SchematicStore {
    private SchematicStore() {
    }

    public static Path structuresDir() {
        return FMLPaths.CONFIGDIR.get().resolve(EasyPonders.MODID).resolve("structures");
    }

    public static void ensureDirs() {
        try {
            Files.createDirectories(structuresDir());
            Files.createDirectories(ProjectStore.projectsDir());
        } catch (IOException e) {
            EasyPonders.LOGGER.warn("Failed to create EasyPonders config dirs", e);
        }
    }

    public static List<Path> list() {
        List<Path> files = new ArrayList<>();
        Path dir = structuresDir();
        if (!Files.isDirectory(dir)) {
            return files;
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "*.nbt")) {
            for (Path path : stream) {
                files.add(path);
            }
        } catch (IOException e) {
            EasyPonders.LOGGER.warn("Failed to list EasyPonders structures", e);
        }
        files.sort(null);
        return files;
    }

    public static Path resolve(String ref) {
        String safe = safePath(ref);
        if (safe == null) {
            return null;
        }
        Path file = structuresDir().resolve(safe + ".nbt");
        return Files.isRegularFile(file) ? file : null;
    }

    public static String safePath(String ref) {
        if (ref == null || ref.isBlank()) {
            return null;
        }
        String path = ref.contains(":") ? ref.substring(ref.indexOf(':') + 1) : ref;
        path = path.trim();
        if (path.isEmpty() || path.equals(".") || path.equals("..")
                || path.contains("/") || path.contains("\\") || path.contains("\0")
                || path.startsWith("~")) {
            EasyPonders.LOGGER.warn("EasyPonders: rejecting unsafe schematic ref '{}'", ref);
            return null;
        }
        if (path.endsWith(".nbt")) {
            path = path.substring(0, path.length() - 4);
        }
        return path.isEmpty() ? null : path;
    }

    public static int[] readSize(Path file) {
        try {
            var root = net.minecraft.nbt.NbtIo.readCompressed(file,
                    net.minecraft.nbt.NbtAccounter.unlimitedHeap());
            if (root.contains("size", net.minecraft.nbt.Tag.TAG_LIST)) {
                var sizeTag = root.getList("size", net.minecraft.nbt.Tag.TAG_INT);
                if (sizeTag.size() == 3) {
                    return new int[]{
                            Math.max(1, sizeTag.getInt(0)),
                            Math.max(1, sizeTag.getInt(1)),
                            Math.max(1, sizeTag.getInt(2))};
                }
            }
        } catch (IOException | RuntimeException e) {
            EasyPonders.LOGGER.warn("EasyPonders: cannot read size of {}", file.getFileName(), e);
        }
        return null;
    }

    public static Path importSchematic(Path source, String name) throws IOException {
        ensureDirs();
        String base = name.endsWith(".nbt") ? name.substring(0, name.length() - 4) : name;
        String safe = safePath(base);
        if (safe == null) {
            throw new IOException("Invalid schematic name '" + name + "'.");
        }
        Path target = structuresDir().resolve(safe + ".nbt");
        Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
        return target;
    }
}
