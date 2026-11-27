package net.multyfora.easyponders.ui;

import net.multyfora.easyponders.ponder.InstructionRegistry;
import net.multyfora.easyponders.ponder.Step;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class ParamVisibility {
    private ParamVisibility() {
    }

    private static final Map<String, String> LABELS = Map.ofEntries(
            Map.entry("pos", "Position"),
            Map.entry("pos2", "Second position"),
            Map.entry("rx", "X rotation"),
            Map.entry("ry", "Y rotation"),
            Map.entry("rz", "Z rotation"),
            Map.entry("x", "X"),
            Map.entry("y", "Y"),
            Map.entry("op", "Operation"),
            Map.entry("nbt", "NBT"),
            Map.entry("snbt", "SNBT"),
            Map.entry("edits", "NBT edits"),
            Map.entry("rpm", "Speed (rpm)"),
            Map.entry("independentY", "Floating Y"),
            Map.entry("placeNearTarget", "Near target"),
            Map.entry("componentPos", "Component"),
            Map.entry("beType", "Block entity"),
            Map.entry("yRotation", "Y rotation"),
            Map.entry("args", "Arguments"),
            Map.entry("mod", "Required mod"),
            Map.entry("code", "Java code"),
            Map.entry("id", "Callback id"),
            Map.entry("from", "From"),
            Map.entry("to", "To"));

    private static final Set<String> ENTITY_OP_TYPES = Set.of(
            InstructionRegistry.WORLD_MODIFY_ENTITY,
            InstructionRegistry.WORLD_MODIFY_ENTITIES,
            InstructionRegistry.WORLD_MODIFY_ENTITIES_INSIDE);

    private static final Set<String> BLOCK_OP_TYPES = Set.of(
            InstructionRegistry.WORLD_MODIFY_BLOCK,
            InstructionRegistry.WORLD_MODIFY_BLOCKS);

    private static final Set<String> BIRB_POSE_TYPES = Set.of(
            InstructionRegistry.SPECIAL_CREATE_BIRB,
            InstructionRegistry.SPECIAL_CHANGE_BIRB_POSE);

    private static final Set<String> ADVANCED = Set.of(
            "particles", "keyframe", "blocking", "cycles", "pointing", "placeNearTarget");

    static String label(InstructionRegistry.Param param) {
        String known = LABELS.get(param.name());
        return known != null ? known : humanize(param.name());
    }

    static String humanize(String name) {
        if (name == null || name.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (i > 0 && Character.isUpperCase(c) && !Character.isUpperCase(name.charAt(i - 1))) {
                out.append(' ');
                out.append(Character.toLowerCase(c));
            } else {
                out.append(c);
            }
        }
        return Character.toUpperCase(out.charAt(0)) + out.substring(1);
    }

    static String enumLabel(String constant) {
        if (constant == null || constant.isEmpty()) {
            return "";
        }
        String words = constant.replace('_', ' ').toLowerCase(Locale.ROOT);
        return Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }

    static boolean shown(Step step, InstructionRegistry.Param param) {
        String name = param.name();
        if (ENTITY_OP_TYPES.contains(step.type)) {
            String op = upper(step, "op", "DISCARD");
            return switch (name) {
                case "motion" -> op.equals("SET_MOTION");
                case "pos" -> op.equals("TELEPORT");
                case "nbt" -> op.equals("SET_NBT");
                default -> true;
            };
        }
        if (BLOCK_OP_TYPES.contains(step.type)) {
            String op = upper(step, "op", "CYCLE_PROPERTY");
            return switch (name) {
                case "property" -> !op.equals("KEEP_PROPERTIES_CHANGE_BLOCK");
                case "value" -> op.equals("SET_PROPERTY");
                case "block" -> op.equals("KEEP_PROPERTIES_CHANGE_BLOCK");
                default -> true;
            };
        }
        if (BIRB_POSE_TYPES.contains(step.type) && name.equals("componentPos")) {
            return upper(step, "pose", "FACE_POINT_OF_INTEREST").equals("SPIN_ON_COMPONENT");
        }
        if (InstructionRegistry.OVERLAY_OUTLINE.equals(step.type) && name.equals("placeNearTarget")) {
            return !step.stringParam("text", "").isBlank();
        }
        if (InstructionRegistry.CUSTOM_IMPORTED.equals(step.type)) {
            return switch (name) {
                case "source", "from", "to", "check" -> false;
                default -> true;
            };
        }
        if (InstructionRegistry.OVERLAY_TEXT.equals(step.type)) {
            boolean anchored = step.boolParam("anchored", true);
            return switch (name) {
                case "pos", "placeNearTarget" -> anchored;
                case "independentY" -> !anchored;
                default -> true;
            };
        }
        return true;
    }

    static boolean advanced(Step step, InstructionRegistry.Param param) {
        if (param.name().equals("motion")) {
            return InstructionRegistry.EFFECT_PARTICLES.equals(step.type);
        }
        return ADVANCED.contains(param.name());
    }

    static boolean controlsOthers(Step step, InstructionRegistry.Param param) {
        return switch (param.name()) {
            case "op" -> ENTITY_OP_TYPES.contains(step.type) || BLOCK_OP_TYPES.contains(step.type);
            case "pose" -> BIRB_POSE_TYPES.contains(step.type);
            case "anchored" -> InstructionRegistry.OVERLAY_TEXT.equals(step.type);
            default -> false;
        };
    }

    private static String upper(Step step, String name, String fallback) {
        return step.stringParam(name, fallback).trim().toUpperCase(Locale.ROOT);
    }
}
