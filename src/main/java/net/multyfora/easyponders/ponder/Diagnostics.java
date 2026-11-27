package net.multyfora.easyponders.ponder;

import java.util.ArrayList;
import java.util.List;

public final class Diagnostics {
    private Diagnostics() {
    }

    public enum Level {
        ERROR,
        WARN,
        INFO
    }

    public record Issue(Level level, String sceneId, int stepIndex, String message) {
        @Override
        public String toString() {
            String where = sceneId.isEmpty() ? "<project>" : "scene '" + sceneId + "'"
                    + (stepIndex >= 0 ? " step #" + (stepIndex + 1) : "");
            return "[" + level + "] " + where + ": " + message;
        }
    }

    public static List<Issue> validate(ProjectModel project) {
        List<Issue> issues = new ArrayList<>();
        if (project == null) {
            issues.add(new Issue(Level.ERROR, "", -1, "Project is null"));
            return issues;
        }
        if (project.anchorItem == null || project.anchorItem.isBlank()) {
            issues.add(new Issue(Level.ERROR, "", -1, "Missing anchor item id"));
        }
        if (project.scenes == null || project.scenes.isEmpty()) {
            issues.add(new Issue(Level.ERROR, "", -1, "Project has no scenes"));
            return issues;
        }
        for (ProjectModel.SceneDef scene : project.scenes) {
            if (scene != null) {
                validateScene(scene, issues);
            }
        }
        validateMacros(project, issues);
        return issues;
    }

    private static void validateMacros(ProjectModel project, List<Issue> issues) {
        if (project.scenes != null) {
            for (ProjectModel.SceneDef scene : project.scenes) {
                if (scene == null || scene.steps == null) {
                    continue;
                }
                for (Step step : allSteps(scene.steps)) {
                    if (InstructionRegistry.FLOW_CALL.equals(step.type)
                            && project.macroByName(step.stringParam("macro", "").trim()) == null) {
                        issues.add(new Issue(Level.ERROR, scene.id, -1,
                                "flow.call references unknown macro '" + step.stringParam("macro", "") + "'"));
                    }
                }
            }
        }
        if (project.macros != null) {
            for (ProjectModel.MacroDef macro : project.macros) {
                if (macro == null || macro.name == null || macro.name.isBlank()) {
                    continue;
                }
                if (macroCycles(project, macro.name, new java.util.HashSet<>())) {
                    issues.add(new Issue(Level.ERROR, "", -1,
                            "Macro '" + macro.name + "' calls itself"));
                }
            }
        }
    }

    private static List<Step> allSteps(List<Step> steps) {
        List<Step> out = new ArrayList<>();
        if (steps == null) {
            return out;
        }
        for (Step step : steps) {
            if (step == null) {
                continue;
            }
            out.add(step);
            out.addAll(allSteps(step.children));
        }
        return out;
    }

    private static boolean macroCycles(ProjectModel project, String name, java.util.Set<String> visiting) {
        if (!visiting.add(name)) {
            return true;
        }
        ProjectModel.MacroDef macro = project.macroByName(name);
        if (macro != null) {
            for (Step step : allSteps(macro.steps)) {
                if (InstructionRegistry.FLOW_CALL.equals(step.type)
                        && macroCycles(project, step.stringParam("macro", "").trim(), visiting)) {
                    return true;
                }
            }
        }
        visiting.remove(name);
        return false;
    }

