package net.multyfora.easyponders.ponder;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

public final class VecParams {
    private VecParams() {
    }

    public static boolean isObject(Step step, String name) {
        JsonElement element = step.params.get(name);
        return element != null && element.isJsonObject();
    }

    public static Vec3 resolve(Step step, String name, SceneBuildingUtil util, double[] fallback) {
        if (isObject(step, name)) {
            JsonObject object = step.params.getAsJsonObject(name);
            String mode = string(object, "mode", "ABSOLUTE").toUpperCase(java.util.Locale.ROOT);
            int[] pos = intArray(object, "pos", new int[]{0, 0, 0});
            Direction face = direction(object, "face", Direction.UP);
            float margin = (float) number(object, "margin", 0);
            return switch (mode) {
                case "CENTER_OF" -> util.vector().centerOf(pos[0], pos[1], pos[2]);
                case "TOP_OF" -> util.vector().topOf(pos[0], pos[1], pos[2]);
                case "SURFACE" -> util.vector().blockSurface(new BlockPos(pos[0], pos[1], pos[2]), face, margin);
                default -> util.vector().of(pos[0], pos[1], pos[2]);
            };
        }
        double[] array = step.doubleArrayParam(name, fallback);
        return util.vector().of(array[0], array[1], array[2]);
    }

    public static double[] flatten(Step step, String name) {
        JsonObject object = step.params.getAsJsonObject(name);
        String mode = string(object, "mode", "ABSOLUTE").toUpperCase(java.util.Locale.ROOT);
        int[] pos = intArray(object, "pos", new int[]{0, 0, 0});
        Direction face = direction(object, "face", Direction.UP);
        double margin = number(object, "margin", 0);
        double cx = pos[0] + 0.5;
        double cy = pos[1] + 0.5;
        double cz = pos[2] + 0.5;
        return switch (mode) {
            case "CENTER_OF" -> new double[]{cx, cy, cz};
            case "TOP_OF" -> new double[]{cx, pos[1] + 1.0, cz};
            case "SURFACE" -> new double[]{
                    cx + face.getStepX() * (0.5 + margin),
                    cy + face.getStepY() * (0.5 + margin),
                    cz + face.getStepZ() * (0.5 + margin)};
            default -> new double[]{pos[0], pos[1], pos[2]};
        };
    }

    public static String java(Step step, String name, double[] fallback) {
        if (isObject(step, name)) {
            JsonObject object = step.params.getAsJsonObject(name);
            String mode = string(object, "mode", "ABSOLUTE").toUpperCase(java.util.Locale.ROOT);
            int[] pos = intArray(object, "pos", new int[]{0, 0, 0});
            Direction face = direction(object, "face", Direction.UP);
            float margin = (float) number(object, "margin", 0);
            return switch (mode) {
                case "CENTER_OF" -> "util.vector().centerOf(" + pos[0] + ", " + pos[1] + ", " + pos[2] + ")";
                case "TOP_OF" -> "util.vector().topOf(" + pos[0] + ", " + pos[1] + ", " + pos[2] + ")";
                case "SURFACE" -> "util.vector().blockSurface(new BlockPos(" + pos[0] + ", " + pos[1] + ", "
                        + pos[2] + "), Direction." + face.name() + ", " + margin + "f)";
                default -> "util.vector().of(" + pos[0] + ", " + pos[1] + ", " + pos[2] + ")";
            };
        }
        double[] array = step.doubleArrayParam(name, fallback);
        return "new Vec3(" + num(array[0]) + ", " + num(array[1]) + ", " + num(array[2]) + ")";
    }

    private static String num(double value) {
        if (!Double.isFinite(value)) {
            return "0";
        }
        if (value == Math.rint(value) && Math.abs(value) < 1e15) {
            return String.valueOf((long) value);
        }
        return String.valueOf(value);
    }

    private static String string(JsonObject object, String name, String fallback) {
        if (object.has(name) && object.get(name).isJsonPrimitive()) {
            return object.get(name).getAsString();
        }
        return fallback;
    }

    private static double number(JsonObject object, String name, double fallback) {
        try {
            if (object.has(name) && object.get(name).isJsonPrimitive()) {
                return object.get(name).getAsDouble();
            }
        } catch (RuntimeException ignored) {
        }
        return fallback;
    }

    private static int[] intArray(JsonObject object, String name, int[] fallback) {
        try {
            if (object.has(name) && object.get(name).isJsonArray()) {
                var array = object.getAsJsonArray(name);
                if (array.size() == 3) {
                    return new int[]{array.get(0).getAsInt(), array.get(1).getAsInt(), array.get(2).getAsInt()};
                }
            }
        } catch (RuntimeException ignored) {
        }
        return fallback;
    }

    private static Direction direction(JsonObject object, String name, Direction fallback) {
        String raw = string(object, name, fallback.getName());
        Direction direction = Direction.byName(raw.toLowerCase(java.util.Locale.ROOT));
        return direction == null ? fallback : direction;
    }
}
