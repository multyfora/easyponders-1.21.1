package net.multyfora.easyponders.ponder.codegen;

import net.multyfora.easyponders.ponder.AnchorIds;
import net.multyfora.easyponders.ponder.InstructionRegistry;
import net.multyfora.easyponders.ponder.ProjectModel;
import net.multyfora.easyponders.ponder.SchematicStore;
import net.multyfora.easyponders.ponder.SelectionDef;
import net.multyfora.easyponders.ponder.Step;
import net.multyfora.easyponders.ponder.StoryboardCompiler;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

final class Codegen {
    private static final Set<String> RESERVED = Set.of(
            "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class",
            "const", "continue", "default", "do", "double", "else", "enum", "extends", "final",
            "finally", "float", "for", "goto", "if", "implements", "import", "instanceof", "int",
            "interface", "long", "native", "new", "package", "private", "protected", "public",
            "return", "short", "static", "strictfp", "super", "switch", "synchronized", "this",
            "throw", "throws", "transient", "try", "void", "volatile", "while", "true", "false",
            "null", "var", "record", "yield", "sealed", "permits", "_",
            "scene", "util", "event", "Ponder", "Java", "helper", "tag",
            "create", "BlockPos", "CreateSceneBuilder", "AABB", "Facing", "PonderPalette", "Item", "Text",
            "BlockEntity", "ArmPhase", "SignalState", "DyeColor", "AllIcons", "RotateSceneInstruction");

    private Codegen() {
    }

    static String javaIdent(String raw, String fallback) {
        String clean = raw == null ? "" : raw.replaceAll("[^A-Za-z0-9_]", "_");
        if (clean.isEmpty()) {
            return fallback;
        }
        if (Character.isDigit(clean.charAt(0))) {
            clean = "_" + clean;
        }
        return RESERVED.contains(clean) ? clean + "_" : clean;
    }

    static String itemStackJava(String raw) {
        if (net.multyfora.easyponders.ponder.ItemStacks.isSnbt(raw)) {
            return "importedStack(" + javaString(raw.trim()) + ")";
        }
        int count = net.multyfora.easyponders.ponder.ItemStacks.count(raw);
        return "new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("
                + resourceLiteral(net.multyfora.easyponders.ponder.ItemStacks.id(raw)) + "))"
                + (count > 1 ? ", " + count : "") + ")";
    }

    static String resourceLiteral(String raw) {
        String canonical = AnchorIds.normalize(raw == null ? "" : raw.trim().toLowerCase(java.util.Locale.ROOT));
        if (ResourceLocation.tryParse(canonical) == null) {
            return javaString("minecraft:");
        }
        return javaString(canonical);
    }

    static String javaString(String value) {
        return "\"" + escape(value, false) + "\"";
    }

    static String jsString(String value) {
        return "\"" + escape(value, true) + "\"";
    }

    private static String escape(String value, boolean js) {
        StringBuilder out = new StringBuilder(value.length() + 8);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '\\' -> out.append("\\\\");
                case '"' -> out.append("\\\"");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                case '$' -> out.append(js ? "\\$" : "$");
                default -> {
                    if (c < 0x20 || c == 0x7F || c == '\u2028' || c == '\u2029') {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.toString();
    }

    static String unescapeJava(String value) {
        StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c != '\\' || i + 1 >= value.length()) {
                out.append(c);
                continue;
            }
            char next = value.charAt(++i);
            switch (next) {
                case 'n' -> out.append('\n');
                case 'r' -> out.append('\r');
                case 't' -> out.append('\t');
                case 'b' -> out.append('\b');
                case 'f' -> out.append('\f');
                case 'u' -> {
                    out.append((char) Integer.parseInt(value.substring(i + 1, i + 5), 16));
                    i += 4;
                }
                default -> out.append(next);
            }
        }
        return out.toString();
    }

    static String comment(String value) {
        return value == null ? ""
                : value.replace("\r", " ").replace("\n", " ").replace("*/", "* /");
    }

    static String direction(Step step) {
        String raw = step.stringParam("direction", "UP").trim().toUpperCase(java.util.Locale.ROOT);
        return switch (raw) {
            case "DOWN", "UP", "NORTH", "SOUTH", "WEST", "EAST" -> raw;
            default -> "UP";
        };
    }

    static String palette(Step step) {
        try {
            return net.createmod.ponder.api.PonderPalette
                    .valueOf(step.stringParam("color", "FAST").trim().toUpperCase(java.util.Locale.ROOT)).name();
        } catch (IllegalArgumentException e) {
            return "FAST";
        }
    }

