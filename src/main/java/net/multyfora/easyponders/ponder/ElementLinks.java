package net.multyfora.easyponders.ponder;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class ElementLinks {
    public static final String KIND_SECTION = "SECTION";
    public static final String KIND_ENTITY = "ENTITY";
    public static final String KIND_PARROT = "PARROT";
    public static final String KIND_CART = "CART";
    public static final String KIND_BELT_ITEM = "BELT_ITEM";
    public static final String KIND_ANIMATED = "ANIMATED";
    public static final String KIND_ANY = "ANY";
    public static final List<String> KINDS = List.of(
            KIND_SECTION, KIND_ENTITY, KIND_PARROT, KIND_CART, KIND_BELT_ITEM, KIND_ANIMATED);

    public static boolean kindMatches(String expected, String actual) {
        if (expected == null || actual == null) {
            return true;
        }
        if (expected.equals(actual) || KIND_ANY.equals(actual) || KIND_ANY.equals(expected)) {
            return true;
        }
        return KIND_ANIMATED.equals(expected)
                && (KIND_SECTION.equals(actual) || KIND_PARROT.equals(actual) || KIND_CART.equals(actual));
    }

    public static final String OUT_PREFIX = "linkOut:";
    public static final String IN_PREFIX = "linkIn:";

    private ElementLinks() {
    }

    public static boolean isLinkOut(String kind) {
        return kind != null && kind.startsWith(OUT_PREFIX);
    }

    public static boolean isLinkIn(String kind) {
        return kind != null && kind.startsWith(IN_PREFIX);
    }

    public static String linkKind(String paramKind) {
        if (isLinkOut(paramKind)) {
            return paramKind.substring(OUT_PREFIX.length());
        }
        if (isLinkIn(paramKind)) {
            return paramKind.substring(IN_PREFIX.length());
        }
        return null;
    }

    public static String produced(Step step) {
        return linkValue(step, true);
    }

    public static String consumed(Step step) {
        return linkValue(step, false);
    }

    private static String linkValue(Step step, boolean out) {
        if (step == null || step.type == null) {
            return null;
        }
        InstructionRegistry.StepType type = InstructionRegistry.get(step.type);
        if (type == null) {
            return null;
        }
        for (InstructionRegistry.Param param : type.params()) {
            boolean matches = out ? isLinkOut(param.kind()) : isLinkIn(param.kind());
            if (matches) {
                String name = step.stringParam(param.name(), "");
                return name.isBlank() ? null : name;
            }
        }
        return null;
    }

    public static String producedKind(Step step) {
        return linkKindOf(step, true);
    }

    public static String consumedKind(Step step) {
        return linkKindOf(step, false);
    }

    private static String linkKindOf(Step step, boolean out) {
        if (step == null || step.type == null) {
            return null;
        }
        InstructionRegistry.StepType type = InstructionRegistry.get(step.type);
        if (type == null) {
            return null;
        }
        for (InstructionRegistry.Param param : type.params()) {
            boolean matches = out ? isLinkOut(param.kind()) : isLinkIn(param.kind());
            if (matches) {
                return linkKind(param.kind());
            }
        }
        return null;
    }

    public static String outParamName(InstructionRegistry.StepType type) {
        return paramName(type, true);
    }

    public static String inParamName(InstructionRegistry.StepType type) {
        return paramName(type, false);
    }

    private static String paramName(InstructionRegistry.StepType type, boolean out) {
        if (type == null) {
            return null;
        }
        for (InstructionRegistry.Param param : type.params()) {
            boolean matches = out ? isLinkOut(param.kind()) : isLinkIn(param.kind());
            if (matches) {
                return param.name();
            }
        }
        return null;
    }

    public static boolean isIdentifier(String name) {
        return name != null && name.matches("[A-Za-z_][A-Za-z0-9_]*");
    }

    public static Set<String> allNames(ProjectModel.SceneDef scene) {
        Set<String> names = new LinkedHashSet<>();
        if (scene == null || scene.steps == null) {
            return names;
        }
        for (Step step : scene.steps) {
            String produced = produced(step);
            if (produced != null) {
                names.add(produced);
            }
            String consumed = consumed(step);
            if (consumed != null) {
                names.add(consumed);
            }
        }
        return names;
    }

    public static String autoName(ProjectModel.SceneDef scene, String base) {
        Set<String> taken = new LinkedHashSet<>(allNames(scene));
        if (scene != null && scene.selections != null) {
            for (SelectionDef def : scene.selections) {
                taken.add(def.name);
            }
        }
        int counter = 1;
        String candidate = base + "_" + counter;
        while (taken.contains(candidate)) {
            candidate = base + "_" + (++counter);
        }
        return candidate;
    }

    public static List<Integer> producersBefore(ProjectModel.SceneDef scene, int index, String kind) {
        List<Integer> producers = new ArrayList<>();
        if (scene == null || scene.steps == null) {
            return producers;
        }
        for (int i = 0; i < index && i < scene.steps.size(); i++) {
            Step step = scene.steps.get(i);
            if (step == null || !step.enabled) {
                continue;
            }
            String producedKind = producedKind(step);
            if (kind != null && producedKind != null && kindMatches(kind, producedKind)
                    && produced(step) != null) {
                producers.add(i);
            }
        }
        return producers;
    }
}
