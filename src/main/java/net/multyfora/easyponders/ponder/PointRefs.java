package net.multyfora.easyponders.ponder;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;

import java.util.List;

public final class PointRefs {
    private static final Gson GSON = new GsonBuilder().create();
    private static final List<String> VEC_KEYS = List.of(
            "pos", "from", "to", "motion", "offset", "anchor", "componentPos");

    private PointRefs() {
    }

    public static boolean isRef(String value) {
        return value != null && value.length() > 1 && value.charAt(0) == '@';
    }

    public static ProjectModel.SceneDef resolved(ProjectModel.SceneDef scene) {
        if (scene == null || scene.points == null || scene.points.isEmpty() || scene.steps == null) {
            return scene;
        }
        boolean hasRef = false;
        for (Step step : scene.steps) {
            if (step == null || step.params == null) {
                continue;
            }
            for (String key : VEC_KEYS) {
                JsonElement element = step.params.get(key);
                if (element != null && element.isJsonPrimitive()
                        && element.getAsJsonPrimitive().isString()
                        && isRef(element.getAsString())) {
                    hasRef = true;
                    break;
                }
            }
            if (hasRef) {
                break;
            }
        }
        if (!hasRef) {
            return scene;
        }
        ProjectModel.SceneDef copy = GSON.fromJson(GSON.toJson(scene), ProjectModel.SceneDef.class);
        for (Step step : copy.steps) {
            if (step == null || step.params == null) {
                continue;
            }
            InstructionRegistry.StepType type = InstructionRegistry.get(step.type);
            for (String key : VEC_KEYS) {
                JsonElement element = step.params.get(key);
                if (element == null || !element.isJsonPrimitive()
                        || !element.getAsJsonPrimitive().isString()) {
                    continue;
                }
                String raw = element.getAsString();
                if (!isRef(raw)) {
                    continue;
                }
                ProjectModel.SceneDef.NamedPoint point = copy.pointByName(raw.substring(1));
                if (point == null) {
                    continue;
                }
                boolean integral = paramIsPos3(type, key);
                step.params.add(key, integral ? intArray(point) : doubleArray(point));
            }
        }
        return copy;
    }

    private static boolean paramIsPos3(InstructionRegistry.StepType type, String key) {
        if (type == null) {
            return false;
        }
        for (InstructionRegistry.Param param : type.params()) {
            if (param.name().equals(key) && param.kind().equals("pos3")) {
                return true;
            }
        }
        return false;
    }

    private static JsonArray intArray(ProjectModel.SceneDef.NamedPoint point) {
        int[] pos = point.pos != null && point.pos.length == 3 ? point.pos : new int[]{0, 1, 0};
        JsonArray array = new JsonArray();
        array.add(pos[0]);
        array.add(pos[1]);
        array.add(pos[2]);
        return array;
    }

    private static JsonArray doubleArray(ProjectModel.SceneDef.NamedPoint point) {
        int[] pos = point.pos != null && point.pos.length == 3 ? point.pos : new int[]{0, 1, 0};
        double x = pos[0] + 0.5;
        double y = pos[1];
        double z = pos[2] + 0.5;
        String mode = point.mode == null ? "CENTER" : point.mode.toUpperCase(java.util.Locale.ROOT);
        switch (mode) {
            case "TOP" -> y = pos[1] + 1;
            case "SURFACE" -> {
                String face = point.face == null ? "UP" : point.face.toUpperCase(java.util.Locale.ROOT);
                if (face.equals("UP")) {
                    y = pos[1] + 1 + point.margin;
                } else if (face.equals("DOWN")) {
                    y = pos[1] - point.margin;
                } else if (face.equals("NORTH")) {
                    z = pos[2];
                } else if (face.equals("SOUTH")) {
                    z = pos[2] + 1 + point.margin;
                } else if (face.equals("WEST")) {
                    x = pos[0];
                } else if (face.equals("EAST")) {
                    x = pos[0] + 1 + point.margin;
                }
            }
            default -> {
            }
        }
        JsonArray array = new JsonArray();
        array.add(x);
        array.add(y);
        array.add(z);
        return array;
    }
}
