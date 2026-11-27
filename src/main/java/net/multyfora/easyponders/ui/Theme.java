package net.multyfora.easyponders.ui;

import com.lowdragmc.lowdraglib2.gui.texture.GuiTextureGroup;
import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.texture.Icons;
import com.lowdragmc.lowdraglib2.gui.texture.SDFRectTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Scroller;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Selector;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Toggle;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEventListener;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.style.Property;
import com.lowdragmc.lowdraglib2.gui.ui.style.PropertyRegistry;
import com.lowdragmc.lowdraglib2.gui.ui.style.animation.Transition;
import com.lowdragmc.lowdraglib2.math.interpolate.Eases;
import com.lowdragmc.lowdraglib2.math.interpolate.IEase;
import com.lowdragmc.lowdraglib2.utils.TextUtilities;
import com.lowdragmc.lowdraglib2.utils.animation.Animation;
import dev.vfyjxf.taffy.style.AlignItems;
import dev.vfyjxf.taffy.style.FlexDirection;
import dev.vfyjxf.taffy.style.FlexWrap;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Tuple;
import org.appliedenergistics.yoga.YogaJustify;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.function.Function;

public final class Theme {
    private Theme() {
    }

    public static final float GAP_XS = 2f;
    public static final float GAP_SM = 4f;
    public static final float GAP_MD = 8f;
    public static final float GAP_LG = 12f;

    public static final float RADIUS_PANEL = 5f;
    public static final float RADIUS_BUTTON = 4f;
    public static final float RADIUS_CARD = 6f;
    public static final float DEFAULT_FONT_SIZE = 9f;
    public static final float CONTROL_HEIGHT = 22f;
    public static final float FIXED_LABEL_WIDTH = 88f;
    public static final float EMPTY_STATE_GUESS = 180f;
    public static final float PANEL_PROSE_GUESS = EMPTY_STATE_GUESS;

    private static ThemePalette active = ThemePalette.defaults();

    public static int BACKDROP = ThemePalette.defaultOf("backdrop");
    public static int PANEL_BG = ThemePalette.defaultOf("panel_bg");
    public static int PANEL_BG_ALT = ThemePalette.defaultOf("panel_bg_alt");
    public static int RAISED = ThemePalette.defaultOf("raised");
    public static int INSET_BG = ThemePalette.defaultOf("inset_bg");
    public static int BORDER = ThemePalette.defaultOf("border");
    public static int BORDER_SOFT = ThemePalette.defaultOf("border_soft");
    public static int SCROLL_TRACK = ThemePalette.defaultOf("scroll_track");
    public static int SCROLL_THUMB = ThemePalette.defaultOf("scroll_thumb");

    public static int ACCENT = ThemePalette.defaultOf("accent");
    public static int ACCENT_HOVER = ThemePalette.defaultOf("accent_hover");
    public static int ACCENT_PRESSED = ThemePalette.defaultOf("accent_pressed");
    public static int ACCENT_BORDER = ThemePalette.defaultOf("accent_border");
    public static int ACCENT_SUBTLE = ThemePalette.defaultOf("accent_subtle");

    public static int RUN = ThemePalette.defaultOf("run");
    public static int RUN_HOVER = ThemePalette.defaultOf("run_hover");
    public static int RUN_PRESSED = ThemePalette.defaultOf("run_pressed");
    public static int RUN_BORDER = ThemePalette.defaultOf("run_border");

    public static int STEP_SCENE = ThemePalette.defaultOf("step_scene");
    public static int STEP_BLOCKS = ThemePalette.defaultOf("step_blocks");
    public static int STEP_TEXT = ThemePalette.defaultOf("step_text");
    public static int STEP_OVERLAY = ThemePalette.defaultOf("step_overlay");
    public static int STEP_EFFECT = ThemePalette.defaultOf("step_effect");
    public static int STEP_IDLE = ThemePalette.defaultOf("step_idle");
    public static int STEP_CAMERA = ThemePalette.defaultOf("step_camera");
    public static int STEP_DEBUG = ThemePalette.defaultOf("step_debug");
    public static int STEP_ENTITY = ThemePalette.defaultOf("step_entity");
    public static int STEP_CREATE = ThemePalette.defaultOf("step_create");
    public static int STEP_CUSTOM = ThemePalette.defaultOf("step_custom");

    public static int KEYFRAME = ThemePalette.defaultOf("keyframe");
    public static int KEYFRAME_BORDER = ThemePalette.defaultOf("keyframe_border");

    public static int OK = ThemePalette.defaultOf("ok");
    public static int WARN = ThemePalette.defaultOf("warn");
    public static int DANGER = ThemePalette.defaultOf("danger");
    public static int DANGER_HOVER = ThemePalette.defaultOf("danger_hover");
    public static int DANGER_BORDER = ThemePalette.defaultOf("danger_border");
    public static int INFO = ThemePalette.defaultOf("info");

    public static int NEUTRAL = ThemePalette.defaultOf("neutral");
    public static int NEUTRAL_HOVER = ThemePalette.defaultOf("neutral_hover");
    public static int NEUTRAL_PRESSED = ThemePalette.defaultOf("neutral_pressed");
    public static int SELECTED = ThemePalette.defaultOf("selected");
    public static int SELECTED_HOVER = ThemePalette.defaultOf("selected_hover");
    public static int SELECTED_BORDER = ThemePalette.defaultOf("selected_border");
    public static int DISABLED = ThemePalette.defaultOf("disabled");
    public static int DISABLED_BORDER = ThemePalette.defaultOf("disabled_border");

    public static int TEXT_PRIMARY = ThemePalette.defaultOf("text_primary");
    public static int TEXT_SECONDARY = ThemePalette.defaultOf("text_secondary");
    public static int TEXT_MUTED = ThemePalette.defaultOf("text_muted");
    public static int TEXT_DISABLED = ThemePalette.defaultOf("text_disabled");
    public static int TEXT_ON_ACCENT = ThemePalette.defaultOf("text_on_accent");

    public static int GLOW_NEUTRAL = ThemePalette.defaultOf("glow_neutral");
    public static int WASH = ThemePalette.defaultOf("wash");
    public static int GLYPH = ThemePalette.defaultOf("glyph");

    public static int SCRIM = ThemePalette.defaultOf("scrim");
    public static int SCRIM_DIALOG = ThemePalette.defaultOf("scrim_dialog");

    public static int AXIS_X = ThemePalette.defaultOf("axis_x");
    public static int AXIS_Y = ThemePalette.defaultOf("axis_y");
    public static int AXIS_Z = ThemePalette.defaultOf("axis_z");

    public static ThemePalette palette() {
        return active;
    }

