package net.multyfora.easyponders.ui;

import com.lowdragmc.lowdraglib2.gui.texture.Icons;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import net.multyfora.easyponders.Config;
import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import net.multyfora.easyponders.ponder.InstructionRegistry;
import net.multyfora.easyponders.ponder.ProjectModel;
import net.multyfora.easyponders.ponder.Step;

import java.util.ArrayList;
import java.util.List;

public final class StepMenu {
    private static final float MARGIN = 6f;
    private static final float ESTIMATED_WIDTH = 168f;
    private static final float ROW_HEIGHT = Theme.CONTROL_HEIGHT;

    private final EditorSession session;
    private final Runnable onMutate;
    private final Runnable onEdit;
    private final ScrollerView content = Theme.styleMenu(new ScrollerView());
    private final UIElement panel = new UIElement();

    private int index = -1;
    private boolean open;

    public StepMenu(EditorSession session, Runnable onMutate, Runnable onEdit) {
        this.session = session;
        this.onMutate = onMutate;
        this.onEdit = onEdit;

        panel.addChild(content);
        panel.layout(l -> {
            l.positionType(dev.vfyjxf.taffy.style.TaffyPosition.ABSOLUTE);
            l.width(ESTIMATED_WIDTH);
            l.maxHeight(240f);
        });
        content.layout(l -> l.widthPercent(100));
        panel.setDisplay(false);
    }

    public UIElement panel() {
        return panel;
    }

    public boolean isOpen() {
        return open;
    }

    public void show(int stepIndex, float x, float y, float screenWidth, float screenHeight) {
        ProjectModel.SceneDef scene = scene();
        if (scene == null || stepIndex < 0 || stepIndex >= scene.steps.size()) {
            return;
        }
        index = stepIndex;
        rebuild();

        float left = Math.max(MARGIN, Math.min(x, screenWidth - ESTIMATED_WIDTH - MARGIN));
        float top = Math.max(MARGIN, Math.min(y, screenHeight - estimateHeight() - MARGIN));
        panel.layout(l -> l.left(left).top(top));
        open = true;
        panel.setDisplay(true);
    }

    public void close() {
        open = false;
        index = -1;
        panel.setDisplay(false);
    }

    public void dismissOnOutsideClick(UIElement root) {
        root.addEventListener(UIEvents.MOUSE_DOWN, event -> {
            if (!open || panel.isSelfOrChildHover()) {
                return;
            }
            close();
            event.stopPropagation();
        }, true);
    }

    private ProjectModel.SceneDef scene() {
        return session.scene();
    }

    private Step step() {
        ProjectModel.SceneDef scene = scene();
        if (scene == null || index < 0 || index >= scene.steps.size()) {
            return null;
        }
        return scene.steps.get(index);
    }

    private void rebuild() {
        List<UIElement> copy = new ArrayList<>(content.viewContainer.getChildren());
        for (UIElement child : copy) {
            content.viewContainer.removeChild(child);
        }
        Step step = step();
        if (step == null) {
            return;
        }
        ProjectModel.SceneDef scene = scene();
        int last = scene.steps.size() - 1;
        InstructionRegistry.StepType type = InstructionRegistry.get(step.type);
        String name = type == null ? String.valueOf(step.type) : type.label();

        content.viewContainer.addChild(heading("Action " + (index + 1)
                + (name.isEmpty() ? "" : ": " + name)));

        content.viewContainer.addChild(item(Icons.EDIT_FILE, "Edit step", true, () -> {
            close();
            session.selectStep(index);
            onEdit.run();
            onMutate.run();
        }));
        content.viewContainer.addChild(item(Icons.UP, "Move up", index > 0, () -> {
            close();
            session.selectStep(index);
            session.moveStep(-1);
            onMutate.run();
        }));
        content.viewContainer.addChild(item(Icons.DOWN, "Move down", index < last, () -> {
            close();
            session.selectStep(index);
            session.moveStep(1);
            onMutate.run();
        }));
        content.viewContainer.addChild(item(Icons.COPY, "Duplicate", true, () -> {
            close();
            session.selectStep(index);
            session.duplicateStep();
            onMutate.run();
        }));
        content.viewContainer.addChild(item(Icons.EDIT_ON,
                step.enabled ? "Disable" : "Enable", true, () -> {
            close();
            session.selectStep(index);
            session.toggleStepEnabled();
            onMutate.run();
        }));
        content.viewContainer.addChild(item(StudioIcons.of("delete"), "Delete", true, Theme.Kind.DANGER_QUIET, () -> {
            close();
            session.selectStep(index);
            Runnable drop = () -> {
                session.deleteStep();
                onMutate.run();
            };
            if (Config.confirmDestructive()) {
                Dialogs.confirm("Delete action " + (index + 1) + "?", drop);
            } else {
                drop.run();
            }
        }));
    }

    private static UIElement heading(String text) {
        return Theme.menuHeading(text);
    }

    private UIElement item(IGuiTexture icon, String text, boolean enabled, Runnable action) {
        return item(icon, text, enabled, Theme.Kind.NEUTRAL, action);
    }

    private UIElement item(IGuiTexture icon, String text, boolean enabled, Theme.Kind kind, Runnable action) {
        return Theme.menuItem(icon, text, e -> {
            if (enabled) {
                action.run();
            }
        }, enabled, kind);
    }

    private float estimateHeight() {
        return (ROW_HEIGHT + Theme.GAP_XS) * 6f + 44f;
    }
}
