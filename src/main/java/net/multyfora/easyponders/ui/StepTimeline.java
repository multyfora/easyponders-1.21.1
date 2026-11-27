package net.multyfora.easyponders.ui;

import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.texture.Icons;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import dev.vfyjxf.taffy.style.AlignItems;
import dev.vfyjxf.taffy.style.FlexDirection;
import net.multyfora.easyponders.Config;
import org.appliedenergistics.yoga.YogaJustify;
import net.multyfora.easyponders.ponder.InstructionRegistry;
import net.multyfora.easyponders.ponder.ProjectModel;
import net.multyfora.easyponders.ponder.Step;

import java.util.ArrayList;
import java.util.Map;
import java.util.IdentityHashMap;
import java.util.HashMap;
import java.util.List;

public class StepTimeline {
    public static final float HEADER_HEIGHT = 24f;
    public static final float CARD_HEIGHT = 42f;
    public static final float RULER_HEIGHT = 16f;
    private static final float STRIP_HEIGHT = RULER_HEIGHT + CARD_HEIGHT + 16f;
    public static final float HEIGHT = Theme.GAP_MD * 2f + Theme.CONTROL_HEIGHT + Theme.GAP_SM + STRIP_HEIGHT;
    private static final float CHIP_SIZE = 18f;
    private static final float CARD_PADDING = Theme.GAP_SM;
    private static final float CHIP_GUTTER = Theme.GAP_SM;
    private static final float GLYPH_INDENT = Theme.ICON_BUTTON_GLYPH + Theme.GAP_SM;
    private static final float PIXELS_PER_TICK = 2f;
    private static final float MIN_CARD_WIDTH = 96f;
    private static final float STRIP_GAP = 4f;
    private static final float CARET_WIDTH = 2f;
    private static final float CARET_HEIGHT = CARD_HEIGHT - 6f;
    private static final float MIN_ZOOM = 0.05f;
    private static final float MAX_ZOOM = 4f;
    private static final float ZOOM_STEP = 1.25f;
    private static final float SLIVER_WIDTH = 3f;
    private static final float RULER_LABEL_SPACING = 36f;

    private final EditorSession session;
    private final Runnable onMutate;
    private final UIElement root = new UIElement();
    private final UIElement header = new UIElement();
    private final UIElement sceneRow = new UIElement();
    private final ScrollerView strip = new ScrollerView();
    private final UIElement timeTrack = new UIElement();
    private final UIElement rulerRow = new UIElement();
    private final UIElement cardsRow = new UIElement();
    private UIElement playhead;
    private final List<float[]> geometry = new ArrayList<>();
    private final StepMenu menu;
    private final Map<UIElement, Integer> cardIndex = new IdentityHashMap<>();
    private final List<Button> cards = new ArrayList<>();
    private UIElement caret;
    private int dragFrom = -1;
    private int dropTarget = -1;
    private float pressX;
    private float pressY;
    private int dragButton;
    private boolean scrubbing;
    private float zoom = 1f;
    private float pendingScroll = Float.NaN;
    private float expectedTrackWidth;
    private int pendingScrollTicks;
    private static final float DRAG_THRESHOLD = 4f;