    public static void apply(ThemePalette palette) {
        if (palette == null) {
            return;
        }
        active = palette;
        BACKDROP = palette.get("backdrop");
        PANEL_BG = palette.get("panel_bg");
        PANEL_BG_ALT = palette.get("panel_bg_alt");
        RAISED = palette.get("raised");
        INSET_BG = palette.get("inset_bg");
        BORDER = palette.get("border");
        BORDER_SOFT = palette.get("border_soft");
        SCROLL_TRACK = palette.get("scroll_track");
        SCROLL_THUMB = palette.get("scroll_thumb");
        ACCENT = palette.get("accent");
        ACCENT_HOVER = palette.get("accent_hover");
        ACCENT_PRESSED = palette.get("accent_pressed");
        ACCENT_BORDER = palette.get("accent_border");
        ACCENT_SUBTLE = palette.get("accent_subtle");
        RUN = palette.get("run");
        RUN_HOVER = palette.get("run_hover");
        RUN_PRESSED = palette.get("run_pressed");
        RUN_BORDER = palette.get("run_border");
        STEP_SCENE = palette.get("step_scene");
        STEP_BLOCKS = palette.get("step_blocks");
        STEP_TEXT = palette.get("step_text");
        STEP_OVERLAY = palette.get("step_overlay");
        STEP_EFFECT = palette.get("step_effect");
        STEP_IDLE = palette.get("step_idle");
        STEP_CAMERA = palette.get("step_camera");
        STEP_DEBUG = palette.get("step_debug");
        STEP_ENTITY = palette.get("step_entity");
        STEP_CREATE = palette.get("step_create");
        STEP_CUSTOM = palette.get("step_custom");
        KEYFRAME = palette.get("keyframe");
        KEYFRAME_BORDER = palette.get("keyframe_border");
        OK = palette.get("ok");
        WARN = palette.get("warn");
        DANGER = palette.get("danger");
        DANGER_HOVER = palette.get("danger_hover");
        DANGER_BORDER = palette.get("danger_border");
        INFO = palette.get("info");
        NEUTRAL = palette.get("neutral");
        NEUTRAL_HOVER = palette.get("neutral_hover");
        NEUTRAL_PRESSED = palette.get("neutral_pressed");
        SELECTED = palette.get("selected");
        SELECTED_HOVER = palette.get("selected_hover");
        SELECTED_BORDER = palette.get("selected_border");
        DISABLED = palette.get("disabled");
        DISABLED_BORDER = palette.get("disabled_border");
        TEXT_PRIMARY = palette.get("text_primary");
        TEXT_SECONDARY = palette.get("text_secondary");
        TEXT_MUTED = palette.get("text_muted");
        TEXT_DISABLED = palette.get("text_disabled");
        TEXT_ON_ACCENT = palette.get("text_on_accent");
        GLOW_NEUTRAL = palette.get("glow_neutral");
        WASH = palette.get("wash");
        GLYPH = palette.get("glyph");
        AXIS_X = palette.get("axis_x");
        AXIS_Y = palette.get("axis_y");
        AXIS_Z = palette.get("axis_z");
        SCRIM = palette.get("scrim");
        SCRIM_DIALOG = palette.get("scrim_dialog");
    }

    public static void resetPalette() {
        apply(ThemePalette.defaults());
    }

    public static final float MOTION_PRESS = 0.06f;
    public static final float MOTION_HOVER = 0.11f;
    public static final float MOTION_TRAVEL = 0.17f;

    public static final float RAIL_WIDTH_PERCENT = 5f;
    public static final float RAIL_MIN = 46f;
    public static final float RAIL_MAX = 60f;
    public static final float PALETTE_WIDTH_PERCENT = 19f;
    public static final float PALETTE_MIN = 190f;
    public static final float PALETTE_MAX = 300f;
    public static final float SIDE_WIDTH_PERCENT = 19f;
    public static final float SIDE_MIN = 212f;
    public static final float SIDE_MAX = 268f;

    public static final float ROW_HEIGHT = 34f;
    public static final float ROW_ICON = 20f;
    public static final float ROW_TEXT_WIDTH = 128f;

    public static final float ICON_BUTTON_SIZE = 26f;
    public static final float ICON_BUTTON_GLYPH = 16f;
    public static final float DISCLOSURE_GLYPH = 8f;

    public static final float BAR_HEIGHT = 36f;

    public static IGuiTexture panel(int bg) {
        return panel(bg, BORDER);
    }

    public static IGuiTexture panel(int bg, int border) {
        return face(bg, border, RADIUS_PANEL);
    }

    public static IGuiTexture panelSoft(int bg) {
        return face(bg, BORDER_SOFT, RADIUS_PANEL);
    }

    public static IGuiTexture card(int bg, int border) {
        return face(bg, border, RADIUS_CARD);
    }

    public static IGuiTexture rect(int color) {
        return SDFRectTexture.of(color).setRadius(0f);
    }

    public static IGuiTexture plate(int bg, int border, float radius) {
        return face(bg, border, radius);
    }

    public static IGuiTexture face(int bg, int border, float radius) {
        return SDFRectTexture.of(bg).setRadius(radius).setStroke(1f).setBorderColor(border);
    }

    public static <T extends UIElement> T withPanel(T element, int bg) {
        element.style(s -> s.backgroundTexture(panel(bg)));
        return element;
    }

    public static IGuiTexture stage() {
        return face(mix(PANEL_BG_ALT, GLOW_NEUTRAL, 0.15f), BORDER_SOFT, RADIUS_PANEL);
    }

    public static <T extends UIElement> T withInset(T element) {
        element.style(s -> s.backgroundTexture(panelSoft(INSET_BG)));
        return element;
    }

    public static final float WHEEL_MIN = 28f;
    public static final float WHEEL_MAX = 40f;

    public static ScrollerView styleScroller(ScrollerView scroller, int background) {
        if (scroller == null) {
            return null;
        }
        scroller.style(s -> s.backgroundTexture(panel(background)));
        scroller.viewPort(viewPort -> {
            viewPort.style(s -> s.backgroundTexture(IGuiTexture.EMPTY));
            viewPort.layout(l -> l.paddingAll(0));
        });
        scroller.verticalContainer.layout(l -> {
            l.widthPercent(100);
            l.minWidth(0);
        });
        scroller.viewPort.layout(l -> l.widthPercent(100));
        UIElement wrapper = scroller.viewContainer.getParent();
        if (wrapper != null) {
            wrapper.layout(l -> {
                l.widthPercent(100);
                l.minWidth(0);
            });
        }
        scroller.viewContainer.layout(l -> {
            l.widthPercent(100);
            l.minWidth(0);
            l.alignItems(AlignItems.STRETCH);
        });
        for (Scroller bar : new Scroller[]{scroller.verticalScroller, scroller.horizontalScroller}) {
            styleScrollbar(bar, bar == scroller.verticalScroller);
        }
        scroller.scrollerStyle(style -> style.minScrollPixel(WHEEL_MIN).maxScrollPixel(WHEEL_MAX));
        return scroller;
    }

    private static void styleScrollbar(Scroller scroller, boolean vertical) {
        scroller.scrollContainer.style(s -> s.backgroundTexture(rect(SCROLL_TRACK)));
        scroller.scrollBar.buttonStyle(bs -> bs
                .baseTexture(rounded(SCROLL_THUMB, mix(BORDER, GLOW_NEUTRAL, 0.5f)))
                .hoverTexture(rounded(mix(SCROLL_THUMB, GLOW_NEUTRAL, 0.25f),
                        mix(BORDER, GLOW_NEUTRAL, 0.7f)))
                .pressedTexture(rounded(mix(SCROLL_THUMB, GLOW_NEUTRAL, 0.45f),
                        mix(BORDER, GLOW_NEUTRAL, 0.6f))));
        arrow(scroller, vertical, true);
        arrow(scroller, vertical, false);
    }

