package net.multyfora.easyponders.ui;

import net.multyfora.easyponders.EasyPonders;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

public final class ThemeStore {
    private ThemeStore() {
    }

    public static Path root() {
        return FMLPaths.CONFIGDIR.get().resolve("easyponders");
    }

    public static Path themesDir() {
        return root().resolve("themes");
    }

    public static Path activeFile() {
        return root().resolve("theme.json");
    }

    public static Optional<ThemePalette> loadActive() {
        Path file = activeFile();
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        try {
            ThemePalette palette = ThemePalette.load(file);
            String retired = ThemePalette.retiredDefaultOf(readJson(file));
            if (retired != null) {
                offerRetired(retired);
                return Optional.empty();
            }
            return Optional.of(palette);
        } catch (IOException e) {
            EasyPonders.LOGGER.warn("EasyPonders: could not read theme.json; the default palette is in use", e);
            return Optional.empty();
        }
    }

    private static com.google.gson.JsonObject readJson(Path file) {
        try {
            return com.google.gson.JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static void offerRetired(String name) {
        Path file = themesDir().resolve(name + ".json");
        if (Files.exists(file)) {
            return;
        }
        try {
            ThemePalette.retired(name).save(file);
        } catch (IOException e) {
            EasyPonders.LOGGER.warn("EasyPonders: could not write themes/{}.json", name, e);
        }
    }

    public static boolean saveActive(ThemePalette palette) {
        try {
            palette.save(activeFile());
            return true;
        } catch (IOException e) {
            EasyPonders.LOGGER.warn("EasyPonders: could not write theme.json", e);
            return false;
        }
    }

    public record Entry(String name, Path path) {
    }

    public static List<Entry> available() {
        Path dir = themesDir();
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        List<Entry> entries = new ArrayList<>();
        try (Stream<Path> files = Files.list(dir)) {
            files.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json"))
                    .sorted(Comparator.comparing(path -> path.getFileName().toString()))
                    .forEach(path -> entries.add(new Entry(stem(path.getFileName().toString()), path)));
        } catch (IOException e) {
            EasyPonders.LOGGER.warn("EasyPonders: could not list the themes folder", e);
        }
        return entries;
    }

    public static ThemePalette load(Path file) throws IOException {
        return ThemePalette.load(file);
    }

    public static Path export(ThemePalette palette, String requestedName) throws IOException {
        String display = requestedName == null || requestedName.isBlank() ? "theme" : requestedName.trim();
        String fileName = sanitizeName(display);
        ThemePalette copy = palette.copy();
        copy.setName(display);
        Path file = themesDir().resolve(fileName + ".json");
        copy.save(file);
        return file;
    }

    public static String sanitizeName(String name) {
        String base = name == null ? "" : name.trim();
        if (base.toLowerCase(Locale.ROOT).endsWith(".json")) {
            base = base.substring(0, base.length() - 5);
        }
        base = base.replaceAll("[^A-Za-z0-9 _-]", "_")
                .replaceAll("_+", "_")
                .replaceAll("^[ _]+", "")
                .replaceAll("[ _]+$", "");
        if (base.isEmpty()) {
            base = "theme";
        }
        if (base.length() > 48) {
            base = base.substring(0, 48).replaceAll("[ _]+$", "");
        }
        return base;
    }

    private static String stem(String fileName) {
        return fileName.toLowerCase(Locale.ROOT).endsWith(".json")
                ? fileName.substring(0, fileName.length() - 5)
                : fileName;
    }
}