    private static void validateScene(ProjectModel.SceneDef scene, List<Issue> issues) {
        String id = scene.id == null ? "" : scene.id;
        if (id.isBlank()) {
            issues.add(new Issue(Level.ERROR, id, -1, "Scene is missing its id"));
        }
        if (scene.titleFallback == null || scene.titleFallback.isBlank()) {
            issues.add(new Issue(Level.WARN, id, -1, "Scene has no title; export will fall back to the scene id"));
        }
        boolean hasVisible = false;
        for (int i = 0; i < steps(scene).size(); i++) {
            Step step = steps(scene).get(i);
            if (step == null) {
                continue;
            }
            if (!step.enabled) {
                continue;
            }
            if (!InstructionRegistry.known(step.type)) {
                issues.add(new Issue(Level.ERROR, id, i, "Unknown step type '" + step.type + "'"));
                continue;
            }
            hasVisible |= true;
            validateStep(scene, i, step, issues);
        }
        if (!hasVisible) {
            issues.add(new Issue(Level.ERROR, id, -1, "Scene has no enabled steps; it would play empty"));
        }
        if (StoryboardCompiler.needsBasePlate(scene)) {
            issues.add(new Issue(Level.WARN, id, -1,
                    "Scene never reveals any blocks; the baseplate is auto-shown at runtime"));
        }
        if (placesWithoutReveal(scene)) {
            issues.add(new Issue(Level.WARN, id, -1,
                    "Scene places blocks (set/replace) but never shows a section; placed blocks stay hidden until revealed"));
        }
        if (scene.schematic != null && !scene.schematic.isBlank()
                && !StoryboardCompiler.hasStagedSchematic(scene)) {
            issues.add(new Issue(Level.WARN, id, -1,
                    "Schematic '" + scene.schematic + "' not found in structures dir; preview uses baseplate only"));
        }
        if (scene.selections != null) {
            java.util.Set<String> names = new java.util.HashSet<>();
            java.util.Map<String, String> sanitized = new java.util.HashMap<>();
            for (SelectionDef def : scene.selections) {
                if (def == null || def.name == null || def.name.isBlank()) {
                    continue;
                }
                if (!names.add(def.name)) {
                    issues.add(new Issue(Level.ERROR, id, -1,
                            "Duplicate selection name '" + def.name + "'; steps resolve to the first one"));
                }
                String ident = def.name.replaceAll("[^A-Za-z0-9_]", "_");
                String other = sanitized.putIfAbsent(ident, def.name);
                if (other != null && !other.equals(def.name)) {
                    issues.add(new Issue(Level.WARN, id, -1,
                            "Selection names '" + other + "' and '" + def.name
                                    + "' collide when exported; one will be suffixed"));
                }
                if ("compose".equals(def.kind)) {
                    validateCompose(scene, def, issues);
                }
            }
        }
        validateLinks(scene, issues);
        validatePoints(scene, issues);
        validateImported(scene, issues);
    }

    private static void validateImported(ProjectModel.SceneDef scene, List<Issue> issues) {
        if (scene.steps == null) {
            return;
        }
        String id = scene.id == null ? "" : scene.id;
        int first = -1;
        int count = 0;
        String source = "";
        for (int i = 0; i < scene.steps.size(); i++) {
            Step step = scene.steps.get(i);
            if (step != null && step.enabled && InstructionRegistry.CUSTOM_IMPORTED.equals(step.type)) {
                if (first < 0) {
                    first = i;
                    source = step.stringParam("source", "");
                }
                count++;
            }
        }
        if (count == 0) {
            return;
        }
        if (!importSourcePresent(source)) {
            issues.add(new Issue(Level.WARN, id, first, count + " imported step(s) come from a Ponder scene "
                    + "that is not registered (is its mod installed?); they will be skipped"));
        } else {
            issues.add(new Issue(Level.INFO, id, first, count + " imported step(s) replay the original mod's "
                    + "code: they play in game but are left out of the Java and KubeJS exports"));
        }
    }

