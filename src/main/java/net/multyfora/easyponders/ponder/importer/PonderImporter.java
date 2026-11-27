package net.multyfora.easyponders.ponder.importer;

import net.createmod.ponder.api.level.PonderLevel;
import net.createmod.ponder.api.registration.StoryBoardEntry;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.foundation.PonderIndex;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.instruction.PonderInstruction;
import net.createmod.ponder.foundation.registration.PonderLocalization;
import net.createmod.ponder.foundation.registration.PonderSceneRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.multyfora.easyponders.EasyPonders;
import net.multyfora.easyponders.ponder.AnchorIds;
import net.multyfora.easyponders.ponder.LangInjector;
import net.multyfora.easyponders.ponder.PonderBridge;
import net.multyfora.easyponders.ponder.ProjectModel;
import net.multyfora.easyponders.ponder.ProjectStore;
import net.multyfora.easyponders.ponder.SchematicStore;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

public final class PonderImporter {
    private PonderImporter() {
    }

    public record Recording(PonderSources.Source source, ImportRecorder recorder, RuntimeException failure) {
        PonderScene scene() {
            return recorder.scene;
        }
    }

    public record ImportedScene(ProjectModel.SceneDef scene, int converted, int replayed, String problem) {
    }

    public record Summary(String anchorItem, List<ImportedScene> scenes, int skipped, boolean created) {
        public int replayed() {
            int total = 0;
            for (ImportedScene scene : scenes) {
                total += scene.replayed();
            }
            return total;
        }

        public int converted() {
            int total = 0;
            for (ImportedScene scene : scenes) {
                total += scene.converted();
            }
            return total;
        }
    }

