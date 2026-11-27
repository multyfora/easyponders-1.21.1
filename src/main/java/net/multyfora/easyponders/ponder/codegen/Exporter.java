package net.multyfora.easyponders.ponder.codegen;

import net.multyfora.easyponders.EasyPonders;
import net.multyfora.easyponders.ponder.InstructionRegistry;
import net.multyfora.easyponders.ponder.ProjectModel;
import net.multyfora.easyponders.ponder.ProjectStore;
import net.multyfora.easyponders.ponder.SchematicStore;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

public final class Exporter {
    private Exporter() {
    }

    public record ExportResult(List<Path> files, List<String> notes) {
    }

    public static Path exportDir() {
        return FMLPaths.CONFIGDIR.get().resolve(EasyPonders.MODID).resolve("export");
    }

    static String anchorNamespace(ProjectModel project) {
        String anchor = project.anchorItem.contains(":")
                ? project.anchorItem.substring(0, project.anchorItem.indexOf(':'))
                : "minecraft";
        return anchor.isEmpty() ? "minecraft" : anchor;
    }

    public static ExportResult exportJava(List<ProjectStore.LoadedProject> projects) throws IOException {
        List<Path> files = new ArrayList<>();
        List<String> notes = new ArrayList<>();
        Path root = exportDir().resolve("java");
        clear(root);
        String namespace = javaNamespace(projects);
        String packageName = javaPackage(namespace);
        Path javaDir = root.resolve("src/main/java").resolve(packageName.replace('.', '/'));
        Path resources = root.resolve("src/main/resources/assets");
        Path schematicDir = resources.resolve(namespace).resolve("ponder");
        Files.createDirectories(javaDir);
        JavaEmitter.Bundle bundle = new JavaEmitter.Bundle(namespace);
        java.util.Set<String> classNames = new java.util.HashSet<>();
        classNames.add(PLUGIN_CLASS);
        List<String> sceneClasses = new ArrayList<>();
        for (ProjectStore.LoadedProject loaded : projects) {
            ProjectModel project = loaded.project();
            String className = unique(JavaEmitter.classNameFor(project), classNames);
            Path javaFile = javaDir.resolve(className + ".java");
            Files.writeString(javaFile, JavaEmitter.emit(project, className, packageName, bundle), StandardCharsets.UTF_8);
            files.add(javaFile);
            sceneClasses.add(className);
            for (ProjectModel.SceneDef scene : project.scenes) {
                exportSchematic(scene, schematicDir, files, notes);
            }
        }
        Path plugin = javaDir.resolve(PLUGIN_CLASS + ".java");
        Files.writeString(plugin, JavaEmitter.emitBundlePlugin(packageName, PLUGIN_CLASS, bundle, sceneClasses),
                StandardCharsets.UTF_8);
        files.add(plugin);
        Path lang = resources.resolve(namespace + "_ponder").resolve("lang/en_us.json");
        Files.createDirectories(lang.getParent());
        Files.writeString(lang, GSON.toJson(bundle.lang) + "\n", StandardCharsets.UTF_8);
        files.add(lang);
        Path readme = root.resolve("README.txt");
        Files.writeString(readme, javaReadme(namespace, packageName), StandardCharsets.UTF_8);
        files.add(readme);
        return new ExportResult(files, notes);
    }

    static final String PLUGIN_CLASS = "ExportedPonderPlugin";

    private static final com.google.gson.Gson GSON = new com.google.gson.GsonBuilder()
            .setPrettyPrinting().disableHtmlEscaping().create();

    private static final java.util.Set<String> FOREIGN_NAMESPACES = java.util.Set.of("minecraft", "create", "ponder");

    static String javaNamespace(List<ProjectStore.LoadedProject> projects) {
        String configured = net.multyfora.easyponders.Config.exportNamespace().toLowerCase(java.util.Locale.ROOT);
        if (configured.matches("[a-z0-9_.-]+")) {
            return configured;
        }
        for (ProjectStore.LoadedProject loaded : projects) {
            String ns = anchorNamespace(loaded.project());
            if (!FOREIGN_NAMESPACES.contains(ns) && ns.matches("[a-z0-9_.-]+")) {
                return ns;
            }
        }
        return "easyponders_export";
    }

    static String javaPackage(String namespace) {
        String configured = net.multyfora.easyponders.Config.exportPackage();
        if (configured.matches("[A-Za-z_$][A-Za-z0-9_$]*(\\.[A-Za-z_$][A-Za-z0-9_$]*)*")) {
            return configured;
        }
        return Codegen.javaIdent(namespace.replace('.', '_').replace('-', '_'), "export") + ".ponder";
    }

