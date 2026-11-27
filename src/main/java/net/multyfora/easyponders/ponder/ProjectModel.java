package net.multyfora.easyponders.ponder;

import java.util.ArrayList;
import java.util.List;

public class ProjectModel {
    public static final int VERSION = 3;

    public int version = VERSION;
    public String anchorItem = "";
    public List<String> anchors = new ArrayList<>();
    public List<SharedText> sharedTexts = new ArrayList<>();
    public List<String> indexExclusions = new ArrayList<>();
    public List<ProjectTag> tags = new ArrayList<>();
    public List<MacroDef> macros = new ArrayList<>();
    public List<SceneDef> scenes = new ArrayList<>();

    public ProjectModel() {
    }

    public MacroDef macroByName(String name) {
        if (name == null || macros == null) {
            return null;
        }
        for (MacroDef macro : macros) {
            if (macro != null && name.equals(macro.name)) {
                return macro;
            }
        }
        return null;
    }

    public static class MacroDef {
        public String name = "";
        public List<Step> steps = new ArrayList<>();

        public MacroDef() {
        }

        public MacroDef(String name) {
            this.name = name;
        }
    }

    public static class ProjectTag {
        public String id = "";
        public String title = "";
        public String description = "";
        public String icon = "";
        public boolean idAsIcon = false;
        public String iconItem = "";
        public boolean addToIndex = true;
        public List<String> members = new ArrayList<>();

        public ProjectTag() {
        }
    }

    public List<String> resolvedAnchors() {
        if (anchors != null && !anchors.isEmpty()) {
            return anchors;
        }
        if (anchorItem == null || anchorItem.isBlank()) {
            return List.of();
        }
        return List.of(anchorItem);
    }

    public static class SharedText {
        public String key = "";
        public String en = "";

        public SharedText() {
        }

        public SharedText(String key, String en) {
            this.key = key;
            this.en = en;
        }
    }

    public static ProjectModel createDefault(String anchorItem) throws java.io.IOException {
        return createDefault(anchorItem, net.multyfora.easyponders.Config.basePlateSize());
    }

    public static ProjectModel createDefault(String anchorItem, int plateSize) throws java.io.IOException {
        int plate = BasePlateSchematics.clampSize(plateSize);
        String schematic = BasePlateSchematics.nameFor(plate);
        BasePlateSchematics.ensure(plate);

        ProjectModel project = new ProjectModel();
        project.anchorItem = anchorItem;
        project.anchors.add(anchorItem);

        SceneDef scene = new SceneDef();
        scene.id = "intro";
        scene.titleFallback = "Intro";
        scene.titleId = "intro";
        scene.schematic = schematic;
        scene.basePlate = new int[]{0, 0, plate};
        scene.selections.add(SelectionDef.layersFrom("base", 1));

        scene.steps.add(new Step(InstructionRegistry.SCENE_SHOW_BASE_PLATE));
        scene.steps.add(Step.idle(20));

        Step text = new Step(InstructionRegistry.OVERLAY_TEXT);
        text.ticks = 80;
        text.keyframe = true;
        text.params.addProperty("text", "Edit me in the EasyPonders editor");
        var pos = new com.google.gson.JsonArray();
        pos.add(plate / 2.0 + 0.5);
        pos.add(1.5);
        pos.add(plate / 2.0 + 0.5);
        text.params.add("pos", pos);
        text.params.addProperty("color", "FAST");
        text.params.addProperty("placeNearTarget", true);
        scene.steps.add(text);
        scene.steps.add(Step.idle(20));

        project.scenes.add(scene);
        return project;
    }

    public SceneDef newScene(String id, String title) {
        SceneDef scene = new SceneDef();
        scene.id = id == null || id.isBlank() ? "scene" : id;
        scene.titleId = scene.id;
        scene.titleFallback = title == null || title.isBlank() ? scene.id : title;
        scene.schematic = "";
        scene.basePlate = new int[]{0, 0, net.multyfora.easyponders.Config.basePlateSize()};
        scene.selections.add(SelectionDef.layersFrom("base", 1));
        scene.steps.add(new Step(InstructionRegistry.SCENE_SHOW_BASE_PLATE));
        return scene;
    }

    public static class SceneDef {
        public static final String BASE = "base";

        public String id = "";
        public String titleId = "";
        public String titleFallback = "";
        public String schematic = "";
        public int[] basePlate = new int[]{0, 0, 5};
        public Float scale;
        public Float offsetY;
        public boolean removeShadow = false;
        public boolean autoFinish = true;
        public String importedFrom;
        public boolean replacesOriginal = false;
        public List<String> tags = new ArrayList<>();
        public boolean highlightAllTags = false;
        public List<OrderEntry> order = new ArrayList<>();
        public List<NamedPoint> points = new ArrayList<>();
        public List<SelectionDef> selections = new ArrayList<>();
        public List<Step> steps = new ArrayList<>();

        public SceneDef() {
        }

        public NamedPoint pointByName(String name) {
            if (name == null || points == null) {
                return null;
            }
            for (NamedPoint point : points) {
                if (point != null && name.equals(point.name)) {
                    return point;
                }
            }
            return null;
        }

        public static class NamedPoint {
            public String name = "";
            public String mode = "CENTER";
            public int[] pos = new int[]{0, 1, 0};
            public String face = "UP";
            public float margin = 0f;

            public NamedPoint() {
            }

            public NamedPoint(String name, String mode, int[] pos) {
                this.name = name;
                this.mode = mode;
                this.pos = pos;
            }
        }

        public static class OrderEntry {
            public String type = "BEFORE";
            public String namespace = "create";
            public String sceneId = "";

            public OrderEntry() {
            }

            public OrderEntry(String type, String namespace, String sceneId) {
                this.type = type;
                this.namespace = namespace;
                this.sceneId = sceneId;
            }
        }

        public float scale() {
            return scale == null ? 1f : scale;
        }

        public float offsetY() {
            return offsetY == null ? 0f : offsetY;
        }

        public SelectionDef selectionByName(String name) {
            if (name == null) {
                return null;
            }
            for (SelectionDef def : selections) {
                if (def.name.equals(name)) {
                    return def;
                }
            }
            return null;
        }

        public SelectionDef resolvedSelection(String name) {
            SelectionDef named = selectionByName(name);
            if (named != null) {
                return named;
            }
            SelectionDef base = selectionByName(BASE);
            if (base != null) {
                return base;
            }
            return selections == null || selections.isEmpty() ? null : selections.get(0);
        }

        public String resolvedSelectionName(String name) {
            SelectionDef def = resolvedSelection(name);
            return def == null ? "" : def.name;
        }
    }
}
