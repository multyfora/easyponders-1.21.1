package net.multyfora.easyponders.ui;

import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.texture.Icons;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Transform2D;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Scene;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import com.lowdragmc.lowdraglib2.gui.ui.style.PropertyRegistry;
import com.lowdragmc.lowdraglib2.math.interpolate.Eases;
import com.lowdragmc.lowdraglib2.utils.data.BlockInfo;
import com.lowdragmc.lowdraglib2.utils.data.BlockPosFace;
import com.lowdragmc.lowdraglib2.utils.virtuallevel.DummyWorld;
import dev.vfyjxf.taffy.style.AlignItems;
import dev.vfyjxf.taffy.style.FlexDirection;
import dev.vfyjxf.taffy.style.TaffyPosition;
import net.createmod.ponder.api.level.PonderLevel;
import net.createmod.ponder.foundation.registration.PonderSceneRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.appliedenergistics.yoga.YogaJustify;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.multyfora.easyponders.EasyPonders;
import net.multyfora.easyponders.ponder.ProjectModel;
import net.multyfora.easyponders.ponder.SchematicCapture;
import net.multyfora.easyponders.ponder.SchematicStore;
import org.joml.Vector3f;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

public class ViewportView {
    public enum Mode {
        VIEW("View", "Drag to orbit, wheel to zoom. Clicking does nothing."),
        PICK("Pick", "Click a block to send its position to the selected step."),
        PLACE("Place", "Click a face to put the block beside it, facing the way you clicked."),
        ROTATE("Rotate", "Click a block to step its facing round to the next direction."),
        DEBUG("Debug hand", "Click a block for its states, pick one below, then click to change it."),
        ERASE("Erase", "Click a block to remove it from the stage."),
        SELECT("Select", "Click a corner, then the opposite one. Makes a region of the scene.");

        private final String label;
        private final String hint;

        Mode(String label, String hint) {
            this.label = label;
            this.hint = hint;
        }

        public String label() {
            return label;
        }

        public String toolbarLabel() {
            return this == DEBUG ? "Debug" : label;
        }

        public String hint() {
            return hint;
        }
    }

    private static final int EDIT_RADIUS = 64;
    private static final float PALETTE_ICON = 16f;
    private static final float PALETTE_WIDTH = 150f;
    private static final float CARET = 10f;
    static final float SEGMENT_GAP = Theme.GAP_XS;
    static final float SEGMENT_PAD = Theme.GAP_XS;
    private static final float TOOLBAR_PAD = Theme.GAP_XS;
    private static final float FLOAT_INSET = Theme.GAP_MD;
    static final float SEGMENT_MIN = 56f;
    static final float SEGMENT_ICON = 12f;
    static final float SEGMENT_HOTKEY = 10f;
    private static final float CAMERA_FIT = 3.0f;
    private static final float CAMERA_MARGIN = 1.15f;

    private final Scene sceneWidget = new StudioScene();
    private final Label hint = new Label();
    private final UIElement modeRow = new UIElement();
    private final UIElement footer = new UIElement();
    private UIElement gizmo;
    private final UIElement debugRow = new UIElement();
    private final UIElement hintRow = new UIElement();
    private final UIElement paletteFace = new UIElement();
    private final Button paletteButton = new Button();
    private final KineticPreview preview = new KineticPreview();
    private final BlockPicker picker;
    private final StagePanel root = new StagePanel();
    private final Map<BlockPos, BlockInfo> staged = new LinkedHashMap<>();
    private final Map<BlockPos, CompoundTag> stagedNbt = new HashMap<>();
    private final Map<Mode, Button> modeButtons = new LinkedHashMap<>();
    private final Map<Mode, Label> modeSegmentLabels = new LinkedHashMap<>();
    private UIElement indicator;
    private final StageOverlay overlay;
    private BlockPos regionAnchor;
    private Consumer<RegionBox> onRegionDrawn = region -> {
    };
    private final Map<Mode, Float> segmentWidths = new LinkedHashMap<>();

    private EditorSession session;
    private Runnable onMutate = () -> {
    };
    private Mode mode = Mode.VIEW;
    private Consumer<BlockPos> pickTarget;
    private String debugState;
    private BlockPos debugPos;
    private ProjectModel.SceneDef currentScene;
    private ResourceLocation paletteId = ResourceLocation.withDefaultNamespace("stone");
    private boolean worldDirty;
    private int lastSizeX = 5;
    private int lastSizeY = 1;
    private int lastSizeZ = 5;
    private String lastSource = "baseplate";
    private final Vector3f cameraCenter = new Vector3f(0.5f);

    public ViewportView() {
        sceneWidget.setDraggable(true);
        sceneWidget.setScalable(true);
        overlay = new StageOverlay(sceneWidget).style(this::overlayStyle);
        overlay.attach();
        sceneWidget.setIntractable(true);
        sceneWidget.setOnSelected(this::onSceneClick);
        hint.textStyle(ts -> ts.textColor(Theme.TEXT_MUTED).textShadow(false).textAlignVertical(com.lowdragmc.lowdraglib2.gui.ui.data.Vertical.CENTER));
        hint.setText(Component.literal(Mode.VIEW.hint()));

        Theme.style(paletteButton, Theme.Kind.NEUTRAL);
        paletteButton.noText();
        paletteButton.layout(l -> {
            l.width(PALETTE_WIDTH);
            l.flexShrink(0);
            l.height(Theme.CONTROL_HEIGHT);
        });
        paletteFace.layout(l -> {
            l.widthPercent(100);
            l.heightPercent(100);
            l.flexDirection(FlexDirection.ROW);
            l.alignItems(AlignItems.CENTER);
            l.gapAll(Theme.GAP_SM);
        });
        paletteButton.addChild(paletteFace);
        picker = new BlockPicker(id -> {
            paletteId = id;
            refreshPaletteFace();
            updateHint();
        });
        paletteButton.setOnClick(e -> picker.open(paletteButton, paletteId));
        refreshPaletteFace();

        buildGizmo();

        modeRow.layout(l -> {
            l.flexDirection(FlexDirection.ROW);
            l.alignItems(AlignItems.CENTER);
            l.gapAll(Theme.GAP_SM);
            l.paddingAll(TOOLBAR_PAD);
        });
        modeRow.style(s -> s.backgroundTexture(
                Theme.plate(Theme.alpha(Theme.PANEL_BG_ALT, 0.96f), Theme.BORDER, Theme.RADIUS_BUTTON)));
        modeRow.setOverflowVisible(false);
        floatTopCentre(modeRow, FLOAT_INSET);

        footer.layout(l -> {
            l.flexDirection(FlexDirection.ROW);
            l.alignItems(AlignItems.CENTER);
            l.gapAll(Theme.GAP_SM);
        });
        footer.setOverflowVisible(false);
        footer.layout(l -> {
            l.positionType(TaffyPosition.ABSOLUTE);
            l.left(FLOAT_INSET);
            l.bottom(FLOAT_INSET);
        });

        hintRow.addChild(hint);
        hintRow.setOverflowVisible(false);
        hintRow.layout(l -> {
            l.alignItems(AlignItems.CENTER);
        });
        floatBottomCentre(hintRow, FLOAT_INSET);
        debugRow.layout(l -> {
            l.flexDirection(FlexDirection.ROW);
            l.alignItems(AlignItems.CENTER);
            l.gapAll(Theme.GAP_XS);
            l.paddingAll(2f);
        });
        debugRow.style(s -> s.backgroundTexture(
                Theme.plate(Theme.alpha(Theme.PANEL_BG_ALT, 0.96f), Theme.BORDER, Theme.RADIUS_BUTTON)));
        floatBottomCentre(debugRow, 34f);

        root.layout(l -> {
            l.flexGrow(1);
            l.flexShrink(0);
            l.minWidth(0);
            l.minHeight(60);
            l.paddingAll(0);
        });
        Theme.withPanel(root, Theme.PANEL_BG);
        root.setOverflowVisible(false);

        sceneWidget.layout(l -> {
            l.flexShrink(0);
            l.minWidth(0);
            l.minHeight(0);
        });
        sceneWidget.style(s -> s.backgroundTexture(Theme.stage()));

        root.stage(sceneWidget);
        sceneWidget.addEventListener(UIEvents.TICK, e -> {
            if (sceneWidget.getDummyWorld() != null) {
                preview.tick(sceneWidget.getDummyWorld(), staged.keySet());
            }
        });
        root.addChildren(sceneWidget, modeRow, gizmo, footer, hintRow, debugRow);
        rebuildModeRow();
        rebuildFooter();
    }