    public static Recording record(PonderSources.Source source) {
        StoryBoardEntry entry = source.entry();
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            throw new IllegalStateException("Ponder scenes can only be imported in a world");
        }
        StructureTemplate template = PonderSceneRegistry.loadSchematic(entry.getSchematicLocation());
        PonderLevel level = new PonderLevel(BlockPos.ZERO, minecraft.level);
        template.placeInWorld(level, BlockPos.ZERO, BlockPos.ZERO, new StructurePlaceSettings(), level.random,
                Block.UPDATE_CLIENTS);
        level.createBackup();
        PonderScene scene = new PonderScene(level, localization(), entry.getNamespace(), entry.getComponent(),
                entry.getTags(), entry.getOrderingEntries());
        SceneBuilder builder = scene.builder();
        var util = scene.getSceneBuildingUtil();
        RuntimeException[] failure = {null};
        ImportRecorder recorder = ImportRecorder.record(scene, () -> {
            try {
                entry.getBoard().program(builder, util);
            } catch (RuntimeException e) {
                failure[0] = e;
            }
        });
        if (failure[0] != null) {
            EasyPonders.LOGGER.warn("EasyPonders: the storyboard of '{}' threw while it was recorded; "
                    + "keeping the {} instruction(s) before the error", source.key(),
                    recorder.schedule.size(), failure[0]);
        }
        return new Recording(source, recorder, failure[0]);
    }

    public static ImportRecorder recordInto(PonderSources.Source source, PonderScene scene) {
        List<PonderInstruction> schedule = Reflect.schedule(scene);
        int mark = schedule.size();
        Map<java.lang.reflect.Field, Object> saved = SceneState.save(scene);
        SceneBuilder builder = scene.builder();
        var util = scene.getSceneBuildingUtil();
        ImportRecorder recorder;
        try {
            recorder = ImportRecorder.record(scene, () -> {
                try {
                    source.entry().getBoard().program(builder, util);
                } catch (RuntimeException e) {
                    EasyPonders.LOGGER.warn("EasyPonders: the storyboard of '{}' threw while it was replayed",
                            source.key(), e);
                }
            });
        } finally {
            SceneState.restore(scene, saved);
        }
        recorder.detach(mark);
        return recorder;
    }

    private static PonderLocalization localization() {
        if (PonderIndex.getLangAccess() instanceof PonderLocalization localization) {
            return localization;
        }
        throw new IllegalStateException("Ponder's localization is not the expected type");
    }

    public static ImportedScene importScene(PonderSources.Source source, ProjectModel project) throws IOException {
        Recording recording = record(source);
        PonderScene scene = recording.scene();
        ResourceLocation id = scene.getId();

        ProjectModel.SceneDef def = new ProjectModel.SceneDef();
        def.id = uniqueSceneId(project, id.getPath());
        def.titleId = "i_" + slug(id.getNamespace() + "_" + id.getPath()) + "_" + anchorHash(project.anchorItem);
        String title = scene.getTitle();
        def.titleFallback = title == null || title.isBlank() ? def.id : title;
        def.basePlate = new int[]{scene.getBasePlateOffsetX(), scene.getBasePlateOffsetZ(), scene.getBasePlateSize()};
        def.scale = scene.getScaleFactor() != 1f ? scene.getScaleFactor() : null;
        def.offsetY = scene.getYOffset() != 0f ? scene.getYOffset() : null;
        def.removeShadow = scene.shouldHidePlatformShadow();
        def.autoFinish = false;
        def.importedFrom = source.key();
        def.replacesOriginal = true;
        for (ResourceLocation tag : source.entry().getTags()) {
            def.tags.add(tag.toString());
        }
        for (StoryBoardEntry.SceneOrderingEntry order : source.entry().getOrderingEntries()) {
            def.order.add(new ProjectModel.SceneDef.OrderEntry(order.type().name(),
                    order.sceneId().getNamespace(), order.sceneId().getPath()));
        }
        def.schematic = copySchematic(source.schematic(), project.anchorItem);

        SceneConverter converter = new SceneConverter(recording.recorder(), source.key(), def);
        converter.convert();
        String problem = recording.failure() == null ? null
                : "The original storyboard stopped with " + recording.failure().getClass().getSimpleName()
                        + "; the scene ends where it did.";
        return new ImportedScene(def, converter.converted, converter.replayed, problem);
    }

    public static Summary importItem(String anchorItem) throws IOException {
        String anchor = AnchorIds.normalize(anchorItem);
        List<PonderSources.Source> sources = PonderSources.forComponent(anchor);
        if (sources.isEmpty()) {
            throw new IOException("No other mod registers a Ponder scene for " + anchor);
        }
        ProjectModel project = null;
        for (ProjectStore.LoadedProject loaded : ProjectStore.loadAll()) {
            if (AnchorIds.normalize(loaded.project().anchorItem).equals(anchor)) {
                project = loaded.project();
                break;
            }
        }
        boolean created = project == null;
        if (created) {
            project = new ProjectModel();
            project.anchorItem = anchor;
            project.anchors.add(anchor);
        }
        Set<String> already = new HashSet<>();
        for (ProjectModel.SceneDef scene : project.scenes) {
            if (scene != null && scene.importedFrom != null) {
                already.add(scene.importedFrom);
            }
        }
        List<ImportedScene> imported = new ArrayList<>();
        int skipped = 0;
        for (PonderSources.Source source : sources) {
            if (already.contains(source.key())) {
                skipped++;
                continue;
            }
            ImportedScene scene = importScene(source, project);
            project.scenes.add(scene.scene());
            imported.add(scene);
        }
        if (!imported.isEmpty()) {
            ProjectStore.save(anchor, project);
            PonderBridge.reloadScenes();
            LangInjector.injectProjects(ProjectStore.loadAll());
        }
        EasyPonders.LOGGER.info("EasyPonders: imported {} Ponder scene(s) for {} ({} skipped as already imported)",
                imported.size(), anchor, skipped);
        return new Summary(anchor, imported, skipped, created);
    }

    private static String copySchematic(ResourceLocation location, String anchorItem) throws IOException {
        ResourceLocation file = ResourceLocation.fromNamespaceAndPath(location.getNamespace(),
                "ponder/" + location.getPath() + ".nbt");
        Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(file);
        if (resource.isEmpty()) {
            EasyPonders.LOGGER.warn("EasyPonders: Ponder schematic {} is missing; the imported scene has none", file);
            return "";
        }
        String name = "imp_" + slug(location.getNamespace() + "_" + location.getPath()) + "_" + anchorHash(anchorItem);
        SchematicStore.ensureDirs();
        Path target = SchematicStore.structuresDir().resolve(name + ".nbt");
        if (Files.isRegularFile(target)) {
            return name;
        }
        Path partial = target.resolveSibling(target.getFileName() + ".part");
        try (InputStream in = resource.get().open()) {
            Files.copy(in, partial, StandardCopyOption.REPLACE_EXISTING);
        }
        Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING);
        return name;
    }

    private static String uniqueSceneId(ProjectModel project, String raw) {
        String base = slug(raw);
        String candidate = base;
        int counter = 2;
        while (sceneIdTaken(project, candidate)) {
            candidate = base + "_" + counter++;
        }
        return candidate;
    }

    private static boolean sceneIdTaken(ProjectModel project, String id) {
        for (ProjectModel.SceneDef scene : project.scenes) {
            if (scene != null && id.equals(scene.id)) {
                return true;
            }
        }
        return false;
    }

    static String slug(String raw) {
        String text = raw == null ? "" : raw.toLowerCase(Locale.ROOT);
        text = text.replaceAll("[^a-z0-9_-]", "_").replaceAll("_+", "_").replaceAll("^_+|_+$", "");
        if (text.length() > 48) {
            text = text.substring(0, 48).replaceAll("_+$", "");
        }
        return text.isEmpty() ? "scene" : text;
    }

    private static String anchorHash(String anchorItem) {
        String raw = anchorItem == null ? "" : anchorItem;
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder out = new StringBuilder(8);
            for (int i = 0; i < 4; i++) {
                out.append(String.format("%02x", bytes[i]));
            }
            return out.toString();
        } catch (NoSuchAlgorithmException e) {
            return Integer.toHexString(raw.hashCode());
        }
    }
}
