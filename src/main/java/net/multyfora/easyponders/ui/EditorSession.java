package net.multyfora.easyponders.ui;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.multyfora.easyponders.ponder.BasePlateSchematics;
import net.multyfora.easyponders.ponder.InstructionRegistry;
import net.multyfora.easyponders.ponder.ProjectModel;
import net.multyfora.easyponders.ponder.ProjectStore;
import net.multyfora.easyponders.ponder.SelectionDef;
import net.multyfora.easyponders.ponder.Step;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;

public class EditorSession {
    private static final Gson GSON = new GsonBuilder().create();
    private static final int UNDO_LIMIT = 64;

    private final List<ProjectStore.LoadedProject> projects = new ArrayList<>();
    private final Deque<Snapshot> undoStack = new ArrayDeque<>();
    private final Deque<Snapshot> redoStack = new ArrayDeque<>();
    private final Deque<String> recentTypes = new ArrayDeque<>();
    private static final int RECENT_LIMIT = 6;
    private int projectIndex;
    private int sceneIndex;
    private int stepIndex = -1;
    private int selectionIndex = -1;
    private boolean dirty;
    private long savedAt = System.currentTimeMillis();
    private boolean touchedSinceSave;
    private Consumer<Status> statusListener = message -> {
    };

    public EditorSession() {
        reload();
    }

    public enum Severity {
        INFO,
        SUCCESS,
        WARN,
        ERROR
    }

    public record Status(Severity severity, String message) {
    }

    public void setStatusListener(Consumer<Status> listener) {
        this.statusListener = listener;
    }

    public void report(Status message) {
        statusListener.accept(message);
    }

    public void report(Severity severity, String message) {
        report(new Status(severity, message));
    }

    private void say(Severity severity, String message) {
        report(new Status(severity, message));
    }

    public void reload() {
        projects.clear();
        projects.addAll(ProjectStore.loadAll());
        projectIndex = 0;
        sceneIndex = 0;
        stepIndex = -1;
        selectionIndex = -1;
        dirty = false;
        touchedSinceSave = false;
        undoStack.clear();
        redoStack.clear();
        clampSelection();
    }

    public List<ProjectStore.LoadedProject> projects() {
        return projects;
    }

    public boolean isEmpty() {
        return projects.isEmpty();
    }

    public ProjectModel project() {
        return projects.isEmpty() ? null : projects.get(projectIndex).project();
    }

    public ProjectModel.SceneDef scene() {
        ProjectModel project = project();
        return project == null || project.scenes.isEmpty() ? null : project.scenes.get(sceneIndex);
    }

    public Step step() {
        ProjectModel.SceneDef scene = scene();
        return scene == null || stepIndex < 0 || stepIndex >= scene.steps.size() ? null
                : scene.steps.get(stepIndex);
    }

    public SelectionDef selection() {
        ProjectModel.SceneDef scene = scene();
        return scene == null || selectionIndex < 0 || selectionIndex >= scene.selections.size() ? null
                : scene.selections.get(selectionIndex);
    }

    public int sceneIndex() {
        return sceneIndex;
    }

    public int stepIndex() {
        return stepIndex;
    }

    public int selectionIndex() {
        return selectionIndex;
    }

    public boolean dirty() {
        return dirty;
    }

    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    public boolean canRedo() {
        return !redoStack.isEmpty();
    }

    public String undoDescription() {
        Snapshot snapshot = undoStack.peek();
        return snapshot == null ? "" : snapshot.description;
    }

    public String redoDescription() {
        Snapshot snapshot = redoStack.peek();
        return snapshot == null ? "" : snapshot.description;
    }

    public void selectProject(int index) {
        if (index >= 0 && index < projects.size() && index != projectIndex) {
            projectIndex = index;
            sceneIndex = 0;
            stepIndex = -1;
            selectionIndex = -1;
            undoStack.clear();
            redoStack.clear();
            lastCoalesceKey = null;
        }
        clampSelection();
    }

    public void selectScene(int index) {
        ProjectModel project = project();
        if (project != null && index >= 0 && index < project.scenes.size()) {
            sceneIndex = index;
            stepIndex = -1;
            selectionIndex = -1;
        }
        clampSelection();
    }