    private static void floatTopCentre(UIElement element, float top) {
        element.layout(l -> {
            l.positionType(TaffyPosition.ABSOLUTE);
            l.top(top);
        });
        centreHorizontally(element);
    }

    private static void floatBottomCentre(UIElement element, float bottom) {
        element.layout(l -> {
            l.positionType(TaffyPosition.ABSOLUTE);
            l.bottom(bottom);
        });
        centreHorizontally(element);
    }

    private static void centreHorizontally(UIElement element) {
        float[] centred = {Float.NaN, Float.NaN};
        Runnable recentre = () -> {
            UIElement parent = element.getParent();
            if (parent == null) {
                return;
            }
            float parentWidth = parent.getContentWidth();
            float width = element.getSizeWidth();
            if (Math.abs(centred[0] - parentWidth) < 0.5f && Math.abs(centred[1] - width) < 0.5f) {
                return;
            }
            centred[0] = parentWidth;
            centred[1] = width;
            element.getLayout().left(Math.max(0f, (parentWidth - width) / 2f));
        };
        element.addEventListener(UIEvents.LAYOUT_CHANGED, e -> recentre.run(), true);
        element.addEventListener(UIEvents.TICK, e -> recentre.run(), true);
    }

    private static void floatTopLeft(UIElement element, float top, float left) {
        element.layout(l -> {
            l.positionType(TaffyPosition.ABSOLUTE);
            l.top(top);
            l.left(left);
        });
    }

    private static void floatTopRight(UIElement element, float top, float right) {
        element.layout(l -> {
            l.positionType(TaffyPosition.ABSOLUTE);
            l.top(top);
            l.right(right);
        });
    }

    private static final class StudioScene extends Scene {
        @Override
        public void drawBackgroundAdditional(GUIContext ctx) {
            float mouseX = ctx.localMouseX;
            float mouseY = ctx.localMouseY;
            float scale = EditorOpener.uiRenderScale();
            ctx.localMouseX = mouseX * scale;
            ctx.localMouseY = mouseY * scale;
            try {
                super.drawBackgroundAdditional(ctx);
            } finally {
                ctx.localMouseX = mouseX;
                ctx.localMouseY = mouseY;
            }
        }
    }

    private static final class StagePanel extends UIElement {
        private UIElement stage;

        void stage(UIElement stage) {
            this.stage = stage;
        }

        @Override
        protected void onLayoutChanged() {
            super.onLayoutChanged();
            if (stage == null) return;
            float taken = getTaffyStyle().style.gap.height.getValue() * (getChildren().size() - 1);
            for (UIElement child : getChildren()) {
                if (child == stage || child.getLayout().getPositionType() == TaffyPosition.ABSOLUTE) {
                    continue;
                }
                taken += child.getSizeHeight();
            }
            float target = getContentHeight() - taken;
            if (target <= 0 || Math.abs(stage.getSizeHeight() - target) < 0.5f) return;
            stage.layout(l -> l.height(target));
        }
    }

    public void hooks(EditorSession session, Runnable onMutate) {
        this.session = session;
        this.onMutate = onMutate;
    }

    private EditorSession session() {
        return session;
    }

    public void onRegionDrawn(Consumer<RegionBox> target) {
        this.onRegionDrawn = target;
    }

    public void armPick(Consumer<BlockPos> target) {
        this.pickTarget = target;
        setMode(Mode.PICK);
        report("Pick: click a block in the stage.");
    }

    public UIElement root() {
        return root;
    }

    public BlockPicker picker() {
        return picker;
    }

    public boolean worldDirty() {
        return worldDirty;
    }

    public void refresh(ProjectModel.SceneDef scene) {
        Minecraft minecraft = Minecraft.getInstance();
        if (scene == null) {
            report("No scene selected.");
            hint.setText(Component.literal("Pick or add a scene to start staging."));
            currentScene = null;
            clearWorld();
            return;
        }
        if (minecraft.level == null) {
            report("No world loaded.");
            hint.setText(Component.literal("Join a world to use the 3D stage."));
            currentScene = null;
            clearWorld();
            return;
        }
        if (scene == currentScene) {
                return;
        }
        if (stagesSameBlocks(scene)) {
            currentScene = scene;
                return;
        }
        currentScene = scene;
        staged.clear();
        stagedNbt.clear();
        worldDirty = false;
        setMode(Mode.VIEW);

        int[] size = defaultPlateSize(scene);
        String source = "baseplate";
        String ref = scene.schematic == null ? "" : scene.schematic.trim();
        Path file = ref.isEmpty() ? null : SchematicStore.resolve(ref);
        if (file == null && !ref.isEmpty()) {
            report("Schematic '" + ref + "' not found.");
            hint.setText(Component.literal("Expected " + ref + ".nbt in config/easyponders/structures/. "
                    + "The baseplate is shown instead."));
            currentScene = null;
            clearWorld();
            return;
        }
        try {
            if (file != null) {
                HolderGetter<Block> blocks = minecraft.level.registryAccess().lookupOrThrow(Registries.BLOCK);
                CompoundTag tag = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
                staged.putAll(parseStructure(tag, blocks));
                stagedNbt.putAll(parseBlockEntityNbt(tag));
                size = structureSize(tag, size);
                source = file.getFileName().toString();
            } else {
                staged.putAll(defaultPlate(size));
            }
            present(size, source);
            if (file != null) {
                String check = sandboxStage(file);
                if (net.multyfora.easyponders.Config.verboseCompiler()
                        || check.startsWith("Ponder check FAILED")) {
                    hint.setText(Component.literal(check));
                } else {
                    updateHint();
                }
            }
        } catch (IOException | RuntimeException e) {
            EasyPonders.LOGGER.warn("EasyPonders: failed to load schematic {}", file, e);
            report("Failed to read the schematic.");
            hint.setText(Component.literal(String.valueOf(e.getMessage())));
            currentScene = null;
            clearWorld();
        }
    }

