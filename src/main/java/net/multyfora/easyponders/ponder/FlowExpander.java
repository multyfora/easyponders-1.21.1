package net.multyfora.easyponders.ponder;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.util.ArrayList;
import java.util.List;

public final class FlowExpander {
    private static final Gson GSON = new GsonBuilder().create();

    private FlowExpander() {
    }

    public static boolean hasRepeat(ProjectModel.SceneDef scene) {
        return scene != null && (hasRepeat(scene.steps) || hasCall(scene.steps));
    }

    private static boolean hasRepeat(List<Step> steps) {
        if (steps == null) {
            return false;
        }
        for (Step step : steps) {
            if (step == null) {
                continue;
            }
            if (InstructionRegistry.FLOW_REPEAT.equals(step.type) || hasRepeat(step.children)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasCall(List<Step> steps) {
        if (steps == null) {
            return false;
        }
        for (Step step : steps) {
            if (step == null) {
                continue;
            }
            if (InstructionRegistry.FLOW_CALL.equals(step.type) || hasCall(step.children)) {
                return true;
            }
        }
        return false;
    }

    public static ProjectModel.SceneDef expand(ProjectModel.SceneDef scene) {
        return expand(scene, java.util.List.of());
    }

    public static ProjectModel.SceneDef expand(ProjectModel.SceneDef scene,
            List<ProjectModel.MacroDef> macros) {
        if (!hasRepeat(scene)) {
            return scene;
        }
        ProjectModel.SceneDef copy = GSON.fromJson(GSON.toJson(scene), ProjectModel.SceneDef.class);
        copy.steps = expandList(copy.steps, macros == null ? java.util.List.of() : macros,
                new java.util.HashSet<>());
        return copy;
    }

    private static List<Step> expandList(List<Step> steps, List<ProjectModel.MacroDef> macros,
            java.util.Set<String> visiting) {
        if (steps == null) {
            return null;
        }
        List<Step> out = new ArrayList<>();
        for (Step step : steps) {
            if (step == null) {
                continue;
            }
            if (InstructionRegistry.FLOW_REPEAT.equals(step.type)) {
                int count = Math.max(0, step.intParam("count", 3));
                if (step.children == null || step.children.isEmpty() || count == 0) {
                    continue;
                }
                List<Step> children = expandList(deepCopy(step.children), macros, visiting);
                for (int i = 0; i < count; i++) {
                    out.addAll(deepCopy(children));
                }
            } else if (InstructionRegistry.FLOW_CALL.equals(step.type)) {
                String name = step.stringParam("macro", "").trim();
                ProjectModel.MacroDef macro = null;
                for (ProjectModel.MacroDef candidate : macros) {
                    if (candidate != null && name.equals(candidate.name)) {
                        macro = candidate;
                        break;
                    }
                }
                if (macro == null || macro.steps == null || !visiting.add(name)) {
                    continue;
                }
                out.addAll(expandList(deepCopy(macro.steps), macros, visiting));
                visiting.remove(name);
            } else {
                if (step.children != null) {
                    step.children = expandList(step.children, macros, visiting);
                }
                out.add(step);
            }
        }
        return out;
    }

    private static List<Step> deepCopy(List<Step> steps) {
        if (steps == null) {
            return null;
        }
        List<Step> copy = GSON.fromJson(GSON.toJson(steps), new TypeToken<List<Step>>() {
        }.getType());
        return copy == null ? new ArrayList<>() : copy;
    }
}