    public void selectStep(int index) {
        ProjectModel.SceneDef scene = scene();
        if (scene != null && index >= 0 && index < scene.steps.size()) {
            stepIndex = index;
        }
    }

    public void selectSelection(int index) {
        ProjectModel.SceneDef scene = scene();
        if (scene != null && index >= 0 && index < scene.selections.size()) {
            selectionIndex = index;
        }
    }

    public void mutate(String description, Runnable action) {
        ProjectModel project = project();
        if (project == null) {
            return;
        }
        undoStack.push(new Snapshot(projectIndex, GSON.toJsonTree(project), description));
        while (undoStack.size() > UNDO_LIMIT) {
            undoStack.removeLast();
        }
        redoStack.clear();
        action.run();
        dirty = true;
        clampSelection();
        say(Severity.INFO, description + " (unsaved)");
    }

    public void touch(String message) {
        dirty = true;
        touchedSinceSave = true;
        redoStack.clear();
        lastCoalesceKey = null;
        say(Severity.INFO, message + " (unsaved)");
    }

    public void mutateCoalescing(String key, String description, Runnable action) {
        if (key.equals(lastCoalesceKey) && !undoStack.isEmpty()) {
            redoStack.clear();
            action.run();
            dirty = true;
            say(Severity.INFO, description + " (unsaved)");
            return;
        }
        lastCoalesceKey = key;
        mutate(description, action);
    }

    public void endCoalescing() {
        lastCoalesceKey = null;
    }

    private String lastCoalesceKey;

    public void undo() {
        ProjectModel project = project();
        if (project == null || undoStack.isEmpty()) {
            say(Severity.WARN, "Nothing to undo.");
            return;
        }
        Snapshot snapshot = undoStack.pop();
        String undone = snapshot.description;
        redoStack.push(new Snapshot(projectIndex, GSON.toJsonTree(project), undone));
        apply(snapshot);
        dirty = !undoStack.isEmpty() || touchedSinceSave;
        lastCoalesceKey = null;
        say(Severity.INFO, undone.isEmpty() ? "Undone." : "Undone: " + undone + ".");
    }

    public void redo() {
        if (redoStack.isEmpty()) {
            say(Severity.WARN, "Nothing to redo.");
            return;
        }
        ProjectModel project = project();
        if (project == null) {
            return;
        }
        Snapshot snapshot = redoStack.pop();
        String redone = snapshot.description;
        undoStack.push(new Snapshot(projectIndex, GSON.toJsonTree(project), redone));
        apply(snapshot);
        dirty = !undoStack.isEmpty() || touchedSinceSave;
        lastCoalesceKey = null;
        say(Severity.INFO, redone.isEmpty() ? "Redone." : "Redone: " + redone + ".");
    }

    private void apply(Snapshot snapshot) {
        if (snapshot.projectIndex() < 0 || snapshot.projectIndex() >= projects.size()) {
            return;
        }
        if (snapshot.projectIndex() != projectIndex) {
            projectIndex = snapshot.projectIndex();
            sceneIndex = 0;
            stepIndex = -1;
            selectionIndex = -1;
        }
        ProjectModel restored = GSON.fromJson(snapshot.json(), ProjectModel.class);
        if (restored == null) {
            return;
        }
        ProjectStore.sanitize(restored);
        projects.set(projectIndex, new ProjectStore.LoadedProject(
                ProjectStore.projectsDir().resolve(ProjectStore.fileNameForAnchor(restored.anchorItem)),
                restored));
        clampSelection();
    }

    private int indexOf(ProjectModel project) {
        for (int i = 0; i < projects.size(); i++) {
            if (projects.get(i).project() == project) {
                return i;
            }
        }
        return -1;
    }

    private record Snapshot(int projectIndex, com.google.gson.JsonElement json, String description) {
    }

    public List<String> recentTypes() {
        return List.copyOf(recentTypes);
    }

    private void rememberRecent(String type) {
        recentTypes.remove(type);
        recentTypes.addFirst(type);
        while (recentTypes.size() > RECENT_LIMIT) {
            recentTypes.removeLast();
        }
    }

