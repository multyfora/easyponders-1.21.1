package net.multyfora.easyponders.ui;

import net.multyfora.easyponders.ponder.BasePlateSchematics;
import net.multyfora.easyponders.ponder.LangInjector;
import net.multyfora.easyponders.ponder.PonderBridge;
import net.multyfora.easyponders.ponder.ProjectModel;
import net.multyfora.easyponders.ponder.ProjectStore;
import net.multyfora.easyponders.ponder.SchematicStore;
import net.multyfora.easyponders.ponder.TemplatePonders;

import java.io.IOException;

public final class ProjectSetup {
    private final ProjectModel project;
    private final ProjectModel.SceneDef scene;
    private final boolean newProject;
    private String templateId = "";
    private String templateSchematicId = "";
    private String error = "";

    private ProjectSetup(ProjectModel project, boolean newProject) {
        this.project = project;
        this.scene = project.scenes.get(0);
        this.newProject = newProject;
    }

    public static ProjectSetup forNewProject(String anchorItem, int plateSize) {
        try {
            return new ProjectSetup(ProjectModel.createDefault(anchorItem, plateSize), true);
        } catch (IOException e) {
            ProjectModel fallback = new ProjectModel();
            fallback.anchorItem = anchorItem;
            fallback.scenes.add(fallback.newScene("intro", "Intro"));
            ProjectSetup setup = new ProjectSetup(fallback, true);
            setup.error = "Could not write the base plate: " + e.getMessage();
            return setup;
        }
    }

    public static ProjectSetup forTemplate(TemplatePonders.Template template, String anchorItem) {
        ProjectSetup setup;
        try {
            setup = new ProjectSetup(TemplatePonders.instantiate(template, anchorItem), true);
        } catch (RuntimeException e) {
            setup = forNewProject(anchorItem, 5);
            setup.error = "Could not load the '" + template.name + "' template: " + e.getMessage();
            return setup;
        }
        setup.templateId = template.id;
        setup.templateSchematicId = template.id;
        return setup;
    }

    public static ProjectSetup forExisting(ProjectModel project) {
        if (project.scenes == null || project.scenes.isEmpty()) {
            project.scenes = new java.util.ArrayList<>();
            project.scenes.add(project.newScene("intro", "Intro"));
        }
        return new ProjectSetup(project, false);
    }

    public boolean isNewProject() {
        return newProject;
    }

    public String anchorItem() {
        return project.anchorItem;
    }

    public ProjectModel project() {
        return project;
    }

    public String error() {
        return error;
    }

    public String templateId() {
        return templateId;
    }

    public TemplatePonders.Template template() {
        return TemplatePonders.byId(templateId).orElse(null);
    }

    public TemplatePonders.Template pendingTemplate() {
        return TemplatePonders.byId(templateSchematicId).orElse(null);
    }

    public int plateSize() {
        return scene.basePlate != null && scene.basePlate.length == 3 ? scene.basePlate[2] : 5;
    }

    public int plateX() {
        return scene.basePlate != null && scene.basePlate.length == 3 ? scene.basePlate[0] : 0;
    }

    public int plateZ() {
        return scene.basePlate != null && scene.basePlate.length == 3 ? scene.basePlate[1] : 0;
    }

    public String sceneId() {
        return scene.id;
    }

    public String title() {
        return scene.titleFallback;
    }

    public String schematic() {
        return scene.schematic == null ? "" : scene.schematic;
    }

    public boolean usesGeneratedPlate() {
        return schematic().startsWith("baseplate_");
    }

    public boolean usesTemplateSchematic() {
        return pendingTemplate() != null;
    }

    public void setPlateSize(int size) {
        int clamped = BasePlateSchematics.clampSize(size);
        if (clamped == plateSize()) {
            error = "";
            return;
        }
        templateSchematicId = "";
        try {
            BasePlateSchematics.resizePlate(scene, clamped);
            error = "";
        } catch (IOException e) {
            error = "Could not write the " + clamped + "×" + clamped
                    + " plate: " + e.getMessage();
        }
    }

    public void setPlateOffset(int x, int z) {
        scene.basePlate = new int[]{Math.max(0, x), Math.max(0, z), plateSize()};
    }

    public void setSceneId(String id) {
        String clean = EditorSession.sanitizeId(id, scene.id, project, true, scene);
        scene.id = clean;
        TemplatePonders.Template template = template();
        scene.titleId = template == null
                ? clean : TemplatePonders.titleId(template, project.anchorItem, clean);
    }

    public void setTitle(String title) {
        String clean = title == null ? "" : title.trim();
        scene.titleFallback = clean.isEmpty() ? scene.id : clean;
    }

    public void setSchematic(String reference) {
        String clean = reference == null ? "" : reference.trim();
        if (!clean.equals(schematic())) {
            templateSchematicId = "";
        }
        scene.schematic = clean;
    }

    public void writeToDisk() throws IOException {
        TemplatePonders.Template template = pendingTemplate();
        if (template != null) {
            TemplatePonders.ensureSchematic(template, SchematicStore.safePath(schematic()));
        }
        ProjectStore.save(project.anchorItem, project);
    }

    public void save() throws IOException {
        writeToDisk();
        PonderBridge.reloadScenes();
        LangInjector.injectProjects(ProjectStore.loadAll());
    }
}
