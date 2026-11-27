package net.multyfora.easyponders.ui;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import dev.vfyjxf.taffy.style.AlignItems;
import dev.vfyjxf.taffy.style.FlexDirection;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CommandPalette {
    public record Command(String name, String shortcut, Runnable run) {
    }

    private static final int MAX_RESULTS = 12;

    private final List<Command> commands;
    private final UIElement backdrop = new UIElement();
    private final UIElement panel = new UIElement();
    private final TextField search = Theme.search("Type a command...", text -> refresh());
    private final ScrollerView list = Theme.styleMenu(new ScrollerView());
    private boolean open;

    public CommandPalette(List<Command> commands) {
        this.commands = commands;

        backdrop.layout(l -> {
            l.positionType(dev.vfyjxf.taffy.style.TaffyPosition.ABSOLUTE);
            l.left(0);
            l.top(0);
            l.right(0);
            l.bottom(0);
        });
        Theme.transition(backdrop, com.lowdragmc.lowdraglib2.gui.ui.style.PropertyRegistry.BACKGROUND,
                Theme.MOTION_HOVER, com.lowdragmc.lowdraglib2.math.interpolate.Eases.QUAD_OUT);
        backdrop.style(s -> s.backgroundTexture(Theme.face(0x00000000, 0x00000000, 0f)));
        backdrop.addEventListener(UIEvents.MOUSE_DOWN, e -> {
            close();
            e.stopPropagation();
        }, true);
        backdrop.setDisplay(false);

        panel.layout(l -> {
            l.flexDirection(FlexDirection.COLUMN);
            l.gapAll(Theme.GAP_SM);
            l.paddingAll(Theme.GAP_MD);
            l.width(360f);
            l.maxHeight(330f);
            l.flexShrink(0);
            l.positionType(dev.vfyjxf.taffy.style.TaffyPosition.ABSOLUTE);
            l.top(64f);
            l.left(50f);
        });
        panel.style(s -> s.backgroundTexture(Theme.panel(Theme.PANEL_BG_ALT)));
        panel.setDisplay(false);
        panel.addEventListener(UIEvents.LAYOUT_CHANGED, e -> {
            UIElement parent = panel.getParent();
            if (parent == null) {
                return;
            }
            float x = Math.max(0f, (parent.getContentWidth() - panel.getSizeWidth()) / 2f);
            if (Math.abs(panel.getPositionX() - x) >= 0.5f) {
                panel.getLayout().left(x);
            }
        }, true);
        search.layout(l -> {
            l.widthPercent(100);
            l.flexShrink(0);
        });
        search.addEventListener(UIEvents.KEY_DOWN, e -> {
            boolean ctrl = (e.modifiers & org.lwjgl.glfw.GLFW.GLFW_MOD_CONTROL) != 0;
            if (ctrl && e.keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_K) {
                close();
                e.stopPropagation();
            } else if (e.keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER
                    || e.keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER) {
                runFirst();
                e.stopPropagation();
            } else if (e.keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
                close();
                e.stopPropagation();
            }
        }, true);
        panel.addChild(search);
        list.layout(l -> {
            l.widthPercent(100);
            l.flexGrow(1);
            l.minHeight(0);
            l.flexShrink(1);
        });
        list.viewContainer.layout(l -> l.widthPercent(100));
        panel.addChild(list);
        refresh();
    }

    public UIElement panel() {
        return panel;
    }

    public UIElement backdrop() {
        return backdrop;
    }

    public boolean isOpen() {
        return open;
    }

    public void toggle() {
        if (open) {
            close();
        } else {
            open();
        }
    }

    public void open() {
        open = true;
        panel.setDisplay(true);
        backdrop.setDisplay(true);
        backdrop.style(s -> s.backgroundTexture(Theme.face(Theme.SCRIM, 0x00000000, 0f)));
        search.setText("", false);
        search.focus();
        refresh();
    }

    public void close() {
        open = false;
        panel.setDisplay(false);
        backdrop.setDisplay(false);
        backdrop.style(s -> s.backgroundTexture(Theme.face(0x00000000, 0x00000000, 0f)));
    }

    private void runFirst() {
        List<Command> matches = matches();
        if (matches.isEmpty()) {
            return;
        }
        Command first = matches.get(0);
        close();
        first.run().run();
    }

    private void refresh() {
        List<UIElement> copy = new ArrayList<>(list.viewContainer.getChildren());
        for (UIElement child : copy) {
            list.viewContainer.removeChild(child);
        }
        for (Command command : matches()) {
            UIElement row = new UIElement();
            row.layout(l -> {
                l.flexDirection(FlexDirection.ROW);
                l.alignItems(AlignItems.CENTER);
                l.gapAll(Theme.GAP_SM);
                l.widthPercent(100);
                l.height(Theme.CONTROL_HEIGHT);
                l.paddingHorizontal(Theme.GAP_SM);
                l.flexShrink(0);
            });
            Theme.fadeTexture(row,
                    Theme.face(0x00000000, 0x00000000, Theme.RADIUS_BUTTON),
                    Theme.face(Theme.alpha(Theme.WASH, 0.07f), 0x00000000, Theme.RADIUS_BUTTON));
            row.addChild(Theme.text(command.name(), Theme.TEXT_PRIMARY, 0f));
            row.addChild(Theme.spacer());
            if (command.shortcut() != null && !command.shortcut().isBlank()) {
                row.addChild(Theme.mono(command.shortcut(), Theme.TEXT_DISABLED, 0f));
            }
            row.addEventListener(UIEvents.MOUSE_UP, e -> {
                close();
                command.run().run();
            });
            list.viewContainer.addChild(row);
        }
        if (list.viewContainer.getChildren().isEmpty()) {
            list.viewContainer.addChild(Theme.muted("No command matches."));
        }
    }

    private List<Command> matches() {
        String query = search.getText() == null ? "" : search.getText().trim().toLowerCase(Locale.ROOT);
        List<Command> result = new ArrayList<>();
        for (Command command : commands) {
            if (query.isEmpty() || fuzzy(command.name().toLowerCase(Locale.ROOT), query)) {
                result.add(command);
            }
        }
        if (!query.isEmpty()) {
            result.sort((a, b) -> Integer.compare(
                    a.name().toLowerCase(Locale.ROOT).indexOf(query.substring(0, 1)),
                    b.name().toLowerCase(Locale.ROOT).indexOf(query.substring(0, 1))));
        }
        return result.size() > MAX_RESULTS ? result.subList(0, MAX_RESULTS) : result;
    }

    static boolean fuzzy(String hay, String needle) {
        int at = 0;
        for (int i = 0; i < hay.length() && at < needle.length(); i++) {
            if (hay.charAt(i) == needle.charAt(at)) {
                at++;
            }
        }
        return at == needle.length();
    }

    public TextField field() {
        return search;
    }
}