    private static void validatePoints(ProjectModel.SceneDef scene, List<Issue> issues) {
        if (scene.steps == null) {
            return;
        }
        String id = scene.id == null ? "" : scene.id;
        for (int i = 0; i < scene.steps.size(); i++) {
            Step step = scene.steps.get(i);
            if (step == null || step.params == null) {
                continue;
            }
            for (var entry : step.params.entrySet()) {
                var value = entry.getValue();
                if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
                    String raw = value.getAsString();
                    if (PointRefs.isRef(raw) && scene.pointByName(raw.substring(1)) == null) {
                        issues.add(new Issue(Level.WARN, id, i,
                                "References unknown point '" + raw + "'"));
                    }
                }
            }
        }
    }

    private static void validateCompose(ProjectModel.SceneDef scene, SelectionDef def, List<Issue> issues) {
        String id = scene.id == null ? "" : scene.id;
        String base = def.baseName();
        if (!base.isBlank() && scene.selectionByName(base) == null) {
            issues.add(new Issue(Level.ERROR, id, -1,
                    "Compose selection '" + def.name + "' has an unknown base '" + base + "'"));
        }
        for (var element : def.opsArray()) {
            if (!element.isJsonObject()) {
                continue;
            }
            String name = element.getAsJsonObject().has("selection")
                    ? element.getAsJsonObject().get("selection").getAsString() : "";
            if (!name.isBlank() && scene.selectionByName(name) == null) {
                issues.add(new Issue(Level.ERROR, id, -1,
                        "Compose selection '" + def.name + "' references unknown '" + name + "'"));
            }
        }
        if (composeCycles(scene, def, new java.util.HashSet<>())) {
            issues.add(new Issue(Level.ERROR, id, -1,
                    "Selection '" + def.name + "' composes itself"));
        }
    }

    private static boolean composeCycles(ProjectModel.SceneDef scene, SelectionDef def,
            java.util.Set<String> visiting) {
        if (!visiting.add(def.name)) {
            return true;
        }
        java.util.List<SelectionDef> referenced = new java.util.ArrayList<>();
        String base = def.baseName();
        if (!base.isBlank()) {
            SelectionDef baseDef = scene.selectionByName(base);
            if (baseDef != null) {
                referenced.add(baseDef);
            }
        }
        for (var element : def.opsArray()) {
            if (element.isJsonObject() && element.getAsJsonObject().has("selection")) {
                SelectionDef other = scene.selectionByName(
                        element.getAsJsonObject().get("selection").getAsString());
                if (other != null) {
                    referenced.add(other);
                }
            }
        }
        for (SelectionDef other : referenced) {
            if ("compose".equals(other.kind) && composeCycles(scene, other, visiting)) {
                return true;
            }
        }
        visiting.remove(def.name);
        return false;
    }

    private static void validateLinks(ProjectModel.SceneDef scene, List<Issue> issues) {
        String id = scene.id == null ? "" : scene.id;
        List<Step> steps = steps(scene);
        java.util.Map<String, String> kindByName = new java.util.HashMap<>();
        java.util.Map<String, Integer> indexByName = new java.util.HashMap<>();
        java.util.Map<String, Boolean> enabledByName = new java.util.HashMap<>();

        for (int i = 0; i < steps.size(); i++) {
            Step step = steps.get(i);
            if (step == null) {
                continue;
            }
            String produced = ElementLinks.produced(step);
            if (produced == null) {
                continue;
            }
            if (!ElementLinks.isIdentifier(produced)) {
                issues.add(new Issue(Level.ERROR, id, i,
                        "Link name '" + produced + "' is not a valid identifier"));
            }
            if (kindByName.containsKey(produced)) {
                issues.add(new Issue(Level.ERROR, id, i,
                        "Duplicate link name '" + produced + "'; two steps produce it"));
                continue;
            }
            kindByName.put(produced, ElementLinks.producedKind(step));
            indexByName.put(produced, i);
            enabledByName.put(produced, step.enabled);
        }

        java.util.Set<String> hidden = new java.util.HashSet<>();
        for (int i = 0; i < steps.size(); i++) {
            Step step = steps.get(i);
            if (step == null || !step.enabled || step.type == null) {
                continue;
            }
            String consumed = ElementLinks.consumed(step);
            boolean alreadyHidden = consumed != null && hidden.contains(consumed);
            if (InstructionRegistry.WORLD_HIDE_INDEPENDENT_SECTION.equals(step.type) && consumed != null) {
                hidden.add(consumed);
            }
            if (consumed == null) {
                if (ElementLinks.consumedKind(step) != null) {
                    issues.add(new Issue(Level.ERROR, id, i,
                            "Has no target link; it will be skipped"));
                }
                continue;
            }
            if (!kindByName.containsKey(consumed)) {
                issues.add(new Issue(Level.ERROR, id, i,
                        "References link '" + consumed + "' which no earlier step produces"));
                continue;
            }
            String expected = ElementLinks.consumedKind(step);
            String actual = kindByName.get(consumed);
            if (expected != null && !ElementLinks.kindMatches(expected, actual)) {
                issues.add(new Issue(Level.ERROR, id, i,
                        "Link '" + consumed + "' is a " + actual + " link, not " + expected));
            }
            if (!enabledByName.getOrDefault(consumed, true)) {
                issues.add(new Issue(Level.ERROR, id, i,
                        "Link '" + consumed + "' is produced by a disabled step"));
            } else if (indexByName.getOrDefault(consumed, -1) >= i) {
                issues.add(new Issue(Level.ERROR, id, i,
                        "Link '" + consumed + "' is produced later in the scene"));
            } else if (alreadyHidden) {
                issues.add(new Issue(Level.WARN, id, i,
                        "Link '" + consumed + "' was already hidden; this step may do nothing"));
            }
        }
    }

    private static void validateStep(ProjectModel.SceneDef scene, int index, Step step, List<Issue> issues) {
        String id = scene.id == null ? "" : scene.id;
        if (step.type.equals(InstructionRegistry.OVERLAY_TEXT)
                && step.stringParam("text", "").isBlank()
                && !step.boolParam("shared", false)) {
            issues.add(new Issue(Level.WARN, id, index, "Text step has empty text"));
        }
        if (step.type.equals(InstructionRegistry.CUSTOM_CALLBACK)) {
            String callbackId = step.stringParam("id", "").trim();
            if (callbackId.isEmpty()) {
                issues.add(new Issue(Level.ERROR, id, index, "Custom callback has no id"));
            } else if (StepCallbacks.get(callbackId) == null) {
                issues.add(new Issue(Level.WARN, id, index,
                        "Custom callback '" + callbackId + "' is not registered; it will be skipped"));
            }
        }
        if (step.type.equals(InstructionRegistry.CUSTOM_RAW_JAVA)) {
            issues.add(new Issue(Level.INFO, id, index,
                    "Raw Java is export-only and never runs in the preview"));
        }
        if (step.type.equals(InstructionRegistry.CUSTOM_INSTRUCTION)) {
            String fqn = step.stringParam("class", "").trim();
            if (fqn.isEmpty()) {
                issues.add(new Issue(Level.ERROR, id, index, "Custom instruction has no class"));
            } else {
                try {
                    Class<?> type = Class.forName(fqn);
                    if (!net.createmod.ponder.foundation.instruction.PonderInstruction.class
                            .isAssignableFrom(type)) {
                        issues.add(new Issue(Level.ERROR, id, index,
                                "'" + fqn + "' is not a PonderInstruction"));
                    }
                } catch (ClassNotFoundException | LinkageError e) {
                    issues.add(new Issue(Level.WARN, id, index,
                            "Custom instruction class '" + fqn + "' is not present; it will be skipped"));
                }
            }
        }
        if ((step.type.equals(InstructionRegistry.SCENE_IDLE)
                && (step.ticks > 0 ? step.ticks : step.intParam("ticks", 20)) <= 0)
                || (step.type.equals(InstructionRegistry.SCENE_IDLE_SECONDS) && step.intParam("seconds", 0) <= 0)) {
            issues.add(new Issue(Level.WARN, id, index, "Idle step has non-positive duration"));
        }
        if (ITEM_REQUIRED.contains(step.type) && step.stringParam("item", "").isBlank()) {
            issues.add(new Issue(Level.WARN, id, index, "Has no item; it will be skipped"));
        }
        if (step.type.equals(InstructionRegistry.CREATE_CREATE_ITEM_ON_BELT) && !beltRunsBefore(scene, index)) {
            issues.add(new Issue(Level.WARN, id, index,
                    "No Set kinetic speed runs before this step, and Create only puts items on a "
                            + "moving belt; move a speed step above it"));
        }
        for (String selection : referencedSelections(step)) {
            if (scene.selectionByName(selection) == null) {
                issues.add(new Issue(Level.ERROR, id, index,
                        "References unknown selection '" + selection + "'"));
            }
        }
    }

    private static boolean beltRunsBefore(ProjectModel.SceneDef scene, int index) {
        List<Step> steps = steps(scene);
        for (int i = 0; i < index && i < steps.size(); i++) {
            Step earlier = steps.get(i);
            if (earlier != null && earlier.enabled
                    && InstructionRegistry.WORLD_SET_KINETIC_SPEED.equals(earlier.type)
                    && earlier.doubleParam("rpm", 8.0) != 0.0) {
                return true;
            }
        }
        return false;
    }

    private static final java.util.Set<String> ITEM_REQUIRED = java.util.Set.of(
            InstructionRegistry.WORLD_CREATE_ITEM_ENTITY,
            InstructionRegistry.CREATE_CREATE_ITEM_ON_BELT,
            InstructionRegistry.CREATE_CREATE_ITEM_ON_BELT_LIKE,
            InstructionRegistry.CREATE_CHANGE_BELT_ITEM,
            InstructionRegistry.CREATE_SET_FILTER_DATA,
            InstructionRegistry.CREATE_SET_CRAFTING_RESULT);

    private static List<Step> steps(ProjectModel.SceneDef scene) {
        return scene.steps == null ? List.of() : scene.steps;
    }

    private static boolean placesWithoutReveal(ProjectModel.SceneDef scene) {
        boolean places = false;
        for (Step step : steps(scene)) {
            if (!step.enabled || step.type == null) {
                continue;
            }
            switch (step.type) {
                case InstructionRegistry.WORLD_SET_BLOCK,
                     InstructionRegistry.WORLD_SET_BLOCKS,
                     InstructionRegistry.WORLD_REPLACE_BLOCKS -> places = true;
                default -> {
                }
            }
        }
        return places && !StoryboardCompiler.hasRevealStep(scene)
                && !StoryboardCompiler.hasStagedSchematic(scene);
    }

    private static List<String> referencedSelections(Step step) {
        if (step == null || step.type == null) {
            return List.of();
        }
        InstructionRegistry.StepType type = InstructionRegistry.get(step.type);
        if (type == null) {
            return List.of();
        }
        for (InstructionRegistry.Param param : type.params()) {
            if ("selection".equals(param.kind())) {
                String name = step.stringParam(param.name(), "");
                return name.isBlank() ? List.of() : List.of(name);
            }
        }
        return List.of();
    }

    private static boolean importSourcePresent(String key) {
        if (!net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            return true;
        }
        try {
            return net.multyfora.easyponders.ponder.importer.PonderSources.byKey(key).isPresent();
        } catch (RuntimeException | LinkageError e) {
            return true;
        }
    }
}
