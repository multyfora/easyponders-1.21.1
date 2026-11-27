package net.multyfora.easyponders.ponder;

public final class SceneNormalizer {
    private SceneNormalizer() {
    }

    public static ProjectModel.SceneDef normalize(ProjectModel.SceneDef scene) {
        return normalize(scene, java.util.List.of());
    }

    public static ProjectModel.SceneDef normalize(ProjectModel.SceneDef scene,
            java.util.List<ProjectModel.MacroDef> macros) {
        return PointRefs.resolved(TrackFlattener.flatten(FlowExpander.expand(scene, macros)));
    }
}
