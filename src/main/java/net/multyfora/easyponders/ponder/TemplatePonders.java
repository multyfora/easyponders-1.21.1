package net.multyfora.easyponders.ponder;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.multyfora.easyponders.EasyPonders;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class TemplatePonders {
    private static final Gson GSON = new GsonBuilder().create();
    private static final String ROOT = "/assets/easyponders/templates/";

    private static volatile List<Template> cache;

    private TemplatePonders() {
    }

    public static final class Template {
        public String id = "";
        public String name = "";
        public String description = "";
        public String iconItem = "";
        public String schematic = "";
        public ProjectModel project = new ProjectModel();

        public String schematicResource() {
            String path = schematic == null ? "" : schematic.trim();
            if (path.endsWith(".nbt")) {
                path = path.substring(0, path.length() - 4);
            }
            return ROOT + path + ".nbt";
        }

        public ProjectModel.SceneDef scene() {
            if (project == null || project.scenes == null || project.scenes.isEmpty()) {
                return null;
            }
            return project.scenes.get(0);
        }

        public int stepCount() {
            ProjectModel.SceneDef scene = scene();
            return scene == null || scene.steps == null ? 0 : scene.steps.size();
        }
    }

    public static List<Template> all() {
        List<Template> local = cache;
        if (local == null) {
            synchronized (TemplatePonders.class) {
                local = cache;
                if (local == null) {
                    cache = local = load();
                }
            }
        }
        return local;
    }

    public static Optional<Template> byId(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        for (Template template : all()) {
            if (template.id.equals(id)) {
                return Optional.of(template);
            }
        }
        return Optional.empty();
    }

    public static ProjectModel instantiate(Template template, String anchorItem) {
        if (template == null || template.project == null) {
            throw new IllegalArgumentException("Unknown template");
        }
        ProjectModel copy = GSON.fromJson(GSON.toJson(template.project), ProjectModel.class);
        ProjectStore.sanitize(copy);
        copy.anchorItem = anchorItem == null ? "" : anchorItem;
        copy.anchors = new ArrayList<>();
        if (!copy.anchorItem.isBlank()) {
            copy.anchors.add(copy.anchorItem);
        }
        String schematic = schematicName(template, copy.anchorItem);
        for (ProjectModel.SceneDef scene : copy.scenes) {
            scene.schematic = schematic;
            scene.titleId = titleId(template, copy.anchorItem, scene.id);
        }
        return copy;
    }

    public static String titleId(Template template, String anchorItem, String sceneId) {
        String scene = sceneId == null || sceneId.isBlank() ? template.id : sceneId;
        return "t_" + slug(template.id) + "_" + anchorKey(anchorItem) + "_" + slug(scene);
    }

    public static String schematicName(Template template, String anchorItem) {
        return "template_" + slug(template.schematic) + "_" + anchorKey(anchorItem);
    }

    private static String anchorKey(String anchorItem) {
        String raw = anchorItem == null ? "" : anchorItem;
        return slug(raw) + "_" + shortHash(raw);
    }

    private static String shortHash(String raw) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder out = new StringBuilder(8);
            for (int i = 0; i < 4; i++) {
                out.append(String.format("%02x", bytes[i]));
            }
            return out.toString();
        } catch (NoSuchAlgorithmException e) {
            return Integer.toHexString(raw.hashCode());
        }
    }

    public static void ensureSchematic(Template template, String targetName) throws IOException {
        String safe = SchematicStore.safePath(targetName);
        if (safe == null) {
            throw new IOException("Invalid template schematic name '" + targetName + "'");
        }
        Path target = SchematicStore.structuresDir().resolve(safe + ".nbt");
        Files.createDirectories(target.getParent());
        Path partial = target.resolveSibling(target.getFileName() + ".part");
        try (InputStream in = openSchematic(template)) {
            Files.copy(in, partial, StandardCopyOption.REPLACE_EXISTING);
        }
        Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING);
    }

    public static InputStream openSchematic(Template template) throws IOException {
        if (template == null || template.schematic == null || template.schematic.isBlank()) {
            throw new IOException("Template has no schematic");
        }
        return open(template.schematicResource());
    }

    private static List<Template> load() {
        List<Template> templates = new ArrayList<>();
        try (Reader reader = new InputStreamReader(open(ROOT + "index.json"), StandardCharsets.UTF_8)) {
            JsonElement root = JsonParser.parseReader(reader);
            if (!root.isJsonArray()) {
                EasyPonders.LOGGER.warn("EasyPonders: template index is not an array");
                return Collections.emptyList();
            }
            JsonArray ids = root.getAsJsonArray();
            for (JsonElement element : ids) {
                if (!element.isJsonPrimitive()) {
                    continue;
                }
                String id = element.getAsString();
                Template template = read(id);
                if (template != null) {
                    templates.add(template);
                }
            }
        } catch (IOException | RuntimeException e) {
            EasyPonders.LOGGER.warn("EasyPonders: could not load the bundled Ponder templates", e);
        }
        return Collections.unmodifiableList(templates);
    }

    private static Template read(String id) {
        try (Reader reader = new InputStreamReader(
                open(ROOT + id + ".json"), StandardCharsets.UTF_8)) {
            Template template = GSON.fromJson(reader, Template.class);
            if (template == null || !id.equals(template.id)) {
                EasyPonders.LOGGER.warn("EasyPonders: template file '{}' has the wrong id", id);
                return null;
            }
            if (template.name == null || template.name.isBlank()
                    || template.schematic == null || template.schematic.isBlank()) {
                EasyPonders.LOGGER.warn("EasyPonders: template '{}' is incomplete", id);
                return null;
            }
            String path = template.schematic.replace('\\', '/');
            if (path.startsWith("/") || path.contains("..") || path.contains(":")) {
                EasyPonders.LOGGER.warn("EasyPonders: template '{}' has an unsafe schematic path", id);
                return null;
            }
            if (template.project == null || template.project.scenes == null
                    || template.project.scenes.size() != 1 || template.project.scenes.get(0) == null) {
                EasyPonders.LOGGER.warn("EasyPonders: template '{}' must have exactly one scene", id);
                return null;
            }
            return template;
        } catch (IOException | RuntimeException e) {
            EasyPonders.LOGGER.warn("EasyPonders: could not read template '{}'", id, e);
            return null;
        }
    }

    private static InputStream open(String path) throws IOException {
        InputStream in = TemplatePonders.class.getResourceAsStream(path);
        if (in != null) {
            return in;
        }
        try {
            var modList = net.neoforged.fml.ModList.get();
            var info = modList == null ? null : modList.getModFileById(EasyPonders.MODID);
            if (info != null) {
                Path file = info.getFile().findResource(path.startsWith("/") ? path.substring(1) : path);
                if (file != null && Files.isRegularFile(file)) {
                    return Files.newInputStream(file);
                }
            }
        } catch (RuntimeException ignored) {
        }
        throw new IOException("Missing bundled resource " + path);
    }

    private static String slug(String raw) {
        String text = raw == null ? "" : raw.toLowerCase(Locale.ROOT);
        text = text.replace(':', '_').replace('/', '_');
        text = text.replaceAll("[^a-z0-9_-]", "_");
        text = text.replaceAll("_+", "_");
        text = text.replaceAll("^_+|_+$", "");
        if (text.length() > 48) {
            text = text.substring(0, 48);
            text = text.replaceAll("_+$", "");
        }
        return text.isEmpty() ? "template" : text;
    }
}
