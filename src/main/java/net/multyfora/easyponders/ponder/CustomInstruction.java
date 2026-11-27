package net.multyfora.easyponders.ponder;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.createmod.ponder.foundation.instruction.PonderInstruction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.multyfora.easyponders.EasyPonders;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;

public final class CustomInstruction {
    private static final Object NO_MATCH = new Object();

    public record Arg(String type, JsonElement value) {
    }

    private CustomInstruction() {
    }

    public static boolean modLoaded(String mod) {
        if (mod == null || mod.isBlank()) {
            return true;
        }
        try {
            var modList = net.neoforged.fml.ModList.get();
            return modList == null || modList.isLoaded(mod);
        } catch (LinkageError | RuntimeException e) {
            return false;
        }
    }

    public static List<Arg> parse(Step step) {
        List<Arg> args = new ArrayList<>();
        JsonArray array = readArray(step);
        for (JsonElement element : array) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject object = element.getAsJsonObject();
            String type = object.has("type") ? object.get("type").getAsString() : "string";
            JsonElement value = object.has("value") ? object.get("value")
                    : new com.google.gson.JsonPrimitive("");
            args.add(new Arg(type.trim().toLowerCase(java.util.Locale.ROOT), value));
        }
        return args;
    }

    private static JsonArray readArray(Step step) {
        String raw = step.stringParam("args", "[]").trim();
        if (raw.isEmpty()) {
            return new JsonArray();
        }
        try {
            JsonElement parsed = JsonParser.parseString(raw);
            if (parsed.isJsonArray()) {
                return parsed.getAsJsonArray();
            }
        } catch (RuntimeException ignored) {
        }
        return new JsonArray();
    }

    public static Class<?> resolveClass(String fqn) {
        if (fqn == null || fqn.isBlank()) {
            return null;
        }
        try {
            Class<?> type = Class.forName(fqn);
            if (!PonderInstruction.class.isAssignableFrom(type)) {
                EasyPonders.LOGGER.warn("EasyPonders: '{}' is not a PonderInstruction", fqn);
                return null;
            }
            return type;
        } catch (ClassNotFoundException | LinkageError e) {
            EasyPonders.LOGGER.warn("EasyPonders: custom instruction class '{}' is not present", fqn);
            return null;
        }
    }

    public static PonderInstruction construct(Class<?> type, List<Arg> args,
            SceneBuildingUtil util, ProjectModel.SceneDef scene) {
        for (Constructor<?> constructor : type.getConstructors()) {
            if (constructor.getParameterCount() != args.size()) {
                continue;
            }
            Class<?>[] parameters = constructor.getParameterTypes();
            Object[] values = new Object[args.size()];
            boolean matched = true;
            for (int i = 0; i < parameters.length; i++) {
                Object value = coerce(args.get(i), parameters[i], util, scene);
                if (value == NO_MATCH) {
                    matched = false;
                    break;
                }
                values[i] = value;
            }
            if (!matched) {
                continue;
            }
            try {
                return (PonderInstruction) constructor.newInstance(values);
            } catch (ReflectiveOperationException e) {
                EasyPonders.LOGGER.warn("EasyPonders: could not construct '{}': {}",
                        type.getName(), e.getMessage());
                return null;
            }
        }
        EasyPonders.LOGGER.warn("EasyPonders: no constructor of '{}' matches {} argument(s)",
                type.getName(), args.size());
        return null;
    }

    private static Object coerce(Arg arg, Class<?> target, SceneBuildingUtil util,
            ProjectModel.SceneDef scene) {
        String type = arg.type();
        JsonElement value = arg.value();
        try {
            if ((target == int.class || target == Integer.class) && type.equals("int")) {
                return value.getAsInt();
            }
            if ((target == long.class || target == Long.class)
                    && (type.equals("int") || type.equals("long"))) {
                return value.getAsLong();
            }
            if ((target == float.class || target == Float.class)
                    && (type.equals("float") || type.equals("int"))) {
                return value.getAsFloat();
            }
            if ((target == double.class || target == Double.class)
                    && (type.equals("double") || type.equals("float") || type.equals("int"))) {
                return value.getAsDouble();
            }
            if ((target == boolean.class || target == Boolean.class) && type.equals("bool")) {
                return value.getAsBoolean();
            }
            if (target == String.class && type.equals("string")) {
                return value.getAsString();
            }
            if (target == Direction.class && type.equals("direction")) {
                Direction direction = Direction.byName(value.getAsString().toLowerCase(java.util.Locale.ROOT));
                return direction == null ? NO_MATCH : direction;
            }
            if (target == BlockPos.class && (type.equals("pos") || type.equals("pos3"))) {
                int[] pos = ints(value);
                return pos == null ? NO_MATCH : new BlockPos(pos[0], pos[1], pos[2]);
            }
            if (target == Vec3.class && type.equals("vec3")) {
                double[] vec = doubles(value);
                return vec == null ? NO_MATCH : new Vec3(vec[0], vec[1], vec[2]);
            }
            if (target == Selection.class && type.equals("selection")) {
                SelectionDef def = scene == null ? null : scene.selectionByName(value.getAsString());
                return def == null ? NO_MATCH : StoryboardCompiler.resolveKind(scene, def, util, 0);
            }
        } catch (RuntimeException e) {
            return NO_MATCH;
        }
        return NO_MATCH;
    }

    private static int[] ints(JsonElement value) {
        if (value.isJsonArray()) {
            JsonArray array = value.getAsJsonArray();
            if (array.size() == 3) {
                return new int[]{array.get(0).getAsInt(), array.get(1).getAsInt(), array.get(2).getAsInt()};
            }
        }
        return null;
    }

    private static double[] doubles(JsonElement value) {
        if (value.isJsonArray()) {
            JsonArray array = value.getAsJsonArray();
            if (array.size() == 3) {
                return new double[]{array.get(0).getAsDouble(), array.get(1).getAsDouble(),
                        array.get(2).getAsDouble()};
            }
        }
        return null;
    }
}