    public void addStep(String type) {
        addStepAt(type, -1);
    }

    public void addStepAt(String type, int index) {
        ProjectModel.SceneDef scene = scene();
        if (scene == null || InstructionRegistry.get(type) == null) {
            return;
        }
        rememberRecent(type);
        mutate("Added " + type, () -> {
            Step step = new Step(type);
            int at = index >= 0 ? Math.min(index, scene.steps.size())
                    : stepIndex >= 0 ? Math.min(stepIndex + 1, scene.steps.size()) : scene.steps.size();
            InstructionRegistry.StepType descriptor = InstructionRegistry.get(type);
            for (InstructionRegistry.Param param : descriptor.params()) {
                String fallback = param.fallback();
                if ("selection".equals(param.kind()) && fallback.isBlank()) {
                    fallback = scene.resolvedSelectionName("");
                }
                if (net.multyfora.easyponders.ponder.ElementLinks.isLinkOut(param.kind())
                        && fallback.isBlank()) {
                    String kind = net.multyfora.easyponders.ponder.ElementLinks.linkKind(param.kind());
                    fallback = net.multyfora.easyponders.ponder.ElementLinks.autoName(scene,
                            kind == null ? "link" : kind.toLowerCase(java.util.Locale.ROOT));
                }
                if (net.multyfora.easyponders.ponder.ElementLinks.isLinkIn(param.kind())
                        && fallback.isBlank()) {
                    fallback = latestProducer(scene, at,
                            net.multyfora.easyponders.ponder.ElementLinks.linkKind(param.kind()));
                }
                if (fallback.equals(param.fallback())) {
                    step.params.add(param.name(), InstructionRegistry.defaultValue(param));
                } else {
                    step.params.addProperty(param.name(), fallback);
                }
            }
            step.ticks = InstructionRegistry.defaultTicks(type);
            scene.steps.add(at, step);
            stepIndex = at;
        });
    }

    private static String latestProducer(ProjectModel.SceneDef scene, int before, String kind) {
        List<Integer> producers = net.multyfora.easyponders.ponder.ElementLinks.producersBefore(scene, before, kind);
        if (producers.isEmpty()) {
            return "";
        }
        Step producer = scene.steps.get(producers.get(producers.size() - 1));
        String name = net.multyfora.easyponders.ponder.ElementLinks.produced(producer);
        return name == null ? "" : name;
    }

    public void duplicateStep() {
        ProjectModel.SceneDef scene = scene();
        Step current = step();
        if (scene == null || current == null) {
            return;
        }
        mutate("Duplicated step", () -> {
            Step copy = GSON.fromJson(GSON.toJsonTree(current), Step.class);
            scene.steps.add(stepIndex + 1, copy);
            stepIndex = stepIndex + 1;
        });
    }

    public void deleteStep() {
        ProjectModel.SceneDef scene = scene();
        Step current = step();
        if (scene == null || current == null) {
            return;
        }
        String type = current.type;
        mutate("Deleted " + type, () -> {
            scene.steps.remove(current);
            stepIndex = Math.min(stepIndex, scene.steps.size() - 1);
        });
    }

    public void moveStep(int delta) {
        ProjectModel.SceneDef scene = scene();
        Step current = step();
        if (scene == null || current == null) {
            return;
        }
        int from = scene.steps.indexOf(current);
        int to = from + delta;
        if (to < 0 || to >= scene.steps.size()) {
            say(Severity.WARN, delta < 0 ? "Already first." : "Already last.");
            return;
        }
        moveStepTo(from, to);
    }

    public void moveStepTo(int from, int to) {
        ProjectModel.SceneDef scene = scene();
        if (scene == null) {
            return;
        }
        int size = scene.steps.size();
        if (from < 0 || from >= size) {
            return;
        }
        int target = Math.max(0, Math.min(size - 1, to));
        if (target == from) {
            return;
        }
        mutate("Moved step to " + target, () -> {
            Step moved = scene.steps.remove(from);
            scene.steps.add(target, moved);
            stepIndex = target;
        });
    }
    public void toggleStepEnabled() {
        Step current = step();
        if (current == null) {
            return;
        }
        mutate(current.enabled ? "Disabled step" : "Enabled step",
                () -> current.enabled = !current.enabled);
    }

