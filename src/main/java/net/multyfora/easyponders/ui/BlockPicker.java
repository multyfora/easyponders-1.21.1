package net.multyfora.easyponders.ui;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import dev.vfyjxf.taffy.style.AlignItems;
import dev.vfyjxf.taffy.style.FlexDirection;
import dev.vfyjxf.taffy.style.TaffyPosition;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

public final class BlockPicker {
    private static final float MARGIN = 6f;
    private static final float PANEL_WIDTH = 264f;
    private static final float PANEL_HEIGHT = 320f;
    private static final float ROW_HEIGHT = Theme.CONTROL_HEIGHT;
    private static final float ROW_GAP = Theme.GAP_XS;
    private static final float ROW_PAD = Theme.GAP_SM;
    private static final float ICON = 16f;
    private static final String TITLE = "Select blocks";

    static final int PAGE_ROWS = 100;

    private static final float AT_END = 1f;

    record Candidate(ResourceLocation id, String label, String search, String folded) {
        static Candidate of(String id, String label) {
            ResourceLocation location = ResourceLocation.parse(id);
            return new Candidate(location, label, searchKey(label, location), fold(label));
        }
    }

    static final Comparator<Candidate> BY_NAME =
            Comparator.comparing(Candidate::label, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(candidate -> candidate.id().toString());

    static Set<String> sharedNames(List<Candidate> candidates) {
        Map<String, Integer> counts = new HashMap<>();
        for (Candidate candidate : candidates) {
            counts.merge(candidate.folded(), 1, Integer::sum);
        }
        counts.values().removeIf(count -> count < 2);
        return counts.keySet();
    }

    private static String fold(String text) {
        return text.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    static String normalize(String text) {
        return text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
    }

    static String searchKey(String label, ResourceLocation id) {
        return normalize(label + " " + id);
    }

    static boolean matches(Candidate candidate, String filter) {
        String needle = normalize(filter);
        return needle.isEmpty() || candidate.search().contains(needle);
    }

    private static final class Row {
        private final Button button;
        private final List<UIElement> tinted = new ArrayList<>();
        private final Label label;

        private Row(Button button, Label label, List<UIElement> tinted) {
            this.button = button;
            this.label = label;
            this.tinted.addAll(tinted);
        }

        private void paint(boolean current, boolean focused) {
            Theme.setEnabled(button, true, focused ? Theme.Kind.PRIMARY
                    : current ? Theme.Kind.SELECTED : Theme.Kind.NEUTRAL);
            int color = focused ? Theme.TEXT_ON_ACCENT : Theme.TEXT_PRIMARY;
            label.textStyle(ts -> ts.textColor(color).textShadow(false).textAlignVertical(com.lowdragmc.lowdraglib2.gui.ui.data.Vertical.CENTER));
            for (UIElement element : tinted) {
                element.style(s -> s.color(color));
            }
        }
    }

    private final Consumer<ResourceLocation> onPick;
    private final UIElement panel = new UIElement();
    private final ScrollerView list = Theme.styleMenu(new ScrollerView());
    private final TextField search;
    private final List<Row> rows = new ArrayList<>();
    private final List<Candidate> matches = new ArrayList<>();

    private List<Candidate> candidates;
    private UIElement host;
    private Set<String> shared = Set.of();
    private String selected = "";
    private int highlight = -1;
    private boolean open;
    private float pendingOffset = -1f;

    public BlockPicker(Consumer<ResourceLocation> onPick) {
        this.onPick = onPick;

        search = Theme.search("Search blocks or ids…", text -> fill(text));
        search.layout(l -> {
            l.widthPercent(100);
            l.flexShrink(0);
            l.flexGrow(0);
        });

        UIElement title = Theme.accent(TITLE);
        title.layout(l -> l.flexShrink(0));
        UIElement header = Theme.row(Theme.GAP_SM, AlignItems.CENTER, title, Theme.spacer());
        header.layout(l -> {
            l.widthPercent(100);
            l.height(Theme.CONTROL_HEIGHT);
            l.flexShrink(0);
        });

        list.scrollerStyle(style -> style.mode(ScrollerMode.VERTICAL));
        list.layout(l -> {
            l.widthPercent(100);
            l.flexGrow(1);
            l.flexShrink(1);
            l.minHeight(0);
        });
        list.verticalScroller.layout(l -> l.marginRight(3f));
        list.verticalScroller.setOnValueChanged(value -> onScrolled());
        list.addEventListener(UIEvents.MOUSE_WHEEL, this::onWheel, true);
        list.viewContainer.addEventListener(UIEvents.LAYOUT_CHANGED, this::onContainerLayoutChanged);

        UIElement stack = new UIElement();
        stack.layout(l -> {
            l.flexDirection(FlexDirection.COLUMN);
            l.widthPercent(100);
            l.heightPercent(100);
            l.gapAll(Theme.GAP_SM);
        });
        stack.addChildren(header, search, list);

        panel.addChild(stack);
        panel.layout(l -> {
            l.positionType(TaffyPosition.ABSOLUTE);
            l.width(PANEL_WIDTH);
            l.height(PANEL_HEIGHT);
            l.paddingAll(Theme.GAP_MD);
        });
        panel.setDisplay(false);
        panel.setOverflowVisible(false);
        panel.style(s -> s.backgroundTexture(Theme.panel(Theme.PANEL_BG_ALT,
                Theme.mix(Theme.BORDER, Theme.GLOW_NEUTRAL, 0.35f))));
        panel.addEventListener(UIEvents.KEY_DOWN, this::onKeyDown, true);
    }

    public UIElement panel() {
        return panel;
    }

    public boolean isOpen() {
        return open;
    }

    public void attachTo(UIElement editorRoot) {
        this.host = editorRoot;
        editorRoot.addEventListener(UIEvents.MOUSE_DOWN, event -> {
            if (!open || panel.isSelfOrChildHover()) {
                return;
            }
            close();
            event.stopPropagation();
        }, true);
    }

    public void open(UIElement trigger, ResourceLocation currentId) {
        if (host == null) {
            return;
        }
        if (candidates == null) {
            candidates = collect();
            shared = sharedNames(candidates);
        }
        selected = currentId == null ? "" : currentId.toString();
        search.setText("", false);
        fill("");

        float left = trigger.getPositionX() - host.getContentX();
        float top = trigger.getPositionY() - host.getContentY() - PANEL_HEIGHT;
        float rightmost = host.getContentWidth() - PANEL_WIDTH - MARGIN;
        panel.layout(l -> l
                .left(Math.max(MARGIN, Math.min(left, rightmost)))
                .top(Math.max(MARGIN, top)));
        open = true;
        panel.setDisplay(true);
        search.focus();
    }

    public void close() {
        if (!open) {
            return;
        }
        open = false;
        highlight = -1;
        panel.setDisplay(false);
    }

    private void fill(String filter) {
        if (candidates == null) {
            return;
        }
        for (UIElement child : new ArrayList<>(list.viewContainer.getChildren())) {
            list.viewContainer.removeChild(child);
        }
        rows.clear();
        matches.clear();
        pendingOffset = -1f;
        list.verticalScroller.setNormalizedValue(0f);

        for (Candidate candidate : candidates) {
            if (matches(candidate, filter)) {
                matches.add(candidate);
            }
        }
        fillRows(PAGE_ROWS);
        if (matches.isEmpty()) {
            list.viewContainer.addChild(Theme.emptyState("No block matches '" + filter + "'",
                    "Try a shorter search, e.g. 'gear' or 'stone'."));
        }
        highlight = -1;
    }

    private void fillRows(int howMany) {
        int end = Math.min(matches.size(), rows.size() + howMany);
        for (int index = rows.size(); index < end; index++) {
            Candidate candidate = matches.get(index);
            Row row = row(candidate);
            rows.add(row);
            list.viewContainer.addChild(row.button);
        }
    }

    private boolean loadMore() {
        if (rows.size() >= matches.size()) {
            return false;
        }
        pendingOffset = contentOffset();
        fillRows(PAGE_ROWS);
        return true;
    }

    private float contentOffset() {
        return list.verticalScroller.getNormalizedValue() * scrollSpan();
    }

    private float scrollSpan() {
        return Math.max(0f, list.getContainerHeight() - list.viewPort.getContentHeight());
    }

    static float valueForOffset(float offset, float span) {
        if (span <= 0f) {
            return 0f;
        }
        return Math.min(1f, offset / span);
    }

    private void onContainerLayoutChanged(UIEvent event) {
        if (pendingOffset < 0f) {
            return;
        }
        float offset = pendingOffset;
        pendingOffset = -1f;
        list.verticalScroller.setNormalizedValue(valueForOffset(offset, scrollSpan()));
    }

    private boolean atEnd() {
        return atEnd(list.verticalScroller.getNormalizedValue());
    }

    static boolean atEnd(float scrollValue) {
        return scrollValue >= AT_END;
    }

    private void onScrolled() {
        if (atEnd()) {
            loadMore();
        }
    }

    private void onWheel(UIEvent event) {
        if (event.deltaY < 0 && atEnd()) {
            loadMore();
        }
    }

    private Row row(Candidate candidate) {
        Button button = Theme.button(null, e -> pick(candidate), Theme.Kind.NEUTRAL);
        button.noText();
        button.layout(l -> {
            l.widthPercent(100);
            l.height(ROW_HEIGHT);
            l.flexShrink(0);
            l.justifyContent(org.appliedenergistics.yoga.YogaJustify.FLEX_START);
            l.paddingAll(0f);
        });

        UIElement icon = iconOf(candidate);
        Label label = Theme.label(candidate.label());
        boolean ambiguous = shared.contains(candidate.folded());
        List<UIElement> children = ambiguous
                ? List.of(icon, label, Theme.spacer(), Theme.muted(candidate.id().getNamespace()))
                : List.of(icon, label, Theme.spacer());
        UIElement body = Theme.row(Theme.GAP_SM, AlignItems.CENTER, children.toArray(UIElement[]::new));
        body.layout(l -> {
            l.widthPercent(100);
            l.heightPercent(100);
            l.paddingHorizontal(ROW_PAD);
        });
        body.setOverflowVisible(false);
        button.addChild(body);

        Row row = new Row(button, label, List.of(icon));
        row.paint(candidate.id().toString().equals(selected), false);
        return row;
    }

    private static UIElement iconOf(Candidate candidate) {
        Block block = BuiltInRegistries.BLOCK.get(candidate.id());
        Item item = block == null ? Items.AIR : block.asItem();
        if (item != null && item != Items.AIR) {
            return ItemIcon.of(new ItemStack(item), ICON);
        }
        UIElement swatch = new UIElement();
        swatch.style(s -> s.backgroundTexture(Theme.plate(Theme.INSET_BG, Theme.BORDER_SOFT, 2f)));
        swatch.layout(l -> {
            l.width(ICON);
            l.height(ICON);
            l.flexShrink(0);
        });
        return swatch;
    }

    private void pick(Candidate candidate) {
        close();
        onPick.accept(candidate.id());
    }

    private void onKeyDown(UIEvent event) {
        if (!open) {
            return;
        }
        switch (event.keyCode) {
            case GLFW.GLFW_KEY_DOWN -> move(1);
            case GLFW.GLFW_KEY_UP -> move(-1);
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                if (highlight < 0 || highlight >= rows.size()) {
                    return;
                }
                pick(matches.get(highlight));
            }
            case GLFW.GLFW_KEY_ESCAPE -> close();
            default -> {
                return;
            }
        }
        event.stopPropagation();
    }

    static int nextHighlight(int current, int delta, int count) {
        if (count <= 0) {
            return -1;
        }
        int next = current < 0 ? (delta > 0 ? 0 : count - 1)
                : Math.max(0, Math.min(count - 1, current + delta));
        return next == current ? -1 : next;
    }

    private void move(int delta) {
        int next = nextHighlight(highlight, delta, rows.size());
        boolean paged = next < 0 && wantsNextPage(highlight, delta, rows.size()) && loadMore();
        if (paged) {
            next = nextHighlight(highlight, delta, rows.size());
        }
        if (next < 0) {
            return;
        }
        paintRow(highlight, false);
        highlight = next;
        paintRow(highlight, true);
        if (paged) {
            pendingOffset = offsetForRow(highlight);
            return;
        }
        scrollHighlightIntoView();
    }

    static boolean wantsNextPage(int current, int delta, int loaded) {
        return delta > 0 && current >= 0 && current == loaded - 1;
    }

    private void paintRow(int index, boolean focused) {
        if (index < 0 || index >= rows.size()) {
            return;
        }
        rows.get(index).paint(matches.get(index).id().toString().equals(selected), focused);
    }

    private void scrollHighlightIntoView() {
        float view = list.getContentHeight();
        float span = scrollSpan();
        if (view <= 0f || span <= 0f) {
            return;
        }
        list.verticalScroller.setNormalizedValue(valueForOffset(offsetForRow(highlight), span));
    }

    private float offsetForRow(int index) {
        float centre = Theme.GAP_SM + index * (ROW_HEIGHT + ROW_GAP) + ROW_HEIGHT / 2f;
        return Math.max(0f, centre - list.viewPort.getContentHeight() / 2f);
    }

    private List<Candidate> collect() {
        List<Candidate> result = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
            if (block == null || id == null) {
                continue;
            }
            String label = block.getName().getString();
            result.add(new Candidate(id, label, searchKey(label, id), fold(label)));
        }
        result.sort(BY_NAME);
        return result;
    }
}
