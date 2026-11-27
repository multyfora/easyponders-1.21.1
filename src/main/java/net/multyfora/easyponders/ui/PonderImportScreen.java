package net.multyfora.easyponders.ui;

import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.texture.Icons;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;
import dev.vfyjxf.taffy.style.AlignItems;
import dev.vfyjxf.taffy.style.FlexDirection;
import dev.vfyjxf.taffy.style.FlexWrap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.multyfora.easyponders.EasyPonders;
import net.multyfora.easyponders.ponder.AnchorIds;
import net.multyfora.easyponders.ponder.ProjectStore;
import net.multyfora.easyponders.ponder.importer.PonderImporter;
import net.multyfora.easyponders.ponder.importer.PonderSources;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class PonderImportScreen {
    private PonderImportScreen() {
    }

    private record Entry(ResourceLocation item, ItemStack stack, int scenes, Set<String> mods,
                         boolean imported, boolean hasProject) {
        String searchText() {
            return (item + " " + String.join(" ", mods) + " "
                    + stack.getHoverName().getString()).toLowerCase(Locale.ROOT);
        }
    }

    public static ModularUI create() {
        return create("");
    }

    private static ModularUI create(String message) {
        List<Entry> entries = entries();

        ScrollerView grid = Theme.styleScroller(new ScrollerView(), Theme.PANEL_BG);
        grid.layout(l -> {
            l.flexGrow(1);
            l.flexShrink(1);
            l.minHeight(0);
        });
        grid.viewContainer.layout(l -> {
            l.flexDirection(FlexDirection.ROW);
            l.flexWrap(FlexWrap.WRAP);
            l.alignItems(AlignItems.CENTER);
            l.gapAll(Theme.GAP_SM);
            l.paddingAll(Theme.GAP_MD);
        });
        fill(grid, entries, "");

        TextField search = Theme.search("Search items or mods…", text ->
                fill(grid, entries, text == null ? "" : text.trim().toLowerCase(Locale.ROOT)));
        search.layout(l -> {
            l.width(240);
            l.flexShrink(0);
        });

        UIElement bar = Theme.bar(
                Theme.heading("Import a Ponder"),
                Theme.muted(Theme.plural(entries.size(), "item") + " with Ponder scenes from other mods"),
                Theme.spacer(),
                search,
                Theme.button("Back", Icons.LEFT_ARROW_NO_BAR, e -> EditorOpener.open(), Theme.Kind.NEUTRAL));

        UIElement hint = Theme.note(
                "Click an item to copy all of its Ponder scenes into a project you can edit. The copies "
                        + "replace the originals in the Ponder screen; turn that off per scene in the Scene tab.",
                Theme.TEXT_MUTED);
        hint.layout(l -> {
            l.paddingHorizontal(Theme.GAP_MD);
            l.flexShrink(0);
        });

        UIElement root = new UIElement();
        root.layout(l -> {
            l.flexDirection(FlexDirection.COLUMN);
            l.widthPercent(100);
            l.heightPercent(100);
            l.paddingAll(Theme.GAP_MD);
            l.gapAll(Theme.GAP_MD);
        });
        root.setOverflowVisible(false);
        Theme.withPanel(root, Theme.BACKDROP);
        root.addChildren(bar, hint);
        if (!message.isEmpty()) {
            UIElement note = Theme.note(message, Theme.WARN);
            note.layout(l -> {
                l.paddingHorizontal(Theme.GAP_MD);
                l.flexShrink(0);
            });
            root.addChild(note);
        }
        root.addChild(grid);
        return ModularUI.of(UI.of(root));
    }

    private static List<Entry> entries() {
        Map<ResourceLocation, List<PonderSources.Source>> byItem = new LinkedHashMap<>();
        for (PonderSources.Source source : PonderSources.all()) {
            byItem.computeIfAbsent(source.component(), k -> new ArrayList<>()).add(source);
        }
        Set<String> projects = new HashSet<>();
        for (ProjectStore.LoadedProject loaded : ProjectStore.loadAll()) {
            projects.add(AnchorIds.normalize(loaded.project().anchorItem));
        }
        List<Entry> entries = new ArrayList<>();
        for (Map.Entry<ResourceLocation, List<PonderSources.Source>> item : byItem.entrySet()) {
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(item.getKey()));
            if (stack.isEmpty() || stack.getItem() == Items.AIR) {
                continue;
            }
            Set<String> mods = new LinkedHashSet<>();
            boolean imported = true;
            for (PonderSources.Source source : item.getValue()) {
                mods.add(source.namespace());
                imported &= source.hidden();
            }
            entries.add(new Entry(item.getKey(), stack, item.getValue().size(), mods, imported,
                    projects.contains(AnchorIds.normalize(item.getKey().toString()))));
        }
        entries.sort(java.util.Comparator.comparing((Entry e) -> e.item().getNamespace())
                .thenComparing(e -> e.stack().getHoverName().getString().toLowerCase(Locale.ROOT)));
        return entries;
    }

    private static void fill(ScrollerView grid, List<Entry> entries, String filter) {
        for (UIElement child : new ArrayList<>(grid.viewContainer.getChildren())) {
            grid.viewContainer.removeChild(child);
        }
        int shown = 0;
        for (Entry entry : entries) {
            if (!filter.isEmpty() && !entry.searchText().contains(filter)) {
                continue;
            }
            shown++;
            grid.viewContainer.addChild(card(entry));
        }
        if (shown == 0) {
            grid.viewContainer.addChild(entries.isEmpty()
                    ? Theme.emptyState("No Ponder scenes to import",
                            "No other mod has registered a Ponder scene. Install one that has (Create does).")
                    : Theme.emptyState("No item matches '" + filter + "'",
                            "Try a mod id such as 'create' or 'aeronautics', or part of an item id."));
        }
    }

    private static UIElement card(Entry entry) {
        Button card = new Button();
        card.noText();
        card.layout(l -> {
            l.flexDirection(FlexDirection.COLUMN);
            l.alignItems(AlignItems.CENTER);
            l.gapAll(Theme.GAP_XS);
            l.paddingAll(0f);
            l.paddingTop(Theme.GAP_SM);
            l.paddingHorizontal(Theme.GAP_XS);
            l.paddingBottom(Theme.GAP_XS);
            l.width(76);
            l.height(92);
            l.flexShrink(0);
        });
        card.buttonStyle(bs -> bs
                .baseTexture(IGuiTexture.EMPTY)
                .hoverTexture(IGuiTexture.EMPTY)
                .pressedTexture(IGuiTexture.EMPTY));
        int border = entry.imported() ? Theme.mix(Theme.BORDER, Theme.ACCENT, 0.45f) : Theme.BORDER;
        Theme.fadeTexture(card,
                Theme.face(Theme.PANEL_BG_ALT, border, Theme.RADIUS_CARD),
                Theme.face(Theme.mix(Theme.PANEL_BG_ALT, Theme.GLOW_NEUTRAL, 0.1f),
                        Theme.mix(Theme.BORDER, Theme.ACCENT, 0.45f), Theme.RADIUS_CARD));
        card.setOnClick(e -> importItem(entry));

        String scenes = Theme.plural(entry.scenes(), "scene");
        String state = entry.imported()
                ? "Imported - the project's copies replace these scenes. Click to open it"
                : entry.hasProject()
                        ? "Has a project: these scenes are added to it. Click to import"
                        : "Click to import into a new project";
        Theme.tooltip(card, entry.item().toString(), scenes + " from " + String.join(", ", entry.mods()), state);

        card.addChild(ItemIcon.of(entry.stack(), 40f));
        Label name = Theme.text(Theme.fitToWidth(Theme.shortId(entry.item().toString()), 68f),
                Theme.TEXT_SECONDARY, 0f);
        Theme.fadeCaption(card, name, Theme.TEXT_SECONDARY, Theme.TEXT_PRIMARY);
        card.addChild(name);
        Label count = Theme.text(entry.imported() ? "imported" : scenes,
                entry.imported() ? Theme.ACCENT : Theme.TEXT_MUTED, 0f);
        card.addChild(count);
        return card;
    }

    private static void importItem(Entry entry) {
        String anchor = entry.item().toString();
        if (entry.imported()) {
            EditorOpener.openProject(anchor);
            return;
        }
        PonderImporter.Summary summary;
        try {
            summary = PonderImporter.importItem(anchor);
        } catch (IOException | RuntimeException e) {
            EasyPonders.LOGGER.error("EasyPonders: importing the Ponder scenes of {} failed", anchor, e);
            EditorOpener.show(create("Could not import " + anchor + ": " + e.getMessage()));
            return;
        }
        toast(summary);
        EditorOpener.openProject(summary.anchorItem());
    }

    static void toast(PonderImporter.Summary summary) {
        String title = summary.scenes().isEmpty()
                ? "Nothing new to import for " + Theme.shortId(summary.anchorItem())
                : "Imported " + Theme.plural(summary.scenes().size(), "Ponder scene");
        String detail = summary.replayed() == 0
                ? Theme.plural(summary.converted(), "step") + ", all editable"
                : Theme.plural(summary.converted(), "editable step") + ", "
                        + summary.replayed() + " replayed from the original mod";
        for (PonderImporter.ImportedScene scene : summary.scenes()) {
            if (scene.problem() != null) {
                detail = scene.problem();
                break;
            }
        }
        SystemToast.addOrUpdate(Minecraft.getInstance().getToasts(),
                SystemToast.SystemToastId.PERIODIC_NOTIFICATION, Component.literal(title), Component.literal(detail));
    }
}