    private boolean stagesSameBlocks(ProjectModel.SceneDef scene) {
        return currentScene != null
                && Objects.equals(currentScene.id, scene.id)
                && Objects.equals(trimmed(currentScene.schematic), trimmed(scene.schematic));
    }

    private static String trimmed(String ref) {
        return ref == null ? "" : ref.trim();
    }

    private void present(int[] size, String source) {
        var dummy = ensureWorld();
        dummy.clear();
        dummy.addBlocks(staged);
        lastSizeX = size[0];
        lastSizeY = size[1];
        lastSizeZ = size[2];
        sceneWidget.setRenderedCore(new ArrayList<>(staged.keySet()), null, false);
        applyPreview();
        frameCamera();
        sceneWidget.needCompileCache();
    }

    public String sizeLabel() {
        return lastSizeX + "×" + lastSizeY + "×" + lastSizeZ;
    }

    public int blockCount() {
        return staged.size();
    }

    private void updateHint() {
        if (mode == Mode.PLACE) {
            hint.setText(Component.literal(Mode.PLACE.hint() + "  Block: " + paletteLabel()));
        } else {
            hint.setText(Component.literal(mode.hint()));
        }
    }

    private void refreshPaletteFace() {
        for (UIElement child : new ArrayList<>(paletteFace.getChildren())) {
            paletteFace.removeChild(child);
        }
        String name = paletteLabel();
        paletteFace.addChild(paletteIcon());
        float nameWidth = PALETTE_WIDTH - Theme.GAP_MD * 2f - PALETTE_ICON - CARET - Theme.GAP_SM * 3f;
        paletteFace.addChild(Theme.label(Theme.fitToWidth(name, nameWidth)));
        paletteFace.addChild(Theme.spacer());
        UIElement caret = new UIElement();
        caret.layout(l -> {
            l.width(CARET);
            l.height(CARET);
            l.flexShrink(0);
        });
        caret.style(s -> s.backgroundTexture(Icons.DOWN_ARROW_NO_BAR.copy().setColor(Theme.TEXT_MUTED)));
        paletteFace.addChild(caret);
        Theme.setTooltip(paletteButton, name, paletteId.toString(),
                "Click to search every block. Up and Down to move, Enter to pick.");
    }

    private UIElement paletteIcon() {
        Block block = BuiltInRegistries.BLOCK.get(paletteId);
        Item item = block == null ? Items.AIR : block.asItem();
        if (item != null && item != Items.AIR) {
            return ItemIcon.of(new ItemStack(item), PALETTE_ICON);
        }
        return Theme.iconImage(IGuiTexture.EMPTY, PALETTE_ICON);
    }

    private String paletteLabel() {
        Block block = BuiltInRegistries.BLOCK.get(paletteId);
        return block == null ? String.valueOf(paletteId) : block.getName().getString();
    }