    private static void arrow(Scroller scroller, boolean vertical, boolean head) {
        IGuiTexture sprite = vertical
                ? (head ? Icons.UP_ARROW_NO_BAR_S : Icons.DOWN_ARROW_NO_BAR_S)
                : (head ? Icons.LEFT_ARROW_NO_BAR_S : Icons.RIGHT_ARROW_NO_BAR_S);
        Button button = head ? scroller.headButton : scroller.tailButton;
        button.buttonStyle(bs -> bs
                .baseTexture(sprite.copy().setColor(TEXT_MUTED))
                .hoverTexture(sprite.copy().setColor(TEXT_PRIMARY))
                .pressedTexture(sprite.copy().setColor(TEXT_PRIMARY)));
    }

    public static ScrollerView styleStrip(ScrollerView scroller, int background, float height) {
        styleScroller(scroller, background);
        scroller.layout(l -> {
            l.flexGrow(1);
            l.flexShrink(1);
            l.minWidth(0);
            l.height(height);
        });
        scroller.scrollerStyle(style -> style
                .mode(com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode.HORIZONTAL)
                .scrollerViewMargin());
        scroller.viewContainer.layout(l -> {
            l.flexDirection(FlexDirection.ROW);
            l.alignItems(AlignItems.CENTER);
            l.gapAll(GAP_SM);
            l.paddingAll(GAP_XS);
        });
        return scroller;
    }

    public static <T extends UIElement> T transition(T element, Property<?> property, float seconds, IEase ease) {
        Map<Property<?>, Animation> merged = new LinkedHashMap<>();
        Transition existing = element.getStyle().getInline(PropertyRegistry.TRANSITION);
        if (existing != null) {
            merged.putAll(existing.animations());
        }
        merged.put(property, new Animation(seconds, 0f, ease));
        element.style(s -> s.transition(new Transition(merged)));
        return element;
    }

    private static final Map<String, Set<UIElement>> WIRED = new WeakHashMap<>();

    private static final Map<UIElement, int[]> CAPTION_COLORS = new WeakHashMap<>();
    private static final Map<UIElement, int[]> TINT_COLORS = new WeakHashMap<>();
    private static final Map<UIElement, IGuiTexture[]> TEXTURE_COLORS = new WeakHashMap<>();

    private static boolean firstTime(UIElement owner, String kind) {
        return WIRED.computeIfAbsent(kind, key -> Collections.newSetFromMap(new WeakHashMap<>()))
                .add(owner);
    }

    public static <T extends UIElement> T fadeCaption(T owner, TextElement caption, int resting, int hover) {
        if (caption == null || resting == hover) {
            return owner;
        }
        transition(caption, PropertyRegistry.TEXT_COLOR, MOTION_HOVER, Eases.QUAD_OUT);
        int[] colors = CAPTION_COLORS.computeIfAbsent(owner, key -> new int[2]);
        colors[0] = resting;
        colors[1] = hover;
        if (!firstTime(owner, "caption")) {
            return owner;
        }
        owner.addEventListener(UIEvents.MOUSE_ENTER, e -> caption.textStyle(ts -> ts.textColor(colors[1])), true);
        owner.addEventListener(UIEvents.MOUSE_LEAVE, e -> caption.textStyle(ts -> ts.textColor(colors[0])), true);
        return owner;
    }

    public static <T extends UIElement> T fadeTexture(T owner, IGuiTexture resting, IGuiTexture hover) {
        return fadeTexture(owner, owner, resting, hover);
    }

    public static <T extends UIElement> T fadeTexture(T trigger, UIElement surface,
                                                     IGuiTexture resting, IGuiTexture hover) {
        if (surface == null || resting == hover) {
            return trigger;
        }
        transition(surface, PropertyRegistry.BACKGROUND, MOTION_HOVER, Eases.QUAD_OUT);
        surface.style(s -> s.backgroundTexture(resting));
        IGuiTexture[] textures = TEXTURE_COLORS.computeIfAbsent(trigger, key -> new IGuiTexture[2]);
        textures[0] = resting;
        textures[1] = hover;
        if (!firstTime(trigger, "texture")) {
            return trigger;
        }
        trigger.addEventListener(UIEvents.MOUSE_ENTER, e -> surface.style(s -> s.backgroundTexture(textures[1])), true);
        trigger.addEventListener(UIEvents.MOUSE_LEAVE, e -> surface.style(s -> s.backgroundTexture(textures[0])), true);
        return trigger;
    }

    public static <T extends UIElement> T tintOnHover(T owner, UIElement glyph, int resting, int hover) {
        if (glyph == null || resting == hover) {
            return owner;
        }
        transition(glyph, PropertyRegistry.COLOR, MOTION_HOVER, Eases.QUAD_OUT);
        glyph.style(s -> s.color(resting));
        int[] colors = TINT_COLORS.computeIfAbsent(owner, key -> new int[2]);
        colors[0] = resting;
        colors[1] = hover;
        if (!firstTime(owner, "tint")) {
            return owner;
        }
        owner.addEventListener(UIEvents.MOUSE_ENTER, e -> glyph.style(s -> s.color(colors[1])), true);
        owner.addEventListener(UIEvents.MOUSE_LEAVE, e -> glyph.style(s -> s.color(colors[0])), true);
        return owner;
    }

    public static int alpha(int color, float factor) {
        int a = Math.round(Math.max(0f, Math.min(1f, factor)) * 255f);
        return (a << 24) | (color & 0x00FFFFFF);
    }