    static String vec3Java(double[] vec) {
        return "new Vec3(" + num(vec[0]) + ", " + num(vec[1]) + ", " + num(vec[2]) + ")";
    }

    static String vec3Js(double[] vec) {
        return "[" + num(vec[0]) + ", " + num(vec[1]) + ", " + num(vec[2]) + "]";
    }

    static String num(double value) {
        if (!Double.isFinite(value)) {
            return "0";
        }
        if (value == Math.rint(value) && value >= Long.MIN_VALUE && value <= Long.MAX_VALUE) {
            return String.valueOf((long) value);
        }
        return String.valueOf(value);
    }

    static String javaFloat(float value) {
        if (Float.isNaN(value)) {
            return "Float.NaN";
        }
        if (value == Float.POSITIVE_INFINITY) {
            return "Float.POSITIVE_INFINITY";
        }
        if (value == Float.NEGATIVE_INFINITY) {
            return "Float.NEGATIVE_INFINITY";
        }
        return String.valueOf(value) + "f";
    }

    static String blockId(Step step) {
        String raw = step.stringParam("block", "minecraft:stone").trim();
        return raw.isEmpty() ? "minecraft:stone" : raw;
    }

    static String particleId(Step step) {
        String raw = step.stringParam("particle", "minecraft:smoke").trim();
        return raw.isEmpty() ? "minecraft:smoke" : raw;
    }

    static int waitTicks(Step step) {
        return net.multyfora.easyponders.ponder.TimelineClock.effectiveWait(step);
    }

    static String selectionLocal(ProjectModel.SceneDef scene, Step step) {
        var def = scene.resolvedSelection(step.stringParam("selection", ""));
        if (def == null || def.name == null || def.name.isBlank()) {
            return null;
        }
        return selectionLocals(scene).get(def.name);
    }

    static Map<String, String> linkLocals(ProjectModel.SceneDef scene) {
        Map<String, String> locals = new LinkedHashMap<>();
        if (scene == null || scene.steps == null) {
            return locals;
        }
        Set<String> taken = new LinkedHashSet<>(selectionLocals(scene).values());
        for (Step step : scene.steps) {
            String name = net.multyfora.easyponders.ponder.ElementLinks.produced(step);
            if (name == null) {
                continue;
            }
            String base = javaIdent(name, "link");
            String unique = base;
            int counter = 2;
            while (!taken.add(unique)) {
                unique = base + "_" + counter++;
            }
            locals.put(name, unique);
        }
        return locals;
    }

    static String linkLocal(ProjectModel.SceneDef scene, Step step) {
        String name = net.multyfora.easyponders.ponder.ElementLinks.produced(step);
        return name == null ? null : linkLocals(scene).get(name);
    }

    static String consumedLinkLocal(ProjectModel.SceneDef scene, Step step) {
        String name = net.multyfora.easyponders.ponder.ElementLinks.consumed(step);
        return name == null ? null : linkLocals(scene).get(name);
    }

    static String elementType(String linkKind) {
        return switch (linkKind == null ? "" : linkKind) {
            case "SECTION" -> "WorldSectionElement";
            case "ENTITY" -> "EntityElement";
            case "PARROT" -> "ParrotElement";
            case "CART" -> "MinecartElement";
            case "BELT_ITEM" -> "com.simibubi.create.foundation.ponder.element.BeltItemElement";
            default -> "PonderElement";
        };
    }

    static Map<String, String> selectionLocals(ProjectModel.SceneDef scene) {
        Map<String, String> locals = new LinkedHashMap<>();
        if (scene == null || scene.selections == null) {
            return locals;
        }
        Set<String> taken = new LinkedHashSet<>();
        for (SelectionDef def : scene.selections) {
            if (def == null || def.name == null || def.name.isBlank()) {
                continue;
            }
            String base = javaIdent(def.name, "sel");
            String unique = base;
            int counter = 2;
            while (!taken.add(unique)) {
                unique = base + "_" + counter++;
            }
            locals.put(def.name, unique);
        }
        return locals;
    }

    static String selectJava(ProjectModel.SceneDef scene, Step step) {
        var def = scene.resolvedSelection(step.stringParam("selection", ""));
        if (def == null) {
            return "util.select().everywhere()";
        }
        return selectionJava(def, scene);
    }

