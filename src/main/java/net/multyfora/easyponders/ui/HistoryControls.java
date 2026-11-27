package net.multyfora.easyponders.ui;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.event.CommandEvents;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEventListener;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import dev.vfyjxf.taffy.style.AlignItems;

import java.util.Locale;

public final class HistoryControls {
    private static final String UNDO_SHORTCUT = "Ctrl+Z";
    private static final String REDO_SHORTCUT = "Ctrl+Shift+Z  /  Ctrl+Y";

    private final EditorSession session;
    private final Runnable onMutate;
    private final UIEventListener undoClick = e -> undo();
    private final UIEventListener redoClick = e -> redo();
    private final Button undo;
    private final Button redo;
    private final UIElement root;

    public HistoryControls(EditorSession session, Runnable onMutate) {
        this.session = session;
        this.onMutate = onMutate;
        this.undo = Theme.iconButton(StudioIcons.of("undo"), StudioIcons.CELL, undoClick, Theme.Kind.NEUTRAL);
        this.redo = Theme.iconButton(StudioIcons.of("redo"), StudioIcons.CELL, redoClick, Theme.Kind.NEUTRAL);
        this.root = Theme.row(Theme.GAP_XS, AlignItems.CENTER, undo, redo);
        this.root.layout(l -> l.flexShrink(0));
        sync();
    }

    public UIElement root() {
        return root;
    }

    public void sync() {
        paint(undo, session.canUndo(), undoClick, "Undo", UNDO_SHORTCUT, session.undoDescription());
        paint(redo, session.canRedo(), redoClick, "Redo", REDO_SHORTCUT, session.redoDescription());
    }

    private void paint(Button button, boolean enabled, UIEventListener click, String name, String shortcut,
                       String description) {
        Theme.setEnabled(button, enabled, Theme.Kind.NEUTRAL);
        button.setOnClick(enabled ? click : null);
        Theme.setTooltip(button, name + "   " + shortcut,
                enabled && !description.isEmpty() ? description
                        : "Nothing to " + name.toLowerCase(Locale.ROOT));
    }

    public void undo() {
        if (!session.canUndo()) {
            return;
        }
        session.undo();
        onMutate.run();
    }

    public void redo() {
        if (!session.canRedo()) {
            return;
        }
        session.redo();
        onMutate.run();
    }

    public void bindShortcuts(UIElement root) {
        root.addEventListener(UIEvents.VALIDATE_COMMAND, this::onValidateCommand, true);
        root.addEventListener(UIEvents.EXECUTE_COMMAND, this::onExecuteCommand);
    }

    private void onValidateCommand(UIEvent event) {
        if (claims(event)) {
            event.stopPropagation();
        }
    }

    private void onExecuteCommand(UIEvent event) {
        if (CommandEvents.UNDO.equals(event.command) && session.canUndo()) {
            undo();
        } else if (CommandEvents.REDO.equals(event.command) && session.canRedo()) {
            redo();
        }
    }

    private boolean claims(UIEvent event) {
        return CommandEvents.UNDO.equals(event.command) ? session.canUndo()
                : CommandEvents.REDO.equals(event.command) && session.canRedo();
    }
}