    public static int mix(int from, int to, float t) {
        float k = Math.max(0f, Math.min(1f, t));
        int a = Math.round(((from >>> 24) & 0xFF) + (((to >>> 24) & 0xFF) - ((from >>> 24) & 0xFF)) * k);
        int r = Math.round(((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * k);
        int g = Math.round(((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * k);
        int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * k);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static IGuiTexture ring(float radius, int color, float width) {
        return SDFRectTexture.of(0x00000000)
                .setRadius(radius)
                .setStroke(Math.max(0.5f, width))
                .setBorderColor(color);
    }

    public enum Kind {
        PRIMARY, RUN, NEUTRAL, SELECTED, DISABLED, DANGER, DANGER_QUIET, GHOST
    }

    private static int glyphOf(Kind kind) {
        return switch (kind) {
            case PRIMARY, RUN, DANGER -> TEXT_ON_ACCENT;
            default -> GLYPH;
        };
    }

    public static Button button(String text, UIEventListener onClick, Kind kind) {
        Button button = new Button();
        if (text != null) {
            button.setText(text);
        }
        if (onClick != null) {
            button.setOnClick(onClick);
        }
        style(button, kind);
        return button;
    }

    public static Button button(String text, IGuiTexture icon, UIEventListener onClick, Kind kind) {
        Button button = button(text, onClick, kind);
        if (icon != null) {
            leadGlyph(button, icon.copy().setColor(glyphOf(kind)));
        }
        return button;
    }

    private static UIElement leadGlyph(Button button, IGuiTexture icon) {
        button.addPreIcon(icon);
        UIElement glyph = button.getChildren().get(0);
        glyph.layout(l -> {
            l.width(ICON_BUTTON_GLYPH);
            l.height(ICON_BUTTON_GLYPH);
            l.flexShrink(0);
        });
        button.layout(l -> {
            l.alignItems(AlignItems.CENTER);
            l.gapAll(GAP_XS);
        });
        return glyph;
    }

    public static UIElement chip(String text, int color) {
        UIElement chip = row(GAP_XS, AlignItems.CENTER, mono(text, color, 0f));
        chip.layout(l -> {
            l.paddingHorizontal(GAP_MD);
            l.paddingVertical(GAP_XS);
            l.height(CONTROL_HEIGHT);
            l.flexShrink(0);
        });
        chip.style(s -> s.backgroundTexture(plate(INSET_BG, BORDER_SOFT, RADIUS_BUTTON)));
        return chip;
    }

    public static Button iconButton(IGuiTexture icon, UIEventListener onClick, Kind kind) {
        return iconButton(icon, ICON_BUTTON_GLYPH, onClick, kind);
    }

    public static Button iconButton(IGuiTexture icon, float glyphSize, UIEventListener onClick, Kind kind) {
        Button button = button(null, onClick, kind);
        button.noText();
        button.addPreIcon(icon.copy().setColor(glyphOf(kind)));
        button.layout(l -> {
            l.width(ICON_BUTTON_SIZE);
            l.height(ICON_BUTTON_SIZE);
            l.flexShrink(0);
            l.alignItems(AlignItems.CENTER);
            l.paddingHorizontal(0f);
            l.paddingVertical(0f);
        });
        UIElement glyph = button.getChildren().get(0);
        glyph.layout(l -> {
            l.width(glyphSize);
            l.height(glyphSize);
            l.flexShrink(0);
        });
        if (kind == Kind.NEUTRAL || kind == Kind.GHOST) {
            tintOnHover(button, glyph, TEXT_SECONDARY, TEXT_PRIMARY);
        }
        return button;
    }

    public static void style(Button button, Kind kind) {
        paint(button, kind);
        button.layout(l -> {
            l.paddingHorizontal(GAP_MD);
            l.height(CONTROL_HEIGHT);
            l.flexShrink(0);
        });
    }

    public static void setEnabled(Button button, boolean enabled, Kind kind) {
        paint(button, enabled ? kind : Kind.DISABLED);
    }

    public static com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture dragGhost() {
        return card(mix(PANEL_BG_ALT, BACKDROP, 0.45f), mix(BORDER, ACCENT, 0.35f));
    }

    public static com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture dragGhost(String label) {
        return GuiTextureGroup.of(
                card(alpha(RAISED, 0.94f), mix(BORDER, ACCENT, 0.6f)),
                new com.lowdragmc.lowdraglib2.gui.texture.TextTexture(label, TEXT_PRIMARY).setDropShadow(false));
    }

    public static UIElement menuItem(com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture icon,
                                    String text, boolean enabled, UIEventListener onClick) {
        return menuItem(icon, text, onClick, enabled, Kind.NEUTRAL);
    }

    public static UIElement menuItem(com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture icon,
                                    String text, UIEventListener onClick, boolean enabled, Kind kind) {
        Button button = button(text, enabled ? onClick : null,
                enabled ? kind : Kind.DISABLED);
        boolean danger = enabled && kind == Kind.DANGER_QUIET;
        UIElement glyph = icon == null ? null : leadGlyph(button, !enabled ? icon.copy().setColor(TEXT_DISABLED)
                : danger ? icon.copy().setColor(DANGER) : icon.copy());
        button.layout(l -> {
            l.widthPercent(100);
            l.height(CONTROL_HEIGHT);
            l.flexShrink(0);
            l.justifyContent(org.appliedenergistics.yoga.YogaJustify.FLEX_START);
            l.paddingLeft(GAP_SM);
        });
        if (enabled && !danger && glyph != null) {
            tintOnHover(button, glyph, TEXT_SECONDARY, TEXT_PRIMARY);
        }
        return button;
    }

    public static ScrollerView styleMenu(ScrollerView menu) {
        styleScroller(menu, RAISED);
        menu.style(s -> s.backgroundTexture(panel(RAISED, mix(BORDER, GLOW_NEUTRAL, 0.35f))));
        menu.viewContainer.layout(l -> {
            l.flexDirection(FlexDirection.COLUMN);
            l.gapAll(GAP_XS);
            l.paddingAll(GAP_SM);
        });
        return menu;
    }

    public static UIElement menuHeading(String text) {
        UIElement wrap = column(GAP_XS, text(text, TEXT_MUTED, 0f));
        wrap.layout(l -> {
            l.widthPercent(100);
            l.paddingTop(GAP_SM);
            l.paddingLeft(GAP_SM);
        });
        return wrap;
    }

    public static UIElement disclosure(boolean open) {
        return iconImage((open ? Icons.DOWN : Icons.RIGHT).copy().setColor(TEXT_MUTED), DISCLOSURE_GLYPH);
    }

    private static void paint(Button button, Kind kind) {
        int base;
        int hover;
        int pressed;
        int border;
        int foreground;
        switch (kind) {
            case PRIMARY -> {
                base = ACCENT;
                hover = ACCENT_HOVER;
                pressed = ACCENT_PRESSED;
                border = ACCENT_BORDER;
                foreground = TEXT_ON_ACCENT;
            }
            case RUN -> {
                base = RUN;
                hover = RUN_HOVER;
                pressed = RUN_PRESSED;
                border = RUN_BORDER;
                foreground = TEXT_ON_ACCENT;
            }
            case SELECTED -> {
                base = SELECTED;
                hover = SELECTED_HOVER;
                pressed = SELECTED;
                border = SELECTED_BORDER;
                foreground = TEXT_PRIMARY;
            }
            case DANGER -> {
                base = DANGER;
                hover = DANGER_HOVER;
                pressed = DANGER_BORDER;
                border = DANGER_BORDER;
                foreground = TEXT_ON_ACCENT;
            }
            case DANGER_QUIET -> {
                base = NEUTRAL;
                hover = mix(NEUTRAL_HOVER, DANGER, 0.18f);
                pressed = NEUTRAL_PRESSED;
                border = mix(BORDER, DANGER_BORDER, 0.55f);
                foreground = DANGER;
            }
            case DISABLED -> {
                base = DISABLED;
                hover = DISABLED;
                pressed = DISABLED;
                border = DISABLED_BORDER;
                foreground = TEXT_DISABLED;
            }
            case GHOST -> {
                base = 0x00000000;
                hover = NEUTRAL_HOVER;
                pressed = NEUTRAL_PRESSED;
                border = 0x00000000;
                foreground = TEXT_SECONDARY;
            }
            default -> {
                base = NEUTRAL;
                hover = NEUTRAL_HOVER;
                pressed = NEUTRAL_PRESSED;
                border = BORDER;
                foreground = TEXT_PRIMARY;
            }
        }
        int hoverBorder = kind == Kind.NEUTRAL || kind == Kind.GHOST
                ? mix(border, GLOW_NEUTRAL, 0.45f)
                : border;
        button.buttonStyle(bs -> bs
                .baseTexture(rounded(base, border))
                .hoverTexture(rounded(hover, hoverBorder))
                .pressedTexture(rounded(pressed, hoverBorder)));
        button.textStyle(ts -> ts.textColor(foreground).textShadow(false)
                .textAlignVertical(VERTICAL_CENTER));
    }

    public static IGuiTexture rounded(int color, int border) {
        return SDFRectTexture.of(color).setRadius(RADIUS_BUTTON).setStroke(1f).setBorderColor(border);
    }

    public static IGuiTexture keyframeBar() {
        return SDFRectTexture.of(KEYFRAME).setRadius(1.5f);
    }

    public static Button menuButton(UIEventListener onClick) {
        Button button = button(null, onClick, Kind.NEUTRAL);
        button.noText();
        button.layout(l -> {
            l.width(ICON_BUTTON_SIZE);
            l.height(ICON_BUTTON_SIZE);
            l.flexShrink(0);
        });
        UIElement bars = column(GAP_XS);
        bars.layout(l -> {
            l.alignItems(AlignItems.CENTER);
            l.justifyContent(YogaJustify.CENTER);
            l.widthPercent(100);
            l.heightPercent(100);
        });
        for (int i = 0; i < 3; i++) {
            UIElement bar = new UIElement();
            bar.style(s -> s.backgroundTexture(rect(TEXT_SECONDARY)));
            bar.layout(l -> {
                l.width(13);
                l.height(2);
            });
            bars.addChild(bar);
        }
        button.addChild(bars);
        return button;
    }

    private static final com.lowdragmc.lowdraglib2.gui.ui.data.Vertical VERTICAL_CENTER =
            com.lowdragmc.lowdraglib2.gui.ui.data.Vertical.CENTER;

    public static final ResourceLocation FONT_UI = null;
    public static final ResourceLocation FONT_UI_MEDIUM = null;
    public static final ResourceLocation FONT_UI_SEMIBOLD = null;
    public static final ResourceLocation FONT_MONO = null;

    public static Label text(String text, int color, float fontSize) {
        return label(text, color, fontSize, true, FONT_UI);
    }

    public static Label text(String text, int color) {
        return label(text, color, 0f, true, FONT_UI);
    }

    public static Label pixel(String text, int color, float fontSize) {
        return label(text, color, fontSize, true, null);
    }

    public static Label mono(String text, int color, float fontSize) {
        return label(text, color, fontSize, true, FONT_MONO);
    }

    private static Label label(String text, int color, float fontSize, boolean adaptive) {
        return label(text, color, fontSize, adaptive, FONT_UI);
    }

    private static Label label(String text, int color, float fontSize, boolean adaptive,
                               ResourceLocation font) {
        Label label = new Label();
        label.setText(Component.literal(text));
        float size = fontSize > 0f ? fontSize : DEFAULT_FONT_SIZE;
        label.textStyle(ts -> {
            ts.textColor(color);
            ts.textShadow(false).textAlignVertical(com.lowdragmc.lowdraglib2.gui.ui.data.Vertical.CENTER);
            if (font != null) {
                ts.font(font);
            }
            if (fontSize > 0f) {
                ts.fontSize(fontSize);
            }
            if (adaptive) {
                ts.adaptiveWidth(true);
            }
        });
        label.layout(l -> {
            l.flexShrink(0);
            l.height(size + 4f);
        });
        return label;
    }

    public static Label paragraph(String text, int color) {
        return paragraph(text, color, Horizontal.LEFT);
    }

    public static UIElement wrappedLines(List<String> lines, int color, Horizontal align, float wrapWidth) {
        UIElement block = new UIElement();
        block.layout(l -> {
            l.flexDirection(FlexDirection.COLUMN);
            l.alignItems(align == Horizontal.CENTER ? AlignItems.CENTER : AlignItems.STRETCH);
            l.gapAll(GAP_XS);
            l.flexShrink(0);
        });
        for (String line : lines) {
            block.addChild(caption(line, color, wrapWidth, align));
        }
        return block;
    }

    public static UIElement responsive(String text, int color, Horizontal align, float guess) {
        return responsive(text, color, align, guess, null, 0, Horizontal.LEFT, 0f);
    }

    public static UIElement responsivePair(String title, int titleColor, String detail,
                                           int detailColor, float guess) {
        return responsive(title, titleColor, Horizontal.LEFT, guess,
                detail, detailColor, Horizontal.LEFT, 0f);
    }

    private static UIElement responsive(String text, int color, Horizontal align, float guess,
                                        String second, int secondColor, Horizontal secondAlign,
                                        float secondGap) {
        UIElement box = new UIElement();
        box.layout(l -> {
            l.flexDirection(FlexDirection.COLUMN);
            l.alignItems(align == Horizontal.CENTER ? AlignItems.CENTER : AlignItems.STRETCH);
            l.gapAll(second == null ? 0f : GAP_XS);
            l.widthPercent(100);
            l.flexShrink(0);
        });
        float[] laidOut = {0f};
        Runnable[] rebuild = {() -> {
        }};
        rebuild[0] = () -> {
            float measured = box.getContentWidth();
            if (measured <= 1f) {
                if (laidOut[0] > 0f) {
                    return;
                }
                measured = guess;
            } else if (Math.abs(measured - laidOut[0]) < 0.5f) {
                return;
            }
            laidOut[0] = measured;
            List<UIElement> lines = new ArrayList<>();
            lines.add(wrappedLines(greedy(text, measured), color, align, measured));
            if (second != null && !second.isBlank()) {
                if (secondGap > 0f) {
                    UIElement gap = new UIElement();
                    gap.layout(l -> l.height(secondGap).flexShrink(0));
                    lines.add(gap);
                }
                lines.add(wrappedLines(greedy(second, measured), secondColor, secondAlign, measured));
            }
            replace(box, lines);
        };
        box.addEventListener(UIEvents.LAYOUT_CHANGED, event -> rebuild[0].run(), true);
        rebuild[0].run();
        return box;
    }

    public static List<String> greedy(String text, float maxWidth) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isBlank() || maxWidth <= 0f) {
            lines.add(text == null ? "" : text);
            return lines;
        }
        StringBuilder line = new StringBuilder();
        for (String word : text.trim().split("\\s+")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && textWidth(candidate) > maxWidth) {
                lines.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(candidate);
            }
        }
        if (!line.isEmpty()) {
            lines.add(line.toString());
        }
        return lines;
    }

    private static void replace(UIElement parent, List<UIElement> children) {
        for (UIElement child : new ArrayList<>(parent.getChildren())) {
            parent.removeChild(child);
        }
        for (UIElement child : children) {
            parent.addChild(child);
        }
    }

    public static Label paragraph(String text, int color, Horizontal align) {
        Label label = new Label();
        label.setText(Component.literal(text));
        label.textStyle(ts -> ts.textColor(color).textShadow(false).textAlignVertical(com.lowdragmc.lowdraglib2.gui.ui.data.Vertical.CENTER)
                .textWrap(TextWrap.WRAP)
                .textAlignHorizontal(align)
                .adaptiveHeight(true));
        label.layout(l -> {
            l.alignSelf(AlignItems.STRETCH);
            l.flexShrink(0);
            l.heightAuto();
        });
        return label;
    }

    public static Label secondary(String text) {
        return text(text, TEXT_SECONDARY, 0f);
    }

    public static Label muted(String text) {
        return text(text, TEXT_MUTED, 0f);
    }

    public static Label label(String text) {
        return text(text, TEXT_PRIMARY, 0f);
    }

    public static Label heading(String text) {
        return pixel(text, TEXT_PRIMARY, 10f);
    }

    public static Label title(String text) {
        return pixel(text, TEXT_PRIMARY, 11f);
    }

    public static UIElement wordmark(float fontSize) {
        UIElement mark = row(3f, AlignItems.CENTER,
                pixel("Easy Ponder", TEXT_PRIMARY, fontSize),
                pixel("Studio", ACCENT, fontSize));
        mark.layout(l -> l.flexShrink(0));
        return mark;
    }

    public static Label accent(String text) {
        return text(text, ACCENT, 0f);
    }

    public static Label ok(String text) {
        return text(text, OK, 0f);
    }

    public static Label warn(String text) {
        return text(text, WARN, 0f);
    }

    public static Label error(String text) {
        return text(text, DANGER, 0f);
    }

    public static Label info(String text) {
        return text(text, INFO, 0f);
    }

    public static int colorOf(EditorSession.Severity severity) {
        return switch (severity) {
            case SUCCESS -> OK;
            case WARN -> WARN;
            case ERROR -> DANGER;
            case INFO -> INFO;
        };
    }

    public static Label caption(String text, int color, float width) {
        return caption(text, color, width, Horizontal.CENTER);
    }

    public static Label caption(String text, int color, float width, Horizontal align) {
        return caption(text, color, width, align, FONT_UI, DEFAULT_FONT_SIZE);
    }

    public static Label monoCaption(String text, int color, float width, Horizontal align) {
        return caption(text, color, width, align, FONT_MONO, DEFAULT_FONT_SIZE);
    }

    public static Label caption(String text, int color, float width, Horizontal align,
                                ResourceLocation font, float fontSize) {
        Label label = new Label();
        label.setText(Component.literal(text));
        label.textStyle(ts -> {
            ts.textColor(color);
            ts.textShadow(false).textAlignVertical(com.lowdragmc.lowdraglib2.gui.ui.data.Vertical.CENTER);
            ts.textAlignHorizontal(align);
            if (font != null) {
                ts.font(font);
            }
            if (fontSize > 0f) {
                ts.fontSize(fontSize);
            }
        });
        label.layout(l -> {
            l.width(width);
            l.flexShrink(0);
            l.height((fontSize > 0f ? fontSize : DEFAULT_FONT_SIZE) + 4f);
        });
        label.setOverflowVisible(false);
        return label;
    }

    public static Label fieldLabel(String text) {
        String fitted = fitToWidth(text, FIXED_LABEL_WIDTH);
        Label label = label(fitted, TEXT_MUTED, 0f, false);
        label.layout(l -> {
            l.width(FIXED_LABEL_WIDTH);
            l.flexShrink(0);
        });
        if (!fitted.equals(text)) {
            tooltip(label, text);
        }
        return label;
    }

    public static Label inlineLabel(String text) {
        Label label = text(text, TEXT_MUTED, 0f);
        label.layout(l -> l.flexShrink(0));
        return label;
    }

    public static void styleField(TextField field) {
        styleField(field, null);
    }

    public static void styleField(TextField field, ResourceLocation valueFont) {
        field.style(s -> s.backgroundTexture(well(INSET_BG, BORDER)));
        field.textFieldStyle(fs -> {
            fs.textColor(TEXT_PRIMARY)
                    .textShadow(false)
                    .cursorColor(ACCENT)
                    .focusOverlay(SDFRectTexture.of(0x00000000).setRadius(RADIUS_BUTTON)
                            .setStroke(1.5f).setBorderColor(ACCENT));
            if (valueFont != null) {
                fs.font(valueFont);
            }
        });
        fadeTexture(field, well(INSET_BG, BORDER),
                well(INSET_BG, mix(BORDER, ACCENT, 0.55f)));
    }

    public static TextField field(String initial) {
        TextField field = new TextField();
        field.textFieldStyle(fs -> fs.placeholder(Component.empty()));
        field.setText(initial == null ? "" : initial, false);
        field.layout(l -> {
            l.flexGrow(1);
            l.minWidth(0);
            l.height(CONTROL_HEIGHT);
        });
        styleField(field);
        return field;
    }

    public static TextField search(String placeholder, Consumer<String> onChange) {
        TextField field = new TextField();
        field.textFieldStyle(fs -> fs.placeholder(Component.literal(placeholder)));
        field.layout(l -> {
            l.flexGrow(1);
            l.minWidth(0);
            l.height(CONTROL_HEIGHT);
        });
        styleField(field);
        field.setTextResponder(onChange);
        return field;
    }

    public static <T> Selector<T> dropdown(List<T> candidates, T selected, Function<T, String> naming,
                                           Consumer<T> onChange) {
        return dropdown(candidates, selected, naming, onChange, 0f);
    }

    public static final float FORM_DROPDOWN_TEXT = SIDE_MIN - FIXED_LABEL_WIDTH - GAP_MD * 5f - 14f;

    public static <T> Selector<T> dropdown(List<T> candidates, T selected, Function<T, String> naming,
                                           Consumer<T> onChange, float maxTextWidth) {
        Selector<T> selector = new Selector<>();
        selector.setCandidates(candidates);
        selector.setSelected(selected, false);
        selector.setCandidateUIProvider(candidate -> {
            String name = nameOf(naming, candidate);
            return label(maxTextWidth > 0f ? fitToWidth(name, maxTextWidth) : name, TEXT_PRIMARY, 0f, true);
        });
        selector.setOnValueChanged(value -> {
            if (value != null) {
                onChange.accept(value);
            }
        });
        selector.layout(l -> {
            l.flexGrow(1);
            l.minWidth(0);
            l.height(CONTROL_HEIGHT);
        });
        selector.style(s -> s.backgroundTexture(well(INSET_BG, BORDER)));
        fadeTexture(selector, well(INSET_BG, BORDER),
                well(INSET_BG, mix(BORDER, ACCENT, 0.55f)));
        selector.dialog.style(s -> s.backgroundTexture(panel(RAISED)));
        selector.selectorStyle(style -> style
                .scrollerViewHeight(160f)
                .maxItemCount(12));
        styleScroller(selector.scrollerView, RAISED);
        selector.scrollerView.viewPort.layout(l -> l.paddingAll(GAP_XS));
        return selector;
    }

    private static <T> String nameOf(Function<T, String> naming, T candidate) {
        if (candidate == null) {
            return "-";
        }
        String text = naming.apply(candidate);
        return text == null || text.isEmpty() ? "-" : text;
    }

    public static Toggle toggle(boolean initial, it.unimi.dsi.fastutil.booleans.BooleanConsumer onChange) {
        Toggle toggle = new Toggle();
        toggle.noText();
        toggle.setOn(initial, false);
        toggle.setOnToggleChanged(onChange);
        toggle.layout(l -> {
            l.height(CONTROL_HEIGHT);
            l.flexShrink(0);
        });
        toggle.toggleStyle(style -> style
                .baseTexture(well(INSET_BG, BORDER))
                .hoverTexture(well(INSET_BG, mix(BORDER, ACCENT, 0.55f)))
                .unmarkTexture(IGuiTexture.EMPTY)
                .markTexture(Icons.CHECK_SPRITE.copy().setColor(ACCENT)));
        return toggle;
    }

    private static IGuiTexture well(int bg, int border) {
        return SDFRectTexture.of(bg).setRadius(RADIUS_BUTTON).setStroke(1f).setBorderColor(border);
    }

    public static UIElement row(UIElement... children) {
        return row(GAP_SM, AlignItems.CENTER, children);
    }

    public static UIElement row(float gap, AlignItems align, UIElement... children) {
        UIElement row = new UIElement();
        row.layout(l -> {
            l.flexDirection(FlexDirection.ROW);
            l.alignItems(align);
            l.gapAll(gap);
        });
        row.addChildren(children);
        return row;
    }

    public static UIElement column(UIElement... children) {
        return column(GAP_SM, children);
    }

    public static UIElement column(float gap, UIElement... children) {
        UIElement column = new UIElement();
        column.layout(l -> {
            l.flexDirection(FlexDirection.COLUMN);
            l.gapAll(gap);
        });
        column.addChildren(children);
        return column;
    }

    public static UIElement wrappingRow(UIElement... children) {
        UIElement row = new UIElement();
        row.layout(l -> {
            l.flexDirection(FlexDirection.ROW);
            l.alignItems(AlignItems.CENTER);
            l.flexWrap(FlexWrap.WRAP);
            l.gapAll(GAP_SM);
            l.widthPercent(100);
            l.minWidth(0);
        });
        row.addChildren(children);
        return row;
    }

    public static UIElement spacer() {
        UIElement spacer = new UIElement();
        spacer.layout(l -> l.flexGrow(1));
        return spacer;
    }

    public static UIElement rule() {
        UIElement rule = new UIElement();
        rule.layout(l -> {
            l.height(1);
            l.flexShrink(0);
        });
        rule.style(s -> s.backgroundTexture(rect(BORDER_SOFT)));
        return rule;
    }

    public static UIElement sectionTitle(String title) {
        UIElement line = rule();
        line.layout(l -> {
            l.flexGrow(1);
            l.flexShrink(1);
            l.minWidth(0);
        });
        UIElement row = row(GAP_SM, AlignItems.CENTER, text(title, TEXT_PRIMARY, 0f), line);
        row.layout(l -> {
            l.widthPercent(100);
            l.minWidth(0);
            l.flexShrink(0);
            l.marginTop(GAP_XS);
        });
        return row;
    }

    public static UIElement bar(UIElement... children) {
        UIElement bar = row(GAP_MD, AlignItems.CENTER, children);
        bar.layout(l -> {
            l.paddingHorizontal(GAP_MD);
            l.paddingVertical(GAP_SM);
            l.height(BAR_HEIGHT);
            l.flexShrink(0);
        });
        bar.setOverflowVisible(false);
        withPanel(bar, PANEL_BG_ALT);
        return bar;
    }

    public static UIElement vRule() {
        UIElement rule = new UIElement();
        rule.layout(l -> {
            l.width(1);
            l.height(16);
            l.flexShrink(0);
            l.alignSelf(AlignItems.CENTER);
        });
        rule.style(s -> s.backgroundTexture(rect(BORDER)));
        return rule;
    }

    public static UIElement formRow(String label, UIElement... controls) {
        UIElement row = row(GAP_MD, AlignItems.CENTER, fieldLabel(label));
        row.layout(l -> {
            l.widthPercent(100);
            l.minWidth(0);
            l.flexShrink(0);
        });
        UIElement group = row(GAP_SM, AlignItems.CENTER, controls);
        group.layout(l -> {
            l.flexGrow(1);
            l.minWidth(0);
        });
        row.addChild(group);
        return row;
    }

    public static UIElement formIndent(UIElement... controls) {
        UIElement row = row(GAP_SM, AlignItems.CENTER, controls);
        row.layout(l -> {
            l.widthPercent(100);
            l.minWidth(0);
            l.flexShrink(0);
            l.paddingLeft(FIXED_LABEL_WIDTH + GAP_MD);
        });
        return row;
    }

    public static List<String> codeLines(String code, float maxWidth) {
        List<String> raw = List.of((code == null ? "" : code).split("\n", -1));
        int common = Integer.MAX_VALUE;
        for (String line : raw) {
            if (line.isBlank()) {
                continue;
            }
            int indent = 0;
            while (indent < line.length() && line.charAt(indent) == ' ') {
                indent++;
            }
            common = Math.min(common, indent);
        }
        if (common == Integer.MAX_VALUE) {
            common = 0;
        }
        List<String> out = new ArrayList<>();
        for (String line : raw) {
            String rest = line.length() >= common ? line.substring(common) : line.stripLeading();
            String hang = "";
            while (true) {
                String shown = hang + rest;
                if (textWidth(shown) <= maxWidth || rest.length() <= 1) {
                    out.add(shown);
                    break;
                }
                int fit = 1;
                while (fit < rest.length() && textWidth(hang + rest.substring(0, fit + 1)) <= maxWidth) {
                    fit++;
                }
                int cut = fit;
                for (int i = fit; i > fit / 2; i--) {
                    char c = rest.charAt(i - 1);
                    if (c == ' ' || c == ',' || c == '(' || c == '.') {
                        cut = i;
                        break;
                    }
                }
                out.add(hang + rest.substring(0, cut).stripTrailing());
                rest = rest.substring(cut).stripLeading();
                hang = "    ";
                if (rest.isEmpty()) {
                    break;
                }
            }
        }
        return out;
    }

    public static int stepTint(String category) {
        return switch (category == null ? "" : category) {
            case "scene" -> STEP_SCENE;
            case "world" -> STEP_BLOCKS;
            case "overlay" -> STEP_OVERLAY;
            case "effect" -> STEP_EFFECT;
            case "entity" -> STEP_ENTITY;
            case "create" -> STEP_CREATE;
            case "custom" -> STEP_CUSTOM;
            case "debug" -> STEP_DEBUG;
            default -> GLOW_NEUTRAL;
        };
    }

    public static UIElement note(String text, int color) {
        return responsive(text, color, Horizontal.LEFT, PANEL_PROSE_GUESS);
    }

    public static UIElement emptyState(String title, String detail) {
        return emptyStateBox(null, title, detail);
    }

    public static UIElement emptyState(IGuiTexture icon, String title, String detail) {
        return emptyStateBox(icon == null ? null : iconImage(icon.copy().setColor(GLYPH), 22f), title, detail);
    }

    private static UIElement emptyStateBox(UIElement mark, String title, String detail) {
        UIElement box = row(GAP_MD, AlignItems.FLEX_START);
        box.layout(l -> {
            l.widthPercent(100);
            l.flexShrink(0);
            l.paddingAll(GAP_SM);
        });
        if (mark != null) {
            box.addChild(mark);
        }
        UIElement text = responsivePair(title, TEXT_SECONDARY, detail, TEXT_MUTED, EMPTY_STATE_GUESS);
        text.layout(l -> {
            l.flexGrow(1);
            l.flexShrink(1);
            l.minWidth(0);
        });
        box.addChild(text);
        return box;
    }

    public static void paintTooltip(net.neoforged.neoforge.client.event.RenderTooltipEvent.Color event) {
        if (!EditorOpener.isStudio(Minecraft.getInstance().screen)) {
            return;
        }
        event.setBackground(alpha(RAISED, 0.97f));
        event.setBorderStart(BORDER);
        event.setBorderEnd(BORDER);
    }

    public static <T extends UIElement> T tooltip(T element, String... lines) {
        element.style(s -> s.appendTooltipsString(lines));
        return element;
    }

    public static <T extends UIElement> T setTooltip(T element, String... lines) {
        element.style(s -> s.tooltips(lines));
        return element;
    }

    public static final class StatusBar extends UIElement {
        private final Label message;

        public StatusBar() {
            layout(l -> {
                l.flexDirection(FlexDirection.ROW);
                l.alignItems(AlignItems.CENTER);
                l.gapAll(GAP_SM);
                l.flexGrow(1);
                l.flexShrink(1);
                l.minWidth(0);
                l.height(CONTROL_HEIGHT - 2f);
                l.paddingHorizontal(GAP_MD);
            });
            style(s -> s.backgroundTexture(plate(PANEL_BG, BORDER_SOFT, RADIUS_BUTTON)));

            message = new Label();
            message.setText(Component.literal(""));
            message.textStyle(ts -> {
                ts.textColor(TEXT_SECONDARY);
                ts.textShadow(false).textAlignVertical(com.lowdragmc.lowdraglib2.gui.ui.data.Vertical.CENTER);
                ts.adaptiveWidth(true);
            });
            message.layout(l -> {
                l.flexShrink(1);
                l.minWidth(0);
                l.height(DEFAULT_FONT_SIZE + 4f);
            });
            addChild(message);

            show(new EditorSession.Status(EditorSession.Severity.INFO, ""));
        }

        public void show(EditorSession.Status status) {
            int color = status.severity() == EditorSession.Severity.INFO ? TEXT_SECONDARY : colorOf(status.severity());
            message.setText(Component.literal(status.message()));
            message.textStyle(ts -> ts.textColor(color));
        }
    }

    public static UIElement actionRow(String name, String description, IGuiTexture icon,
                                      int glyphTint, UIEventListener onClick, String... tooltip) {
        Button row = button(null, onClick, Kind.NEUTRAL);
        row.noText();
        if (tooltip.length > 0) {
            tooltip(row, tooltip);
        }
        row.buttonStyle(bs -> bs
                .baseTexture(IGuiTexture.EMPTY)
                .hoverTexture(IGuiTexture.EMPTY)
                .pressedTexture(IGuiTexture.EMPTY));
        row.layout(l -> {
            l.flexDirection(FlexDirection.ROW);
            l.alignItems(AlignItems.CENTER);
            l.gapAll(GAP_MD);
            l.widthPercent(100);
            l.height(ROW_HEIGHT);
            l.flexShrink(0);
            l.paddingHorizontal(GAP_SM);
        });
        fadeTexture(row,
                face(alpha(PANEL_BG_ALT, 0f), alpha(BORDER_SOFT, 0f), RADIUS_BUTTON),
                face(mix(PANEL_BG_ALT, GLOW_NEUTRAL, 0.1f), BORDER, RADIUS_BUTTON));

        UIElement plate = new UIElement();
        plate.layout(l -> {
            l.width(ROW_ICON);
            l.height(ROW_ICON);
            l.flexShrink(0);
            l.alignItems(AlignItems.CENTER);
            l.justifyContent(YogaJustify.CENTER);
        });
        if (icon != null) {
            plate.addChild(iconImage(icon.copy().setColor(glyphTint), ICON_BUTTON_GLYPH));
        }
        row.addChild(plate);

        UIElement text = column(GAP_XS);
        text.layout(l -> {
            l.flexGrow(1);
            l.flexShrink(1);
            l.minWidth(0);
        });
        Label title = caption(fitToWidth(name, ROW_TEXT_WIDTH), TEXT_PRIMARY,
                ROW_TEXT_WIDTH, Horizontal.LEFT);
        Label detail = caption(fitToWidth(description == null ? "" : description, ROW_TEXT_WIDTH),
                TEXT_MUTED, ROW_TEXT_WIDTH, Horizontal.LEFT);
        text.addChild(title);
        text.addChild(detail);
        row.addChild(text);

        fadeCaption(row, detail, TEXT_MUTED, TEXT_SECONDARY);
        return row;
    }

    public static UIElement iconImage(IGuiTexture icon, float size) {
        UIElement image = new UIElement();
        image.layout(l -> {
            l.width(size);
            l.height(size);
            l.flexShrink(0);
        });
        image.style(s -> s.backgroundTexture(icon));
        return image;
    }

    public static float textWidth(String text, float fontSize) {
        return textWidth(text, fontSize, FONT_UI);
    }

    public static float textWidth(String text, float fontSize, ResourceLocation font) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.font == null) {
            return text.length() * 6f;
        }
        net.minecraft.network.chat.MutableComponent component = Component.literal(text);
        if (font != null) {
            component = component.withStyle(style -> style.withFont(font));
        }
        List<Tuple<FormattedCharSequence, Float>> lines = TextUtilities.computeFormattedLines(
                minecraft.font, component, fontSize > 0f ? fontSize : DEFAULT_FONT_SIZE,
                Float.MAX_VALUE);
        return lines.isEmpty() ? 0f : lines.get(0).getB();
    }

    public static float textWidth(String text) {
        return textWidth(text, DEFAULT_FONT_SIZE);
    }

    public static String fitToWidth(String text, float maxWidth) {
        return fitToWidth(text, maxWidth, FONT_UI);
    }

    public static String fitToWidth(String text, float maxWidth, ResourceLocation font) {
        return fitToWidth(text, maxWidth, font, DEFAULT_FONT_SIZE);
    }

    public static String fitToWidth(String text, float maxWidth, ResourceLocation font, float fontSize) {
        if (text == null) {
            return "";
        }
        if (textWidth(text, fontSize, font) <= maxWidth) {
            return text;
        }
        for (int keep = text.length() - 1; keep > 0; keep--) {
            String candidate = text.substring(0, keep) + "…";
            if (textWidth(candidate, fontSize, font) <= maxWidth) {
                return candidate;
            }
        }
        return "…";
    }

    public static String ticks(int value) {
        if (value <= 0) {
            return "-";
        }
        return value + "t (" + String.format(java.util.Locale.ROOT, "%.1fs", value / 20.0) + ")";
    }

    public static String clock(int ticks) {
        int totalSeconds = Math.max(0, ticks) / 20;
        return String.format(java.util.Locale.ROOT, "%d:%02d", totalSeconds / 60, totalSeconds % 60);
    }

    public static String seconds(int ticks) {
        return String.format(java.util.Locale.ROOT, "%.2fs", Math.max(0, ticks) / 20.0);
    }

    public static String plural(int count, String singular) {
        return count + " " + singular + (count == 1 ? "" : "s");
    }

    public static String shortId(String id) {
        if (id == null) {
            return "";
        }
        int colon = id.indexOf(':');
        return colon < 0 ? id : id.substring(colon + 1);
    }
}
