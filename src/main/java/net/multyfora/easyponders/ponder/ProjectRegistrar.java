package net.multyfora.easyponders.ponder;

import net.createmod.ponder.api.registration.IndexExclusionHelper;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.SharedTextRegistrationHelper;
import net.createmod.ponder.api.registration.StoryBoardEntry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.multyfora.easyponders.EasyPonders;

import java.util.ArrayList;
import java.util.List;

public final class ProjectRegistrar {
    private ProjectRegistrar() {
    }

    public static int registerAll(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        SchematicStore.ensureDirs();
        var loaded = ProjectStore.loadAll();
        int scenes = 0;
        for (ProjectStore.LoadedProject project : loaded) {
            scenes += registerProject(helper, project.project());
        }
        LangInjector.injectProjects(loaded);
        EasyPonders.LOGGER.info("EasyPonders: registered {} scene(s) from {} project(s)",
                scenes, loaded.size());
        return scenes;
    }

    private static int registerProject(PonderSceneRegistrationHelper<ResourceLocation> helper, ProjectModel project) {
        List<ResourceLocation> anchors = new ArrayList<>();
        for (String raw : project.resolvedAnchors()) {
            try {
                anchors.add(AnchorIds.parseLenient(raw));
            } catch (RuntimeException e) {
                EasyPonders.LOGGER.warn("EasyPonders: skipping bad anchor '{}'", raw);
            }
        }
        if (anchors.isEmpty()) {
            EasyPonders.LOGGER.warn("EasyPonders: project has no anchors; skipping its scenes");
            return 0;
        }
        int count = 0;
        for (ProjectModel.SceneDef scene : project.scenes) {
            String schematic = registrationPath(scene.schematic);
            ProjectModel.SceneDef captured = scene;
            ProjectModel.SceneDef expanded = FlowExpander.expand(scene, project.macros);
            try {
                helper.forComponents(anchors).addStoryBoard(schematic,
                        (sceneBuilder, util) -> StoryboardCompiler.play(expanded, sceneBuilder, util),
                        entry -> applyMetadata(entry, captured));
                count++;
            } catch (RuntimeException e) {
                EasyPonders.LOGGER.warn("EasyPonders: failed to register scene '{}' for '{}'",
                        scene.id, project.anchorItem, e);
            }
        }
        return count;
    }

    private static void applyMetadata(StoryBoardEntry entry, ProjectModel.SceneDef scene) {
        if (scene.tags != null) {
            for (String tag : scene.tags) {
                try {
                    entry.highlightTag(ResourceLocation.parse(tag));
                } catch (RuntimeException e) {
                    EasyPonders.LOGGER.warn("EasyPonders: bad tag '{}' on scene '{}'", tag, scene.id);
                }
            }
        }
        if (scene.highlightAllTags) {
            entry.highlightAllTags();
        }
        if (scene.order != null) {
            for (ProjectModel.SceneDef.OrderEntry order : scene.order) {
                if (order == null || order.sceneId == null || order.sceneId.isBlank()) {
                    continue;
                }
                if ("AFTER".equalsIgnoreCase(order.type)) {
                    entry.orderAfter(order.namespace, order.sceneId);
                } else {
                    entry.orderBefore(order.namespace, order.sceneId);
                }
            }
        }
    }

    public static void registerTags(
            net.createmod.ponder.api.registration.PonderTagRegistrationHelper<ResourceLocation> helper) {
        for (ProjectStore.LoadedProject loaded : ProjectStore.loadAll()) {
            ProjectModel project = loaded.project();
            if (project.tags == null) {
                continue;
            }
            for (ProjectModel.ProjectTag tag : project.tags) {
                if (tag == null || tag.id == null || tag.id.isBlank()) {
                    continue;
                }
                ResourceLocation id = ResourceLocation.tryParse(tag.id);
                if (id == null) {
                    EasyPonders.LOGGER.warn("EasyPonders: bad tag id '{}'", tag.id);
                    continue;
                }
                net.createmod.ponder.api.registration.TagBuilder builder = helper.registerTag(id);
                if (tag.title != null && !tag.title.isBlank()) {
                    builder.title(tag.title);
                }
                if (tag.description != null && !tag.description.isBlank()) {
                    builder.description(tag.description);
                }
                if (tag.icon != null && !tag.icon.isBlank()) {
                    ResourceLocation icon = ResourceLocation.tryParse(tag.icon);
                    if (icon != null) {
                        builder.icon(icon);
                    }
                } else if (tag.idAsIcon) {
                    builder.idAsIcon();
                } else if (tag.iconItem != null && !tag.iconItem.isBlank()) {
                    String itemId = tag.iconItem.contains(":") ? tag.iconItem : "minecraft:" + tag.iconItem;
                    Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(itemId));
                    if (item != Items.AIR) {
                        builder.item(item, false, false);
                    }
                }
                if (tag.addToIndex) {
                    builder.addToIndex();
                }
                builder.register();

                if (tag.members != null) {
                    for (String member : tag.members) {
                        if (member == null || member.isBlank()) {
                            continue;
                        }
                        String normalized = member.contains(":") ? member : "minecraft:" + member;
                        ResourceLocation component = ResourceLocation.tryParse(normalized);
                        if (component != null) {
                            helper.addToTag(id).add(component);
                        }
                    }
                }
            }
        }
    }

    public static void registerSharedTexts(SharedTextRegistrationHelper helper) {        for (ProjectStore.LoadedProject loaded : ProjectStore.loadAll()) {
            ProjectModel project = loaded.project();
            if (project.sharedTexts == null) {
                continue;
            }
            for (ProjectModel.SharedText text : project.sharedTexts) {
                if (text != null && text.key != null && !text.key.isBlank()) {
                    helper.registerSharedText(text.key, text.en == null ? "" : text.en);
                }
            }
        }
    }

    public static void applyIndexExclusions(IndexExclusionHelper helper) {
        for (ProjectStore.LoadedProject loaded : ProjectStore.loadAll()) {
            ProjectModel project = loaded.project();
            if (project.indexExclusions == null) {
                continue;
            }
            for (String id : project.indexExclusions) {
                if (id == null || id.isBlank()) {
                    continue;
                }
                String normalized = id.contains(":") ? id : "minecraft:" + id;
                ResourceLocation key = ResourceLocation.tryParse(normalized);
                if (key == null) {
                    EasyPonders.LOGGER.warn("EasyPonders: bad index exclusion '{}'", id);
                    continue;
                }
                Item item = BuiltInRegistries.ITEM.get(key);
                if (item != Items.AIR || key.getPath().equals("air")) {
                    helper.exclude(item);
                } else {
                    EasyPonders.LOGGER.warn("EasyPonders: unknown index exclusion item '{}'", id);
                }
            }
        }
    }

    private static String registrationPath(String schematic) {
        String safe = SchematicStore.safePath(schematic);
        if (safe == null) {
            return "generated_baseplate";
        }
        String normalized = safe.toLowerCase(java.util.Locale.ROOT);
        if (!normalized.matches("[a-z0-9/._-]+")) {
            EasyPonders.LOGGER.warn("EasyPonders: schematic ref '{}' is not a legal ResourceLocation path; "
                    + "registering its scene without a schematic", schematic);
            return "generated_baseplate";
        }
        return normalized;
    }
}
