package net.multyfora.easyponders.ui;

import com.lowdragmc.lowdraglib2.gui.texture.Icons;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;
import dev.vfyjxf.taffy.style.AlignItems;
import dev.vfyjxf.taffy.style.FlexDirection;
import net.multyfora.easyponders.Config;
import net.multyfora.easyponders.EasyPonders;
import net.multyfora.easyponders.ponder.BasePlateSchematics;
import net.multyfora.easyponders.ponder.SchematicStore;
import net.multyfora.easyponders.ponder.TemplatePonders;
import net.multyfora.easyponders.ponder.importer.PonderSources;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class NewProjectSetupScreen {
    private static final float CARD_WIDTH = 420f;

    private NewProjectSetupScreen() {
    }

    public static ModularUI create(ProjectSetup setup) {
        return ModularUI.of(UI.of(layout(setup)));
    }

    private static UIElement layout(ProjectSetup setup) {
        UIElement card = Theme.column(Theme.GAP_MD);
        card.layout(l -> {
            l.width(CARD_WIDTH);
            l.flexShrink(0);
            l.paddingAll(Theme.GAP_LG);
            l.gapAll(Theme.GAP_MD);
        });
        card.setOverflowVisible(false);
        Theme.withPanel(card, Theme.PANEL_BG);

        card.addChild(header(setup));
        if (!setup.error().isEmpty()) {
            card.addChild(Theme.note(setup.error(), Theme.WARN));
        }

        UIElement existing = existingSection(setup);
        if (existing != null) {
            card.addChild(section("Existing Ponder", existing));
        }

        UIElement templates = templateSection(setup);
        if (templates != null) {
            card.addChild(section("Start from", templates));
        }

        Runnable[] refreshSummary = {() -> {
        }};
        card.addChild(section("Base plate", plateSection(setup, refreshSummary)));
        card.addChild(section("Scene", sceneSection(setup)));
        card.addChild(section("Structure", structureSection(setup, refreshSummary)));
        card.addChild(actions(setup));

        UIElement centre = new UIElement();
        centre.layout(l -> {
            l.flexDirection(FlexDirection.COLUMN);
            l.alignItems(AlignItems.CENTER);
            l.justifyContent(org.appliedenergistics.yoga.YogaJustify.CENTER);
            l.widthPercent(100);
            l.heightPercent(100);
            l.paddingAll(Theme.GAP_LG);
        });
        centre.setOverflowVisible(false);
        Theme.withPanel(centre, Theme.BACKDROP);
        centre.addChild(card);
        return centre;
    }

    private static UIElement header(ProjectSetup setup) {
        UIElement iconBox = ItemIcon.of(EditorShell.itemFor(setup.anchorItem()), 32f);
        iconBox.layout(l -> l.flexShrink(0f));

        UIElement text = Theme.column(Theme.GAP_XS);
        text.layout(l -> l.flexShrink(1f).minWidth(0f));
        text.addChild(Theme.text("New ponder", Theme.TEXT_PRIMARY, 10f));
        text.addChild(Theme.text(setup.anchorItem(), Theme.TEXT_MUTED, 0f));

        return Theme.row(Theme.GAP_MD, AlignItems.CENTER, iconBox, text);
    }

    private static UIElement section(String title, UIElement content) {
        UIElement box = Theme.column(Theme.GAP_SM);
        box.setOverflowVisible(false);
        box.addChild(Theme.sectionTitle(title));
        box.addChild(content);
        return box;
    }

    private static UIElement existingSection(ProjectSetup setup) {
        if (!setup.isNewProject()) {
            return null;
        }
        int scenes;
        try {
            scenes = PonderSources.forComponent(setup.anchorItem()).size();
        } catch (RuntimeException e) {
            return null;
        }
        if (scenes == 0) {
            return null;
        }
        UIElement rows = Theme.column(Theme.GAP_SM);
        rows.setOverflowVisible(false);
        rows.addChild(Theme.note("This item already has " + Theme.plural(scenes, "Ponder scene")
                + ". Import copies them - schematic, steps, text and timings - into this project, "
                + "and the copies replace the originals in the Ponder screen.", Theme.TEXT_MUTED));
        var button = Theme.button("Import " + Theme.plural(scenes, "scene"), Icons.IMPORT,
                e -> EditorOpener.importPonder(setup.anchorItem()), Theme.Kind.PRIMARY);
        button.layout(l -> l.alignSelf(AlignItems.FLEX_START));
        rows.addChild(button);
        return rows;
    }

    private static UIElement templateSection(ProjectSetup setup) {
        if (!setup.isNewProject()) {
            return null;
        }
        List<TemplatePonders.Template> templates = TemplatePonders.all();
        if (templates.isEmpty()) {
            return null;
        }
        Map<String, String> names = new LinkedHashMap<>();
        List<String> ids = new ArrayList<>();
        ids.add("");
        names.put("", "Blank (base plate only)");
        for (TemplatePonders.Template template : templates) {
            ids.add(template.id);
            names.put(template.id, template.name);
        }

        UIElement rows = Theme.column(Theme.GAP_SM);
        rows.setOverflowVisible(false);
        var picker = Theme.dropdown(ids, setup.templateId(),
                id -> names.getOrDefault(id, id),
                id -> {
                    if (id == null || id.isEmpty()) {
                        EditorOpener.show(NewProjectSetupScreen.create(
                                ProjectSetup.forNewProject(setup.anchorItem(), Config.basePlateSize())));
                        return;
                    }
                    TemplatePonders.byId(id).ifPresent(template ->
                            EditorOpener.show(NewProjectSetupScreen.create(
                                    ProjectSetup.forTemplate(template, setup.anchorItem()))));
                });
        picker.layout(l -> l.flexShrink(1f).minWidth(0f));
        rows.addChild(Theme.formRow("Template", picker));

        TemplatePonders.Template template = setup.template();
        if (template == null) {
            rows.addChild(Theme.note("A generated base plate and an intro text, ready to edit.",
                    Theme.TEXT_MUTED));
        } else if (setup.pendingTemplate() != null) {
            rows.addChild(Theme.note(template.description + " " + template.stepCount()
                    + " steps, copied with its schematic and timings.", Theme.TEXT_MUTED));
        } else {
            rows.addChild(Theme.note(template.description
                    + " The schematic was replaced, so its blocks no longer match the template.",
                    Theme.TEXT_MUTED));
            var restore = Theme.button("Restore template", e -> EditorOpener.show(
                    NewProjectSetupScreen.create(ProjectSetup.forTemplate(template, setup.anchorItem()))),
                    Theme.Kind.NEUTRAL);
            Theme.setTooltip(restore, "Reloads Create's scene, schematic and timings; your edits are replaced");
            restore.layout(l -> l.alignSelf(AlignItems.FLEX_START));
            rows.addChild(restore);
        }
        return rows;
    }

    private static UIElement plateSection(ProjectSetup setup, Runnable[] refreshSummary) {
        UIElement rows = Theme.column(Theme.GAP_SM);
        rows.setOverflowVisible(false);

        UIElement summary = Theme.column(Theme.GAP_XS);
        summary.layout(l -> l.widthPercent(100));
        Runnable update = () -> {
            for (UIElement child : new java.util.ArrayList<>(summary.getChildren())) {
                summary.removeChild(child);
            }
            summary.addChild(Theme.note(plateSummaryText(setup), Theme.TEXT_MUTED));
        };
        refreshSummary[0] = update;

        TextField size = Theme.field(String.valueOf(setup.plateSize()));
        size.layout(l -> l.width(72f).flexGrow(0f).flexShrink(0f));
        size.setNumbersOnlyInt(1, BasePlateSchematics.MAX_SIZE);
        size.setTextResponder(text -> {
            if (text.isBlank()) {
                return;
            }
            try {
                setup.setPlateSize(Integer.parseInt(text.trim()));
                update.run();
            } catch (NumberFormatException ignored) {
            }
        });
        rows.addChild(Theme.formRow("Size", size, Theme.muted("blocks per side")));

        TextField offsetX = offsetField(setup.plateX());
        offsetX.setTextResponder(text -> applyOffset(setup, text, 0));
        TextField offsetZ = offsetField(setup.plateZ());
        offsetZ.setTextResponder(text -> applyOffset(setup, text, 1));
        rows.addChild(Theme.formRow("Offset x / z", offsetX, offsetZ,
                Theme.muted("leave at 0 unless off-centre")));
        rows.addChild(summary);
        update.run();

        return rows;
    }

    private static TextField offsetField(int value) {
        TextField field = Theme.field(String.valueOf(value));
        field.layout(l -> l.width(56f).flexGrow(0f).flexShrink(0f));
        field.setNumbersOnlyInt(0, 1000);
        return field;
    }

    private static void applyOffset(ProjectSetup setup, String text, int index) {
        if (text == null || text.isBlank()) {
            return;
        }
        try {
            int value = Math.max(0, Integer.parseInt(text.trim()));
            setup.setPlateOffset(index == 0 ? value : setup.plateX(),
                    index == 1 ? value : setup.plateZ());
        } catch (NumberFormatException ignored) {
        }
    }

    private static String plateSummaryText(ProjectSetup setup) {
        int size = setup.plateSize();
        if (setup.usesTemplateSchematic()) {
            return "Create template plate, " + size + "×" + size
                    + ". Its blocks are part of the template's schematic.";
        }
        if (!setup.usesGeneratedPlate()) {
            return "The scene uses '" + setup.schematic()
                    + "'. Changing the size links a generated plate instead.";
        }
        return "Generated plate, " + size + "×" + size + ".";
    }

    private static UIElement sceneSection(ProjectSetup setup) {
        UIElement rows = Theme.column(Theme.GAP_SM);
        rows.setOverflowVisible(false);

        TextField id = Theme.field(setup.sceneId());
        id.layout(l -> l.flexShrink(1f).minWidth(0f));
        id.setTextResponder(text -> setup.setSceneId(text));
        rows.addChild(Theme.formRow("Id", id));

        TextField title = Theme.field(setup.title());
        title.layout(l -> l.flexShrink(1f).minWidth(0f));
        title.setTextResponder(text -> setup.setTitle(text));
        rows.addChild(Theme.formRow("Title", title));

        return rows;
    }

    private static UIElement structureSection(ProjectSetup setup, Runnable[] refreshSummary) {
        List<String> options = InspectorView.schematicOptions(setup.schematic());
        UIElement rows = Theme.column(Theme.GAP_SM);
        rows.setOverflowVisible(false);
        UIElement notes = Theme.column(Theme.GAP_SM);
        notes.setOverflowVisible(false);
        Runnable refreshNotes = () -> {
            for (UIElement child : new java.util.ArrayList<>(notes.getChildren())) {
                notes.removeChild(child);
            }
            String linked = setup.schematic();
            if (setup.usesTemplateSchematic()) {
                notes.addChild(Theme.note("Create's original schematic is copied into the structures "
                        + "folder when the project is created.", Theme.TEXT_MUTED));
            } else if (!linked.isEmpty() && !Files.isRegularFile(SchematicStore.resolve(linked))) {
                notes.addChild(Theme.note("'" + linked + "' is not in the structures folder, so "
                        + "preview falls back to the baseplate.", Theme.WARN));
            } else if (linked.isEmpty()) {
                notes.addChild(Theme.note("No schematic: the scene plays against its base plate only.",
                        Theme.TEXT_MUTED));
            }
        };
        UIElement dropdown = Theme.dropdown(options, setup.schematic(),
                value -> value.isEmpty() ? "(none, base plate only)" : value,
                value -> {
                    setup.setSchematic(value);
                    refreshNotes.run();
                    refreshSummary[0].run();
                });
        dropdown.layout(l -> l.flexShrink(1f).minWidth(0f));

        rows.addChild(Theme.formRow("Schematic", dropdown));
        rows.addChild(notes);
        refreshNotes.run();
        return rows;
    }

    private static UIElement actions(ProjectSetup setup) {
        return Theme.row(Theme.GAP_SM, AlignItems.CENTER,
                Theme.button("Back", Icons.LEFT_ARROW_NO_BAR, e -> EditorOpener.openCreator(), Theme.Kind.NEUTRAL),
                Theme.spacer(),
                Theme.button("Open studio", Icons.PLAY, e -> openStudio(setup), Theme.Kind.PRIMARY));
    }

    private static void openStudio(ProjectSetup setup) {
        try {
            setup.save();
        } catch (IOException e) {
            EasyPonders.LOGGER.error("EasyPonders: failed to save the new project", e);
            return;
        }
        EditorOpener.openProject(setup.anchorItem());
    }
}