    public void renameLink(Step owner, String paramName, String newName) {
        ProjectModel.SceneDef scene = scene();
        if (scene == null || owner == null) {
            return;
        }
        String clean = newName == null ? "" : newName.trim();
        String previous = owner.stringParam(paramName, "");
        if (clean.equals(previous)) {
            return;
        }
        mutateCoalescing("link@" + System.identityHashCode(owner), "Renamed link", () -> {
            owner.params.addProperty(paramName, clean);
            if (previous.isBlank() || clean.isBlank()) {
                return;
            }
            for (Step candidate : scene.steps) {
                if (previous.equals(net.multyfora.easyponders.ponder.ElementLinks.consumed(candidate))) {
                    String inParam = net.multyfora.easyponders.ponder.ElementLinks.inParamName(
                            InstructionRegistry.get(candidate.type));
                    if (inParam != null) {
                        candidate.params.addProperty(inParam, clean);
                    }
                }
            }
        });
    }

    public List<String> consumersOf(Step producer) {
        ProjectModel.SceneDef scene = scene();
        java.util.List<String> consumers = new java.util.ArrayList<>();
        String name = net.multyfora.easyponders.ponder.ElementLinks.produced(producer);
        if (scene == null || name == null) {
            return consumers;
        }
        for (int i = 0; i < scene.steps.size(); i++) {
            Step candidate = scene.steps.get(i);
            if (candidate != producer && name.equals(
                    net.multyfora.easyponders.ponder.ElementLinks.consumed(candidate))) {
                consumers.add("#" + (i + 1) + " " + candidate.type);
            }
        }
        return consumers;
    }

    public void setStepEnabled(boolean enabled) {
        Step current = step();
        if (current == null || current.enabled == enabled) {
            return;
        }
        mutate(enabled ? "Enabled step" : "Disabled step", () -> current.enabled = enabled);
    }

    public void setStepBlocking(boolean blocking) {
        Step current = step();
        if (current == null || current.blocking == blocking) {
            return;
        }
        mutate(blocking ? "Step blocks the next instruction" : "Step no longer blocks",
                () -> current.blocking = blocking);
    }

    public int totalTicks() {
        return net.multyfora.easyponders.ponder.TimelineClock.of(scene()).totalTicks();
    }

    public String savedAgo() {
        long seconds = (System.currentTimeMillis() - savedAt) / 1000;
        if (seconds < 8) {
            return "Saved";
        }
        if (seconds < 60) {
            return "Saved " + seconds + "s ago";
        }
        return "Saved " + (seconds / 60) + "m ago";
    }

    public boolean autosaveDue(long intervalMillis) {
        return dirty && System.currentTimeMillis() - savedAt >= intervalMillis;
    }

    public static int stepDuration(Step step) {
        if (step.type.equals(InstructionRegistry.SCENE_IDLE)) {
            return Math.max(0, step.ticks > 0 ? step.ticks : step.intParam("ticks", 20));
        }
        if (step.type.equals(InstructionRegistry.SCENE_IDLE_SECONDS)) {
            return Math.max(0, step.intParam("seconds", 1)) * 20;
        }
        return Math.max(0, step.ticks);
    }

    private int playhead;

    public int playhead() {
        return playhead;
    }

    public void setPlayhead(int ticks) {
        playhead = Math.max(0, Math.min(ticks, totalTicks()));
    }

    public int stepIndexAt(int tick) {
        return net.multyfora.easyponders.ponder.TimelineClock.of(scene()).stepIndexAt(tick);
    }

    public int stepStartTick(int index) {
        return net.multyfora.easyponders.ponder.TimelineClock.of(scene()).stepStartTick(index);
    }

    public void setStepWait(int wait) {
        Step current = step();
        int clamped = Math.max(0, wait);
        if (current == null || current.wait == clamped) {
            return;
        }
        mutate("Set wait to " + clamped + "t", () -> current.wait = clamped);
    }

    public void setStepTrack(int track) {
        Step current = step();
        int clamped = Math.max(0, track);
        if (current == null || current.track == clamped) {
            return;
        }
        mutate("Moved step to track " + clamped, () -> current.track = clamped);
    }

