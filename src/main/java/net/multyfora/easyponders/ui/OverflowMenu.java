package net.multyfora.easyponders.ui;

import com.lowdragmc.lowdraglib2.gui.texture.Icons;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import org.appliedenergistics.yoga.YogaJustify;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEventListener;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import net.multyfora.easyponders.Config;
import net.multyfora.easyponders.ponder.ProjectModel;
import net.multyfora.easyponders.ponder.codegen.Exporter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class OverflowMenu {
    private static final float PANEL_WIDTH = 232f;
    private static final float PANEL_MAX_HEIGHT = 280f;
    private static final float ROW_HEIGHT = 24f;
    private static final float PANEL_TOP = 40f;
    private static final float PANEL_RIGHT = 8f;
    private final EditorSession session;
    private final Runnable onMutate;
    private ViewportView viewport;
    private Runnable onTheme = () -> {
    };
    private Runnable onResetTheme = () -> {
    };
    private final Button trigger;
    private final UIElement panel = new UIElement();
    private boolean open;

    public OverflowMenu(EditorSession session, Runnable onMutate) {
        this.session = session;
        this.onMutate = onMutate;
        this.trigger = Theme.menuButton(e -> toggle());

        ScrollerView content = Theme.styleMenu(new ScrollerView());
        content.layout(l -> {
            l.width(PANEL_WIDTH);
            l.maxHeight(PANEL_MAX_HEIGHT);
            l.minHeight(80f);
        });
        panel.addChild(content);
        panel.layout(l -> {
            l.positionType(dev.vfyjxf.taffy.style.TaffyPosition.ABSOLUTE);
            l.top(PANEL_TOP);
            l.right(PANEL_RIGHT);
        });
        panel.setDisplay(false);
    }

    public UIElement trigger() {
        return trigger;
    }

    public UIElement panel() {
        return panel;
    }

    public void dismissOnOutsideClick(UIElement root) {
        root.addEventListener(UIEvents.MOUSE_DOWN, event -> {
            if (!open) return;
            if (panel.isSelfOrChildHover() || trigger.isSelfOrChildHover()) return;
            close();
            event.stopPropagation();
        }, true);
    }

    public void attachViewport(ViewportView viewport) {
        this.viewport = viewport;
    }

    public void onTheme(Runnable openTheme) {
        this.onTheme = openTheme == null ? () -> {
        } : openTheme;
    }

    public void onResetTheme(Runnable resetTheme) {
        this.onResetTheme = resetTheme == null ? () -> {
        } : resetTheme;
    }

    private void toggle() {
        open = !open;
        panel.setDisplay(open);
        if (open) {
            rebuild();
        }
    }

    private void rebuild() {
        ScrollerView content = (ScrollerView) panel.getChildren().get(0);
        List<UIElement> copy = new ArrayList<>(content.viewContainer.getChildren());
        for (UIElement child : copy) {
            content.viewContainer.removeChild(child);
        }

        ProjectModel project = session.project();
        content.viewContainer.addChild(heading(project == null ? "Project" : "Project: "
                + Theme.shortId(project.anchorItem)));
        content.viewContainer.addChild(item("Validate all projects", Icons.CHECK, e -> {
            close();
            onMutate.run();
            selectIssues();
        }));
        content.viewContainer.addChild(item("Export Java", Icons.EXPORT, e -> {
            close();
            export(true);
        }));
        content.viewContainer.addChild(item("Export KubeJS", Icons.EDIT_FILE, e -> {
            close();
            export(false);
        }));
        content.viewContainer.addChild(Theme.rule());

        ProjectModel.SceneDef scene = session.scene();
        content.viewContainer.addChild(heading("Viewport"));
        content.viewContainer.addChild(item(
                viewport != null && viewport.spinning() ? "Spin preview: on" : "Spin preview: off",
                Icons.ROTATION, e -> {
                    close();
                    if (viewport != null) {
                        viewport.toggleSpin();
                    }
                    onMutate.run();
                }));
        content.viewContainer.addChild(Theme.rule());

        content.viewContainer.addChild(heading("Scene"));
        content.viewContainer.addChild(item("Delete scene", StudioIcons.of("delete"), e -> {
            close();
            if (scene == null) {
                return;
            }
            Runnable drop = () -> {
                session.deleteScene();
                onMutate.run();
            };
            if (Config.confirmDestructive()) {
                Dialogs.confirm("Delete scene '" + scene.id + "' and all of its steps?", drop);
            } else {
                drop.run();
            }
        }, scene != null && project != null && project.scenes.size() > 1, Theme.Kind.DANGER_QUIET));
        content.viewContainer.addChild(Theme.rule());

        content.viewContainer.addChild(heading("Selected step"));
        var step = session.step();
        content.viewContainer.addChild(item("Move up", Icons.UP, e -> {
            session.moveStep(-1);
            close();
            onMutate.run();
        }, step != null && session.stepIndex() > 0));
        ProjectModel.SceneDef currentScene = session.scene();
        boolean canMoveDown = step != null && currentScene != null
                && session.stepIndex() < currentScene.steps.size() - 1;
        content.viewContainer.addChild(item("Move down", Icons.DOWN, e -> {
            session.moveStep(1);
            close();
            onMutate.run();
        }, canMoveDown));
        content.viewContainer.addChild(item("Duplicate step", Icons.COPY, e -> {
            session.duplicateStep();
            close();
            onMutate.run();
        }, step != null));
        content.viewContainer.addChild(item(
                step != null && step.enabled ? "Disable step" : "Enable step", Icons.EDIT_ON, e -> {
                    session.toggleStepEnabled();
                    close();
                    onMutate.run();
                }, step != null));
        content.viewContainer.addChild(Theme.rule());

        content.viewContainer.addChild(heading("Studio"));
        content.viewContainer.addChild(item("UI theme…", Icons.PALETTE, e -> {
            close();
            onTheme.run();
        }));
        content.viewContainer.addChild(item("Reset UI theme", Icons.REPLAY, e -> {
            close();
            onResetTheme.run();
        }, !Theme.palette().isAllDefault()));
        content.viewContainer.addChild(Theme.rule());

        content.viewContainer.addChild(heading("Session"));
        content.viewContainer.addChild(item("All projects", Icons.FOLDER, e -> {
            close();
            if (session.dirty()) {
                Dialogs.confirm("You have unsaved changes. Leave the editor anyway?", EditorOpener::open);
            } else {
                EditorOpener.open();
            }
        }));
        content.viewContainer.addChild(item("Close studio", Icons.WINDOW_CLOSE, e -> {
            close();
            if (session.dirty()) {
                Dialogs.confirm("You have unsaved changes. Close the studio anyway?",
                        () -> net.minecraft.client.Minecraft.getInstance().setScreen(null));
            } else {
                net.minecraft.client.Minecraft.getInstance().setScreen(null);
            }
        }, true, Theme.Kind.DANGER_QUIET));
    }

    private Runnable issuesSelector = () -> {
    };

    public void onValidate(Runnable selector) {
        this.issuesSelector = selector;
    }

    private void selectIssues() {
        issuesSelector.run();
    }

    void export(boolean java) {
        if (session.isEmpty()) {
            return;
        }
        try {
            Exporter.ExportResult result = java
                    ? Exporter.exportJava(session.projects())
                    : Exporter.exportKubeJS(session.projects());
            StringBuilder message = new StringBuilder("Exported " + session.projects().size() + " project(s), "
                    + result.files().size() + " files to config/easyponders/export/"
                    + (java ? "java" : "kubejs") + "/.");
            for (String note : result.notes()) {
                message.append(' ').append(note);
            }
            session.report(EditorSession.Severity.SUCCESS, message.toString());
        } catch (IOException | RuntimeException e) {
            session.report(EditorSession.Severity.ERROR, "Export failed: " + e.getMessage());
        }
    }

    private static UIElement heading(String text) {
        return Theme.menuHeading(text);
    }

    private static UIElement item(String text, com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture icon,
                                  UIEventListener onClick) {
        return item(text, icon, onClick, true, Theme.Kind.NEUTRAL);
    }

    private static UIElement item(String text, com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture icon,
                                  UIEventListener onClick, boolean enabled) {
        return item(text, icon, onClick, enabled, Theme.Kind.NEUTRAL);
    }

    private static UIElement item(String text, com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture icon,
                                  UIEventListener onClick, boolean enabled, Theme.Kind kind) {
        return Theme.menuItem(icon, text, onClick, enabled, kind);
    }

    private void close() {
        open = false;
        panel.setDisplay(false);
    }
}
