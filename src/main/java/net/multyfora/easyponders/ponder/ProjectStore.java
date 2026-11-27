package net.multyfora.easyponders.ponder;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.multyfora.easyponders.EasyPonders;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

public final class ProjectStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private ProjectStore() {
    }

    private static void dropExplicitNulls(com.google.gson.JsonElement element) {
        if (element == null) {
            return;
        }
        if (element.isJsonArray()) {
            for (var item : element.getAsJsonArray()) {
                dropExplicitNulls(item);
            }
            return;
        }
        if (!element.isJsonObject()) {
            return;
        }
        com.google.gson.JsonObject object = element.getAsJsonObject();
        List<String> nulls = new ArrayList<>();
        for (var entry : object.entrySet()) {
            if (entry.getValue().isJsonNull()) {
                nulls.add(entry.getKey());
            }
        }
        for (String key : nulls) {
            object.remove(key);
        }
        for (var entry : object.entrySet()) {
            dropExplicitNulls(entry.getValue());
        }
    }

    public static Path projectsDir() {
        return FMLPaths.CONFIGDIR.get().resolve(EasyPonders.MODID).resolve("projects");
    }

    public static String fileNameForAnchor(String anchorItem) {
        String anchor = anchorItem == null ? "" : anchorItem;
        Path encoded = projectsDir().resolve(encodedFileName(anchor));
        if (Files.isRegularFile(encoded) && legacyBelongsTo(encoded, anchor)) {
            return encoded.getFileName().toString();
        }
        Path legacy = projectsDir().resolve(legacyFileName(anchor));
        if (Files.isRegularFile(legacy) && !legacyBelongsTo(legacy, anchor)) {
            return encodedFileName(anchor);
        }
        return legacyFileName(anchor);
    }

    private static String legacyFileName(String anchorItem) {
        return anchorItem.replace(':', '_').replace('/', '_') + ".json";
    }

    private static String encodedFileName(String anchorItem) {
        StringBuilder out = new StringBuilder(anchorItem.length() + 8);
        for (int i = 0; i < anchorItem.length(); i++) {
            char c = anchorItem.charAt(i);
            switch (c) {
                case '%' -> out.append("%25");
                case ':' -> out.append("%3A");
                case '/' -> out.append("%2F");
                default -> out.append(c);
            }
        }
        return out.append(".json").toString();
    }

    private static boolean legacyBelongsTo(Path file, String anchorItem) {
        try {
            ProjectModel model = load(file);
            return AnchorIds.normalize(model.anchorItem).equals(AnchorIds.normalize(anchorItem));
        } catch (IOException | RuntimeException e) {
            return true;
        }
    }

    public static List<Path> listFiles() {
        List<Path> files = new ArrayList<>();
        Path dir = projectsDir();
        if (!Files.isDirectory(dir)) {
            return files;
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "*.json")) {
            for (Path path : stream) {
                files.add(path);
            }
        } catch (IOException e) {
            EasyPonders.LOGGER.warn("Failed to list EasyPonders projects", e);
        }
        files.sort(null);
        return files;
    }

    public static ProjectModel load(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            com.google.gson.JsonElement tree = com.google.gson.JsonParser.parseReader(reader);
            if (tree == null || tree.isJsonNull()) {
                throw new IOException("Empty project file: " + file);
            }
            dropExplicitNulls(tree);
            ProjectModel project = GSON.fromJson(tree, ProjectModel.class);
            if (project == null) {
                throw new IOException("Empty project file: " + file);
            }
            sanitize(project);
            return project;
        } catch (JsonParseException e) {
            throw new IOException("Invalid project JSON: " + file, e);
        }
    }

    public static void sanitize(ProjectModel project) {
        if (project.anchorItem == null) {
            project.anchorItem = "";
        }
        if (project.version > ProjectModel.VERSION) {
            EasyPonders.LOGGER.warn("EasyPonders: project for '{}' was written by a newer studio "
                    + "(format version {}, this studio understands {}); it is loaded as-is and any "
                    + "unknown fields are preserved, but some features may be missing",
                    project.anchorItem, project.version, ProjectModel.VERSION);
        }
        ProjectMigrations.migrate(project);
        if (project.anchors == null) {
            project.anchors = new ArrayList<>();
        }
        if (project.sharedTexts == null) {
            project.sharedTexts = new ArrayList<>();
        }
        if (project.indexExclusions == null) {
            project.indexExclusions = new ArrayList<>();
        }
        if (project.tags == null) {
            project.tags = new ArrayList<>();
        }
        if (project.macros == null) {
            project.macros = new ArrayList<>();
        }
        if (project.scenes == null) {
            project.scenes = new ArrayList<>();
        }
        project.scenes = new ArrayList<>(project.scenes);
        project.scenes.removeIf(scene -> scene == null);
        for (ProjectModel.SceneDef scene : project.scenes) {
            if (scene.id == null) {
                scene.id = "";
            }
            if (scene.titleId == null) {
                scene.titleId = "";
            }
            if (scene.titleFallback == null) {
                scene.titleFallback = "";
            }
            if (scene.schematic == null) {
                scene.schematic = "";
            }
            if (scene.basePlate == null || scene.basePlate.length != 3) {
                scene.basePlate = new int[]{0, 0, 5};
            }
            if (scene.selections == null) {
                scene.selections = new ArrayList<>();
            }
            if (scene.tags == null) {
                scene.tags = new ArrayList<>();
            }
            if (scene.order == null) {
                scene.order = new ArrayList<>();
            }
            if (scene.points == null) {
                scene.points = new ArrayList<>();
            }
            scene.selections = new ArrayList<>(scene.selections);
            scene.selections.removeIf(def -> def == null);
            for (SelectionDef def : scene.selections) {
                if (def.name == null) {
                    def.name = "";
                }
                if (def.kind == null) {
                    def.kind = "";
                }
                if (def.params == null) {
                    def.params = new com.google.gson.JsonObject();
                }
            }
            if (scene.steps == null) {
                scene.steps = new ArrayList<>();
            }
            scene.steps = new ArrayList<>(scene.steps);
            scene.steps.removeIf(step -> step == null);
            for (Step step : scene.steps) {
                if (step.type == null) {
                    step.type = "";
                }
                if (step.params == null) {
                    step.params = new com.google.gson.JsonObject();
                }
            }
        }
    }

    public static List<LoadedProject> loadAll() {
        List<LoadedProject> projects = new ArrayList<>();
        for (Path file : listFiles()) {
            try {
                projects.add(new LoadedProject(file, load(file)));
            } catch (IOException | RuntimeException e) {
                EasyPonders.LOGGER.warn("Skipping EasyPonders project {}", file.getFileName(), e);
            }
        }
        return projects;
    }

    public static Path save(String anchorItem, ProjectModel project) throws IOException {
        Path dir = projectsDir();
        Files.createDirectories(dir);
        Path file = dir.resolve(fileNameForAnchor(anchorItem));
        Path part = file.resolveSibling(file.getFileName() + ".part");
        try (Writer writer = Files.newBufferedWriter(part, StandardCharsets.UTF_8)) {
            GSON.toJson(project, writer);
        }
        Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
        return file;
    }

    public record LoadedProject(Path file, ProjectModel project) {
    }
}
