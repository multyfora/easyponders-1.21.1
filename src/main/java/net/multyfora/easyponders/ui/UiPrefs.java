package net.multyfora.easyponders.ui;

import net.multyfora.easyponders.EasyPonders;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;

public final class UiPrefs {
    private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("easyponders").resolve("ui.properties");
    private static final Properties STORE = new Properties();
    private static boolean loaded;

    private UiPrefs() {
    }

    private static synchronized void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        if (!Files.isRegularFile(FILE)) {
            return;
        }
        try (InputStream in = Files.newInputStream(FILE)) {
            STORE.load(in);
        } catch (IOException e) {
            EasyPonders.LOGGER.warn("EasyPonders: could not read UI preferences", e);
        }
    }

    private static synchronized void save() {
        try {
            Files.createDirectories(FILE.getParent());
            try (OutputStream out = Files.newOutputStream(FILE)) {
                STORE.store(out, "EasyPonders studio UI preferences");
            }
        } catch (IOException e) {
            EasyPonders.LOGGER.warn("EasyPonders: could not write UI preferences", e);
        }
    }

    public static boolean flag(String key, boolean fallback) {
        load();
        return Boolean.parseBoolean(STORE.getProperty(key, String.valueOf(fallback)));
    }

    public static void setFlag(String key, boolean value) {
        load();
        STORE.setProperty(key, String.valueOf(value));
        save();
    }

    public static float number(String key, float fallback) {
        load();
        try {
            return Float.parseFloat(STORE.getProperty(key, String.valueOf(fallback)));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static void setNumber(String key, float value) {
        load();
        STORE.setProperty(key, String.valueOf(value));
        save();
    }

    public static Set<String> idSet(String key) {
        load();
        Set<String> ids = new LinkedHashSet<>();
        String raw = STORE.getProperty(key, "");
        for (String part : raw.split(",")) {
            String id = part.trim();
            if (!id.isEmpty()) {
                ids.add(id);
            }
        }
        return ids;
    }

    public static void setIdSet(String key, Set<String> ids) {
        load();
        STORE.setProperty(key, String.join(",", new ArrayList<>(ids)));
        save();
    }

    public static boolean contains(String key, String id) {
        return idSet(key).contains(id);
    }

    public static void toggle(String key, String id) {
        Set<String> ids = idSet(key);
        if (!ids.remove(id)) {
            ids.add(id);
        }
        setIdSet(key, ids);
    }

    public static List<String> idList(String key) {
        return new ArrayList<>(idSet(key));
    }
}