    private static String javaReadme(String namespace, String packageName) {
        String pkgPath = packageName.replace('.', '/');
        return "EasyPonders Java export\n"
                + "\n"
                + "1. Copy the src folder next to this file into the root of your mod project.\n"
                + "   It merges into your existing src/main.\n"
                + "2. Your mod must depend on Create 6 (and so on Ponder), like any Create addon.\n"
                + "3. Build and run. The scenes register themselves on the client; there is no\n"
                + "   code to call and nothing to rename.\n"
                + "\n"
                + "What is in here\n"
                + "  src/main/java/" + pkgPath + "/" + PLUGIN_CLASS + ".java\n"
                + "      The Ponder plugin. It adds itself to Ponder on client setup.\n"
                + "  src/main/java/" + pkgPath + "/*Scenes.java\n"
                + "      One class per exported item, one method per scene.\n"
                + "  src/main/resources/assets/" + namespace + "/ponder/*.nbt\n"
                + "      The schematics the scenes load.\n"
                + "  src/main/resources/assets/" + namespace + "_ponder/lang/en_us.json\n"
                + "      Scene titles and texts. Ponder reads these from lang files, so keep it.\n"
                + "      Translate by adding e.g. de_de.json next to it. It sits in its own\n"
                + "      folder so it never overwrites your mod's en_us.json.\n"
                + "\n"
                + "The namespace (" + namespace + ") and package (" + packageName + ") come from\n"
                + "export.javaNamespace and export.javaPackage in config/easyponders-common.toml.\n"
                + "This folder is rebuilt from scratch on every export.\n";
    }

    private static void clear(Path dir) throws IOException {
        if (Files.isDirectory(dir)) {
            try (var walk = Files.walk(dir)) {
                for (Path path : walk.sorted(java.util.Comparator.reverseOrder()).toList()) {
                    Files.delete(path);
                }
            }
        }
        Files.createDirectories(dir);
    }

    private static String unique(String base, java.util.Set<String> used) {
        String candidate = base;
        int counter = 2;
        while (!used.add(candidate)) {
            candidate = base + counter++;
        }
        return candidate;
    }

    public static ExportResult exportKubeJS(List<ProjectStore.LoadedProject> projects) throws IOException {
        List<Path> files = new ArrayList<>();
        List<String> notes = new ArrayList<>();
        Path root = exportDir().resolve("kubejs");
        clear(root);
        Path dir = root.resolve("client_scripts");
        Path schematicDir = root.resolve("assets/kubejs/ponder");
        Files.createDirectories(dir);
        int particleSteps = 0;
        java.util.Set<String> scriptNames = new java.util.HashSet<>();
        for (ProjectStore.LoadedProject loaded : projects) {
            ProjectModel project = loaded.project();
            String fileName = KubeJSemitter.fileNameFor(project);
            String stem = fileName.endsWith(".js") ? fileName.substring(0, fileName.length() - 3) : fileName;
            Path script = dir.resolve(unique(stem, scriptNames) + ".js");
            Files.writeString(script, KubeJSemitter.emit(project), StandardCharsets.UTF_8);
            files.add(script);
            for (ProjectModel.SceneDef scene : project.scenes) {
                exportSchematic(scene, schematicDir, files, notes);
                particleSteps += countSteps(scene, InstructionRegistry.EFFECT_PARTICLES);
            }
        }
        if (particleSteps > 0) {
            notes.add(particleSteps + " effect.particles step(s) export as commented outlines: "
                    + "Ponder for KubeJS has no ParticleType binding. Export Java to keep them, "
                    + "or port the outline by hand.");
        }
        Path readme = root.resolve("README.txt");
        Files.writeString(readme, KUBEJS_README, StandardCharsets.UTF_8);
        files.add(readme);
        return new ExportResult(files, notes);
    }

    private static final String KUBEJS_README = "EasyPonders KubeJS export\n"
            + "\n"
            + "Needs KubeJS, Create and Ponder for KubeJS in the instance.\n"
            + "\n"
            + "1. Copy the client_scripts and assets folders next to this file into the\n"
            + "   instance's kubejs folder, so you end up with\n"
            + "     kubejs/client_scripts/ponder_*.js\n"
            + "     kubejs/assets/kubejs/ponder/*.nbt\n"
            + "2. Start the game, or if it is running: F3+T to load the schematics, then\n"
            + "   /kubejs reload client_scripts.\n"
            + "3. Hold W over the item (or run /ponder <item>) to watch it.\n"
            + "\n"
            + "This folder is rebuilt from scratch on every export.\n";

    private static int countSteps(ProjectModel.SceneDef scene, String type) {
        int count = 0;
        for (var step : scene.steps) {
            if (step.enabled && type.equals(step.type)) {
                count++;
            }
        }
        return count;
    }

    private static void exportSchematic(ProjectModel.SceneDef scene, Path targetDir,
            List<Path> files, List<String> notes) throws IOException {
        String ref = scene.schematic == null ? "" : scene.schematic.trim();
        if (ref.isEmpty()) {
            Path target = targetDir.resolve(JavaEmitter.exportedSchematic(scene) + ".nbt");
            if (!Files.exists(target)) {
                int size = scene.basePlate != null && scene.basePlate.length == 3 ? scene.basePlate[2] : 5;
                net.multyfora.easyponders.ponder.BasePlateSchematics.write(size, target);
                files.add(target);
            }
            return;
        }
        Path source = SchematicStore.resolve(ref);
        if (source == null) {
            notes.add("Scene '" + scene.id + "': schematic '" + ref + "' not found or unsafe; skipped.");
            return;
        }
        String path = SchematicStore.safePath(ref).toLowerCase(java.util.Locale.ROOT);
        if (!path.matches("[a-z0-9/._-]+")) {
            notes.add("Scene '" + scene.id + "': schematic '" + ref + "' is not a legal asset path; skipped.");
            return;
        }
        Path target = targetDir.resolve(path + ".nbt");
        Files.createDirectories(target.getParent());
        Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
        if (!files.contains(target)) {
            files.add(target);
        }
    }
}