    public void addScene() {
        ProjectModel project = project();
        if (project == null) {
            return;
        }
        mutate("Added scene", () -> {
            String id = uniqueSceneId(project, "scene");
            String title = uniqueSceneId(project, "Scene");
            project.scenes.add(project.newScene(id, title));
            sceneIndex = project.scenes.size() - 1;
            stepIndex = -1;
            selectionIndex = -1;
        });
    }

    public void deleteScene() {
        ProjectModel project = project();
        if (project == null || project.scenes.size() <= 1) {
            say(Severity.WARN, "A project needs at least one scene.");
            return;
        }
        String id = scene() == null ? "" : scene().id;
        mutate("Deleted scene " + id, () -> {
            project.scenes.remove(sceneIndex);
            sceneIndex = Math.min(sceneIndex, project.scenes.size() - 1);
            stepIndex = -1;
            selectionIndex = -1;
        });
    }

    public void renameScene(String id, String title) {
        ProjectModel project = project();
        ProjectModel.SceneDef scene = scene();
        if (project == null || scene == null) {
            return;
        }
        String cleanId = sanitizeId(id, scene.id, project, true, scene);
        String cleanTitle = title == null || title.isBlank() ? cleanId : title.trim();
        if (cleanId.equals(scene.id) && cleanTitle.equals(scene.titleFallback)) {
            return;
        }
        String key = !cleanId.equals(scene.id)
                ? "scene-id@" + System.identityHashCode(scene)
                : "scene-title@" + System.identityHashCode(scene);
        mutateCoalescing(key, "Renamed scene", () -> {
            scene.id = cleanId;
            scene.titleId = cleanId;
            scene.titleFallback = cleanTitle;
        });
    }

    public void setSceneSchematic(String reference) {
        ProjectModel.SceneDef scene = scene();
        if (scene == null) {
            return;
        }
        String clean = reference == null ? "" : reference.trim();
        if (clean.equals(scene.schematic)) {
            return;
        }
        mutate(clean.isEmpty() ? "Cleared schematic" : "Set schematic to " + clean,
                () -> scene.schematic = clean);
    }

    public void addPoint() {
        ProjectModel.SceneDef scene = scene();
        if (scene == null) {
            return;
        }
        mutate("Added point", () -> {
            String name = uniquePointName(scene, "point");
            scene.points.add(new ProjectModel.SceneDef.NamedPoint(name, "CENTER", new int[]{0, 1, 0}));
        });
    }

    public void removePoint(ProjectModel.SceneDef.NamedPoint point) {
        ProjectModel.SceneDef scene = scene();
        if (scene == null || point == null) {
            return;
        }
        mutate("Removed point " + point.name, () -> scene.points.remove(point));
    }

    public void renamePoint(ProjectModel.SceneDef.NamedPoint point, String name) {
        if (point == null) {
            return;
        }
        String clean = name == null ? "" : name.trim().replaceAll("[^A-Za-z0-9_]", "_");
        if (clean.isEmpty() || clean.equals(point.name)) {
            return;
        }
        mutateCoalescing("point-name@" + System.identityHashCode(point), "Renamed point",
                () -> point.name = clean);
    }

    public void setPointMode(ProjectModel.SceneDef.NamedPoint point, String mode) {
        ProjectModel.SceneDef scene = scene();
        if (point == null || scene == null || mode == null || mode.equals(point.mode)) {
            return;
        }
        mutate("Set point mode to " + mode, () -> point.mode = mode);
    }

    public void setPointCoord(ProjectModel.SceneDef.NamedPoint point, int axis, int value) {
        if (point == null || axis < 0 || axis > 2) {
            return;
        }
        if (point.pos == null || point.pos.length != 3) {
            point.pos = new int[]{0, 1, 0};
        }
        if (point.pos[axis] == value) {
            return;
        }
        mutateCoalescing("point-coord@" + System.identityHashCode(point) + ":" + axis,
                "Set point coordinate", () -> point.pos[axis] = value);
    }