    private static String selectionJava(SelectionDef def, ProjectModel.SceneDef scene) {
        String expr = switch (def.kind) {
            case "everywhere" -> "util.select().everywhere()";
            case "position" -> {
                int[] pos = array(def, "pos", new int[]{0, 1, 0}, 3);
                yield "util.select().position(" + pos[0] + ", " + pos[1] + ", " + pos[2] + ")";
            }
            case "fromTo" -> {
                int[] from = array(def, "from", new int[]{0, 0, 0}, 3);
                int[] to = array(def, "to", new int[]{1, 1, 1}, 3);
                yield "util.select().fromTo(" + from[0] + ", " + from[1] + ", " + from[2]
                        + ", " + to[0] + ", " + to[1] + ", " + to[2] + ")";
            }
            case "column" -> "util.select().column(" + intProp(def, "x", 0) + ", " + intProp(def, "z", 0) + ")";
            case "layer" -> "util.select().layer(" + intProp(def, "layer", 1) + ")";
            case "layers" -> {
                int from = intProp(def, "from", 1);
                yield "util.select().layers(" + from + ", " + StoryboardCompiler.layersHeight(from, intProp(def, "to", 1)) + ")";
            }
            case "cuboid" -> {
                int[] pos = array(def, "pos", new int[]{0, 0, 0}, 3);
                int[] size = array(def, "size", new int[]{1, 1, 1}, 3);
                int[] span = SelectionDef.cuboidSpan(size);
                yield "util.select().cuboid(new BlockPos(" + pos[0] + ", " + pos[1] + ", " + pos[2]
                        + "), new Vec3i(" + span[0] + ", " + span[1] + ", " + span[2] + "))";
            }
            case "compose" -> composeJava(def, scene);
            default -> "util.select().layersFrom(" + intProp(def, "from", 1) + ")";
        };
        if (!def.isBase() || scene == null) {
            return expr;
        }
        StringBuilder out = new StringBuilder(expr);
        for (SelectionDef other : scene.selections) {
            if (other != def) {
                out.append(".substract(").append(selectionJava(other, null)).append(')');
            }
        }
        return out.toString();
    }

    private static String composeJava(SelectionDef def, ProjectModel.SceneDef scene) {
        if (scene == null) {
            return "util.select().everywhere()";
        }
        SelectionDef baseDef = scene.selectionByName(def.baseName());
        StringBuilder expr = new StringBuilder(baseDef == null
                ? "util.select().everywhere()" : selectionJava(baseDef, scene));
        expr.append(".copy()");
        for (var element : def.opsArray()) {
            if (!element.isJsonObject()) {
                continue;
            }
            var op = element.getAsJsonObject();
            String kind = op.has("op") ? op.get("op").getAsString() : "ADD";
            String name = op.has("selection") ? op.get("selection").getAsString() : "";
            SelectionDef other = scene.selectionByName(name);
            if (other == null) {
                continue;
            }
            expr.append("SUBTRACT".equalsIgnoreCase(kind) ? ".substract(" : ".add(")
                    .append(selectionJava(other, scene)).append(')');
        }
        return expr.toString();
    }

    static String selectJs(ProjectModel.SceneDef scene, Step step) {
        var def = scene.resolvedSelection(step.stringParam("selection", ""));
        if (def == null) {
            return "util.select.everywhere()";
        }
        return selectionJs(def, scene);
    }

    private static String selectionJs(SelectionDef def, ProjectModel.SceneDef scene) {
        String expr = switch (def.kind) {
            case "position" -> {
                int[] pos = array(def, "pos", new int[]{0, 1, 0}, 3);
                yield "util.select.position(" + pos[0] + ", " + pos[1] + ", " + pos[2] + ")";
            }
            case "fromTo" -> {
                int[] from = array(def, "from", new int[]{0, 0, 0}, 3);
                int[] to = array(def, "to", new int[]{1, 1, 1}, 3);
                yield "util.select.fromTo(" + from[0] + ", " + from[1] + ", " + from[2]
                        + ", " + to[0] + ", " + to[1] + ", " + to[2] + ")";
            }
            case "cuboid" -> {
                int[] pos = array(def, "pos", new int[]{0, 0, 0}, 3);
                int[] size = array(def, "size", new int[]{1, 1, 1}, 3);
                int[] span = SelectionDef.cuboidSpan(size);
                yield "util.select.fromTo(" + pos[0] + ", " + pos[1] + ", " + pos[2]
                        + ", " + (pos[0] + span[0]) + ", " + (pos[1] + span[1])
                        + ", " + (pos[2] + span[2]) + ")";
            }
            case "everywhere" -> "util.select.everywhere()";
            case "column" -> "util.select.column(" + intProp(def, "x", 0) + ", " + intProp(def, "z", 0) + ")";
            case "layer" -> "util.select.layer(" + intProp(def, "layer", 1) + ")";
            case "layers" -> {
                int from = intProp(def, "from", 1);
                yield "util.select.layers(" + from + ", " + StoryboardCompiler.layersHeight(from, intProp(def, "to", 1)) + ")";
            }
            case "compose" -> composeJs(def, scene);
            default -> "util.select.layersFrom(" + intProp(def, "from", 1) + ")";
        };
        if (!def.isBase() || scene == null) {
            return expr;
        }
        StringBuilder out = new StringBuilder(expr);
        for (SelectionDef other : scene.selections) {
            if (other != def) {
                out.append(".substract(").append(selectionJs(other, null)).append(')');
            }
        }
        return out.toString();
    }