    private static String sandboxStage(Path file) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return "Ponder check: no world loaded";
        }
        try (InputStream in = Files.newInputStream(file)) {
            StructureTemplate template = PonderSceneRegistry.loadSchematic(in);
            PonderLevel sandbox = new PonderLevel(BlockPos.ZERO, minecraft.level);
            boolean placed = template.placeInWorld(sandbox, BlockPos.ZERO, BlockPos.ZERO,
                    new StructurePlaceSettings(), RandomSource.create(), 2);
            return "Ponder check: " + template.getSize().getX() + "×" + template.getSize().getY() + "×"
                    + template.getSize().getZ() + ", placed=" + placed
                    + ", blocks=" + sandbox.getBlockMap().size();
        } catch (IOException | RuntimeException e) {
            EasyPonders.LOGGER.warn("EasyPonders: Ponder pipeline check failed for {}", file.getFileName(), e);
            String message = e.getMessage();
            return "Ponder check FAILED: " + (message == null ? e.getClass().getSimpleName() : message);
        }
    }

    private void setMode(Mode next) {
        boolean changed = this.mode != next;
        this.mode = next;
        if (next != Mode.PICK) {
            this.pickTarget = null;
        }
        if (next != Mode.DEBUG) {
            this.debugState = null;
            this.debugPos = null;
        }
        if (changed) {
            applyMode();
        }
        updateHint();
    }

    private void rebuildModeRow() {
        List<UIElement> copy = new ArrayList<>(modeRow.getChildren());
        for (UIElement child : copy) {
            modeRow.removeChild(child);
        }

        segmentWidths.clear();
        for (Mode value : Mode.values()) {
            segmentWidths.put(value, Math.max(
                    Theme.textWidth(value.toolbarLabel()) + Theme.textWidth(keyHint(value))
                            + Theme.GAP_SM + Theme.GAP_LG,
                    SEGMENT_MIN));
        }

        UIElement track = new UIElement();
        track.setOverflowVisible(false);
        track.style(s -> s.backgroundTexture(IGuiTexture.EMPTY));
        track.layout(l -> {
            l.flexDirection(FlexDirection.ROW);
            l.alignItems(AlignItems.CENTER);
            l.gapAll(SEGMENT_GAP);
            l.paddingAll(SEGMENT_PAD);
            l.flexShrink(0);
        });

        indicator = new UIElement();
        indicator.setAllowHitTest(false);
        indicator.style(s -> s.backgroundTexture(Theme.face(
                Theme.SELECTED, Theme.mix(Theme.ACCENT_BORDER, Theme.SELECTED, 0.25f), Theme.RADIUS_BUTTON)));
        indicator.layout(l -> {
            l.positionType(TaffyPosition.ABSOLUTE);
            l.width(segmentWidth(Mode.VIEW));
            l.height(pillHeight());
            l.top(pillTop());
            l.left(0f);
        });
        Theme.transition(indicator, PropertyRegistry.TRANSFORM_2D, Theme.MOTION_TRAVEL, Eases.CUBIC_OUT);
        track.addChild(indicator);

        modeButtons.clear();
        modeSegmentLabels.clear();
        for (Mode value : Mode.values()) {
            Button button = modeButton(value);
            modeButtons.put(value, button);
            track.addChild(button);
        }
        modeRow.addChild(track);
        modeRow.addChild(Theme.vRule());
        Button reset = Theme.iconButton(Icons.CAMERA, e -> {
            frameCamera();
            report("Camera reset.");
        }, Theme.Kind.NEUTRAL);
        Theme.tooltip(reset, "Reset camera");
        modeRow.addChild(reset);

        applyMode();
    }

    private void applyMode() {
        if (indicator == null) {
            return;
        }
        float at = segmentOffset(mode.ordinal());
        indicator.style(s -> s.transform2D(Transform2D.identity().translate(at, 0f)));
        indicator.getLayout().width(segmentWidth(mode));
        for (Map.Entry<Mode, Button> entry : modeButtons.entrySet()) {
            boolean on = entry.getKey() == mode;
            Button button = entry.getValue();
            Label label = modeSegmentLabels.get(entry.getKey());
            if (label != null) {
                label.textStyle(ts -> ts.textColor(on ? Theme.TEXT_PRIMARY : Theme.TEXT_SECONDARY));
            }
        }
        rebuildFooter();
    }

    static float segmentOffset(int ordinal, float[] widths) {
        float offset = SEGMENT_PAD;
        for (int i = 0; i < ordinal && i < widths.length; i++) {
            offset += widths[i] + SEGMENT_GAP;
        }
        return offset;
    }

    static float trackWidth(float[] widths) {
        float width = 0f;
        for (int i = 0; i < widths.length; i++) {
            width += widths[i];
            if (i > 0) {
                width += SEGMENT_GAP;
            }
        }
        return width;
    }

    private float segmentWidth(Mode mode) {
        Float width = segmentWidths.get(mode);
        return width == null ? SEGMENT_MIN : width;
    }

    private float[] widths() {
        float[] all = new float[Mode.values().length];
        for (Mode mode : Mode.values()) {
            all[mode.ordinal()] = segmentWidth(mode);
        }
        return all;
    }

    private float segmentOffset(int ordinal) {
        return segmentOffset(ordinal, widths());
    }

    static float pillTop() {
        return SEGMENT_PAD;
    }

    static float pillHeight() {
        return Theme.CONTROL_HEIGHT;
    }

    static float trackHeight() {
        return SEGMENT_PAD * 2f + Theme.CONTROL_HEIGHT;
    }

    private static String keyHint(Mode value) {
        return String.valueOf(value.ordinal() + 1);
    }

    private Button modeButton(Mode value) {
        Button button = Theme.button(null, e -> {
            setMode(value);
            report("Mode: " + value.label().toLowerCase(java.util.Locale.ROOT));
        }, Theme.Kind.GHOST);
        button.noText();
        button.buttonStyle(bs -> bs
                .baseTexture(Theme.face(0x00000000, 0x00000000, Theme.RADIUS_BUTTON))
                .hoverTexture(Theme.face(Theme.alpha(Theme.WASH, 0.07f), 0x00000000, Theme.RADIUS_BUTTON))
                .pressedTexture(Theme.face(Theme.alpha(Theme.WASH, 0.13f), 0x00000000, Theme.RADIUS_BUTTON)));
        button.layout(l -> {
            l.flexDirection(FlexDirection.ROW);
            l.alignItems(AlignItems.CENTER);
            l.justifyContent(YogaJustify.CENTER);
            l.gapAll(Theme.GAP_SM);
            l.width(segmentWidth(value));
            l.height(Theme.CONTROL_HEIGHT);
            l.flexShrink(0);
            l.paddingHorizontal(Theme.GAP_MD);
            l.paddingVertical(0f);
        });
        Label label = Theme.text(value.toolbarLabel(), Theme.TEXT_SECONDARY, 0f);
        button.addChild(label);
        button.addChild(Theme.text(keyHint(value), Theme.TEXT_DISABLED, 0f));
        modeSegmentLabels.put(value, label);
        return button;
    }

    private static final class AxisGizmo extends UIElement {
        private static final float SIZE = 56f;
        private static final float REACH = 17f;

        private final Scene scene;
        private java.lang.reflect.Field yawField;
        private java.lang.reflect.Field pitchField;

        AxisGizmo(Scene scene) {
            this.scene = scene;
            layout(l -> {
                l.width(SIZE);
                l.height(SIZE);
                l.flexShrink(0);
            });
            style(s -> s.backgroundTexture(Theme.plate(
                    Theme.alpha(Theme.INSET_BG, 0.92f), Theme.BORDER_SOFT, Theme.RADIUS_BUTTON)));
            try {
                yawField = Scene.class.getDeclaredField("rotationYaw");
                pitchField = Scene.class.getDeclaredField("rotationPitch");
                yawField.setAccessible(true);
                pitchField.setAccessible(true);
            } catch (ReflectiveOperationException e) {
                yawField = null;
                pitchField = null;
            }
            addEventListener(UIEvents.MOUSE_DOWN, this::click, true);
            Theme.setTooltip(this, "Click an axis to look down it");
        }

        private float yaw() {
            try {
                return yawField == null ? -135f : yawField.getFloat(scene);
            } catch (IllegalAccessException e) {
                return -135f;
            }
        }

        private float pitch() {
            try {
                return pitchField == null ? 25f : pitchField.getFloat(scene);
            } catch (IllegalAccessException e) {
                return 25f;
            }
        }

        private float[][] tips() {
            double yawRad = Math.toRadians(yaw());
            double pitchRad = Math.toRadians(pitch());
            double ex = Math.cos(pitchRad) * Math.cos(yawRad);
            double ey = Math.sin(pitchRad);
            double ez = Math.cos(pitchRad) * Math.sin(yawRad);
            double fx = -ex;
            double fy = -ey;
            double fz = -ez;
            double rx = -fz;
            double rz = fx;
            double rl = Math.max(1e-4, Math.sqrt(rx * rx + rz * rz));
            rx /= rl;
            rz /= rl;
            double ux = -rz * fy;
            double uy = rz * fx - rx * fz;
            double uz = rx * fy;
            float cx = getContentX() + getContentWidth() / 2f;
            float cy = getContentY() + getContentHeight() / 2f;
            double[][] axes = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
            float[][] out = new float[6][2];
            for (int i = 0; i < 6; i++) {
                double vx = axes[i][0];
                double vy = axes[i][1];
                double vz = axes[i][2];
                double sx = vx * rx + vy * 0 + vz * rz;
                double sy = vx * ux + vy * uy + vz * uz;
                out[i][0] = cx + (float) (sx * REACH);
                out[i][1] = cy - (float) (sy * REACH);
            }
            return out;
        }

        @Override
        public void drawBackgroundAdditional(com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext ctx) {
            float[][] tips = tips();
            float cx = getContentX() + getContentWidth() / 2f;
            float cy = getContentY() + getContentHeight() / 2f;
            int[] colors = {Theme.AXIS_X, Theme.AXIS_X, Theme.AXIS_Y, Theme.AXIS_Y, Theme.AXIS_Z, Theme.AXIS_Z};
            String[] names = {"X", "-X", "Y", "-Y", "Z", "-Z"};
            net.minecraft.client.gui.Font font = Minecraft.getInstance().font;
            if (font == null) {
                return;
            }
            for (int i = 0; i < 6; i++) {
                boolean positive = i % 2 == 0;
                int color = positive ? colors[i] : Theme.alpha(colors[i], 0.45f);
                drawLine(ctx, cx, cy, tips[i][0], tips[i][1], color);
                if (positive) {
                    ctx.graphics.drawString(font, names[i],
                            (int) tips[i][0] - 2, (int) tips[i][1] - 4, color, false);
                }
            }
        }

        private static void drawLine(com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext ctx,
                                     float x0, float y0, float x1, float y1, int color) {
            int steps = (int) Math.max(1f, Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)));
            for (int i = 0; i <= steps; i++) {
                float t = i / (float) steps;
                int x = Math.round(x0 + (x1 - x0) * t);
                int y = Math.round(y0 + (y1 - y0) * t);
                ctx.graphics.fill(x, y, x + 1, y + 1, color);
            }
        }

        private void click(UIEvent event) {
            float[][] tips = tips();
            float localX = event.x;
            float localY = event.y;
            int best = -1;
            float bestDistance = 17f;
            for (int i = 0; i < 6; i++) {
                float dx = localX - tips[i][0];
                float dy = localY - tips[i][1];
                float distance = (float) Math.sqrt(dx * dx + dy * dy);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = i;
                }
            }
            if (best < 0) {
                return;
            }
            switch (best) {
                case 0 -> scene.setCameraYawAndPitch(0f, 0f);
                case 1 -> scene.setCameraYawAndPitch(180f, 0f);
                case 2 -> scene.setCameraYawAndPitch(yaw(), 89f);
                case 3 -> scene.setCameraYawAndPitch(yaw(), -89f);
                case 4 -> scene.setCameraYawAndPitch(90f, 0f);
                case 5 -> scene.setCameraYawAndPitch(-90f, 0f);
                default -> {
                }
            }
            event.stopPropagation();
        }
    }

    private void buildGizmo() {
        gizmo = new AxisGizmo(sceneWidget);
        gizmo.layout(l -> {
            l.positionType(TaffyPosition.ABSOLUTE);
            l.top(FLOAT_INSET + trackHeight() + TOOLBAR_PAD * 2f + FLOAT_INSET);
            l.right(FLOAT_INSET);
        });
    }

    private void rebuildFooter() {
        clear(footer);
        if (mode == Mode.PLACE) {
            footer.addChild(paletteButton);
        }

        clear(hintRow);
        hintRow.addChild(hint);
        if (mode == Mode.SELECT && regionAnchor != null) {
            hintRow.addChild(Theme.button("Cancel", e -> {
                regionAnchor = null;
                rebuildFooter();
                report("Region cancelled.");
            }, Theme.Kind.NEUTRAL));
        }

        clear(debugRow);
        boolean debugging = mode == Mode.DEBUG;
        debugRow.setDisplay(debugging);
        if (debugging) {
            debugFooter(debugRow);
        }
    }

    private static void clear(UIElement element) {
        List<UIElement> copy = new ArrayList<>(element.getChildren());
        for (UIElement child : copy) {
            element.removeChild(child);
        }
    }

    private void onSceneClick(BlockPos pos, Direction face) {
        if (sceneWidget.getDummyWorld() == null) {
            return;
        }
        switch (mode) {
            case PICK -> {
                Consumer<BlockPos> target = pickTarget;
                if (target != null) {
                    target.accept(pos);
                    setMode(Mode.VIEW);
                }
            }
            case SELECT -> selectRegionCorner(pos);
            case PLACE -> place(pos, face);
            case ROTATE -> rotate(pos);
            case DEBUG -> debugClick(pos);
            case ERASE -> eraseAt(pos);
            case VIEW -> {
            }
        }
    }

    private void selectRegionCorner(BlockPos pos) {
        if (regionAnchor == null) {
            regionAnchor = pos;
            rebuildFooter();
            report("Corner at " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ()
                    + ". Now click the opposite corner.");
            return;
        }
        RegionBox region = RegionBox.between(regionAnchor, pos);
        regionAnchor = null;
        onRegionDrawn.accept(region);
        setMode(Mode.VIEW);
    }

    public void armRegionTool() {
        regionAnchor = null;
        setMode(Mode.SELECT);
    }

    public void frameCameraNow() {
        frameCamera();
        report("Camera framed.");
    }

    public void selectModeOrdinal(int ordinal) {
        Mode[] modes = Mode.values();
        if (ordinal >= 0 && ordinal < modes.length) {
            setMode(modes[ordinal]);
            report("Mode: " + modes[ordinal].label().toLowerCase(java.util.Locale.ROOT));
        }
    }

    public void toggleSpin() {
        preview.cycle();
        applyPreview();
        report(preview.stopped()
                ? "Stage stopped."
                : "Stage turning at " + preview.label() + " (preview only, not saved).");
    }

    public boolean spinning() {
        return !preview.stopped();
    }

    private StageOverlay.Region regionFor(BlockPosFace face) {
        if (regionAnchor != null) {
            if (face == null) {
                return StageOverlay.Region.NONE;
            }
            RegionBox box = RegionBox.between(regionAnchor, face.pos());
            return new StageOverlay.Region(box.min(), box.max(), regionAnchor);
        }
        RegionBox selected = selectedRegion();
        if (selected == null) {
            return StageOverlay.Region.NONE;
        }
        BlockPos min = selected.min();
        BlockPos max = selected.max();
        if (min.getX() == Integer.MIN_VALUE || min.getZ() == Integer.MIN_VALUE
                || max.getY() == Integer.MAX_VALUE) {
            return StageOverlay.Region.NONE;
        }
        return new StageOverlay.Region(min, max, min);
    }

    private RegionBox selectedRegion() {
        if (session == null || session.selection() == null) {
            return null;
        }
        return RegionBox.of(session.selection());
    }

    private void place(BlockPos pos, Direction face) {
        BlockState state = paletteState();
        if (state.isAir()) {
            eraseAt(pos);
            return;
        }
        BlockPos target = targetOf(new BlockPosFace(pos, face));
        if (target == null) {
            BlockPos tooFar = pos.relative(face);
            report("Too far out (" + tooFar.getX() + ", " + tooFar.getY() + ", " + tooFar.getZ()
                    + "). Stages are capped at ±" + EDIT_RADIUS + " blocks.");
            return;
        }
        BlockState placed = BlockRotation.placed(state, face, towardCamera(target));
        if (placed != null) {
            state = placed;
        }
        staged.put(target, new BlockInfo(state));
        stagedNbt.remove(target);
        sceneWidget.getDummyWorld().addBlock(target, new BlockInfo(state));
        mirrorToBuildWorld(target, state);
        afterWorldEdit("Placed " + state.getBlock().getDescriptionId() + " at "
                + target.getX() + ", " + target.getY() + ", " + target.getZ());
    }

    private void rotate(BlockPos pos) {
        BlockInfo current = staged.get(pos);
        if (current == null) {
            report("Nothing there to turn.");
            return;
        }
        BlockState before = current.getBlockState();
        BlockState after = BlockRotation.turned(before);
        if (after == null) {
            report(describe(pos) + " has no direction to turn.");
            return;
        }
        staged.put(pos, new BlockInfo(after));
        sceneWidget.getDummyWorld().addBlock(pos, new BlockInfo(after));
        mirrorToBuildWorld(pos, after);
        afterWorldEdit("Turned " + describe(pos) + " (" + BlockRotation.describeChange(before, after) + ")");
    }

    private void debugClick(BlockPos pos) {
        BlockInfo current = staged.get(pos);
        if (current == null) {
            report("Nothing there to inspect.");
            return;
        }
        this.debugPos = pos;
        rebuildFooter();
        if (debugState == null) {
            report(describe(pos) + ": pick a state below, then click it again.");
            return;
        }
        debugCycle(pos);
    }

    private void debugCycle(BlockPos pos) {
        BlockInfo current = staged.get(pos);
        if (current == null) {
            report("Nothing there to cycle.");
            return;
        }
        if (debugState == null) {
            report("No state selected. Pick one in the bar below.");
            return;
        }
        BlockState before = current.getBlockState();
        BlockState after = BlockRotation.cycled(before, debugState);
        if (after == null) {
            report(describe(pos) + " has no \u201c" + debugState + "\u201d state. It has "
                    + String.join(", ", BlockRotation.stateNames(before)) + ".");
            return;
        }
        staged.put(pos, new BlockInfo(after));
        sceneWidget.getDummyWorld().addBlock(pos, new BlockInfo(after));
        mirrorToBuildWorld(pos, after);
        afterWorldEdit("Cycled " + describe(pos) + " ("
                + BlockRotation.describeChange(before, after) + ")");
    }

    private void debugFooter(UIElement target) {
        BlockInfo chosen = debugPos == null ? null : staged.get(debugPos);
        if (chosen == null) {
            target.addChild(Theme.muted("Click a block to read its states."));
            return;
        }
        BlockState state = chosen.getBlockState();
        target.addChild(Theme.inlineLabel(describe(debugPos)));
        for (String name : BlockRotation.stateNames(state)) {
            String picked = name;
            boolean selected = picked.equals(debugState);
            Button button = Theme.button(BlockRotation.stateOf(state, picked), e -> {
                debugState = picked;
                report(BlockRotation.stateOf(state, picked) + " selected. Left-click a block to cycle it.");
                rebuildFooter();
            }, selected ? Theme.Kind.SELECTED : Theme.Kind.NEUTRAL);
            button.layout(l -> l.flexShrink(0));
            Theme.tooltip(button, "Left-click any block to cycle " + picked + " on it.");
            target.addChild(button);
        }
    }

    private Direction towardCamera(BlockPos pos) {
        var renderer = sceneWidget.getRenderer();
        if (renderer == null) {
            return Direction.SOUTH;
        }
        var eye = renderer.getEyePos();
        return Direction.getNearest(eye.x - pos.getX(), eye.y - pos.getY(), eye.z - pos.getZ());
    }

    private void eraseAt(BlockPos pos) {
        if (staged.remove(pos) != null) {
            stagedNbt.remove(pos);
            sceneWidget.getDummyWorld().removeBlock(pos);
            mirrorToBuildWorld(pos, null);
            afterWorldEdit("Removed the block at " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ());
        }
    }

    private BlockPos targetOf(BlockPosFace face) {
        BlockPos target = face.pos().relative(face.facing());
        return withinBounds(target) ? target : null;
    }

    private StageOverlay.Style overlayStyle() {
        boolean marks = mode != Mode.VIEW;
        return new StageOverlay.Style(marks, staged::containsKey, this::ghostFor, this::regionFor);
    }

    private StageOverlay.Target ghostFor(BlockPosFace face) {
        return switch (mode) {
            case PLACE -> {
                BlockState state = paletteState();
                if (state.isAir()) {
                    yield staged.containsKey(face.pos())
                            ? StageOverlay.Target.of(face.pos(), Theme.DANGER)
                            : StageOverlay.Target.NONE;
                }
                BlockPos target = targetOf(face);
                if (target == null) {
                    yield StageOverlay.Target.NONE;
                }
                BlockState placed = BlockRotation.placed(state, face.facing(), towardCamera(target));
                yield new StageOverlay.Target(target, Theme.ACCENT,
                        placed == null ? null : BlockRotation.points(placed));
            }
            case ROTATE -> {
                BlockInfo current = staged.get(face.pos());
                if (current == null) {
                    yield StageOverlay.Target.NONE;
                }
                BlockState turned = BlockRotation.turned(current.getBlockState());
                yield new StageOverlay.Target(face.pos(), Theme.ACCENT,
                        turned == null ? null : BlockRotation.points(turned));
            }
            case ERASE -> staged.containsKey(face.pos())
                    ? StageOverlay.Target.of(face.pos(), Theme.DANGER)
                    : StageOverlay.Target.NONE;
            case DEBUG -> {
                BlockInfo current = staged.get(face.pos());
                if (current == null || debugState == null) {
                    yield StageOverlay.Target.NONE;
                }
                BlockState cycled = BlockRotation.cycled(current.getBlockState(), debugState);
                yield new StageOverlay.Target(face.pos(), Theme.WARN,
                        cycled == null ? null : BlockRotation.points(cycled));
            }
            case PICK, VIEW, SELECT -> StageOverlay.Target.NONE;
        };
    }

    private String describe(BlockPos pos) {
        BlockInfo info = staged.get(pos);
        return info == null ? "that block" : info.getBlockState().getBlock().getName().getString();
    }

    private static boolean withinBounds(BlockPos pos) {
        return Math.abs(pos.getX()) <= EDIT_RADIUS
                && Math.abs(pos.getY()) <= EDIT_RADIUS
                && Math.abs(pos.getZ()) <= EDIT_RADIUS;
    }

    private void mirrorToBuildWorld(BlockPos pos, BlockState state) {
        if (!BuildWorldLink.available() || session == null || session.project() == null || currentScene == null) {
            return;
        }
        if (!net.multyfora.easyponders.ponder.BuildWorlds.insidePlot(pos)) {
            buildWorldNote = ", outside the build world's plot (0-"
                    + (net.multyfora.easyponders.ponder.BuildWorlds.PLOT_SIZE - 1)
                    + " across, 0-" + (net.multyfora.easyponders.ponder.BuildWorlds.PLOT_HEIGHT - 1)
                    + " up), so not copied there";
            return;
        }
        BuildWorldLink.setBlock(session.project().anchorItem, currentScene.id, pos, state);
    }

    private String buildWorldNote = "";

    private void afterWorldEdit(String message) {
        String note = buildWorldNote;
        buildWorldNote = "";
        worldDirty = true;
        sceneWidget.setRenderedCore(new ArrayList<>(staged.keySet()), null, false);
        sceneWidget.setCenter(cameraCenter);
        sceneWidget.needCompileCache();
        applyPreview();
        rebuildFooter();
        if (session != null) {
            session.touch(message + note + ". Save to write it to disk.");
        }
    }

    private void applyPreview() {
        if (sceneWidget.getDummyWorld() != null) {
            preview.apply(sceneWidget.getDummyWorld(), staged.keySet());
        }
    }

    private BlockState paletteState() {
        Block block = BuiltInRegistries.BLOCK.get(paletteId);
        if (block == null) {
            return Blocks.STONE.defaultBlockState();
        }
        return block.defaultBlockState();
    }

    public boolean saveWorldIfDirty() {
        if (!worldDirty || currentScene == null) {
            return false;
        }
        return saveWorld();
    }

    private boolean saveWorld() {
        if (currentScene == null) {
            report("Nothing to save: no scene selected.");
            return false;
        }
        try {
            String anchorPart = "project";
            if (session != null && session.project() != null) {
                String path = Theme.shortId(session.project().anchorItem);
                if (!path.isBlank()) {
                    anchorPart = path;
                }
            }
            String scenePart = currentScene.id.isBlank() ? "scene" : currentScene.id;
            String name = SchematicCapture.safeFileName(anchorPart + "_" + scenePart);
            String ref = name.substring(0, name.length() - 4);
            SchematicStore.ensureDirs();
            Path file = SchematicStore.structuresDir().resolve(name);
            bakeBeltData();
            NbtIo.writeCompressed(toStructureNbt(staged, stagedNbt), file);
            worldDirty = false;
            boolean refChanged = !ref.equals(currentScene.schematic);
            currentScene.schematic = ref;
            rebuildFooter();
                if (session != null) {
                session.touch("Wrote " + file.getFileName()
                        + (refChanged ? " and linked it to the scene." : "."));
            }
            onMutate.run();
            return true;
        } catch (IOException | RuntimeException e) {
            EasyPonders.LOGGER.warn("EasyPonders: failed to save schematic", e);
            report("Save failed: " + e.getMessage());
            return false;
        }
    }

    private void bakeBeltData() {
        var world = sceneWidget.getDummyWorld();
        if (world == null || Minecraft.getInstance().level == null) {
            return;
        }
        List<BlockPos> belts = new ArrayList<>();
        for (Map.Entry<BlockPos, BlockInfo> entry : staged.entrySet()) {
            if (!stagedNbt.containsKey(entry.getKey())
                    && com.simibubi.create.AllBlocks.BELT.has(entry.getValue().getBlockState())) {
                belts.add(entry.getKey());
            }
        }
        if (belts.isEmpty()) {
            return;
        }
        try {
            net.multyfora.easyponders.ponder.BeltChains.link(world, belts);
            var registries = Minecraft.getInstance().level.registryAccess();
            for (BlockPos pos : belts) {
                if (world.getBlockEntity(pos) instanceof com.simibubi.create.content.kinetics.belt.BeltBlockEntity belt
                        && belt.getController() != null) {
                    stagedNbt.put(pos, belt.saveWithoutMetadata(registries));
                }
            }
        } catch (RuntimeException e) {
            EasyPonders.LOGGER.warn("EasyPonders: could not write belt data into the schematic", e);
        }
    }

    static CompoundTag toStructureNbt(Map<BlockPos, BlockInfo> staged) {
        return toStructureNbt(staged, Map.of());
    }

    static CompoundTag toStructureNbt(Map<BlockPos, BlockInfo> staged, Map<BlockPos, CompoundTag> blockEntityNbt) {
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (BlockPos pos : staged.keySet()) {
            minX = Math.min(minX, pos.getX());
            minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX());
            maxY = Math.max(maxY, pos.getY());
            maxZ = Math.max(maxZ, pos.getZ());
        }
        if (staged.isEmpty()) {
            minX = minY = minZ = maxX = maxY = maxZ = 0;
        }
        List<BlockState> palette = new ArrayList<>();
        Map<BlockState, Integer> indexOf = new LinkedHashMap<>();
        ListTag blockList = new ListTag();
        for (Map.Entry<BlockPos, BlockInfo> entry : staged.entrySet()) {
            BlockState state = entry.getValue().getBlockState();
            int index = indexOf.computeIfAbsent(state, key -> {
                palette.add(key);
                return palette.size() - 1;
            });
            CompoundTag blockEntry = new CompoundTag();
            ListTag posTag = new ListTag();
            posTag.add(net.minecraft.nbt.IntTag.valueOf(entry.getKey().getX() - minX));
            posTag.add(net.minecraft.nbt.IntTag.valueOf(entry.getKey().getY() - minY));
            posTag.add(net.minecraft.nbt.IntTag.valueOf(entry.getKey().getZ() - minZ));
            blockEntry.put("pos", posTag);
            blockEntry.putInt("state", index);
            CompoundTag nbt = blockEntityNbt.get(entry.getKey());
            if (nbt != null) {
                blockEntry.put("nbt", relocated(nbt, minX, minY, minZ));
            }
            blockList.add(blockEntry);
        }
        ListTag paletteTag = new ListTag();
        for (BlockState state : palette) {
            paletteTag.add(NbtUtils.writeBlockState(state));
        }
        ListTag sizeTag = new ListTag();
        sizeTag.add(net.minecraft.nbt.IntTag.valueOf(Math.max(1, maxX - minX + 1)));
        sizeTag.add(net.minecraft.nbt.IntTag.valueOf(Math.max(1, maxY - minY + 1)));
        sizeTag.add(net.minecraft.nbt.IntTag.valueOf(Math.max(1, maxZ - minZ + 1)));
        CompoundTag root = new CompoundTag();
        root.put("size", sizeTag);
        root.put("palette", paletteTag);
        root.put("blocks", blockList);
        root.put("entities", new ListTag());
        return root;
    }

    private com.lowdragmc.lowdraglib2.utils.virtuallevel.TrackedDummyWorld ensureWorld() {
        Minecraft minecraft = Minecraft.getInstance();
        if (sceneWidget.getDummyWorld() == null) {
            sceneWidget.createScene(new DummyWorld(minecraft.level.registryAccess()));
        }
        return sceneWidget.getDummyWorld();
    }

    private void clearWorld() {
        if (sceneWidget.getDummyWorld() != null) {
            sceneWidget.getDummyWorld().clear();
            sceneWidget.setRenderedCore(List.of(), null, false);
            sceneWidget.needCompileCache();
        }
        staged.clear();
        stagedNbt.clear();
    }

    private void frameCamera() {
        int minX = 0;
        int minY = 0;
        int minZ = 0;
        int maxX = Math.max(1, lastSizeX) - 1;
        int maxY = Math.max(1, lastSizeY) - 1;
        int maxZ = Math.max(1, lastSizeZ) - 1;
        for (BlockPos pos : staged.keySet()) {
            minX = Math.min(minX, pos.getX());
            minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX());
            maxY = Math.max(maxY, pos.getY());
            maxZ = Math.max(maxZ, pos.getZ());
        }
        ProjectModel.SceneDef plateScene = currentScene;
        if (plateScene != null && plateScene.basePlate != null && plateScene.basePlate.length == 3
                && plateScene.basePlate[2] > 0) {
            int size = plateScene.basePlate[2];
            minX = plateScene.basePlate[0];
            minZ = plateScene.basePlate[1];
            maxX = minX + size - 1;
            maxZ = minZ + size - 1;
        }
        cameraCenter.set(
                (minX + maxX) / 2f + 0.5f,
                (minY + maxY) / 2f + 0.5f,
                (minZ + maxZ) / 2f + 0.5f);
        sceneWidget.setCenter(cameraCenter);
        sceneWidget.setCameraYawAndPitch(-135f, 25f);
        int longest = Math.max(maxX - minX + 1, Math.max(maxY - minY + 1, maxZ - minZ + 1));
        sceneWidget.setZoom((float) (CAMERA_MARGIN * CAMERA_FIT * Math.sqrt(longest)));
    }

    private void report(String message) {
        if (session != null) {
            session.report(EditorSession.Severity.INFO, message);
        }
    }

    private static int[] defaultPlateSize(ProjectModel.SceneDef scene) {
        int size = net.multyfora.easyponders.Config.basePlateSize();
        if (scene.basePlate != null && scene.basePlate.length == 3 && scene.basePlate[2] > 0) {
            size = Math.min(64, scene.basePlate[2]);
        }
        return new int[]{size, 1, size};
    }

    private static Map<BlockPos, BlockInfo> defaultPlate(int[] size) {
        Map<BlockPos, BlockInfo> plate = new LinkedHashMap<>();
        for (var entry : net.multyfora.easyponders.ponder.BasePlateSchematics
                .plateBlocks(size[0]).entrySet()) {
            plate.put(entry.getKey(), new BlockInfo(entry.getValue()));
        }
        return plate;
    }

    private static int[] structureSize(CompoundTag root, int[] fallback) {
        if (root.contains("size", Tag.TAG_LIST)) {
            var sizeTag = root.getList("size", Tag.TAG_INT);
            if (sizeTag.size() == 3) {
                return new int[]{
                        Math.max(1, sizeTag.getInt(0)),
                        Math.max(1, sizeTag.getInt(1)),
                        Math.max(1, sizeTag.getInt(2))};
            }
        }
        return fallback;
    }

    private static CompoundTag relocated(CompoundTag nbt, int minX, int minY, int minZ) {
        CompoundTag copy = nbt.copy();
        if (copy.contains("Controller", Tag.TAG_INT_ARRAY)) {
            int[] controller = copy.getIntArray("Controller");
            if (controller.length == 3) {
                copy.putIntArray("Controller", new int[]{
                        controller[0] - minX, controller[1] - minY, controller[2] - minZ});
            }
        }
        return copy;
    }

    static Map<BlockPos, CompoundTag> parseBlockEntityNbt(CompoundTag root) {
        ListTag blockList = root.getList("blocks", Tag.TAG_COMPOUND);
        if (root.contains("palettes", Tag.TAG_LIST)) {
            ListTag palettes = root.getList("palettes", Tag.TAG_LIST);
            if (!palettes.isEmpty() && palettes.get(0) instanceof CompoundTag firstCompound) {
                ListTag nestedBlocks = firstCompound.getList("blocks", Tag.TAG_COMPOUND);
                if (!nestedBlocks.isEmpty()) {
                    blockList = nestedBlocks;
                }
            }
        }
        Map<BlockPos, CompoundTag> result = new HashMap<>();
        for (int i = 0; i < blockList.size(); i++) {
            CompoundTag entry = blockList.getCompound(i);
            var posTag = entry.getList("pos", Tag.TAG_INT);
            if (posTag.size() == 3 && entry.contains("nbt", Tag.TAG_COMPOUND)) {
                result.put(new BlockPos(posTag.getInt(0), posTag.getInt(1), posTag.getInt(2)),
                        entry.getCompound("nbt").copy());
            }
        }
        return result;
    }

    static Map<BlockPos, BlockInfo> parseStructure(CompoundTag root, HolderGetter<Block> blocks) {
        ListTag palette = root.getList("palette", Tag.TAG_COMPOUND);
        ListTag blockList = root.getList("blocks", Tag.TAG_COMPOUND);
        if (root.contains("palettes", Tag.TAG_LIST)) {
            ListTag palettes = root.getList("palettes", Tag.TAG_LIST);
            if (!palettes.isEmpty()) {
                Tag first = palettes.get(0);
                if (first instanceof ListTag firstPalette) {
                    palette = firstPalette;
                } else if (first instanceof CompoundTag firstCompound) {
                    palette = firstCompound.getList("palette", Tag.TAG_COMPOUND);
                    ListTag nestedBlocks = firstCompound.getList("blocks", Tag.TAG_COMPOUND);
                    if (!nestedBlocks.isEmpty()) {
                        blockList = nestedBlocks;
                    }
                }
            }
        }
        List<BlockState> states = new ArrayList<>();
        for (int i = 0; i < palette.size(); i++) {
            try {
                states.add(NbtUtils.readBlockState(blocks, palette.getCompound(i)));
            } catch (RuntimeException e) {
                states.add(Blocks.AIR.defaultBlockState());
            }
        }
        Map<BlockPos, BlockInfo> result = new LinkedHashMap<>();
        for (int i = 0; i < blockList.size(); i++) {
            CompoundTag entry = blockList.getCompound(i);
            var posTag = entry.getList("pos", Tag.TAG_INT);
            if (posTag.size() != 3) {
                continue;
            }
            int stateIndex = entry.getInt("state");
            if (stateIndex < 0 || stateIndex >= states.size()) {
                continue;
            }
            BlockState state = states.get(stateIndex);
            if (state.isAir()) {
                continue;
            }
            result.put(new BlockPos(posTag.getInt(0), posTag.getInt(1), posTag.getInt(2)),
                    new BlockInfo(state));
        }
        return result;
    }
}