    private static String uniquePointName(ProjectModel.SceneDef scene, String base) {
        int counter = 1;
        String candidate = base + "_" + counter;
        while (scene.pointByName(candidate) != null) {
            candidate = base + "_" + (++counter);
        }
        return candidate;
    }

    public void addMacro() {
        ProjectModel project = project();
        if (project == null) {
            return;
        }
        mutate("Added macro", () -> {
            String name = "macro";
            int counter = 2;
            while (project.macroByName(name) != null) {
                name = "macro_" + counter++;
            }
            ProjectModel.MacroDef macro = new ProjectModel.MacroDef(name);
            macro.steps.add(Step.idle(10));
            project.macros.add(macro);
        });
    }

    public void removeMacro(ProjectModel.MacroDef macro) {
        ProjectModel project = project();
        if (project == null || macro == null) {
            return;
        }
        mutate("Removed macro " + macro.name, () -> project.macros.remove(macro));
    }

    public void renameMacro(ProjectModel.MacroDef macro, String name) {
        if (macro == null) {
            return;
        }
        String clean = name == null ? "" : name.trim().replaceAll("[^A-Za-z0-9_]", "_");
        if (clean.isEmpty() || clean.equals(macro.name)) {
            return;
        }
        mutateCoalescing("macro-name@" + System.identityHashCode(macro), "Renamed macro",
                () -> macro.name = clean);
    }

    public void setMacroSteps(ProjectModel.MacroDef macro, List<Step> steps) {
        if (macro == null) {
            return;
        }
        mutateCoalescing("macro-steps@" + System.identityHashCode(macro), "Edited macro steps",
                () -> macro.steps = steps == null ? new java.util.ArrayList<>() : steps);
    }

    public void setSceneScale(float value) {        ProjectModel.SceneDef scene = scene();
        if (scene == null || !Float.isFinite(value) || value <= 0f) {
            return;
        }
        if (scene.scale != null && scene.scale == value) {
            return;
        }
        mutate("Set scene scale to " + value, () -> scene.scale = value);
    }

    public void setSceneOffsetY(float value) {
        ProjectModel.SceneDef scene = scene();
        if (scene == null || !Float.isFinite(value)) {
            return;
        }
        if (scene.offsetY != null && scene.offsetY == value) {
            return;
        }
        mutate("Set scene Y offset to " + value, () -> scene.offsetY = value);
    }

    public void setSceneRemoveShadow(boolean value) {
        ProjectModel.SceneDef scene = scene();
        if (scene == null || scene.removeShadow == value) {
            return;
        }
        mutate(value ? "Removed the scene shadow" : "Restored the scene shadow",
                () -> scene.removeShadow = value);
    }

    public void setSceneReplacesOriginal(boolean value) {
        ProjectModel.SceneDef scene = scene();
        if (scene == null || scene.replacesOriginal == value) {
            return;
        }
        mutate(value ? "This scene replaces its original" : "The original scene is shown again",
                () -> scene.replacesOriginal = value);
    }

    public void setBasePlate(int x, int z, int size) {        ProjectModel.SceneDef scene = scene();
        if (scene == null) {
            return;
        }
        int[] current = scene.basePlate != null && scene.basePlate.length == 3
                ? scene.basePlate : new int[]{0, 0, 5};
        int nx = Math.max(0, x);
        int nz = Math.max(0, z);
        int ns = Math.max(1, size);
        if (current[0] == nx && current[1] == nz && current[2] == ns) {
            return;
        }
        mutate("Set base plate to " + nx + "/" + nz + "/" + ns,
                () -> scene.basePlate = new int[]{nx, nz, ns});
    }

    public void setPlateSize(int size) {
        ProjectModel.SceneDef scene = scene();
        if (scene == null) {
            return;
        }
        int clamped = BasePlateSchematics.clampSize(size);
        int currentSize = scene.basePlate != null && scene.basePlate.length == 3
                ? scene.basePlate[2] : 5;
        if (currentSize == clamped) {
            return;
        }
        String name = BasePlateSchematics.nameFor(clamped);
        boolean relinked = !name.equals(scene.schematic);
        try {
            BasePlateSchematics.ensure(clamped);
        } catch (java.io.IOException e) {
            report(Severity.WARN, "Could not write the " + clamped + "×" + clamped
                    + " plate: " + e.getMessage());
            return;
        }
        mutate("Set base plate to " + clamped + "×" + clamped + (relinked ? " and linked " + name : ""),
                () -> BasePlateSchematics.applyPlate(scene, clamped));
    }