    public StepTimeline(EditorSession session, Runnable onMutate, Runnable onEditStep) {
        this.session = session;
        this.onMutate = onMutate;
        this.menu = new StepMenu(session, onMutate, onEditStep);
        root.layout(l -> {
            l.flexDirection(FlexDirection.COLUMN);
            l.gapAll(Theme.GAP_SM);
            l.height(HEIGHT);
            l.minHeight(90);
            l.maxHeight(HEIGHT);
            l.flexShrink(1);
            l.paddingAll(Theme.GAP_MD);
        });
        Theme.withPanel(root, Theme.PANEL_BG);

        Theme.styleStrip(strip, Theme.INSET_BG, STRIP_HEIGHT);
        strip.layout(l -> {
            l.flexGrow(1);
            l.flexShrink(1);
            l.minHeight(0);
        });

        timeTrack.layout(l -> {
            l.flexDirection(FlexDirection.COLUMN);
            l.gapAll(Theme.GAP_XS);
            l.paddingAll(Theme.GAP_XS);
        });
        rulerRow.layout(l -> {
            l.flexDirection(FlexDirection.ROW);
            l.alignItems(AlignItems.FLEX_END);
            l.height(RULER_HEIGHT);
            l.flexShrink(0);
        });
        cardsRow.layout(l -> {
            l.flexDirection(FlexDirection.ROW);
            l.alignItems(AlignItems.CENTER);
            l.gapAll(STRIP_GAP);
            l.height(CARD_HEIGHT);
            l.flexShrink(0);
        });
        playhead = new UIElement();
        playhead.setAllowHitTest(false);
        playhead.layout(l -> {
            l.positionType(dev.vfyjxf.taffy.style.TaffyPosition.ABSOLUTE);
            l.top(0f);
            l.bottom(0f);
            l.width(2f);
        });
        playhead.style(s -> s.backgroundTexture(Theme.rect(Theme.ACCENT)));
        timeTrack.addChildren(rulerRow, cardsRow, playhead);
        strip.viewContainer.layout(l -> {
            l.flexDirection(FlexDirection.ROW);
            l.alignItems(AlignItems.FLEX_START);
            l.gapAll(0f);
            l.paddingAll(0f);
        });
        strip.viewContainer.addChild(timeTrack);

        rulerRow.addEventListener(UIEvents.MOUSE_DOWN, e -> {
            scrubbing = true;
            scrubTo(e.x);
        }, true);
        rulerRow.addEventListener(UIEvents.TICK, e -> {
            if (!scrubbing) {
                return;
            }
            var ui = rulerRow.getModularUI();
            if (ui != null) {
                scrubTo(ui.getLastMouseX() - absoluteX(rulerRow));
            }
        }, true);
        rulerRow.addEventListener(UIEvents.MOUSE_UP, e -> scrubbing = false, true);

        strip.addEventListener(UIEvents.MOUSE_WHEEL, e -> {
            if (!net.minecraft.client.gui.screens.Screen.hasControlDown() || e.deltaY == 0f) {
                return;
            }
            zoomAround(e.x, e.deltaY > 0f ? zoom * ZOOM_STEP : zoom / ZOOM_STEP);
            e.stopPropagation();
        }, true);
        strip.addEventListener(UIEvents.TICK, e -> applyPendingScroll());

        sceneRow.layout(l -> {
            l.flexDirection(FlexDirection.ROW);
            l.alignItems(AlignItems.CENTER);
            l.gapAll(Theme.GAP_SM);
            l.height(Theme.CONTROL_HEIGHT);
            l.minHeight(0);
            l.flexShrink(0);
        });

        root.addChildren(sceneRow, strip);
        listenForDragAndMenu();
        refresh();
    }

    private float absoluteX(UIElement element) {
        float x = 0f;
        UIElement current = element;
        while (current != null) {
            x += current.getPositionX();
            current = current.getParent();
        }
        return x;
    }

    private void scrubTo(float localX) {
        for (float[] entry : geometry) {
            float startX = entry[0];
            float width = entry[1];
            float startTick = entry[2];
            float duration = entry[3];
            if (localX < startX) {
                session.setPlayhead(Math.round(startTick));
                syncPlayback();
                return;
            }
            if (duration > 0f && localX <= startX + width) {
                session.setPlayhead(Math.round(startTick + (localX - startX) / width * duration));
                syncPlayback();
                return;
            }
        }
        session.setPlayhead(session.totalTicks());
        syncPlayback();
    }

    private float scrollRange() {
        return Math.max(0f, strip.getContainerWidth() - strip.viewPort.getContentWidth());
    }

    private float scrollOffset() {
        return strip.horizontalScroller.getNormalizedValue() * scrollRange();
    }

    private void applyPendingScroll() {
        if (Float.isNaN(pendingScroll)) {
            return;
        }
        if (Math.abs(strip.getContainerWidth() - expectedTrackWidth) > 1f && pendingScrollTicks++ < 10) {
            return;
        }
        float range = scrollRange();
        strip.horizontalScroller.setNormalizedValue(range > 0f
                ? Math.max(0f, Math.min(1f, pendingScroll / range)) : 0f);
        pendingScroll = Float.NaN;
    }

    private void scrollTo(float offset) {
        pendingScroll = Math.max(0f, offset);
        pendingScrollTicks = 0;
    }

    private void zoomBy(float factor) {
        zoomAround(strip.viewPort.getPositionX() + strip.viewPort.getSizeWidth() / 2f, zoom * factor);
    }

