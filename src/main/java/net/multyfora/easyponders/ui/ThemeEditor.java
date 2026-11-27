package net.multyfora.easyponders.ui;

import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ColorSelector;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Dialog;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import dev.vfyjxf.taffy.style.AlignItems;
import dev.vfyjxf.taffy.style.FlexDirection;
import net.minecraft.Util;
import org.appliedenergistics.yoga.YogaJustify;
import net.multyfora.easyponders.EasyPonders;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ThemeEditor {
    private static final float CARD_MAX_WIDTH = 920f;
    private static final float ROW_HEIGHT = 30f;
    private static final float SWATCH = 16f;
    private static final float HEX_WIDTH = 88f;
    private static final float PICKER_WIDTH = 240f;

    private ThemeEditor() {
    }

    public record Screen(ModularUI ui, Runnable cancel) {
    }

    public static Screen create(Runnable onBack) {
        State state = new State(onBack);
        return new Screen(ModularUI.of(UI.of(state.build())), state::cancel);
    }

    private static final class State {
        private final Runnable onBack;
        private final ThemePalette original;
        private ThemePalette working;

        private String selected = ThemePalette.tokens().get(0).id();
        private String filter = "";
        private boolean previewDirty = true;

        private UIElement root;
        private UIElement listHost;
        private UIElement detailHeader;
        private UIElement previewHost;
        private ColorSelector picker;
        private TextField nameField;
        private final Map<String, Row> rows = new LinkedHashMap<>();

        State(Runnable onBack) {
            this.onBack = onBack;
            this.original = Theme.palette().copy();
            this.working = original.copy();
        }

        UIElement build() {
            root = new UIElement();
            root.layout(l -> {
                l.flexDirection(FlexDirection.COLUMN);
                l.alignItems(AlignItems.CENTER);
                l.justifyContent(YogaJustify.CENTER);
                l.widthPercent(100);
                l.heightPercent(100);
                l.paddingAll(Theme.GAP_LG);
            });
            root.setOverflowVisible(false);
            root.style(s -> s.backgroundTexture(Theme.panel(Theme.BACKDROP)));
            root.addEventListener(UIEvents.TICK, e -> {
                if (previewDirty) {
                    previewDirty = false;
                    rebuildPreview();
                }
            });

            UIElement card = Theme.column(Theme.GAP_MD);
            card.layout(l -> {
                l.widthPercent(96);
                l.maxWidth(CARD_MAX_WIDTH);
                l.heightPercent(96);
                l.paddingAll(Theme.GAP_LG);
                l.gapAll(Theme.GAP_MD);
                l.flexShrink(0);
            });
            card.setOverflowVisible(false);
            Theme.withPanel(card, Theme.PANEL_BG);

            card.addChild(header());
            card.addChild(body());
            card.addChild(footer());
            root.addChild(card);

            rebuildRows();
            rebuildDetail();
            rebuildPreview();
            return root;
        }

        private UIElement header() {
            UIElement titles = Theme.column(Theme.GAP_XS);
            titles.layout(l -> l.flexShrink(1).minWidth(0));
            titles.addChild(Theme.title("UI theme"));
            titles.addChild(Theme.muted("Every colour the studio draws. Export to share a theme, import one to try it."));

            nameField = Theme.field(working.name());
            nameField.layout(l -> l.width(180f).flexGrow(0f).flexShrink(0f));
            nameField.setTextResponder(text -> working.setName(text));
            UIElement name = Theme.row(Theme.GAP_SM, AlignItems.CENTER,
                    Theme.inlineLabel("Name"), nameField);

            return Theme.row(Theme.GAP_MD, AlignItems.CENTER, titles, Theme.spacer(), name);
        }

        private UIElement body() {
            UIElement body = new UIElement();
            body.layout(l -> {
                l.flexDirection(FlexDirection.ROW);
                l.alignItems(AlignItems.STRETCH);
                l.gapAll(Theme.GAP_MD);
                l.widthPercent(100);
                l.flexGrow(1);
                l.flexShrink(1);
                l.minHeight(0);
            });
            body.setOverflowVisible(false);
            body.addChildren(listPanel(), detailPanel());
            return body;
        }

        private UIElement listPanel() {
            UIElement panel = Theme.column(Theme.GAP_SM);
            panel.layout(l -> {
                l.widthPercent(46);
                l.minWidth(300);
                l.heightPercent(100);
                l.minHeight(0);
                l.flexShrink(0);
            });
            panel.setOverflowVisible(false);
            panel.addChild(Theme.search("Search colours", text -> {
                filter = text == null ? "" : text;
                rebuildRows();
            }));

            ScrollerView scroller = Theme.styleScroller(new ScrollerView(), Theme.INSET_BG);
            scroller.layout(l -> {
                l.widthPercent(100);
                l.flexGrow(1);
                l.minHeight(0);
            });
            listHost = scroller.viewContainer;
            listHost.layout(l -> {
                l.flexDirection(FlexDirection.COLUMN);
                l.gapAll(Theme.GAP_XS);
                l.paddingAll(Theme.GAP_SM);
            });
            panel.addChild(scroller);
            return panel;
        }

        private UIElement detailPanel() {
            UIElement panel = Theme.column(Theme.GAP_SM);
            panel.layout(l -> {
                l.widthPercent(53);
                l.minWidth(260);
                l.heightPercent(100);
                l.minHeight(0);
                l.flexShrink(0);
            });
            panel.setOverflowVisible(false);

            ScrollerView scroller = Theme.styleScroller(new ScrollerView(), Theme.PANEL_BG_ALT);
            scroller.layout(l -> {
                l.widthPercent(100);
                l.flexGrow(1);
                l.minHeight(0);
            });
            UIElement host = scroller.viewContainer;
            host.layout(l -> {
                l.flexDirection(FlexDirection.COLUMN);
                l.alignItems(AlignItems.STRETCH);
                l.gapAll(Theme.GAP_MD);
                l.paddingAll(Theme.GAP_MD);
            });

            detailHeader = Theme.column(Theme.GAP_XS);
            detailHeader.setOverflowVisible(false);
            host.addChild(detailHeader);

            picker = new ColorSelector();
            picker.layout(l -> {
                l.width(PICKER_WIDTH);
                l.alignSelf(AlignItems.CENTER);
                l.flexShrink(0);
            });
            picker.setOnColorChangeListener(this::onPickerChange);
            stylePicker(picker);
            fixPickerPointer(picker);
            UIElement pickerWell = Theme.row(Theme.GAP_MD, AlignItems.CENTER);
            pickerWell.layout(l -> l.paddingAll(Theme.GAP_SM));
            pickerWell.addChild(picker);
            Theme.withInset(pickerWell);
            host.addChild(pickerWell);

            host.addChild(Theme.row(Theme.GAP_SM, AlignItems.CENTER,
                    Theme.button("Reset colour", e -> resetSelected(), Theme.Kind.NEUTRAL),
                    Theme.muted("Double-click a hex field to select it all.")));

            host.addChild(Theme.text("Preview", Theme.TEXT_SECONDARY, 0f));
            previewHost = Theme.column(Theme.GAP_MD);
            previewHost.layout(l -> l.widthPercent(100));
            previewHost.setOverflowVisible(false);
            host.addChild(previewHost);
            panel.addChild(scroller);
            return panel;
        }

        private UIElement footer() {
            return Theme.row(Theme.GAP_LG, AlignItems.CENTER,
                    Theme.row(Theme.GAP_SM, AlignItems.CENTER,
                            Theme.button("Reset to default", e -> resetAll(), Theme.Kind.NEUTRAL),
                            Theme.button("Open folder", e -> openFolder(), Theme.Kind.NEUTRAL)),
                    Theme.spacer(),
                    Theme.row(Theme.GAP_SM, AlignItems.CENTER,
                            Theme.button("Import…", e -> importTheme(), Theme.Kind.NEUTRAL),
                            Theme.button("Export…", e -> exportTheme(), Theme.Kind.NEUTRAL)),
                    Theme.row(Theme.GAP_SM, AlignItems.CENTER,
                            Theme.button("Cancel", e -> cancel(), Theme.Kind.NEUTRAL),
                            Theme.button("Apply", e -> applyAndStay(), Theme.Kind.SELECTED),
                            Theme.button("Done", e -> applyAndBack(), Theme.Kind.PRIMARY)));
        }

        private void rebuildRows() {
            for (UIElement child : new ArrayList<>(listHost.getChildren())) {
                listHost.removeChild(child);
            }
            rows.clear();
            String needle = filter.trim().toLowerCase(Locale.ROOT);
            for (ThemePalette.Token token : ThemePalette.tokens()) {
                if (!matches(token, needle)) {
                    continue;
                }
                Row row = new Row(token);
                rows.put(token.id(), row);
                listHost.addChild(row.root);
            }
            if (rows.isEmpty()) {
                listHost.addChild(Theme.note("No colour matches '" + filter + "'.", Theme.TEXT_MUTED));
            }
        }

        private static boolean matches(ThemePalette.Token token, String needle) {
            if (needle.isEmpty()) {
                return true;
            }
            return token.id().contains(needle)
                    || token.group().toLowerCase(Locale.ROOT).contains(needle)
                    || token.label().toLowerCase(Locale.ROOT).contains(needle);
        }

        private void refreshRowSelection() {
            for (Row row : rows.values()) {
                row.root.style(s -> s.backgroundTexture(rowFace(row.token.id())));
            }
        }

        private IGuiTexture rowFace(String id) {
            return id.equals(selected)
                    ? Theme.face(Theme.SELECTED, Theme.SELECTED_BORDER, Theme.RADIUS_BUTTON)
                    : IGuiTexture.EMPTY;
        }

        private void refreshRow(String id, boolean syncHex) {
            Row row = rows.get(id);
            if (row == null) {
                return;
            }
            row.swatch.style(s -> s.backgroundTexture(
                    Theme.face(working.get(id), Theme.BORDER, Theme.RADIUS_BUTTON)));
            if (syncHex && !isFocused(row.hex)) {
                row.hex.setText(ThemePalette.format(working.get(id)), false);
            }
        }

        private static boolean isFocused(TextField field) {
            var ui = field.getModularUI();
            return ui != null && ui.getFocusedElement() == field;
        }

        private void select(String id) {
            if (id.equals(selected)) {
                return;
            }
            selected = id;
            refreshRowSelection();
            rebuildDetail();
        }

        private void onPickerChange(int argb) {
            applyColor(selected, argb, true);
        }

        private void applyColor(String id, int argb, boolean syncHex) {
            if (working.get(id) == argb) {
                return;
            }
            working.set(id, argb);
            Theme.apply(working);
            refreshRow(id, syncHex);
            if (id.equals(selected)) {
                picker.setColor(argb, false);
            }
            previewDirty = true;
        }

        private void onHexInput(String id, String text) {
            if (!ThemePalette.isColor(text)) {
                return;
            }
            applyColor(id, ThemePalette.parse(text), false);
        }

        private void resetSelected() {
            applyColor(selected, ThemePalette.defaultOf(selected), true);
        }

        private void resetAll() {
            working.resetAll();
            Theme.apply(working);
            for (String id : new ArrayList<>(rows.keySet())) {
                refreshRow(id, true);
            }
            picker.setColor(working.get(selected), false);
            previewDirty = true;
        }

        private void commit() {
            Theme.apply(working);
            if (!ThemeStore.saveActive(working)) {
                EasyPonders.LOGGER.warn("EasyPonders: the theme stayed in memory only");
            }
        }

        private void applyAndStay() {
            commit();
            EditorOpener.openTheme(onBack);
        }

        private void applyAndBack() {
            commit();
            onBack.run();
        }

        private void cancel() {
            Theme.apply(original);
            onBack.run();
        }

        private void exportTheme() {
            Dialog.stringEditorDialog("Export theme", working.name(),
                    text -> text != null && !text.isBlank(),
                    name -> {
                        try {
                            var file = ThemeStore.export(working, name);
                            notify("Theme exported", "Wrote " + file + "\nCopy it to share, or Import… "
                                    + "to load another.");
                        } catch (IOException e) {
                            EasyPonders.LOGGER.warn("EasyPonders: could not export the theme", e);
                            notify("Export failed", String.valueOf(e.getMessage()));
                        }
                    }).show(root);
        }

        private void importTheme() {
            try {
                Files.createDirectories(ThemeStore.themesDir());
            } catch (IOException e) {
                notify("Import failed", "Could not create the themes folder: " + e.getMessage());
                return;
            }
            Dialog.showFileDialog("Import theme", ThemeStore.themesDir().toFile(), true,
                    Dialog.suffixFilter("json"), file -> {
                        try {
                            working = ThemeStore.load(file.toPath()).copy();
                            nameField.setText(working.name(), false);
                            Theme.apply(working);
                            rebuildRows();
                            refreshRowSelection();
                            rebuildDetail();
                            picker.setColor(working.get(selected), false);
                            previewDirty = true;
                            notify("Theme imported", "Loaded '" + working.name()
                                    + "'. Press Done to keep it.");
                        } catch (IOException e) {
                            EasyPonders.LOGGER.warn("EasyPonders: could not import the theme", e);
                            notify("Import failed", String.valueOf(e.getMessage()));
                        }
                    }).show(root);
        }

        private void openFolder() {
            try {
                Files.createDirectories(ThemeStore.themesDir());
            } catch (IOException ignored) {
            }
            Util.getPlatform().openFile(ThemeStore.themesDir().toFile());
        }

        private void notify(String title, String message) {
            Dialog.showNotification(title, message, null).show(root);
        }

        private void rebuildDetail() {
            for (UIElement child : new ArrayList<>(detailHeader.getChildren())) {
                detailHeader.removeChild(child);
            }
            ThemePalette.Token token = tokenById(selected);
            detailHeader.addChild(Theme.text(token.label(), Theme.TEXT_PRIMARY, 10f));
            detailHeader.addChild(Theme.mono(token.id(), Theme.TEXT_MUTED, 0f));
            detailHeader.addChild(Theme.paragraph(token.doc(), Theme.TEXT_SECONDARY));
            picker.setColor(working.get(token.id()), false);
            previewDirty = true;
        }

        private void rebuildPreview() {
            for (UIElement child : new ArrayList<>(previewHost.getChildren())) {
                previewHost.removeChild(child);
            }
            previewHost.addChild(previewGroup("Buttons", Theme.wrappingRow(
                    Theme.button("Primary", null, Theme.Kind.PRIMARY),
                    Theme.button("Run", null, Theme.Kind.RUN),
                    Theme.button("Danger", null, Theme.Kind.DANGER),
                    Theme.button("Neutral", null, Theme.Kind.NEUTRAL),
                    Theme.button("Disabled", null, Theme.Kind.DISABLED))));

            List<UIElement> chips = new ArrayList<>();
            for (String id : List.of("step_scene", "step_blocks", "step_text", "step_overlay",
                    "step_effect", "step_idle", "step_camera", "step_debug")) {
                chips.add(Theme.chip(tokenById(id).label(), working.get(id)));
            }
            previewHost.addChild(previewGroup("Step types", Theme.wrappingRow(chips.toArray(UIElement[]::new))));

            previewHost.addChild(previewGroup("Text", Theme.wrappingRow(
                    Theme.label("Primary"),
                    Theme.secondary("Secondary"),
                    Theme.muted("Muted"),
                    Theme.text("Disabled", Theme.TEXT_DISABLED, 0f),
                    Theme.text("On accent", Theme.TEXT_ON_ACCENT, 0f))));

            previewHost.addChild(previewGroup("Surfaces", Theme.wrappingRow(
                    sample("Backdrop", Theme.BACKDROP, Theme.BORDER),
                    sample("Panel", Theme.PANEL_BG, Theme.BORDER),
                    sample("Raised", Theme.RAISED, Theme.BORDER),
                    sample("Inset", Theme.INSET_BG, Theme.BORDER),
                    sample("Selected", Theme.SELECTED, Theme.SELECTED_BORDER),
                    sample("Disabled", Theme.DISABLED, Theme.DISABLED_BORDER))));

            UIElement keyframe = new UIElement();
            keyframe.layout(l -> {
                l.widthPercent(100);
                l.height(6);
                l.flexShrink(0);
            });
            keyframe.setAllowHitTest(false);
            keyframe.style(s -> s.backgroundTexture(Theme.keyframeBar()));
            previewHost.addChild(previewGroup("Timeline", keyframe));
        }

        private static UIElement previewGroup(String caption, UIElement content) {
            UIElement group = Theme.column(Theme.GAP_XS, Theme.inlineLabel(caption), content);
            group.layout(l -> l.widthPercent(100));
            return group;
        }

        private static void stylePicker(ColorSelector picker) {
            IGuiTexture well = Theme.face(Theme.INSET_BG, Theme.BORDER, Theme.RADIUS_BUTTON);
            picker.colorSlider.style(s -> s.backgroundTexture(well));
            picker.alphaSlider.style(s -> s.backgroundTexture(well));
            Theme.style(picker.hsbButton, Theme.Kind.NEUTRAL);
            restylePicker(picker);
        }

        private static void restylePicker(UIElement element) {
            for (UIElement child : element.getChildren()) {
                if (child instanceof TextField field) {
                    Theme.styleField(field);
                } else if (child instanceof com.lowdragmc.lowdraglib2.gui.ui.elements.Button button) {
                    Theme.style(button, Theme.Kind.NEUTRAL);
                } else if (child instanceof com.lowdragmc.lowdraglib2.configurator.ui.Configurator configurator) {
                    configurator.label.textStyle(ts -> ts.textColor(Theme.TEXT_MUTED).textShadow(false));
                }
                restylePicker(child);
            }
        }

        private static void fixPickerPointer(ColorSelector picker) {
            picker.addEventListener(UIEvents.MOUSE_DOWN, event -> scaleHandleEvent(picker, event), true);
            picker.addEventListener(UIEvents.DRAG_SOURCE_UPDATE, event -> scaleHandleEvent(picker, event), true);
        }

        private static void scaleHandleEvent(ColorSelector picker, UIEvent event) {
            if (!inside(picker.colorPreview, event.target) && !inside(picker.alphaSlider, event.target)) {
                return;
            }
            float scale = EditorOpener.uiRenderScale();
            if (scale == 1f) {
                return;
            }
            event.x *= scale;
            event.y *= scale;
            event.dragStartX *= scale;
            event.dragStartY *= scale;
        }

        private static boolean inside(UIElement ancestor, UIElement element) {
            for (UIElement at = element; at != null; at = at.getParent()) {
                if (at == ancestor) {
                    return true;
                }
            }
            return false;
        }

        private static UIElement sample(String text, int bg, int border) {
            UIElement plate = new UIElement();
            plate.layout(l -> {
                l.width(20);
                l.height(20);
                l.flexShrink(0);
            });
            plate.setAllowHitTest(false);
            plate.style(s -> s.backgroundTexture(Theme.face(bg, border, Theme.RADIUS_BUTTON)));
            UIElement column = Theme.column(Theme.GAP_XS, plate, Theme.caption(text, Theme.TEXT_MUTED, 56f));
            column.layout(l -> l.alignItems(AlignItems.CENTER));
            return column;
        }

        private static ThemePalette.Token tokenById(String id) {
            for (ThemePalette.Token token : ThemePalette.tokens()) {
                if (token.id().equals(id)) {
                    return token;
                }
            }
            return ThemePalette.tokens().get(0);
        }

        private final class Row {
            final ThemePalette.Token token;
            final UIElement root;
            final UIElement swatch;
            final TextField hex;

            Row(ThemePalette.Token token) {
                this.token = token;
                this.root = new UIElement();
                root.layout(l -> {
                    l.flexDirection(FlexDirection.ROW);
                    l.alignItems(AlignItems.CENTER);
                    l.gapAll(Theme.GAP_SM);
                    l.height(ROW_HEIGHT);
                    l.paddingHorizontal(Theme.GAP_SM);
                    l.widthPercent(100);
                    l.minWidth(0);
                    l.flexShrink(0);
                });
                root.style(s -> s.backgroundTexture(rowFace(token.id())));
                root.addEventListener(UIEvents.MOUSE_DOWN, e -> select(token.id()), false);

                swatch = new UIElement();
                swatch.layout(l -> {
                    l.width(SWATCH);
                    l.height(SWATCH);
                    l.flexShrink(0);
                });
                swatch.setAllowHitTest(false);
                swatch.style(s -> s.backgroundTexture(
                        Theme.face(working.get(token.id()), Theme.BORDER, Theme.RADIUS_BUTTON)));

                var label = Theme.text(token.label(), Theme.TEXT_PRIMARY, 0f);
                label.layout(l -> {
                    l.flexGrow(1);
                    l.minWidth(0);
                });

                hex = Theme.field(ThemePalette.format(working.get(token.id())));
                hex.layout(l -> {
                    l.width(HEX_WIDTH);
                    l.flexGrow(0);
                    l.flexShrink(0);
                });
                hex.setTextRegexValidator("#?(?:[0-9a-fA-F]{6}|[0-9a-fA-F]{8})?");
                hex.setTextResponder(text -> onHexInput(token.id(), text));

                root.addChildren(swatch, label, hex);
            }
        }
    }
}