    private static String uniqueSceneId(ProjectModel project, String base) {
        String candidate = base;
        int counter = 2;
        while (sceneIdTaken(project, candidate, null)) {
            candidate = base + "_" + counter++;
        }
        return candidate;
    }

    public static String sanitizeId(String raw, String fallback, ProjectModel project, boolean unique) {
        return sanitizeId(raw, fallback, project, unique, null);
    }

    public static String sanitizeId(String raw, String fallback, ProjectModel project, boolean unique,
                                    ProjectModel.SceneDef self) {
        String clean = raw == null ? "" : raw.trim().toLowerCase(java.util.Locale.ROOT);
        clean = clean.replaceAll("[^a-z0-9_\\-]", "_").replaceAll("_+", "_");
        clean = clean.replaceAll("^_+|_+$", "");
        if (clean.isEmpty()) {
            clean = fallback == null || fallback.isBlank() ? "scene" : sanitizeId(fallback, "scene", project, false);
        }
        if (!unique || project == null) {
            return clean;
        }
        String candidate = clean;
        int counter = 2;
        while (sceneIdTaken(project, candidate, self)) {
            candidate = clean + "_" + counter++;
        }
        return candidate;
    }

    private static boolean sceneIdTaken(ProjectModel project, String candidate, ProjectModel.SceneDef self) {
        for (ProjectModel.SceneDef scene : project.scenes) {
            if (scene != null && scene != self && candidate.equals(scene.id)) {
                return true;
            }
        }
        return false;
    }

    public void addSelection() {
        ProjectModel.SceneDef scene = scene();
        if (scene == null) {
            return;
        }
        mutate("Added selection", () -> {
            String name = uniqueSelectionName(scene, "sel");
            scene.selections.add(SelectionDef.layersFrom(name, 1));
            selectionIndex = scene.selections.size() - 1;
        });
    }

    public void addRegionSelection(RegionBox region) {
        ProjectModel.SceneDef scene = scene();
        if (scene == null || region == null) {
            return;
        }
        mutate("Added region " + region.describe(), () -> {
            String name = uniqueSelectionName(scene, "Region");
            scene.selections.add(region.toSelection(name));
            selectionIndex = scene.selections.size() - 1;
        });
    }

    public boolean selectedStepTakesSelection() {
        Step step = step();
        if (step == null) {
            return false;
        }
        var type = InstructionRegistry.get(step.type);
        return type != null && type.params().stream().anyMatch(p -> p.kind().equals("selection"));
    }

    public boolean giveSelectionToSelectedStep(String name) {
        ProjectModel.SceneDef scene = scene();
        Step step = step();
        if (scene == null || step == null || name == null || name.isBlank()) {
            return false;
        }
        var type = InstructionRegistry.get(step.type);
        if (type == null) {
            return false;
        }
        boolean takesOne = type.params().stream().anyMatch(p -> p.kind().equals("selection"));
        if (!takesOne) {
            return false;
        }
        String param = type.params().stream()
                .filter(p -> p.kind().equals("selection"))
                .findFirst().orElseThrow().name();
        mutate("Set " + param + " = " + name, () -> step.params.addProperty(param, name));
        return true;
    }

    public void deleteSelection() {
        ProjectModel.SceneDef scene = scene();
        SelectionDef current = selection();
        if (scene == null || current == null) {
            return;
        }
        String name = current.name;
        mutate("Deleted selection " + name, () -> {
            scene.selections.remove(current);
            selectionIndex = Math.min(selectionIndex, scene.selections.size() - 1);
            for (Step step : scene.steps) {
                if (name.equals(step.stringParam("selection", ""))) {
                    step.params.remove("selection");
                }
            }
        });
    }

