package net.multyfora.easyponders.ui;

import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEventListener;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Tab;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TabView;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;
import dev.vfyjxf.taffy.style.AlignItems;
import dev.vfyjxf.taffy.style.FlexDirection;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.multyfora.easyponders.Config;
import net.multyfora.easyponders.ponder.Diagnostics;
import net.multyfora.easyponders.ponder.InstructionRegistry;
import net.multyfora.easyponders.ponder.LangInjector;
import net.multyfora.easyponders.ponder.PonderBridge;
import net.multyfora.easyponders.ponder.ProjectModel;
import net.multyfora.easyponders.ponder.Step;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public final class EditorShell {
    private static final float TAB_HEIGHT = 22f;
    private static final float CENTRE_MIN_HEIGHT = 150f;
    private static final float SHEET_WIDTH = 360f;
    private static final float SHEET_KEY_WIDTH = 72f;

    private EditorShell() {
    }

    private static volatile java.util.function.BiPredicate<Integer, Integer> keyHandler;

    public static boolean handleKey(int keyCode, int modifiers) {
        java.util.function.BiPredicate<Integer, Integer> handler = keyHandler;
        return handler != null && handler.test(keyCode, modifiers);
    }

    static void clearKeyHandler() {
        keyHandler = null;
    }

    public static ModularUI create() {
        return create(0);
    }

    public static ModularUI create(int initialProject) {
        EditorSession session = new EditorSession();
        session.selectProject(initialProject);

        Runnable[] refreshAll = new Runnable[1];

        Theme.StatusBar status = new Theme.StatusBar();
        session.setStatusListener(status::show);

        Tab stepTab = tab("Step");
        Tab sceneTab = tab("Scene");
        Tab selectionTab = tab("Selections");
        Tab codeTab = tab("Code");
        Tab issueTab = tab("Issues");
        TabView sideTabs = new TabView();
        sideTabs.layout(l -> {
            l.widthPercent(Theme.SIDE_WIDTH_PERCENT);
            l.minWidth(Theme.SIDE_MIN);
            l.maxWidth(Theme.SIDE_MAX);
            l.flexShrink(0);
            l.minHeight(0);
        });
        sideTabs.tabHeaderContainer(header -> header.layout(l -> {
            l.flexShrink(0);
            l.height(TAB_HEIGHT);
        }));
        sideTabs.tabScroller(scroller -> {
            scroller.layout(l -> l.height(TAB_HEIGHT));
            scroller.viewContainer.layout(l -> l.gapAll(Theme.GAP_XS));
            scroller.viewPort(viewPort -> {
                viewPort.style(s -> s.backgroundTexture(
                        com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture.EMPTY));
                viewPort.layout(l -> l.paddingAll(0));
            });
        });
        sideTabs.tabContentContainer.style(s -> s.backgroundTexture(Theme.panel(Theme.PANEL_BG)));
        sideTabs.tabContentContainer.layout(l -> {
            l.widthPercent(100);
            l.minWidth(0);
            l.flexGrow(1);
            l.flexShrink(1);
            l.minHeight(0);
            l.paddingAll(0);
        });
        ViewportView viewport = new ViewportView();
        ActionPalette palette = new ActionPalette(session, () -> refreshAll[0].run());
        OverflowMenu overflow = new OverflowMenu(session, () -> refreshAll[0].run());
        overflow.attachViewport(viewport);
        overflow.onTheme(() -> openTheme(session, viewport));
        overflow.onResetTheme(() -> resetTheme(session, viewport));
        GroupRail rail = new GroupRail(GroupRail.defaultGroup(), palette::setGroup);
        HistoryControls history = new HistoryControls(session, () -> refreshAll[0].run());

        InspectorView inspector = new InspectorView(session, viewport, () -> refreshAll[0].run(),
                session::report);
        viewport.hooks(session, () -> refreshAll[0].run());
        viewport.onRegionDrawn(region -> {
            session.addRegionSelection(region);
            sideTabs.selectTab(selectionTab);
            refreshAll[0].run();
        });

        StepTimeline timeline = new StepTimeline(session, () -> refreshAll[0].run(),
                () -> sideTabs.selectTab(stepTab));
        palette.setDropTarget(timeline);

        sideTabs.addTab(stepTab, inspector.root());
        sideTabs.addTab(sceneTab, panel(() -> InspectorView.sceneRows(session, () -> refreshAll[0].run())));
        sideTabs.addTab(selectionTab, panel(() -> selectionRows(session, viewport, () -> refreshAll[0].run())));
        sideTabs.addTab(codeTab, panel(() -> InspectorView.codeRows(session)));
        sideTabs.addTab(issueTab, panel(() -> issueRows(session)));
        overflow.onValidate(() -> sideTabs.selectTab(issueTab));

        UIElement breadcrumb = new UIElement();
        breadcrumb.layout(l -> {
            l.flexDirection(FlexDirection.ROW);
            l.alignItems(AlignItems.CENTER);
            l.gapAll(Theme.GAP_SM);
            l.flexGrow(1);
            l.flexShrink(1);
            l.minWidth(0);
        });
        breadcrumb.setOverflowVisible(false);
        UIElement topBar = topBar(session, viewport, history, overflow, () -> refreshAll[0].run());
        Label saveState = Theme.muted("Saved");
        Label sizeState = Theme.muted("");
        Label issueState = Theme.muted("No issues");
        Label selectedState = Theme.muted("No step selected");
        UIElement statusRow = Theme.row(Theme.GAP_MD, AlignItems.CENTER,
                status, saveState, Theme.vRule(), sizeState, Theme.vRule(), issueState,
                Theme.vRule(), selectedState);
        statusRow.layout(l -> {
            l.flexShrink(0);
        });

        UIElement centre = new UIElement();
        centre.layout(l -> {
            l.flexDirection(FlexDirection.COLUMN);
            l.gapAll(Theme.GAP_SM);
            l.flexGrow(1);
            l.flexShrink(1);
            l.minWidth(120);
            l.minHeight(CENTRE_MIN_HEIGHT);
        });
        centre.addChildren(viewport.root(), timeline.root());

        UIElement body = new UIElement();
        body.layout(l -> {
            l.flexDirection(FlexDirection.ROW);
            l.alignItems(AlignItems.STRETCH);
            l.widthPercent(100);
            l.minWidth(0);
            l.gapAll(Theme.GAP_SM);
            l.flexGrow(1);
            l.flexShrink(1);
            l.minHeight(CENTRE_MIN_HEIGHT);
        });
        body.addChildren(rail.root(), palette.root(), centre, sideTabs);
        rail.root().setId("tutorial/groups");
        palette.root().setId("tutorial/palette");
        viewport.root().setId("tutorial/viewport");
        timeline.root().setId("tutorial/timeline");
        sideTabs.setId("tutorial/inspector");
        statusRow.setId("tutorial/status");

        refreshAll[0] = () -> {
            session.endCoalescing();
            timeline.refresh();
            palette.refresh();
            inspector.refresh();
            viewport.refresh(session.scene());
            replaceContent(sceneTab, InspectorView.sceneRows(session, () -> refreshAll[0].run()));
            replaceContent(selectionTab, selectionRows(session, viewport, () -> refreshAll[0].run()));
            replaceContent(codeTab, InspectorView.codeRows(session));
            replaceContent(issueTab, issueRows(session));
            rebuild(breadcrumb, breadcrumbContent(session));
            refreshStatusStrip(session, viewport, issueTab, saveState, sizeState, issueState, selectedState);
            timeline.syncPlayback();
            history.sync();
        };
        refreshAll[0].run();

        UIElement root = new UIElement();
        root.layout(l -> {
            l.flexDirection(FlexDirection.COLUMN);
            l.widthPercent(100);
            l.heightPercent(100);
            l.alignItems(AlignItems.STRETCH);
            l.paddingAll(Theme.GAP_SM);
            l.gapAll(Theme.GAP_SM);
        });
        root.setId("tutorial/editor");
        root.setOverflowVisible(false);
        root.style(s -> s.backgroundTexture(Theme.panel(Theme.BACKDROP)));
        root.addChildren(topBar, body, statusRow);
        root.addChild(overflow.panel());
        overflow.dismissOnOutsideClick(root);
        root.addChild(timeline.menu().panel());
        timeline.menu().dismissOnOutsideClick(root);
        root.addChild(viewport.picker().panel());
        viewport.picker().attachTo(root);
        history.bindShortcuts(root);

        CommandPalette commandPalette = commandPalette(session, viewport, overflow,
                () -> refreshAll[0].run(), issueTab);
        root.addChild(commandPalette.backdrop());
        root.addChild(commandPalette.panel());
        boolean[] cheatOpen = {false};
        UIElement cheat = shortcutSheet();
        root.addChild(cheat);

        root.addEventListener(com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents.MOUSE_DOWN, e -> {
            var ui = root.getModularUI();
            if (ui == null) {
                return;
            }
            UIElement target = e.target;
            while (target != null) {
                if (target instanceof TextField) {
                    return;
                }
                target = target.getParent();
            }
            ui.clearFocus();
        }, false);

        keyHandler = (keyCode, modifiers) -> {
            var ui = root.getModularUI();
            boolean typing = ui != null && ui.getFocusedElement() instanceof TextField;
            boolean ctrl = (modifiers & org.lwjgl.glfw.GLFW.GLFW_MOD_CONTROL) != 0;
            if (ctrl && keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_K) {
                commandPalette.toggle();
                return true;
            }
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
                boolean consumed = false;
                if (Dialogs.isOpen()) {
                    Dialogs.close();
                    consumed = true;
                }
                if (commandPalette.isOpen()) {
                    commandPalette.close();
                    consumed = true;
                }
                if (cheatOpen[0]) {
                    cheatOpen[0] = false;
                    cheat.setDisplay(false);
                    consumed = true;
                }
                return consumed;
            }
            if (typing) {
                return false;
            }
            if (ctrl && keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_S) {
                save(session, viewport, () -> refreshAll[0].run());
                return true;
            }
            if (ctrl && keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_D) {
                session.duplicateStep();
                refreshAll[0].run();
                return true;
            }
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_DELETE
                    || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_BACKSPACE) {
                session.deleteStep();
                refreshAll[0].run();
                return true;
            }
            if (!ctrl && keyCode >= org.lwjgl.glfw.GLFW.GLFW_KEY_1
                    && keyCode <= org.lwjgl.glfw.GLFW.GLFW_KEY_7) {
                viewport.selectModeOrdinal(keyCode - org.lwjgl.glfw.GLFW.GLFW_KEY_1);
                return true;
            }
            if (!ctrl && keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_F) {
                viewport.frameCameraNow();
                return true;
            }
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_SLASH
                    && (modifiers & org.lwjgl.glfw.GLFW.GLFW_MOD_SHIFT) != 0) {
                cheatOpen[0] = !cheatOpen[0];
                cheat.setDisplay(cheatOpen[0]);
                return true;
            }
            return false;
        };

        long[] lastAutosave = {System.currentTimeMillis()};
        root.addEventListener(com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents.TICK, e -> {
            if (!session.dirty()) {
                setState(saveState, session.savedAgo(), Theme.TEXT_MUTED);
            }
            if (session.autosaveDue(30_000L) && System.currentTimeMillis() - lastAutosave[0] >= 30_000L) {
                lastAutosave[0] = System.currentTimeMillis();
                autosave(session, viewport);
                refreshStatusStrip(session, viewport, issueTab, saveState, sizeState, issueState, selectedState);
            }
        });

        ConfirmPopup confirmPopup = new ConfirmPopup();
        root.addChild(confirmPopup.backdrop());
        root.addChild(confirmPopup.card());
        Dialogs.attach(confirmPopup);

        topBar.addChildAt(breadcrumb, 2);

        return ModularUI.of(UI.of(root));
    }

    private static UIElement topBar(EditorSession session, ViewportView viewport, HistoryControls history,
                                    OverflowMenu overflow, Runnable onMutate) {
        UIElement bar = Theme.bar();

        ItemSlot icon = new ItemSlot();
        ProjectModel project = session.project();
        icon.setItem(itemFor(project == null ? "" : project.anchorItem), false);
        icon.slotStyle(style -> style
                .showItemTooltips(true)
                .hoverOverlay(com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture.EMPTY));
        icon.layout(l -> {
            l.width(20);
            l.height(20);
            l.flexShrink(0);
        });
        Theme.fadeTexture(icon,
                Theme.face(0x00000000, 0x00000000, Theme.RADIUS_BUTTON),
                Theme.face(Theme.alpha(Theme.WASH, 0.08f),
                        Theme.mix(Theme.BORDER, Theme.ACCENT, 0.55f), Theme.RADIUS_BUTTON));
        bar.addChild(icon);
        bar.addChild(Theme.wordmark(11f));

        bar.addChild(history.root().setId("tutorial/history"));
        bar.addChild(Theme.vRule());
        if (BuildWorldLink.available()) {
            bar.addChild(buildWorldButton(session, viewport));
        }
        bar.addChild(commitIcon(StudioIcons.of("save"), "Save", Theme.Kind.PRIMARY,
                e -> save(session, viewport, onMutate)).setId("tutorial/save"));
        bar.addChild(commitIcon(StudioIcons.of("preview"), "Preview the scene", Theme.Kind.NEUTRAL,
                e -> preview(session)).setId("tutorial/preview"));
        bar.addChild(overflow.trigger().setId("tutorial/more"));
        return bar;
    }

    private static UIElement buildWorldButton(EditorSession session, ViewportView viewport) {
        boolean inside = BuildWorldLink.currentAnchor() != null;
        Button button = Theme.button(inside ? "Leave build world" : "Build in world", e -> {
            if (!session.isEmpty()) {
                autosave(session, viewport);
            }
            if (inside) {
                BuildWorldLink.leave();
            } else if (session.project() != null) {
                ProjectModel.SceneDef scene = session.scene();
                BuildWorldLink.enter(session.project().anchorItem, scene == null ? "" : scene.id);
            }
        }, Theme.Kind.RUN);
        Theme.setTooltip(button, inside
                ? new String[]{"Back to where you were before entering", "What you built here is in the studio"}
                : new String[]{"Build this scene by hand in the build world",
                        "Blocks placed there and here stay in sync"});
        return button;
    }

    private static UIElement commitIcon(IGuiTexture icon, String name, Theme.Kind kind, UIEventListener onClick) {
        Button button = Theme.iconButton(icon, StudioIcons.CELL, onClick, kind);
        Theme.setTooltip(button, name);
        return button;
    }

    private static List<UIElement> breadcrumbContent(EditorSession session) {
        List<UIElement> parts = new ArrayList<>();
        ProjectModel project = session.project();
        ProjectModel.SceneDef scene = session.scene();
        Step step = session.step();
        if (project != null) {
            parts.add(Theme.accent(project.anchorItem));
        }
        if (scene != null) {
            parts.add(Theme.muted(">"));
            parts.add(Theme.secondary(scene.id));
        }
        if (step != null) {
            parts.add(Theme.muted(">"));
            parts.add(Theme.muted("#" + (session.stepIndex() + 1) + " " + labelOf(step.type)));
        }
        parts.add(Theme.spacer());
        if (session.dirty()) {
            parts.add(Theme.warn("unsaved"));
        }
        return parts;
    }

    private static void save(EditorSession session, ViewportView viewport, Runnable onMutate) {
        if (session.isEmpty()) {
            session.report(EditorSession.Severity.WARN, "Nothing to save.");
            return;
        }
        boolean wroteWorld = viewport.saveWorldIfDirty();
        boolean worldFailed = viewport.worldDirty();
        int saved = session.saveAll();
        String world = wroteWorld ? " and the staged schematic" : "";
        if (worldFailed) {
            session.touch("Staged schematic is still unsaved");
            session.report(EditorSession.Severity.ERROR,
                    "Saved " + saved + " project(s), but the staged schematic could not be written, "
                            + "so it is still unsaved.");
            onMutate.run();
            return;
        }
        if (!Config.autoHotReload()) {
            session.report(EditorSession.Severity.SUCCESS,
                    "Saved " + saved + " project(s)" + world + ". Ponder reads them on next start "
                            + "(studio.autoHotReload is off).");
            onMutate.run();
            return;
        }
        if (PonderBridge.reloadScenes()) {
            LangInjector.injectProjects(session.projects());
            session.report(EditorSession.Severity.SUCCESS,
                    "Saved " + saved + " project(s)" + world + " and reloaded Ponder.");
        } else {
            session.report(EditorSession.Severity.WARN,
                    "Saved " + saved + " project(s)" + world + ", but Ponder could not reload. Restart the game to see it.");
        }
        onMutate.run();
    }

    private static void autosave(EditorSession session, ViewportView viewport) {
        viewport.saveWorldIfDirty();
        session.saveAll();
        if (viewport.worldDirty()) {
            session.touch("Staged schematic is still unsaved");
        }
    }

    private static void openTheme(EditorSession session, ViewportView viewport) {
        if (!session.isEmpty()) {
            save(session, viewport, () -> {
            });
        }
        EditorOpener.openTheme(() -> reopen(session));
    }

    private static void resetTheme(EditorSession session, ViewportView viewport) {
        Runnable reset = () -> {
            if (!session.isEmpty()) {
                save(session, viewport, () -> {
                });
            }
            Theme.resetPalette();
            ThemeStore.saveActive(Theme.palette());
            reopen(session);
        };
        if (Config.confirmDestructive()) {
            Dialogs.confirm("Reset the UI theme to the studio default? "
                    + "The current palette will be replaced.", reset);
        } else {
            reset.run();
        }
    }

    private static void reopen(EditorSession session) {
        String anchor = session.project() == null ? "" : session.project().anchorItem;
        if (anchor.isEmpty()) {
            EditorOpener.open();
        } else {
            EditorOpener.openProject(anchor);
        }
    }

    private static void preview(EditorSession session) {
        ProjectModel project = session.project();
        if (project == null) {
            session.report(EditorSession.Severity.WARN, "Nothing to preview.");
            return;
        }
        if (!PonderBridge.preview(project.anchorItem)) {
            session.report(EditorSession.Severity.WARN,
                    "No Ponder scenes are registered for '" + project.anchorItem + "' yet. Save first; "
                            + "saving registers them.");
        }
    }

    private static Tab tab(String text) {
        Tab tab = new Tab();
        tab.setText(text);
        tab.tabStyle(style -> style
                .baseTexture(Theme.face(0x00000000, 0x00000000, Theme.RADIUS_BUTTON))
                .hoverTexture(Theme.face(Theme.alpha(Theme.WASH, 0.06f), 0x00000000, Theme.RADIUS_BUTTON))
                .selectedTexture(Theme.face(Theme.SELECTED,
                        Theme.mix(Theme.ACCENT_BORDER, Theme.SELECTED, 0.25f), Theme.RADIUS_BUTTON)));
        tab.textStyle(textStyle -> textStyle
                .textColor(Theme.TEXT_SECONDARY)
                .textShadow(false)
                .textAlignVertical(com.lowdragmc.lowdraglib2.gui.ui.data.Vertical.CENTER)
                .fontSize(Theme.DEFAULT_FONT_SIZE));
        Theme.transition(tab.text, com.lowdragmc.lowdraglib2.gui.ui.style.PropertyRegistry.TEXT_COLOR,
                Theme.MOTION_HOVER, com.lowdragmc.lowdraglib2.math.interpolate.Eases.QUAD_OUT);
        tab.setOnTabSelected(() -> tab.text.textStyle(ts -> ts.textColor(Theme.TEXT_PRIMARY)));
        tab.setOnTabUnselected(() -> tab.text.textStyle(ts -> ts.textColor(Theme.TEXT_SECONDARY)));
        tab.layout(l -> {
            l.height(TAB_HEIGHT);
            l.flexShrink(0);
            l.paddingHorizontal(Theme.GAP_SM);
        });
        return tab;
    }

    private static ScrollerView panel(Supplier<List<UIElement>> content) {
        ScrollerView scroller = Theme.styleScroller(new ScrollerView(), Theme.PANEL_BG);
        scroller.layout(l -> {
            l.widthPercent(100);
            l.minWidth(0);
            l.heightPercent(100);
            l.flexShrink(1);
            l.minHeight(0);
        });
        scroller.viewContainer.layout(l -> {
            l.flexDirection(FlexDirection.COLUMN);
            l.gapAll(Theme.GAP_MD);
            l.paddingAll(Theme.GAP_MD);
        });
        replace(scroller, content.get());
        return scroller;
    }

    private static void replaceContent(Tab tab, List<UIElement> children) {
        UIElement content = tab.getContent();
        if (content instanceof ScrollerView scroller) {
            replace(scroller, children);
        }
    }

    private static List<UIElement> selectionRows(EditorSession session, ViewportView viewport, Runnable onMutate) {
        List<UIElement> rows = new ArrayList<>();
        ProjectModel.SceneDef scene = session.scene();
        rows.add(Theme.text("Selections", Theme.TEXT_PRIMARY, 10f));
        if (scene == null) {
            rows.add(Theme.emptyState("No scene", "Add a scene first."));
            return rows;
        }
        UIElement list = Theme.wrappingRow();
        for (int i = 0; i < scene.selections.size(); i++) {
            final int index = i;
            var def = scene.selections.get(i);
            var chip = Theme.button(def.name, e -> {
                session.selectSelection(index);
                onMutate.run();
            }, index == session.selectionIndex() ? Theme.Kind.SELECTED : Theme.Kind.NEUTRAL);
            chip.layout(l -> l.height(Theme.CONTROL_HEIGHT));
            Theme.tooltip(chip, InspectorView.SelectionForms.describe(def.kind));
            list.addChild(chip);
        }
        list.addChild(Theme.tooltip(Theme.button("+", e -> {
            session.addSelection();
            onMutate.run();
        }, Theme.Kind.NEUTRAL), "Add a selection"));
        rows.add(list);

        if (session.selection() != null) {
            String name = session.selection().name;
            rows.add(Theme.button("Delete selection", StudioIcons.of("delete"), e -> {
                Runnable remove = () -> {
                    session.deleteSelection();
                    onMutate.run();
                };
                if (Config.confirmDestructive()) {
                    Dialogs.confirm("Delete selection '" + name + "'? Steps that reference it "
                            + "will lose the reference.", remove);
                } else {
                    remove.run();
                }
            }, Theme.Kind.DANGER_QUIET));
            rows.add(Theme.rule());
        }
        rows.addAll(InspectorView.selectionRows(session, viewport, onMutate, session::report));
        return rows;
    }

    private static List<UIElement> issueRows(EditorSession session) {
        List<UIElement> rows = new ArrayList<>();
        ProjectModel project = session.project();
        if (project == null) {
            rows.add(Theme.emptyState("Nothing to validate", "Create a project first."));
            return rows;
        }
        List<Diagnostics.Issue> issues = Diagnostics.validate(project);
        int errors = 0;
        int warnings = 0;
        for (Diagnostics.Issue issue : issues) {
            if (issue.level() == Diagnostics.Level.ERROR) {
                errors++;
            } else if (issue.level() == Diagnostics.Level.WARN) {
                warnings++;
            }
        }
        rows.add(Theme.text("Validation", Theme.TEXT_PRIMARY, 10f));
        if (issues.isEmpty()) {
            rows.add(Theme.ok("No problems found."));
            return rows;
        }
        rows.add(Theme.row(Theme.GAP_MD, AlignItems.CENTER,
                errors > 0 ? Theme.error(Theme.plural(errors, "error")) : Theme.ok("No errors"),
                warnings > 0 ? Theme.warn(Theme.plural(warnings, "warning")) : Theme.muted("no warnings")));
        rows.add(Theme.rule());
        for (Diagnostics.Issue issue : issues) {
            Label level = switch (issue.level()) {
                case ERROR -> Theme.error("ERROR");
                case WARN -> Theme.warn("WARN");
                case INFO -> Theme.muted("INFO");
            };
            String where = issue.sceneId().isEmpty() ? "project"
                    : issue.sceneId() + (issue.stepIndex() >= 0 ? "  step #" + (issue.stepIndex() + 1) : "");
            rows.add(Theme.column(Theme.GAP_XS,
                    Theme.row(Theme.GAP_SM, AlignItems.CENTER, level, Theme.muted(where)),
                    Theme.responsive(issue.message(), Theme.TEXT_SECONDARY, Horizontal.LEFT, 180f)));
        }
        return rows;
    }

    private static CommandPalette commandPalette(EditorSession session, ViewportView viewport,
                                                 OverflowMenu overflow, Runnable onMutate, Tab issueTab) {
        List<CommandPalette.Command> commands = new ArrayList<>();
        commands.add(new CommandPalette.Command("Save", "Ctrl+S",
                () -> save(session, viewport, onMutate)));
        commands.add(new CommandPalette.Command("Preview scene", null, () -> preview(session)));
        if (BuildWorldLink.available()) {
            commands.add(new CommandPalette.Command("Build in world", null, () -> {
                if (!session.isEmpty()) {
                    autosave(session, viewport);
                }
                if (session.project() != null) {
                    ProjectModel.SceneDef scene = session.scene();
                    BuildWorldLink.enter(session.project().anchorItem, scene == null ? "" : scene.id);
                }
            }));
            commands.add(new CommandPalette.Command("Leave build world", null, () -> {
                if (!session.isEmpty()) {
                    autosave(session, viewport);
                }
                BuildWorldLink.leave();
            }));
        }
        commands.add(new CommandPalette.Command("Validate all projects", null, () -> {
            if (issueTab.getTabView() != null) {
                issueTab.getTabView().selectTab(issueTab);
            }
            onMutate.run();
        }));
        commands.add(new CommandPalette.Command("Export Java", null, () -> overflow.export(true)));
        commands.add(new CommandPalette.Command("Export KubeJS", null, () -> overflow.export(false)));
        commands.add(new CommandPalette.Command("UI theme…", null, () -> openTheme(session, viewport)));
        commands.add(new CommandPalette.Command("Reset UI theme", null,
                () -> resetTheme(session, viewport)));
        commands.add(new CommandPalette.Command("Undo", "Ctrl+Z", () -> {
            session.undo();
            onMutate.run();
        }));
        commands.add(new CommandPalette.Command("Redo", "Ctrl+Shift+Z", () -> {
            session.redo();
            onMutate.run();
        }));
        commands.add(new CommandPalette.Command("Duplicate step", "Ctrl+D", () -> {
            session.duplicateStep();
            onMutate.run();
        }));
        commands.add(new CommandPalette.Command("Delete step", "Del", () -> {
            session.deleteStep();
            onMutate.run();
        }));
        commands.add(new CommandPalette.Command("Frame camera", "F", viewport::frameCameraNow));
        commands.add(new CommandPalette.Command("Toggle spin preview", null, viewport::toggleSpin));
        for (ViewportView.Mode mode : ViewportView.Mode.values()) {
            int ordinal = mode.ordinal();
            commands.add(new CommandPalette.Command("Tool: " + mode.label(), String.valueOf(ordinal + 1),
                    () -> viewport.selectModeOrdinal(ordinal)));
        }
        for (InstructionRegistry.StepType type : InstructionRegistry.all()) {
            if (InstructionRegistry.importOnly(type.id())) {
                continue;
            }
            commands.add(new CommandPalette.Command("Add " + type.label(), null, () -> {
                session.addStep(type.id());
                onMutate.run();
            }));
        }
        commands.add(new CommandPalette.Command("All projects", null, EditorOpener::open));
        commands.add(new CommandPalette.Command("Close studio", null,
                () -> net.minecraft.client.Minecraft.getInstance().setScreen(null)));
        return new CommandPalette(commands);
    }

    private static UIElement shortcutSheet() {
        UIElement panel = new UIElement();
        panel.layout(l -> {
            l.flexDirection(FlexDirection.COLUMN);
            l.gapAll(Theme.GAP_SM);
            l.paddingAll(Theme.GAP_LG);
            l.width(SHEET_WIDTH);
            l.flexShrink(0);
            l.positionType(dev.vfyjxf.taffy.style.TaffyPosition.ABSOLUTE);
            l.top(64f);
            l.right(16f);
        });
        panel.style(s -> s.backgroundTexture(Theme.panel(Theme.PANEL_BG_ALT)));
        panel.setDisplay(false);
        panel.addChild(Theme.heading("Keyboard"));
        String[][] rows = {
                {"Ctrl+K", "Command palette"},
                {"1 – 7", "View, Pick, Place, Rotate, Debug, Erase, Select"},
                {"F", "Frame the camera"},
                {"Ctrl+Scroll", "Zoom the timeline"},
                {"Delete", "Delete the selected step"},
                {"Ctrl+D", "Duplicate the selected step"},
                {"Ctrl+S", "Save"},
                {"Ctrl+Z", "Undo"},
                {"Ctrl+Shift+Z", "Redo"},
                {"?", "Toggle this sheet"},
        };
        for (String[] row : rows) {
            UIElement line = Theme.row(Theme.GAP_MD, AlignItems.CENTER,
                    Theme.monoCaption(row[0], Theme.TEXT_PRIMARY, SHEET_KEY_WIDTH, Horizontal.LEFT),
                    Theme.text(row[1], Theme.TEXT_MUTED, 0f));
            line.layout(l -> l.widthPercent(100));
            panel.addChild(line);
        }
        Button close = Theme.button("Close", e -> panel.setDisplay(false), Theme.Kind.NEUTRAL);
        close.layout(l -> l.alignSelf(AlignItems.FLEX_END));
        panel.addChild(close);
        return panel;
    }

    private static void refreshStatusStrip(EditorSession session, ViewportView viewport, Tab issueTab,
                                           Label saveState, Label sizeState, Label issueState,
                                           Label selectedState) {
        boolean dirty = session.dirty();
        setState(saveState, dirty ? "Unsaved changes" : session.savedAgo(),
                dirty ? Theme.WARN : Theme.TEXT_MUTED);
        setState(sizeState, viewport.sizeLabel() + "  ·  " + Theme.plural(viewport.blockCount(), "block"),
                Theme.TEXT_MUTED);
        ProjectModel project = session.project();
        if (project == null) {
            setState(issueState, "No project", Theme.TEXT_MUTED);
            issueTab.setText("Issues");
        } else {
            List<Diagnostics.Issue> issues = Diagnostics.validate(project);
            int errors = 0;
            int warnings = 0;
            for (Diagnostics.Issue issue : issues) {
                if (issue.level() == Diagnostics.Level.ERROR) {
                    errors++;
                } else if (issue.level() == Diagnostics.Level.WARN) {
                    warnings++;
                }
            }
            if (errors > 0) {
                setState(issueState, Theme.plural(errors, "error"), Theme.DANGER);
            } else if (warnings > 0) {
                setState(issueState, Theme.plural(warnings, "warning"), Theme.WARN);
            } else {
                setState(issueState, "No issues", Theme.OK);
            }
            int total = errors + warnings;
            issueTab.setText(total == 0 ? "Issues" : "Issues " + total);
        }
        Step step = session.step();
        if (step == null) {
            setState(selectedState, "No step selected", Theme.TEXT_MUTED);
        } else {
            setState(selectedState,
                    "Selected: " + labelOf(step.type) + " #" + (session.stepIndex() + 1),
                    Theme.TEXT_SECONDARY);
        }
    }

    private static void setState(Label label, String text, int color) {
        label.setText(net.minecraft.network.chat.Component.literal(text));
        label.textStyle(ts -> ts.textColor(color));
    }

    static ItemStack itemFor(String anchorItem) {
        try {
            ResourceLocation id = net.multyfora.easyponders.ponder.AnchorIds.parseLenient(anchorItem);
            var item = BuiltInRegistries.ITEM.get(id);
            if (item != null && item != Items.AIR) {
                return new ItemStack(item);
            }
        } catch (RuntimeException ignored) {
        }
        return ItemStack.EMPTY;
    }

    private static String labelOf(String type) {
        InstructionRegistry.StepType descriptor = InstructionRegistry.get(type);
        return descriptor == null ? type : descriptor.label();
    }

    private static void replace(ScrollerView scroller, List<UIElement> children) {
        rebuild(scroller.viewContainer, children);
    }

    private static void rebuild(UIElement row, List<UIElement> children) {
        List<UIElement> copy = new ArrayList<>(row.getChildren());
        for (UIElement child : copy) {
            row.removeChild(child);
        }
        for (UIElement child : children) {
            row.addChild(child);
        }
    }
}
