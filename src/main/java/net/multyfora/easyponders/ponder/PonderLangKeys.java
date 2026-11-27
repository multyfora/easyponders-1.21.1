package net.multyfora.easyponders.ponder;

import net.multyfora.easyponders.EasyPonders;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class PonderLangKeys {
    private PonderLangKeys() {
    }

    public static String namespace() {
        return EasyPonders.MODID;
    }

    public static String key(String sceneId, String name) {
        return namespace() + ".ponder." + sceneId + "." + name;
    }

    public static String titleIdOf(ProjectModel.SceneDef scene) {
        return scene.titleId == null || scene.titleId.isBlank() ? scene.id : scene.titleId;
    }

    public static String locationId(ProjectModel.SceneDef scene) {
        String raw = titleIdOf(scene);
        if (raw == null || raw.isBlank()) {
            raw = "scene";
        }
        String clean = raw.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9/._-]", "_");
        return clean.isBlank() ? "scene" : clean;
    }

    public static Map<String, String> entriesFor(List<ProjectStore.LoadedProject> projects) {
        Map<String, String> entries = new LinkedHashMap<>();
        for (ProjectStore.LoadedProject loaded : projects) {
            entries.putAll(entriesFor(loaded.project()));
        }
        return entries;
    }

    public static Map<String, String> entriesFor(ProjectModel project) {
        Map<String, String> entries = new LinkedHashMap<>();
        for (ProjectModel.SceneDef scene : project.scenes) {
            if (scene == null) {
                continue;
            }
            String sceneId = locationId(scene);
            String title = scene.titleFallback == null || scene.titleFallback.isBlank() ? scene.id : scene.titleFallback;
            entries.put(key(sceneId, "header"), title);
            int textIndex = 1;
            for (Step step : scene.steps) {
                if (!step.enabled) {
                    continue;
                }
                if (TextSlots.count(step) > 0) {
                    entries.put(key(sceneId, "text_" + textIndex++), TextSlots.textOf(step));
                }
            }
        }
        return entries;
    }
}