    public void renameSelection(String name) {
        ProjectModel.SceneDef scene = scene();
        SelectionDef current = selection();
        if (scene == null || current == null) {
            return;
        }
        String clean = name == null ? "" : name.trim().replaceAll("[^A-Za-z0-9_]", "_");
        if (clean.isEmpty()) {
            return;
        }
        String renamed = uniqueSelectionName(scene, clean, current);
        if (renamed.equals(current.name)) {
            return;
        }
        String previous = current.name;
        mutateCoalescing("selection-name@" + System.identityHashCode(current), "Renamed selection", () -> {
            current.name = renamed;
            for (Step step : scene.steps) {
                if (previous.equals(step.stringParam("selection", ""))) {
                    step.params.addProperty("selection", renamed);
                }
            }
        });
    }

    private static String uniqueSelectionName(ProjectModel.SceneDef scene, String base) {
        return uniqueSelectionName(scene, base, null);
    }

    private static String uniqueSelectionName(ProjectModel.SceneDef scene, String base, SelectionDef self) {
        String candidate = base;
        int counter = 2;
        while (true) {
            SelectionDef existing = scene.selectionByName(candidate);
            if (existing == null || existing == self) {
                return candidate;
            }
            candidate = base + "_" + counter++;
        }
    }

    void removeProject(int index) {
        if (index < 0 || index >= projects.size()) {
            return;
        }
        ProjectModel project = projects.get(index).project();
        projects.remove(index);
        projectIndex = Math.min(projectIndex, projects.size() - 1);
        sceneIndex = 0;
        stepIndex = -1;
        selectionIndex = -1;
        dirty = true;
        undoStack.clear();
        redoStack.clear();
        say(Severity.SUCCESS, "Removed project for " + project.anchorItem + " (unsaved)");
    }

    public boolean deleteProjectFile(ProjectModel project) {
        try {
            java.nio.file.Path file = ProjectStore.projectsDir()
                    .resolve(ProjectStore.fileNameForAnchor(project.anchorItem));
            if (java.nio.file.Files.isRegularFile(file)) {
                java.nio.file.Files.delete(file);
            }
            removeProject(indexOf(project));
            return true;
        } catch (IOException e) {
            say(Severity.ERROR, "Delete failed: " + e.getMessage());
            return false;
        }
    }

    public int saveAll() {
        if (projects.isEmpty()) {
            dirty = false;
            touchedSinceSave = false;
            say(Severity.WARN, "Nothing to save.");
            return 0;
        }
        int saved = 0;
        int failed = 0;
        List<String> failures = new ArrayList<>();
        for (ProjectStore.LoadedProject loaded : projects) {
            try {
                ProjectStore.save(loaded.project().anchorItem, loaded.project());
                saved++;
            } catch (IOException | RuntimeException e) {
                failed++;
                failures.add(loaded.project().anchorItem + " (" + e.getMessage() + ")");
            }
        }
        if (failed > 0) {
            dirty = true;
        } else {
            dirty = false;
            touchedSinceSave = false;
            savedAt = System.currentTimeMillis();
            undoStack.clear();
            redoStack.clear();
            lastCoalesceKey = null;
        }
        if (failed > 0) {
            say(Severity.ERROR, "Saved " + saved + " project(s), " + failed + " failed: "
                    + String.join(", ", failures));
        } else {
            say(Severity.SUCCESS, "Saved " + saved + " project(s).");
        }
        return saved;
    }

    private void clampSelection() {
        if (projects.isEmpty()) {
            projectIndex = 0;
            sceneIndex = 0;
            stepIndex = -1;
            selectionIndex = -1;
            return;
        }
        projectIndex = Math.max(0, Math.min(projectIndex, projects.size() - 1));
        ProjectModel project = project();
        if (project.scenes.isEmpty()) {
            sceneIndex = 0;
            stepIndex = -1;
            selectionIndex = -1;
            return;
        }
        sceneIndex = Math.max(0, Math.min(sceneIndex, project.scenes.size() - 1));
        ProjectModel.SceneDef scene = scene();
        stepIndex = scene.steps.isEmpty() ? -1
                : Math.max(0, Math.min(stepIndex, scene.steps.size() - 1));
        selectionIndex = scene.selections.isEmpty() ? -1
                : Math.max(-1, Math.min(selectionIndex, scene.selections.size() - 1));
    }
}
