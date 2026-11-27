package net.multyfora.easyponders.ui;

import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import dev.vfyjxf.taffy.style.AlignItems;
import dev.vfyjxf.taffy.style.FlexDirection;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static net.multyfora.easyponders.ui.Theme.tintOnHover;

public class GroupRail {
    public static final String ALL = "all";

    public record Group(String id, String label, IGuiTexture icon) {
    }

    private static final List<Group> GROUPS = List.of(
            new Group(ALL, "All", StudioIcons.of("showSection")),
            new Group("scene", "Scene", StudioIcons.of("markFinished")),
            new Group("world", "World", StudioIcons.of("setBlock")),
            new Group("entity", "Entity", StudioIcons.of("showIndependentSection")),
            new Group("create", "Create", StudioIcons.of("kineticSpeed")),
            new Group("overlay", "Overlay", StudioIcons.of("text")),
            new Group("effect", "Effect", StudioIcons.of("particles")),
            new Group("custom", "Custom", StudioIcons.of("controlsHint")),
            new Group("debug", "Debug", StudioIcons.of("debug")));

    private static final float ENTRY_HEIGHT = 40f;

    private final ScrollerView scroller = new ScrollerView();
    private final List<Button> buttons = new ArrayList<>();
    private final List<UIElement> glyphs = new ArrayList<>();
    private String selected;

    private final List<Label> captions = new ArrayList<>();

    public GroupRail(String initial, Consumer<String> onSelect) {
        this.selected = initial;
        Theme.styleScroller(scroller, Theme.PANEL_BG);
        scroller.layout(l -> {
            l.widthPercent(Theme.RAIL_WIDTH_PERCENT);
            l.minWidth(Theme.RAIL_MIN);
            l.maxWidth(Theme.RAIL_MAX);
            l.heightPercent(100);
            l.flexShrink(0);
        });
        scroller.scrollerStyle(style -> style
                .mode(com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode.VERTICAL)
                .scrollerViewMargin());
        scroller.viewContainer.layout(l -> {
            l.flexDirection(FlexDirection.COLUMN);
            l.alignItems(AlignItems.CENTER);
            l.gapAll(Theme.GAP_XS);
            l.paddingAll(Theme.GAP_XS);
        });

        for (Group group : GROUPS) {
            Button button = entry(group);
            button.setOnClick(e -> {
                select(group.id());
                onSelect.accept(group.id());
            });
            buttons.add(button);
            scroller.viewContainer.addChild(button);
        }
        scroller.viewContainer.addChild(Theme.spacer());
        select(initial);
    }

    public UIElement root() {
        return scroller;
    }

    public String selected() {
        return selected;
    }

    public void select(String id) {
        selected = id;
        for (int i = 0; i < GROUPS.size(); i++) {
            Group group = GROUPS.get(i);
            boolean active = group.id().equals(selected);
            Button button = buttons.get(i);
            int rest = active ? Theme.SELECTED : 0x00000000;
            int edge = active ? Theme.mix(Theme.ACCENT_BORDER, Theme.SELECTED, 0.25f) : 0x00000000;
            button.buttonStyle(bs -> bs
                    .baseTexture(Theme.face(rest, edge, Theme.RADIUS_BUTTON))
                    .hoverTexture(Theme.face(active ? Theme.SELECTED_HOVER : Theme.NEUTRAL_HOVER,
                            active ? edge : Theme.BORDER_SOFT, Theme.RADIUS_BUTTON))
                    .pressedTexture(Theme.face(Theme.NEUTRAL_PRESSED, edge, Theme.RADIUS_BUTTON)));
            tintOnHover(button, glyphs.get(i), glyphOf(active),
                    active ? Theme.WASH : Theme.GLOW_NEUTRAL);
            Label caption = captions.get(i);
            int captionRest = active ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED;
            caption.textStyle(ts -> ts.textColor(captionRest));
            Theme.fadeCaption(button, caption, captionRest, Theme.TEXT_PRIMARY);
        }
    }

    private Button entry(Group group) {
        Button button = Theme.button(null, null,
                group.id().equals(selected) ? Theme.Kind.SELECTED : Theme.Kind.NEUTRAL);
        button.noText();
        button.layout(l -> {
            l.widthPercent(100);
            l.height(ENTRY_HEIGHT);
            l.flexShrink(0);
            l.paddingAll(Theme.GAP_XS);
            l.justifyContent(org.appliedenergistics.yoga.YogaJustify.CENTER);
        });

        UIElement content = Theme.column(Theme.GAP_XS);
        content.layout(l -> {
            l.alignItems(AlignItems.CENTER);
            l.widthPercent(100);
        });
        UIElement glyph = Theme.iconImage(group.icon().copy(), Theme.ICON_BUTTON_GLYPH);
        glyphs.add(glyph);
        content.addChild(glyph);
        Label caption = Theme.caption(group.label(), Theme.TEXT_MUTED, Theme.RAIL_MAX - 10f);
        captions.add(caption);
        content.addChild(caption);
        button.addChild(content);
        return button;
    }

    private static int glyphOf(boolean active) {
        return active ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED;
    }

    public static String defaultGroup() {
        return ALL;
    }
}