    private void zoomAround(float mouseX, float target) {
        float clamped = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, target));
        if (Math.abs(clamped - zoom) < 0.0001f) {
            return;
        }
        float offset = scrollOffset();
        float contentX = mouseX - cardsRow.getPositionX();
        int anchor = -1;
        float fraction = 0f;
        for (int i = 0; i < geometry.size(); i++) {
            float[] entry = geometry.get(i);
            if (contentX < entry[0] + entry[1] || i == geometry.size() - 1) {
                anchor = i;
                fraction = entry[1] <= 0f ? 0f : Math.max(0f, Math.min(1f, (contentX - entry[0]) / entry[1]));
                break;
            }
        }
        zoom = clamped;
        rebuildStrip();
        rebuild(sceneRow, sceneRowContent());
        if (anchor >= 0 && anchor < geometry.size()) {
            float[] entry = geometry.get(anchor);
            scrollTo(offset + entry[0] + fraction * entry[1] - contentX);
        }
    }

    private void zoomToFit() {
        ProjectModel.SceneDef scene = session.scene();
        if (scene == null || scene.steps.isEmpty()) {
            return;
        }
        float[] natural = new float[scene.steps.size()];
        for (int i = 0; i < natural.length; i++) {
            natural[i] = naturalWidth(scene.steps.get(i), i);
        }
        float available = strip.viewPort.getContentWidth() - Theme.GAP_XS * 2f - 2f;
        float low = MIN_ZOOM;
        float high = MAX_ZOOM;
        for (int i = 0; i < 30; i++) {
            float mid = (low + high) / 2f;
            if (trackWidthAt(natural, mid) <= available) {
                low = mid;
            } else {
                high = mid;
            }
        }
        zoom = low;
        rebuildStrip();
        rebuild(sceneRow, sceneRowContent());
        scrollTo(0f);
    }

    private static float trackWidthAt(float[] natural, float zoom) {
        float total = 0f;
        for (float width : natural) {
            total += Math.max(SLIVER_WIDTH, width * zoom);
        }
        return total + Math.max(0, natural.length - 1) * gapAt(zoom);
    }

    private static float gapAt(float zoom) {
        return Math.max(1f, STRIP_GAP * Math.min(1f, zoom));
    }

    public void syncPlayback() {
        if (playhead == null) {
            return;
        }
        playhead.getLayout().left(xForTick(session.playhead()));
        playhead.setDisplay(session.playhead() > 0);
    }

    public UIElement root() {
        return root;
    }

    public StepMenu menu() {
        return menu;
    }

    private void listenForDragAndMenu() {
        strip.addEventListener(UIEvents.MOUSE_UP, event -> {
            if (dragFrom < 0) {
                net.multyfora.easyponders.EasyPonders.LOGGER.info(
                        "EasyPonders: release with no card picked up (button {})", event.button);
                return;
            }
            if (release(event.x, event.y)) {
                event.stopPropagation();
            }
        }, true);

        strip.addEventListener(UIEvents.TICK, event -> {
            if (dragFrom < 0) {
                return;
            }
            var ui = strip.getModularUI();
            if (ui == null) {
                return;
            }
            float x = ui.getLastMouseX();
            float y = ui.getLastMouseY();
            if (!buttonHeld(dragButton)) {
                release(x, y);
                return;
            }
            Button hovered = cardAt(x, y);
            int over = indexOf(hovered);
            if (over == dropTarget) {
                return;
            }
            dropTarget = over;
            int slot = insertionSlot(hovered, over);
            showCaret(hovered, over);
            if (slot >= 0) {
                session.report(EditorSession.Severity.INFO, slot == dragFrom
                        ? "Drop to leave action " + (dragFrom + 1) + " where it is"
                        : "Drop to put action " + (dragFrom + 1) + " in position " + (slot + 1));
            }
        });
    }

    private boolean release(float x, float y) {
        int from = dragFrom;
        int button = dragButton;
        boolean moved = Math.abs(x - pressX) > DRAG_THRESHOLD
                || Math.abs(y - pressY) > DRAG_THRESHOLD;
        Button landed = cardAt(x, y);
        int to = insertionSlot(landed, indexOf(landed));
        endDrag();

        net.multyfora.easyponders.EasyPonders.LOGGER.info(
                "EasyPonders: released action {} button {} at {},{} -> target {} (moved {})",
                from + 1, button, x, y, to + 1, moved);

        if (!moved) {
            session.selectStep(from);
            onMutate.run();
            if (button == 1) {
                menu.show(from, x, y, screenWidth(), screenHeight());
            }
            return true;
        }
        if (to >= 0 && to != from) {
            session.moveStepTo(from, to);
            onMutate.run();
            return true;
        }
        session.report(EditorSession.Severity.INFO, "Action " + (from + 1) + " left where it was.");
        return false;
    }

    private static boolean buttonHeld(int button) {
        var window = net.minecraft.client.Minecraft.getInstance().getWindow();
        int glfwButton = button == 1 ? org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_RIGHT
                : org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT;
        return org.lwjgl.glfw.GLFW.glfwGetMouseButton(window.getWindow(), glfwButton)
                == org.lwjgl.glfw.GLFW.GLFW_PRESS;
    }

    private void liftCard(Button card, int index) {
        float width = card.getSizeWidth();
        float height = card.getSizeHeight();
        var handler = card.startDrag(index, Theme.dragGhost());
        if (handler == null) {
            return;
        }
        handler.setDragTexture(-width / 2f, -height / 2f, width, height);
        rebuildStrip();
    }

    private Button cardAt(float x, float y) {
        for (Button card : cards) {
            if (inside(card, x, y)) {
                return card;
            }
        }
        return null;
    }

    private static boolean inside(UIElement element, float x, float y) {
        return x >= element.getPositionX() && x < element.getPositionX() + element.getSizeWidth()
                && y >= element.getPositionY() && y < element.getPositionY() + element.getSizeHeight();
    }

    private int indexOf(Button card) {
        return card == null ? -1 : cardIndex.getOrDefault(card, -1);
    }

    private int insertionSlot(Button hovered, int modelIndex) {
        if (hovered == null) {
            return -1;
        }
        int visible = cards.indexOf(hovered);
        if (visible < 0) {
            return -1;
        }
        return visible + (movingForwards(modelIndex) ? 1 : 0);
    }

    private boolean movingForwards(int modelIndex) {
        return modelIndex > dragFrom;
    }

    private void showCaret(Button hovered, int modelIndex) {
        if (hovered == null || caret == null) {
            hideCaret();
            return;
        }
        cardsRow.removeChild(caret);
        int at = cardsRow.getChildren().indexOf(hovered);
        if (at < 0) {
            hideCaret();
            return;
        }
        if (movingForwards(modelIndex)) {
            at++;
        }
        cardsRow.addChildAt(caret, at);
        caret.setDisplay(true);
    }

    public int dropSlotAt(float x, float y) {
        if (dragFrom >= 0 || !inside(strip, x, y)) {
            return -1;
        }
        for (int i = 0; i < cards.size(); i++) {
            Button card = cards.get(i);
            if (x < card.getPositionX() + card.getSizeWidth() / 2f) {
                return i;
            }
        }
        return cards.size();
    }

    public void showDropCaret(int slot) {
        if (caret == null || slot < 0) {
            hideCaret();
            return;
        }
        cardsRow.removeChild(caret);
        int at = slot < cards.size() ? cardsRow.getChildren().indexOf(cards.get(slot)) : -1;
        if (at < 0) {
            cardsRow.addChild(caret);
        } else {
            cardsRow.addChildAt(caret, at);
        }
        caret.setDisplay(true);
    }

    public void hideDropCaret() {
        hideCaret();
    }

    private void hideCaret() {
        if (caret != null) {
            caret.setDisplay(false);
        }
    }

    private void endDrag() {
        if (dragFrom < 0) {
            return;
        }
        hideCaret();
        var ui = strip.getModularUI();
        if (ui != null && ui.getDragHandler().isDragging()) {
            ui.getDragHandler().stopDrag();
        }
        dragFrom = -1;
        dropTarget = -1;
        rebuildStrip();
    }

    private float screenWidth() {
        UIElement parent = menu.panel().getParent();
        if (parent != null && parent.getSizeWidth() > 0f) {
            return parent.getSizeWidth();
        }
        return net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScaledWidth();
    }

    private float screenHeight() {
        UIElement parent = menu.panel().getParent();
        if (parent != null && parent.getSizeHeight() > 0f) {
            return parent.getSizeHeight();
        }
        return net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScaledHeight();
    }

    public void refresh() {
        menu.close();
        rebuild(sceneRow, sceneRowContent());
        rebuildStrip();
        rebuild(header, List.of());
    }

    private List<UIElement> sceneRowContent() {
        List<UIElement> parts = new ArrayList<>();
        ProjectModel project = session.project();
        if (project == null) {
            parts.add(Theme.muted("No project"));
            return parts;
        }
        List<String> ids = new ArrayList<>();
        for (ProjectModel.SceneDef scene : project.scenes) {
            ids.add(scene.id);
        }
        int index = session.sceneIndex();
        String current = index >= 0 && index < ids.size() ? ids.get(index) : ids.isEmpty() ? null : ids.get(0);
        if (ids.isEmpty()) {
            parts.add(Theme.muted("No scenes"));
        } else {
            var picker = Theme.dropdown(ids, current, value -> value, value -> {
                session.selectScene(ids.indexOf(value));
                onMutate.run();
            });
            picker.layout(l -> {
                l.width(120);
                l.flexShrink(0);
            });
            parts.add(picker);
        }
        parts.add(Theme.button("New scene", Icons.ADD_FILE, e -> {
            session.addScene();
            onMutate.run();
        }, Theme.Kind.NEUTRAL));

        parts.add(Theme.spacer());
        parts.add(Theme.tooltip(Theme.button("-", e -> zoomBy(1f / ZOOM_STEP), Theme.Kind.NEUTRAL),
                "Zoom out", "Ctrl+Scroll over the timeline"));
        parts.add(Theme.chip(Math.round(zoom * 100f) + "%", Theme.TEXT_SECONDARY));
        parts.add(Theme.tooltip(Theme.button("+", e -> zoomBy(ZOOM_STEP), Theme.Kind.NEUTRAL),
                "Zoom in", "Ctrl+Scroll over the timeline"));
        parts.add(Theme.tooltip(Theme.button("Fit", e -> zoomToFit(), Theme.Kind.NEUTRAL),
                "Fit the whole timeline"));
        int total = session.totalTicks();
        parts.add(Theme.chip("Total: " + Theme.seconds(total) + " (" + total + "t)", Theme.INFO));
        parts.add(Theme.chip(Theme.plural(countSteps(), "step"), Theme.TEXT_SECONDARY));
        return parts;
    }

    private int countSteps() {
        ProjectModel.SceneDef scene = session.scene();
        if (scene == null) {
            return 0;
        }
        int count = 0;
        for (Step step : scene.steps) {
            if (step.enabled) {
                count++;
            }
        }
        return count;
    }

    private void rebuildStrip() {
        cardIndex.clear();
        cards.clear();
        List<UIElement> copy = new ArrayList<>(cardsRow.getChildren());
        for (UIElement child : copy) {
            cardsRow.removeChild(child);
        }
        List<UIElement> rulerCopy = new ArrayList<>(rulerRow.getChildren());
        for (UIElement child : rulerCopy) {
            rulerRow.removeChild(child);
        }
        ProjectModel.SceneDef scene = session.scene();
        if (scene == null || scene.steps.isEmpty()) {
            cardsRow.addChild(Theme.muted("No actions yet. Add one from the palette."));
            return;
        }
        geometry.clear();
        float gap = gapAt(zoom);
        cardsRow.layout(l -> l.gapAll(gap));
        float x = 0f;
        int startTick = 0;
        for (int i = 0; i < scene.steps.size(); i++) {
            Step step = scene.steps.get(i);
            float width = cardWidth(step, i);
            int duration = clockAdvance(step);
            geometry.add(new float[]{x, width, startTick, duration});
            x += width + gap;
            startTick += duration;
            if (i == dragFrom) {
                cardsRow.addChild(gap(width));
                continue;
            }
            Button card = card(step, i);
            cardIndex.put(card, i);
            cards.add(card);
            cardsRow.addChild(card);
        }
        expectedTrackWidth = x - gap + Theme.GAP_XS * 2f;
        rebuildRuler();
        caret = new UIElement();
        caret.layout(l -> l.width(CARET_WIDTH)
                .height(CARET_HEIGHT)
                .marginLeft(-CARET_WIDTH)
                .marginRight(-CARET_WIDTH)
                .flexShrink(0f));
        caret.style(s -> s.backgroundTexture(Theme.rect(Theme.ACCENT)));
        caret.setDisplay(false);
        cardsRow.addChild(caret);

        timeTrack.removeChild(playhead);
        timeTrack.addChild(playhead);
        syncPlayback();
    }

    private void rebuildRuler() {
        int lastSecond = -1;
        float lastLabel = 0f;
        for (float[] entry : geometry) {
            float startX = entry[0];
            float width = entry[1];
            float startTick = entry[2];
            float duration = entry[3];
            if (duration <= 0f) {
                continue;
            }
            float perTick = width / duration;
            for (int second = (int) Math.floor(startTick / 20f) + 1;
                 second * 20f <= startTick + duration + 0.01f; second++) {
                if (second <= lastSecond) {
                    continue;
                }
                lastSecond = second;
                float x = startX + (second * 20f - startTick) * perTick;
                boolean labelled = x - lastLabel >= RULER_LABEL_SPACING;
                if (labelled) {
                    lastLabel = x;
                }
                rulerRow.addChild(rulerMark(second, x, labelled));
            }
        }
        rulerRow.addChild(rulerMark(0, 0f, true));
    }

    private UIElement rulerMark(int second, float x, boolean labelled) {
        UIElement mark = new UIElement();
        mark.setAllowHitTest(false);
        mark.layout(l -> {
            l.positionType(dev.vfyjxf.taffy.style.TaffyPosition.ABSOLUTE);
            l.left(x);
            l.bottom(0f);
            l.width(1f);
            l.height(RULER_HEIGHT);
        });
        mark.style(s -> s.backgroundTexture(Theme.rect(Theme.BORDER)));
        if (!labelled) {
            return mark;
        }
        Label caption = Theme.caption(second + "s", Theme.TEXT_DISABLED, 34f, Horizontal.LEFT);
        caption.layout(l -> {
            l.positionType(dev.vfyjxf.taffy.style.TaffyPosition.ABSOLUTE);
            l.left(2f);
            l.top(0f);
        });
        mark.addChild(caption);
        return mark;
    }

    private float xForTick(int tick) {
        if (geometry.isEmpty() || tick <= 0) {
            return 0f;
        }
        for (float[] entry : geometry) {
            float startX = entry[0];
            float width = entry[1];
            float startTick = entry[2];
            float duration = entry[3];
            if (duration > 0f && tick >= startTick && tick < startTick + duration) {
                return startX + (tick - startTick) / duration * width;
            }
        }
        float[] last = geometry.get(geometry.size() - 1);
        if (tick >= last[2] + last[3]) {
            return last[0] + last[1];
        }
        return 0f;
    }

    private static int clockAdvance(Step step) {
        if (step == null || !step.enabled) {
            return 0;
        }
        return net.multyfora.easyponders.ponder.TimelineClock.idleDuration(step)
                + net.multyfora.easyponders.ponder.TimelineClock.effectiveWait(step);
    }

    private Theme.Kind cardKind(int index) {
        ProjectModel.SceneDef scene = session.scene();
        Step step = scene == null || index >= scene.steps.size() ? null : scene.steps.get(index);
        if (index == session.stepIndex()) {
            return Theme.Kind.SELECTED;
        }
        return step != null && step.enabled ? Theme.Kind.NEUTRAL : Theme.Kind.DISABLED;
    }

    private float textWidth(Step step, int index) {
        String name = cardTitle(step, index);
        String subtitle = runningSubtitleOf(step, index);
        return Math.max(
                GLYPH_INDENT + Theme.textWidth(name) + CHIP_GUTTER + CHIP_SIZE
                        + CARD_PADDING * 2f + 2f,
                GLYPH_INDENT + Theme.textWidth(subtitle) + CARD_PADDING * 2f + Theme.GAP_MD);
    }

    private float naturalWidth(Step step, int index) {
        int ticks = EditorSession.stepDuration(step);
        return Math.max(textWidth(step, index), Math.max(ticks * PIXELS_PER_TICK, MIN_CARD_WIDTH));
    }

    private float cardWidth(Step step, int index) {
        return Math.max(SLIVER_WIDTH, naturalWidth(step, index) * zoom);
    }

    private String runningSubtitleOf(Step step, int index) {
        if (!step.enabled) {
            return "#" + (index + 1) + " · off";
        }
        int start = session.stepStartTick(index);
        int own = net.multyfora.easyponders.ponder.TimelineClock.ownTicks(step);
        String ownText = own > 0 ? own + "t" : "instant";
        return "#" + (index + 1) + " \u00b7 t=" + start + " \u00b7 " + ownText;
    }

    private static String cardTitle(Step step, int index) {
        if (InstructionRegistry.CUSTOM_IMPORTED.equals(step.type)) {
            String label = step.stringParam("label", "").trim();
            return label.isEmpty() ? "Imported" : "Imported: " + label;
        }
        InstructionRegistry.StepType type = InstructionRegistry.get(step.type);
        return type == null ? step.type : type.label();
    }

    private record CardMetrics(String name, String subtitle, float content, float titleWidth, String title) {
    }

    private static CardMetrics metrics(Step step, String name, String subtitle, float width) {
        float content = Math.max(0f, width - CARD_PADDING * 2f);
        float titleWidth = content - GLYPH_INDENT - CHIP_GUTTER - CHIP_SIZE;
        return new CardMetrics(name, subtitle, content, titleWidth, Theme.fitToWidth(name, titleWidth));
    }

    static int stepColor(Step step) {
        return typeColor(step.type);
    }

    static int typeColor(String typeId) {
        switch (typeId == null ? "" : typeId) {
            case InstructionRegistry.SCENE_IDLE, InstructionRegistry.SCENE_IDLE_SECONDS -> {
                return Theme.STEP_IDLE;
            }
            case InstructionRegistry.SCENE_KEYFRAME, InstructionRegistry.SCENE_LAZY_KEYFRAME -> {
                return Theme.KEYFRAME;
            }
            case InstructionRegistry.SCENE_ROTATE_CAMERA_Y, InstructionRegistry.SCENE_ROTATE_CAMERA -> {
                return Theme.STEP_CAMERA;
            }
            case InstructionRegistry.OVERLAY_TEXT, InstructionRegistry.OVERLAY_CONTROLS -> {
                return Theme.STEP_TEXT;
            }
            default -> {
            }
        }
        InstructionRegistry.StepType type = InstructionRegistry.get(typeId);
        return type == null ? Theme.STEP_BLOCKS : Theme.stepTint(type.category());
    }

    private static UIElement gap(float width) {
        UIElement spacer = new UIElement();
        spacer.layout(l -> l.width(width).height(CARD_HEIGHT).flexShrink(0f));
        return spacer;
    }

    private void listenForPress(Button card, int index, UIElement ignore) {
        card.addEventListener(UIEvents.MOUSE_DOWN, event -> {
            if (event.button != 0 && event.button != 1) {
                return;
            }
            if (ignore != null && event.target != null && ignore.isAncestorOf(event.target)) {
                return;
            }
            dragFrom = index;
            pressX = event.x;
            pressY = event.y;
            dragButton = event.button;
            dropTarget = index;
            liftCard(card, index);
            net.multyfora.easyponders.EasyPonders.LOGGER.info(
                    "EasyPonders: picked up action {} with button {} at {},{}",
                    index + 1, event.button, event.x, event.y);
        }, true);
    }

    private Button card(Step step, int index) {
        boolean selected = index == session.stepIndex();
        InstructionRegistry.StepType type = InstructionRegistry.get(step.type);
        String name = cardTitle(step, index);
        int ticks = EditorSession.stepDuration(step);
        int color = stepColor(step);

        String subtitle = runningSubtitleOf(step, index);

        float width = cardWidth(step, index);
        boolean full = width >= textWidth(step, index) - 0.5f;
        boolean labelled = full || width >= GLYPH_INDENT + CARD_PADDING * 2f + 12f;
        boolean glyphOnly = !labelled && width >= Theme.ICON_BUTTON_GLYPH + 4f;
        float padding = labelled ? CARD_PADDING : glyphOnly ? (width - Theme.ICON_BUTTON_GLYPH) / 2f : 0f;
        CardMetrics metrics = metrics(step, name, subtitle, width);
        float content = metrics.content();
        float titleWidth = full ? metrics.titleWidth() : Math.max(0f, content - GLYPH_INDENT);
        String title = full ? metrics.title() : Theme.fitToWidth(name, titleWidth);

        Button card = Theme.button(null, e -> {
            session.selectStep(index);
            onMutate.run();
        }, cardKind(index));
        card.noText();
        int face = selected ? Theme.SELECTED : Theme.mix(Theme.PANEL_BG_ALT, color, full ? 0.06f : 0.3f);
        int border = selected ? Theme.ACCENT : Theme.mix(Theme.BORDER, color, 0.22f);
        int hoverBorder = selected ? Theme.ACCENT : Theme.mix(Theme.BORDER, color, 0.55f);
        card.buttonStyle(bs -> bs
                .baseTexture(IGuiTexture.EMPTY)
                .hoverTexture(IGuiTexture.EMPTY)
                .pressedTexture(IGuiTexture.EMPTY));
        Theme.fadeTexture(card,
                Theme.face(face, border, Theme.RADIUS_CARD),
                Theme.face(Theme.mix(face, Theme.GLOW_NEUTRAL, 0.1f), hoverBorder, Theme.RADIUS_CARD));
        card.layout(l -> {
            l.flexDirection(FlexDirection.COLUMN);
            l.alignItems(labelled ? AlignItems.FLEX_START : AlignItems.CENTER);
            l.justifyContent(YogaJustify.CENTER);
            l.gapAll(Theme.GAP_XS);
            l.width(width);
            l.height(CARD_HEIGHT);
            l.flexShrink(0);
            l.paddingAll(padding);
        });
        UIElement glyph = Theme.iconImage(type == null ? IGuiTexture.EMPTY
                : StudioIcons.of(ActionPalette.iconSlot(type)).copy()
                        .setColor(step.enabled ? color : Theme.TEXT_DISABLED), Theme.ICON_BUTTON_GLYPH);
        if (!labelled) {
            if (glyphOnly) {
                card.addChild(glyph);
            }
            Theme.tooltip(card, cardTooltip(step, name, ticks));
            listenForPress(card, index, null);
            return card;
        }

        Button remove = Theme.button(null, e -> {
            e.stopPropagation();
            Runnable drop = () -> {
                session.selectStep(index);
                session.deleteStep();
                onMutate.run();
            };
            if (Config.confirmDestructive()) {
                Dialogs.confirm("Delete action " + (index + 1) + "?", drop);
            } else {
                drop.run();
            }
        }, Theme.Kind.GHOST);
        remove.noText();
        remove.addPreIcon(StudioIcons.of("delete").copy());
        UIElement removeGlyph = remove.getChildren().get(0);
        removeGlyph.layout(l -> {
            l.width(StudioIcons.CELL);
            l.height(StudioIcons.CELL);
            l.flexShrink(0);
        });
        remove.buttonStyle(bs -> bs
                .baseTexture(IGuiTexture.EMPTY)
                .hoverTexture(IGuiTexture.EMPTY)
                .pressedTexture(IGuiTexture.EMPTY));
        Theme.fadeTexture(remove,
                Theme.face(0x00000000, 0x00000000, Theme.RADIUS_BUTTON),
                Theme.face(Theme.DANGER, Theme.DANGER_BORDER, Theme.RADIUS_BUTTON));
        remove.layout(l -> {
            l.width(CHIP_SIZE);
            l.height(CHIP_SIZE);
            l.flexShrink(0);
            l.paddingHorizontal(0f);
            l.paddingVertical(0f);
            l.alignItems(AlignItems.CENTER);
            l.justifyContent(YogaJustify.CENTER);
        });
        Theme.tintOnHover(remove, removeGlyph, Theme.TEXT_DISABLED, Theme.TEXT_ON_ACCENT);
        Theme.tooltip(remove, "Delete this action");

        UIElement titleRow = Theme.row(CHIP_GUTTER, AlignItems.CENTER);
        titleRow.layout(l -> {
            l.widthPercent(100);
            l.flexShrink(0);
            l.minWidth(0);
        });
        Label nameLabel =
                Theme.caption(title, step.enabled ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED, titleWidth, Horizontal.LEFT);
        Label metaLabel = Theme.monoCaption(
                Theme.fitToWidth(subtitle, content - GLYPH_INDENT, Theme.FONT_MONO),
                step.enabled ? Theme.TEXT_SECONDARY : Theme.TEXT_MUTED, content, Horizontal.LEFT);
        metaLabel.layout(l -> l.paddingLeft(GLYPH_INDENT));
        titleRow.addChild(glyph);
        titleRow.addChild(nameLabel);
        if (full) {
            titleRow.addChild(remove);
        }
        card.addChild(titleRow);
        card.addChild(metaLabel);
        if (step.enabled) {
            Theme.fadeCaption(card, metaLabel, Theme.TEXT_MUTED, Theme.TEXT_SECONDARY);
        }

        Theme.tooltip(card, cardTooltip(step, name, ticks));
        listenForPress(card, index, full ? remove : null);
        return card;
    }

    private static String[] cardTooltip(Step step, String name, int ticks) {
        StringBuilder tooltip = new StringBuilder(name);
        if (step.enabled && ticks > 0) {
            tooltip.append("\n").append(Theme.ticks(ticks));
        }
        if (step.keyframe) {
            tooltip.append("\nKeyframe");
        }
        int wait = net.multyfora.easyponders.ponder.TimelineClock.effectiveWait(step);
        if (wait > 0) {
            tooltip.append("\nWait +").append(wait).append("t");
        }
        if (!step.enabled) {
            tooltip.append("\nDisabled: skipped at runtime");
        }
        return tooltip.toString().split("\n");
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
