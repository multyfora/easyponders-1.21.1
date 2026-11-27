package net.multyfora.easyponders.ponder;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

public final class ProjectMigrations {
    private ProjectMigrations() {
    }

    public static void migrate(ProjectModel project) {
        if (project == null) {
            return;
        }
        int version = project.version;
        if (version >= ProjectModel.VERSION) {
            return;
        }
        if (version < 2) {
            migrateTo2(project);
        }
        if (version < 3) {
            migrateTo3(project);
        }
        project.version = ProjectModel.VERSION;
    }

    private static void migrateTo3(ProjectModel project) {
        if (project.anchors == null || project.anchors.isEmpty()) {
            project.anchors = new java.util.ArrayList<>();
            if (project.anchorItem != null && !project.anchorItem.isBlank()) {
                project.anchors.add(project.anchorItem);
            }
        }
        if (project.sharedTexts == null) {
            project.sharedTexts = new java.util.ArrayList<>();
        }
        if (project.indexExclusions == null) {
            project.indexExclusions = new java.util.ArrayList<>();
        }
        if (project.scenes != null) {
            for (ProjectModel.SceneDef scene : project.scenes) {
                if (scene == null) {
                    continue;
                }
                if (scene.tags == null) {
                    scene.tags = new java.util.ArrayList<>();
                }
                if (scene.order == null) {
                    scene.order = new java.util.ArrayList<>();
                }
            }
        }
    }

    private static void migrateTo2(ProjectModel project) {
        if (project.scenes == null) {
            return;
        }
        for (ProjectModel.SceneDef scene : project.scenes) {
            if (scene == null || scene.steps == null) {
                continue;
            }
            for (Step step : scene.steps) {
                if (step == null) {
                    continue;
                }
                migrateUpdateToParticles(step);
                migrateControlsInput(step);
                migrateBlockingToWait(step);
            }
            migrateIndependentSectionLinks(scene);
        }
    }

    private static void migrateIndependentSectionLinks(ProjectModel.SceneDef scene) {
        for (Step step : scene.steps) {
            if (step == null || !InstructionRegistry.WORLD_SHOW_INDEPENDENT_SECTION.equals(step.type)) {
                continue;
            }
            if (step.params == null) {
                step.params = new JsonObject();
            }
            if (!step.params.has("link") || step.params.get("link").getAsString().isBlank()) {
                step.params.addProperty("link", ElementLinks.autoName(scene, "section"));
            }
        }
    }

    private static void migrateBlockingToWait(Step step) {
        if (step.blocking && step.ticks > 0 && !TimelineClock.isIdle(step)
                && !InstructionRegistry.carriesOwnDuration(step.type)) {
            step.wait = step.ticks;
        }
        step.blocking = false;
    }

    private static void migrateUpdateToParticles(Step step) {
        if (step.params == null) {
            step.params = new JsonObject();
        }
        if (!step.params.has("update")) {
            return;
        }
        JsonElement value = step.params.get("update");
        step.params.remove("update");
        if (!step.params.has("particles")) {
            step.params.add("particles", value);
        }
    }

    private static void migrateControlsInput(Step step) {
        if (!InstructionRegistry.OVERLAY_CONTROLS.equals(step.type)) {
            return;
        }
        if (step.params == null) {
            step.params = new JsonObject();
        }
        step.params.remove("input");
        if (!step.params.has("click")) {
            step.params.addProperty("click", "RIGHT");
        }
        if (!step.params.has("modifier")) {
            step.params.addProperty("modifier", "NONE");
        }
    }
}
