package net.multyfora.easyponders.ui;

import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.texture.Icons;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.style.PropertyRegistry;
import com.lowdragmc.lowdraglib2.math.interpolate.Eases;
import dev.vfyjxf.taffy.style.AlignItems;
import dev.vfyjxf.taffy.style.FlexDirection;
import dev.vfyjxf.taffy.style.FlexWrap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.multyfora.easyponders.Config;
import net.multyfora.easyponders.ponder.AnchorIds;
import net.multyfora.easyponders.ponder.Diagnostics;
import net.multyfora.easyponders.ponder.LangInjector;
import net.multyfora.easyponders.ponder.ProjectModel;
import net.multyfora.easyponders.ponder.ProjectStore;
import net.multyfora.easyponders.ponder.Step;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class ProjectPicker {
    private ProjectPicker() {
    }

    public static ModularUI create() {
        List<ProjectStore.LoadedProject> projects = ProjectStore.loadAll();
        LangInjector.injectProjects(projects);

        ScrollerView grid = Theme.styleScroller(new ScrollerView(), Theme.PANEL_BG);
        grid.layout(l -> {
            l.flexGrow(1);
            l.flexShrink(1);
            l.minHeight(0);
        });
        grid.viewContainer.layout(l -> {
            l.flexDirection(FlexDirection.ROW);
            l.flexWrap(FlexWrap.WRAP);
            l.alignItems(AlignItems.CENTER);
            l.gapAll(Theme.GAP_MD);
            l.paddingAll(Theme.GAP_MD);
        });
        fillGrid(grid, projects, "");
        grid.setId("tutorial/projects");

        UIElement root = new UIElement();
        root.layout(l -> {
            l.flexDirection(FlexDirection.COLUMN);
            l.widthPercent(100);
            l.heightPercent(100);
            l.paddingAll(Theme.GAP_MD);
            l.gapAll(Theme.GAP_MD);
        });
        root.setOverflowVisible(false);
        Theme.withPanel(root, Theme.BACKDROP);
        root.setId("tutorial/home");
        root.addChildren(header(projects, grid), grid, footer());
        ConfirmPopup confirmPopup = new ConfirmPopup();
        root.addChild(confirmPopup.backdrop());
        root.addChild(confirmPopup.card());
        root.addChild(confirmPopup.noticeLayer());
        Dialogs.attach(confirmPopup);
        FirstUse.showEarlyNotice();

        return ModularUI.of(UI.of(root));
    }

    private static UIElement header(List<ProjectStore.LoadedProject> projects, ScrollerView grid) {
        TextField search = Theme.search("Search by item id…", text ->
                fillGrid(grid, projects, text == null ? "" : text.trim().toLowerCase(Locale.ROOT)));
        search.layout(l -> {
            l.width(220);
            l.flexShrink(0);
        });
        search.setId("tutorial/search");

        return Theme.bar(
                Theme.wordmark(10f),
                Theme.muted(tally(projects)),
                Theme.spacer(),
                search,
                Theme.tooltip(Theme.button("Import ponder", Icons.IMPORT,
                        e -> EditorOpener.openImport(), Theme.Kind.NEUTRAL).setId("tutorial/import"),
                        "Import a Ponder", "Copy an item's existing Ponder scenes (from Create or any other mod) "
                                + "into a project you can edit"),
                Theme.button("New project", Icons.EDIT_ON,
                        e -> EditorOpener.openCreator(), Theme.Kind.PRIMARY).setId("tutorial/new_project"));
    }

    private static String tally(List<ProjectStore.LoadedProject> projects) {
        if (projects.isEmpty()) {
            return "No projects yet";
        }
        int broken = 0;
        for (ProjectStore.LoadedProject loaded : projects) {
            if (severity(loaded) == 0) {
                broken++;
            }
        }
        String text = Theme.plural(projects.size(), "project");
        if (broken > 0) {
            text += " · " + Theme.plural(broken, "needs") + " attention";
        }
        return text;
    }

    private static UIElement footer() {
        return Theme.bar(
                Theme.muted("Saved as JSON in config/easyponders/projects/. Projects with errors are listed first."),
                Theme.spacer(),
                Theme.button("Close", Icons.WINDOW_CLOSE,
                        e -> net.minecraft.client.Minecraft.getInstance().setScreen(null), Theme.Kind.NEUTRAL));
    }

    private static final int CARD_WIDTH = 148;
    private static final int CARD_HEIGHT = 176;
    private static final float ICON_SIZE = 96f;
    private static final float DELETE_SIZE = 20f;

    private static List<ProjectStore.LoadedProject> ordered(List<ProjectStore.LoadedProject> projects) {
        List<ProjectStore.LoadedProject> sorted = new ArrayList<>(projects);
        sorted.sort(Comparator.comparingInt(ProjectPicker::severity)
                .thenComparing(p -> Theme.shortId(p.project().anchorItem)));
        return sorted;
    }

    private static int severity(ProjectStore.LoadedProject loaded) {
        int rank = 2;
        for (Diagnostics.Issue issue : Diagnostics.validate(loaded.project())) {
            if (issue.level() == Diagnostics.Level.ERROR) {
                return 0;
            }
            if (issue.level() == Diagnostics.Level.WARN) {
                rank = 1;
            }
        }
        return rank;
    }

    private static void fillGrid(ScrollerView grid, List<ProjectStore.LoadedProject> projects, String filter) {
        List<UIElement> copy = new ArrayList<>(grid.viewContainer.getChildren());
        for (UIElement child : copy) {
            grid.viewContainer.removeChild(child);
        }
        int shown = 0;
        for (ProjectStore.LoadedProject loaded : ordered(projects)) {
            ProjectModel project = loaded.project();
            String full = project.anchorItem.toLowerCase(Locale.ROOT);
            String shortName = Theme.shortId(project.anchorItem).toLowerCase(Locale.ROOT);
            if (!filter.isEmpty() && !full.contains(filter) && !shortName.contains(filter)) {
                continue;
            }
            shown++;
            grid.viewContainer.addChild(card(project));
        }
        if (shown == 0) {
            grid.viewContainer.addChild(Theme.emptyState(
                    projects.isEmpty() ? "No projects yet" : "Nothing matches '" + filter + "'",
                    projects.isEmpty()
                            ? "Create one with New project, or run /easyponders new <item-id>."
                            : "Try a different search."));
        }
    }

    private static UIElement card(ProjectModel project) {
        int errors = 0;
        int warnings = 0;
        for (Diagnostics.Issue issue : Diagnostics.validate(project)) {
            if (issue.level() == Diagnostics.Level.ERROR) {
                errors++;
            } else if (issue.level() == Diagnostics.Level.WARN) {
                warnings++;
            }
        }
        Button card = new Button();
        card.noText();
        card.layout(l -> {
            l.flexDirection(FlexDirection.COLUMN);
            l.alignItems(AlignItems.CENTER);
            l.paddingAll(0f);
            l.width(CARD_WIDTH);
            l.height(CARD_HEIGHT);
            l.flexShrink(0);
        });
        card.buttonStyle(bs -> bs
                .baseTexture(IGuiTexture.EMPTY)
                .hoverTexture(IGuiTexture.EMPTY)
                .pressedTexture(IGuiTexture.EMPTY));
        Theme.fadeTexture(card,
                Theme.face(Theme.PANEL_BG_ALT, Theme.BORDER, Theme.RADIUS_CARD),
                Theme.face(Theme.mix(Theme.PANEL_BG_ALT, Theme.GLOW_NEUTRAL, 0.1f), Theme.mix(Theme.BORDER, Theme.ACCENT, 0.45f), Theme.RADIUS_CARD));
        card.setOnClick(e -> EditorOpener.openProject(project.anchorItem));
        Theme.tooltip(card, project.anchorItem, summary(project));

        UIElement body = new UIElement();
        body.layout(l -> {
            l.flexDirection(FlexDirection.COLUMN);
            l.alignItems(AlignItems.CENTER);
            l.gapAll(Theme.GAP_SM);
            l.paddingAll(Theme.GAP_MD);
            l.justifyContent(org.appliedenergistics.yoga.YogaJustify.CENTER);
            l.widthPercent(100);
            l.flexGrow(1);
            l.flexShrink(1);
            l.minHeight(0);
        });

        ItemIcon image = ItemIcon.of(EditorShell.itemFor(project.anchorItem), ICON_SIZE);
        body.addChild(image);
        float textWidth = CARD_WIDTH - Theme.GAP_MD * 2;
        body.addChild(Theme.caption(Theme.fitToWidth(Theme.shortId(project.anchorItem), textWidth, Theme.FONT_UI, 10f),
                Theme.TEXT_PRIMARY, textWidth, Horizontal.CENTER, Theme.FONT_UI, 10f));
        body.addChild(Theme.muted(counts(project)));
        body.addChild(Theme.spacer());
        UIElement footer = Theme.row(Theme.GAP_XS, AlignItems.CENTER,
                badge(errors, warnings), Theme.spacer(), deleteChip(project));
        footer.layout(l -> {
            l.widthPercent(100);
            l.flexShrink(0);
        });
        body.addChild(footer);
        card.addChild(body);

        return card;
    }

    private static String counts(ProjectModel project) {
        int steps = 0;
        for (ProjectModel.SceneDef scene : project.scenes) {
            for (Step step : scene.steps) {
                if (step.enabled) {
                    steps++;
                }
            }
        }
        String text = Theme.plural(project.scenes.size(), "scene");
        return steps > 0 ? text + " · " + Theme.plural(steps, "step") : text;
    }

    private static UIElement deleteChip(ProjectModel project) {
        UIElement chip = new UIElement();
        chip.layout(l -> {
            l.width(DELETE_SIZE);
            l.height(DELETE_SIZE);
            l.flexShrink(0);
            l.alignItems(AlignItems.CENTER);
            l.justifyContent(org.appliedenergistics.yoga.YogaJustify.CENTER);
        });
        Theme.fadeTexture(chip,
                chipTexture(0x00000000, Theme.BORDER_SOFT),
                chipTexture(Theme.DANGER, Theme.DANGER_BORDER));
        chip.addEventListener(UIEvents.MOUSE_DOWN, event -> {
            event.stopPropagation();
            deleteProject(project);
        });

        UIElement cross = new UIElement();
        cross.layout(l -> {
            l.width(16f);
            l.height(16f);
            l.flexShrink(0);
        });
        cross.style(s -> s.backgroundTexture(StudioIcons.of("delete").copy()));
        chip.addChild(cross);
        Theme.transition(cross, PropertyRegistry.COLOR, Theme.MOTION_HOVER, Eases.QUAD_OUT);
        Theme.tintOnHover(chip, cross, Theme.TEXT_MUTED, Theme.TEXT_ON_ACCENT);
        Theme.tooltip(chip, "Delete this project");
        return chip;
    }

    private static com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture chipTexture(int fill, int border) {
        return Theme.face(fill, border, Theme.RADIUS_BUTTON);
    }

    private static String summary(ProjectModel project) {
        int steps = 0;
        int ticks = 0;
        for (ProjectModel.SceneDef scene : project.scenes) {
            for (Step step : scene.steps) {
                if (!step.enabled) {
                    continue;
                }
                steps++;
                ticks += Math.max(0, step.ticks);
            }
        }
        StringBuilder text = new StringBuilder(Theme.plural(project.scenes.size(), "scene"));
        if (steps > 0) {
            text.append(" · ").append(Theme.plural(steps, "step"));
        }
        if (ticks > 0) {
            text.append(" · ").append(Theme.plural(ticks, "tick"));
        }
        return text.toString();
    }

    private static void deleteProject(ProjectModel project) {
        Runnable drop = () -> {
            EditorSession session = new EditorSession();
            if (session.deleteProjectFile(project)) {
                EditorOpener.open();
            }
        };
        if (Config.confirmDestructive()) {
            Dialogs.confirm("Delete the project for '" + project.anchorItem + "'? "
                    + "This removes " + ProjectStore.fileNameForAnchor(project.anchorItem)
                    + " from disk and cannot be undone.", drop);
        } else {
            drop.run();
        }
    }

    private static UIElement badge(int errors, int warnings) {
        if (errors > 0) {
            return pill(Theme.DANGER, Theme.plural(errors, "error"));
        }
        if (warnings > 0) {
            return pill(Theme.WARN, Theme.plural(warnings, "warning"));
        }
        return Theme.spacer();
    }

    private static UIElement pill(int color, String text) {
        return Theme.text(text, color, 0f);
    }

    public static ModularUI createProject() {
        List<ProjectStore.LoadedProject> existing = ProjectStore.loadAll();
        List<ItemStack> candidates = new ArrayList<>();
        for (var entry : BuiltInRegistries.ITEM) {
            if (entry != Items.AIR && entry != null) {
                candidates.add(new ItemStack(entry));
            }
        }
        candidates.sort(Comparator.comparing(stack -> stack.getHoverName().getString().toLowerCase(Locale.ROOT)));

        ScrollerView grid = Theme.styleScroller(new ScrollerView(), Theme.PANEL_BG);
        grid.layout(l -> {
            l.flexGrow(1);
            l.flexShrink(1);
            l.minHeight(0);
        });
        grid.viewContainer.layout(l -> {
            l.flexDirection(FlexDirection.ROW);
            l.flexWrap(FlexWrap.WRAP);
            l.alignItems(AlignItems.CENTER);
            l.gapAll(Theme.GAP_SM);
            l.paddingAll(Theme.GAP_MD);
        });
        fillItemGrid(grid, candidates, existing, "");

        TextField search = Theme.search("Search items…", text ->
                fillItemGrid(grid, candidates, existing, text == null ? "" : text.trim().toLowerCase(Locale.ROOT)));
        search.layout(l -> {
            l.width(240);
            l.flexShrink(0);
        });

        UIElement bar = Theme.bar(
                Theme.heading("New project"),
                Theme.muted("Pick the item that will show the Ponder"),
                Theme.spacer(),
                search,
                Theme.button("Back", Icons.LEFT_ARROW_NO_BAR, e -> EditorOpener.open(), Theme.Kind.NEUTRAL));

        UIElement root = new UIElement();
        root.layout(l -> {
            l.flexDirection(FlexDirection.COLUMN);
            l.widthPercent(100);
            l.heightPercent(100);
            l.paddingAll(Theme.GAP_MD);
            l.gapAll(Theme.GAP_MD);
        });
        root.setOverflowVisible(false);
        Theme.withPanel(root, Theme.BACKDROP);
        root.addChildren(bar, grid);
        return ModularUI.of(UI.of(root));
    }

    private static void fillItemGrid(ScrollerView grid, List<ItemStack> candidates,
                                     List<ProjectStore.LoadedProject> existing, String filter) {
        List<UIElement> copy = new ArrayList<>(grid.viewContainer.getChildren());
        for (UIElement child : copy) {
            grid.viewContainer.removeChild(child);
        }
        int shown = 0;
        for (ItemStack stack : candidates) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (id == null) {
                continue;
            }
            String full = id.toString().toLowerCase(Locale.ROOT);
            String shortName = id.getPath().toLowerCase(Locale.ROOT);
            if (!filter.isEmpty() && !full.contains(filter) && !shortName.contains(filter)) {
                continue;
            }
            shown++;
            grid.viewContainer.addChild(itemCard(stack, id, hasProject(existing, id.toString())));
            if (shown >= 600) {
                grid.viewContainer.addChild(Theme.muted("Showing the first 600. Narrow the search to see the rest."));
                return;
            }
        }
        if (shown == 0) {
            grid.viewContainer.addChild(Theme.emptyState("No item matches '" + filter + "'",
                    "Try a shorter search, e.g. 'gear' or 'stone'."));
        }
    }

    private static boolean hasProject(List<ProjectStore.LoadedProject> existing, String anchorItem) {
        String normalized = AnchorIds.normalize(anchorItem);
        for (ProjectStore.LoadedProject loaded : existing) {
            if (AnchorIds.normalize(loaded.project().anchorItem).equals(normalized)) {
                return true;
            }
        }
        return false;
    }

    private static UIElement itemCard(ItemStack stack, ResourceLocation id, boolean taken) {
        Button card = new Button();
        card.noText();
        card.layout(l -> {
            l.flexDirection(FlexDirection.COLUMN);
            l.alignItems(AlignItems.CENTER);
            l.gapAll(Theme.GAP_XS);
            l.paddingAll(0f);
            l.paddingTop(Theme.GAP_SM);
            l.paddingHorizontal(Theme.GAP_XS);
            l.paddingBottom(Theme.GAP_XS);
            l.width(64);
            l.height(78);
            l.flexShrink(0);
        });
        int background = taken ? Theme.DISABLED : Theme.PANEL_BG_ALT;
        int border = taken ? Theme.DISABLED_BORDER : Theme.BORDER;
        card.buttonStyle(bs -> bs
                .baseTexture(IGuiTexture.EMPTY)
                .hoverTexture(IGuiTexture.EMPTY)
                .pressedTexture(IGuiTexture.EMPTY));
        if (taken) {
            card.style(s -> s.backgroundTexture(Theme.face(background, border, Theme.RADIUS_CARD)));
        } else {
            Theme.fadeTexture(card,
                    Theme.face(background, border, Theme.RADIUS_CARD),
                    Theme.face(Theme.mix(Theme.PANEL_BG_ALT, Theme.GLOW_NEUTRAL, 0.1f), Theme.mix(Theme.BORDER, Theme.ACCENT, 0.45f), Theme.RADIUS_CARD));
        }
        card.setOnClick(e -> {
            if (taken) {
                EditorOpener.openProject(id.toString());
                return;
            }
            createFor(id.toString());
        });
        Theme.tooltip(card, id.toString(), taken
                ? "Already has a project. Click to open it"
                : "Create a Ponder for this item");

        card.addChild(ItemIcon.of(stack, 40f));
        Label name = Theme.text(Theme.fitToWidth(Theme.shortId(id.toString()), 56f),
                taken ? Theme.TEXT_MUTED : Theme.TEXT_SECONDARY, 0f);
        if (!taken) {
            Theme.fadeCaption(card, name, Theme.TEXT_SECONDARY, Theme.TEXT_PRIMARY);
        }
        card.addChild(name);
        return card;
    }

    private static void createFor(String anchorItem) {
        ProjectSetup setup = ProjectSetup.forNewProject(anchorItem, Config.basePlateSize());
        EditorOpener.show(NewProjectSetupScreen.create(setup));
    }
}
