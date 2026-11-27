package net.multyfora.easyponders.ui;

import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import dev.vfyjxf.taffy.style.AlignItems;
import dev.vfyjxf.taffy.style.FlexDirection;
import net.multyfora.easyponders.ponder.InstructionRegistry;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ActionPalette {
    private static final String FAVORITES_KEY = "palette.favorites";
    private static final List<String> CATEGORIES =
            List.of("scene", "world", "entity", "create", "overlay", "effect", "custom", "debug");

    private static final Map<String, String> TITLES = new LinkedHashMap<>();

    static {
        TITLES.put(GroupRail.ALL, "All actions");
        TITLES.put("scene", "Scene");
        TITLES.put("world", "World");
        TITLES.put("entity", "Entity");
        TITLES.put("create", "Create");
        TITLES.put("overlay", "Overlay");
        TITLES.put("effect", "Effect");
        TITLES.put("custom", "Custom & flow");
        TITLES.put("debug", "Debug");
    }

    private final EditorSession session;
    private final Runnable onMutate;
    private final ScrollerView scroller = new ScrollerView();
    private final Label heading;
    private final TextField searchField;
    private final UIElement body = Theme.column(Theme.GAP_MD);
    private String group = GroupRail.ALL;
    private String search = "";
    private StepTimeline dropTarget;
    private String pressed;
    private UIElement pressedRow;
    private float pressX;
    private float pressY;
    private boolean dragging;
    private int dropSlot = -1;
    private static final float DRAG_THRESHOLD = 4f;

    public ActionPalette(EditorSession session, Runnable onMutate) {
        this.session = session;
        this.onMutate = onMutate;
        Theme.styleScroller(scroller, Theme.PANEL_BG);
        scroller.layout(l -> {
            l.widthPercent(Theme.PALETTE_WIDTH_PERCENT);
            l.minWidth(Theme.PALETTE_MIN);
            l.maxWidth(Theme.PALETTE_MAX);
            l.heightPercent(100);
            l.flexShrink(0);
        });
        scroller.scrollerStyle(style -> style
                .mode(com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode.VERTICAL)
                .scrollerViewMargin());
        scroller.viewContainer.layout(l -> {
            l.flexDirection(FlexDirection.COLUMN);
            l.gapAll(Theme.GAP_MD);
            l.paddingAll(Theme.GAP_MD);
        });
        heading = Theme.heading(TITLES.get(group));
        searchField = Theme.search("Search actions...", text -> {
            search = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
            refresh();
        });
        body.layout(l -> l.widthPercent(100));
        scroller.viewContainer.addChild(heading);
        scroller.viewContainer.addChild(searchField);
        scroller.viewContainer.addChild(Theme.rule());
        scroller.viewContainer.addChild(body);
        scroller.addEventListener(UIEvents.TICK, e -> trackPress());
        refresh();
    }

    public void setDropTarget(StepTimeline timeline) {
        this.dropTarget = timeline;
    }

    private void trackPress() {
        if (pressed == null) {
            return;
        }
        var ui = scroller.getModularUI();
        if (ui == null) {
            cancelPress();
            return;
        }
        float x = ui.getLastMouseX();
        float y = ui.getLastMouseY();
        if (!dragging && (Math.abs(x - pressX) > DRAG_THRESHOLD || Math.abs(y - pressY) > DRAG_THRESHOLD)) {
            liftRow();
        }
        if (!leftButtonHeld()) {
            drop();
            return;
        }
        if (!dragging || dropTarget == null) {
            return;
        }
        int slot = dropTarget.dropSlotAt(x, y);
        if (slot == dropSlot) {
            return;
        }
        dropSlot = slot;
        if (slot < 0) {
            dropTarget.hideDropCaret();
            session.report(EditorSession.Severity.INFO, "Drop on the timeline to add " + labelOf(pressed) + ".");
        } else {
            dropTarget.showDropCaret(slot);
            session.report(EditorSession.Severity.INFO,
                    "Drop to add " + labelOf(pressed) + " as action " + (slot + 1) + ".");
        }
    }

    private void liftRow() {
        dragging = true;
        String label = labelOf(pressed);
        float width = Theme.textWidth(label) + Theme.GAP_LG * 2f;
        float height = Theme.CONTROL_HEIGHT + 2f;
        var handler = pressedRow.startDrag(pressed, Theme.dragGhost(label));
        if (handler != null) {
            handler.setDragTexture(-width / 2f, -height / 2f, width, height);
        }
    }

    private void drop() {
        String type = pressed;
        boolean wasDragging = dragging;
        int slot = dropSlot;
        cancelPress();
        if (!wasDragging) {
            session.addStep(type);
            onMutate.run();
        } else if (slot >= 0) {
            session.addStepAt(type, slot);
            onMutate.run();
        } else {
            session.report(EditorSession.Severity.INFO, "Not added. Drop it on the timeline.");
        }
    }

    private void cancelPress() {
        if (dragging) {
            var ui = scroller.getModularUI();
            if (ui != null && ui.getDragHandler().isDragging()) {
                ui.getDragHandler().stopDrag();
            }
            if (dropTarget != null) {
                dropTarget.hideDropCaret();
            }
        }
        pressed = null;
        pressedRow = null;
        dragging = false;
        dropSlot = -1;
    }

    private static boolean leftButtonHeld() {
        var window = net.minecraft.client.Minecraft.getInstance().getWindow();
        return org.lwjgl.glfw.GLFW.glfwGetMouseButton(window.getWindow(),
                org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
    }

    private static String labelOf(String type) {
        InstructionRegistry.StepType descriptor = InstructionRegistry.get(type);
        return descriptor == null ? type : descriptor.label();
    }

    public void focusSearch() {
        searchField.focus();
    }

    public UIElement root() {
        return scroller;
    }

    public void setGroup(String id) {
        this.group = id;
        refresh();
    }

    public void refresh() {
        heading.setText(TITLES.getOrDefault(group, "Actions"));
        List<UIElement> copy = new ArrayList<>(body.getChildren());
        for (UIElement child : copy) {
            body.removeChild(child);
        }

        if (session.scene() == null) {
            body.addChild(Theme.emptyState("No scene",
                    "Add a scene from the timeline before adding actions."));
            return;
        }
        Map<String, List<UIElement>> sections = sections();
        if (sections.isEmpty()) {
            body.addChild(Theme.emptyState("Nothing matches",
                    search.isEmpty() ? "This category has no instructions."
                            : "No action matches \"" + search + "\"."));
            return;
        }
        if (group.equals(GroupRail.ALL) && search.isEmpty()) {
            List<UIElement> favorites = favoriteRows();
            if (!favorites.isEmpty()) {
                body.addChild(rowBlock(null, "Favorites", favorites));
            }
            List<UIElement> recents = recentRows();
            if (!recents.isEmpty()) {
                body.addChild(rowBlock(null, "Recently used", recents));
            }
        }

        if (!group.equals(GroupRail.ALL) && sections.size() == 1) {
            UIElement list = Theme.column(Theme.GAP_XS);
            list.layout(l -> l.widthPercent(100));
            for (UIElement row : sections.values().iterator().next()) {
                list.addChild(row);
            }
            body.addChild(list);
            return;
        }
        for (Map.Entry<String, List<UIElement>> section : sections.entrySet()) {
            String key = section.getKey();
            body.addChild(rowBlock("palette.collapsed." + key, TITLES.getOrDefault(key, key),
                    section.getValue()));
        }
    }

    private UIElement rowBlock(String collapseKey, String heading, List<UIElement> rows) {
        UIElement block = Theme.column(Theme.GAP_SM);
        block.layout(l -> {
            l.alignItems(AlignItems.CENTER);
            l.widthPercent(100);
        });
        boolean collapsed = collapseKey != null && UiPrefs.flag(collapseKey, false);
        block.addChild(sectionHeading(heading, collapseKey, collapsed));
        if (!collapsed) {
            UIElement list = Theme.column(Theme.GAP_XS);
            list.layout(l -> l.widthPercent(100));
            for (UIElement row : rows) {
                list.addChild(row);
            }
            block.addChild(list);
        }
        return block;
    }

    private List<UIElement> recentRows() {
        List<UIElement> rows = new ArrayList<>();
        for (String id : session.recentTypes()) {
            InstructionRegistry.StepType type = InstructionRegistry.get(id);
            if (type != null) {
                rows.add(row(type));
            }
        }
        return rows;
    }

    private List<UIElement> favoriteRows() {
        List<UIElement> rows = new ArrayList<>();
        for (String id : UiPrefs.idList(FAVORITES_KEY)) {
            InstructionRegistry.StepType type = InstructionRegistry.get(id);
            if (type != null) {
                rows.add(row(type));
            }
        }
        return rows;
    }

    private UIElement sectionHeading(String text, String collapseKey, boolean collapsed) {
        UIElement wrap = Theme.row(Theme.GAP_SM, AlignItems.CENTER);
        wrap.layout(l -> {
            l.widthPercent(100);
            l.paddingLeft(Theme.GAP_SM);
        });
        wrap.addChild(collapseKey != null ? Theme.disclosure(!collapsed)
                : Theme.iconImage(IGuiTexture.EMPTY, Theme.DISCLOSURE_GLYPH));
        wrap.addChild(Theme.text(text, Theme.TEXT_MUTED, 0f));
        UIElement rule = new UIElement();
        rule.layout(l -> {
            l.flexGrow(1);
            l.height(1);
        });
        rule.style(s -> s.backgroundTexture(Theme.rect(Theme.BORDER_SOFT)));
        wrap.addChild(rule);
        if (collapseKey != null) {
            wrap.addEventListener(UIEvents.MOUSE_DOWN, e -> {
                UiPrefs.setFlag(collapseKey, !collapsed);
                refresh();
            }, true);
            Theme.tooltip(wrap, collapsed ? "Show " + text : "Hide " + text);
        }
        return wrap;
    }

    private Map<String, List<UIElement>> sections() {
        Map<String, List<UIElement>> result = new LinkedHashMap<>();
        for (String key : CATEGORIES) {
            result.put(key, new ArrayList<>());
        }
        for (InstructionRegistry.StepType type : InstructionRegistry.all()) {
            if (!matches(type)) {
                continue;
            }
            List<UIElement> bucket = result.get(type.category());
            if (bucket != null) {
                bucket.add(row(type));
            }
        }
        result.values().removeIf(List::isEmpty);
        return result;
    }

    private boolean matches(InstructionRegistry.StepType type) {
        if (InstructionRegistry.importOnly(type.id())) {
            return false;
        }
        if (!group.equals(GroupRail.ALL) && !type.category().equalsIgnoreCase(group)) {
            return false;
        }
        if (search.isEmpty()) {
            return true;
        }
        return type.id().toLowerCase(Locale.ROOT).contains(search)
                || type.label().toLowerCase(Locale.ROOT).contains(search)
                || type.description().toLowerCase(Locale.ROOT).contains(search);
    }

    private UIElement row(InstructionRegistry.StepType type) {
        final String id = type.id();
        UIElement row = Theme.actionRow(type.label(), type.description(), iconFor(type),
                StepTimeline.typeColor(type.id()), null,
                type.id(), "Click to add, or drag onto the timeline",
                "Right-click to " + (UiPrefs.contains(FAVORITES_KEY, id)
                        ? "remove from" : "add to") + " favorites");
        row.addEventListener(UIEvents.MOUSE_DOWN, e -> {
            if (e.button == 1) {
                e.stopPropagation();
                UiPrefs.toggle(FAVORITES_KEY, id);
                refresh();
            } else if (e.button == 0 && pressed == null) {
                pressed = id;
                pressedRow = row;
                pressX = e.x;
                pressY = e.y;
            }
        }, true);
        return row;
    }

    private static final Map<String, String> SLOT_OF = new LinkedHashMap<>();

    static {
        SLOT_OF.put(InstructionRegistry.SCENE_SHOW_BASE_PLATE, "showPlate");
        SLOT_OF.put(InstructionRegistry.SCENE_CONFIGURE_BASE_PLATE, "configurePlate");
        SLOT_OF.put(InstructionRegistry.SCENE_KEYFRAME, "keyframe");
        SLOT_OF.put(InstructionRegistry.SCENE_LAZY_KEYFRAME, "lazyKeyframe");
        SLOT_OF.put(InstructionRegistry.SCENE_IDLE, "idleTicks");
        SLOT_OF.put(InstructionRegistry.SCENE_IDLE_SECONDS, "idleSeconds");
        SLOT_OF.put(InstructionRegistry.SCENE_ROTATE_CAMERA_Y, "rotateCamera");
        SLOT_OF.put(InstructionRegistry.SCENE_MARK_FINISHED, "markFinished");
        SLOT_OF.put(InstructionRegistry.WORLD_SHOW_INDEPENDENT_SECTION, "showIndependentSection");
        SLOT_OF.put(InstructionRegistry.WORLD_HIDE_SECTION, "hideSection");
        SLOT_OF.put(InstructionRegistry.WORLD_SHOW_SECTION, "showSection");
        SLOT_OF.put(InstructionRegistry.WORLD_SET_BLOCK, "setBlock");
        SLOT_OF.put(InstructionRegistry.WORLD_REPLACE_BLOCKS, "replaceBlocks");
        SLOT_OF.put(InstructionRegistry.WORLD_DESTROY_BLOCK, "destroyBlock");
        SLOT_OF.put(InstructionRegistry.WORLD_TOGGLE_REDSTONE, "toggleRedstone");
        SLOT_OF.put(InstructionRegistry.OVERLAY_TEXT, "text");
        SLOT_OF.put(InstructionRegistry.OVERLAY_CONTROLS, "controlsHint");
        SLOT_OF.put(InstructionRegistry.EFFECT_PARTICLES, "particles");
        SLOT_OF.put(InstructionRegistry.DEBUG_SCHEMATIC, "debug");
        SLOT_OF.put(InstructionRegistry.OVERLAY_OUTLINE, "outline");
        SLOT_OF.put(InstructionRegistry.OVERLAY_LINE, "line");
        SLOT_OF.put(InstructionRegistry.WORLD_SET_KINETIC_SPEED, "kineticSpeed");
        SLOT_OF.put(InstructionRegistry.SCENE_ROTATE_CAMERA, "rotateCamera");
        SLOT_OF.put(InstructionRegistry.SCENE_NEXT_UP, "markFinished");
        SLOT_OF.put(InstructionRegistry.WORLD_HIDE_INDEPENDENT_SECTION, "hideSection");
        SLOT_OF.put(InstructionRegistry.WORLD_MOVE_SECTION, "showIndependentSection");
        SLOT_OF.put(InstructionRegistry.WORLD_ROTATE_SECTION, "showIndependentSection");
        SLOT_OF.put(InstructionRegistry.WORLD_CONFIGURE_CENTER_OF_ROTATION, "showIndependentSection");
        SLOT_OF.put(InstructionRegistry.WORLD_CONFIGURE_STABILIZATION, "showIndependentSection");
        SLOT_OF.put(InstructionRegistry.WORLD_SHOW_INDEPENDENT_SECTION_IMMEDIATELY, "showIndependentSection");
        SLOT_OF.put(InstructionRegistry.WORLD_MAKE_SECTION_INDEPENDENT, "showIndependentSection");
        SLOT_OF.put(InstructionRegistry.WORLD_SHOW_SECTION_AND_MERGE, "showSection");
        SLOT_OF.put(InstructionRegistry.WORLD_GLUE_BLOCK_ONTO, "showIndependentSection");
        SLOT_OF.put(InstructionRegistry.WORLD_RESTORE_BLOCKS, "replaceBlocks");
        SLOT_OF.put(InstructionRegistry.WORLD_SET_BLOCKS, "replaceBlocks");
        SLOT_OF.put(InstructionRegistry.WORLD_BREAK_PROGRESS, "destroyBlock");
        SLOT_OF.put(InstructionRegistry.WORLD_SET_REDSTONE_POWER, "toggleRedstone");
        SLOT_OF.put(InstructionRegistry.WORLD_MULTIPLY_KINETIC_SPEED, "kineticSpeed");
        SLOT_OF.put(InstructionRegistry.OVERLAY_CHASE_BOX, "outline");
        SLOT_OF.put(InstructionRegistry.OVERLAY_SCROLL_INPUT, "controlsHint");
        SLOT_OF.put(InstructionRegistry.OVERLAY_REPEATER_INPUT, "controlsHint");
        SLOT_OF.put(InstructionRegistry.OVERLAY_FILTER_SLOT, "controlsHint");
        SLOT_OF.put(InstructionRegistry.EFFECT_INDICATE_REDSTONE, "toggleRedstone");
        SLOT_OF.put(InstructionRegistry.EFFECT_REDSTONE_PARTICLES, "toggleRedstone");
        SLOT_OF.put(InstructionRegistry.SPECIAL_HIDE_ELEMENT, "hideSection");
        SLOT_OF.put(InstructionRegistry.CREATE_SUPER_GLUE, "particles");
        SLOT_OF.put(InstructionRegistry.FLOW_REPEAT, "rotateCamera");
        SLOT_OF.put(InstructionRegistry.FLOW_BARRIER, "keyframe");
    }

    private static final Map<String, String> CATEGORY_SLOT = new LinkedHashMap<>();

    static {
        CATEGORY_SLOT.put("scene", "showPlate");
        CATEGORY_SLOT.put("world", "setBlock");
        CATEGORY_SLOT.put("entity", "showIndependentSection");
        CATEGORY_SLOT.put("create", "kineticSpeed");
        CATEGORY_SLOT.put("custom", "controlsHint");
        CATEGORY_SLOT.put("overlay", "text");
        CATEGORY_SLOT.put("effect", "particles");
        CATEGORY_SLOT.put("debug", "debug");
    }

    static String iconSlot(InstructionRegistry.StepType type) {
        String slot = SLOT_OF.get(type.id());
        return slot != null ? slot : CATEGORY_SLOT.get(type.category());
    }

    private static IGuiTexture iconFor(InstructionRegistry.StepType type) {
        return StudioIcons.of(iconSlot(type));
    }
}