    private static String composeJs(SelectionDef def, ProjectModel.SceneDef scene) {
        if (scene == null) {
            return "util.select.everywhere()";
        }
        SelectionDef baseDef = scene.selectionByName(def.baseName());
        StringBuilder expr = new StringBuilder(baseDef == null
                ? "util.select.everywhere()" : selectionJs(baseDef, scene));
        expr.append(".copy()");
        for (var element : def.opsArray()) {
            if (!element.isJsonObject()) {
                continue;
            }
            var op = element.getAsJsonObject();
            String kind = op.has("op") ? op.get("op").getAsString() : "ADD";
            String name = op.has("selection") ? op.get("selection").getAsString() : "";
            SelectionDef other = scene.selectionByName(name);
            if (other == null) {
                continue;
            }
            expr.append("SUBTRACT".equalsIgnoreCase(kind) ? ".substract(" : ".add(")
                    .append(selectionJs(other, scene)).append(')');
        }
        return expr.toString();
    }

    private static int intProp(net.multyfora.easyponders.ponder.SelectionDef def, String name, int fallback) {
        try {
            if (def.params.has(name) && def.params.get(name).isJsonPrimitive()) {
                return def.params.get(name).getAsInt();
            }
        } catch (NumberFormatException | UnsupportedOperationException ignored) {
        }
        return fallback;
    }

    private static int[] array(net.multyfora.easyponders.ponder.SelectionDef def, String name, int[] fallback, int expected) {
        try {
            if (def.params.has(name) && def.params.get(name).isJsonArray()) {
                var json = def.params.getAsJsonArray(name);
                if (json.size() == expected) {
                    int[] result = new int[expected];
                    for (int i = 0; i < expected; i++) {
                        result[i] = json.get(i).getAsInt();
                    }
                    return result;
                }
            }
        } catch (NumberFormatException | UnsupportedOperationException ignored) {
        }
        return fallback;
    }

    static boolean needsAutoReveal(ProjectModel.SceneDef scene) {
        return StoryboardCompiler.hasStagedSchematic(scene)
                && !StoryboardCompiler.hasRevealStep(scene);
    }

    static String revealSelection(ProjectModel.SceneDef scene) {
        int[] size = stagedSize(scene);
        if (size == null) {
            return "util.select().everywhere()";
        }
        return "util.select().fromTo(0, 0, 0, " + (size[0] - 1) + ", " + (size[1] - 1) + ", " + (size[2] - 1) + ")";
    }

    private static int[] stagedSize(ProjectModel.SceneDef scene) {
        try {
            if (scene.schematic == null || scene.schematic.isBlank()) {
                return null;
            }
            var file = SchematicStore.resolve(scene.schematic);
            return file == null ? null : SchematicStore.readSize(file);
        } catch (RuntimeException e) {
            return null;
        }
    }

    static Set<String> usedSelections(ProjectModel.SceneDef scene) {
        Set<String> names = new LinkedHashSet<>();
        if (scene == null || scene.steps == null) {
            return names;
        }
        for (Step step : scene.steps) {
            if (step == null || !step.enabled || step.type == null) {
                continue;
            }
            InstructionRegistry.StepType type = InstructionRegistry.get(step.type);
            if (type == null) {
                continue;
            }
            for (InstructionRegistry.Param param : type.params()) {
                if ("selection".equals(param.kind())) {
                    String name = scene.resolvedSelectionName(step.stringParam(param.name(), ""));
                    if (!name.isBlank()) {
                        names.add(name);
                    }
                    break;
                }
            }
        }
        return names;
    }
}
