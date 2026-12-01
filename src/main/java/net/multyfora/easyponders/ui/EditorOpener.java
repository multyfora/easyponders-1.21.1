package net.multyfora.easyponders.ui;

import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.multyfora.easyponders.network.StudioPayload;
import net.multyfora.easyponders.ponder.AnchorIds;
import net.multyfora.easyponders.ponder.PonderBridge;
import net.multyfora.easyponders.ponder.ProjectStore;

import java.util.List;

@OnlyIn(Dist.CLIENT)
public final class EditorOpener {
    private EditorOpener() {
    }

    public static void open() {
        if (Minecraft.getInstance().player == null) {
            return;
        }
        String building = BuildWorldLink.currentAnchor();
        if (building != null) {
            openProject(building);
            return;
        }
        show(ProjectPicker.create());
    }

    public static void openSetup(String anchorItem) {
        if (Minecraft.getInstance().player == null) {
            return;
        }
        for (ProjectStore.LoadedProject loaded : ProjectStore.loadAll()) {
            if (AnchorIds.normalize(loaded.project().anchorItem).equals(AnchorIds.normalize(anchorItem))) {
                show(NewProjectSetupScreen.create(ProjectSetup.forExisting(loaded.project())));
                return;
            }
        }
        show(ProjectPicker.createProject());
    }

    public static void openCreator() {
        if (Minecraft.getInstance().player == null) {
            return;
        }
        show(ProjectPicker.createProject());
    }

    public static void openImport() {
        if (Minecraft.getInstance().player == null) {
            return;
        }
        show(PonderImportScreen.create());
    }

    public static void importPonder(String anchorItem) {
        if (Minecraft.getInstance().player == null) {
            return;
        }
        try {
            PonderImportScreen.toast(net.multyfora.easyponders.ponder.importer.PonderImporter.importItem(anchorItem));
            openProject(anchorItem);
        } catch (java.io.IOException | RuntimeException e) {
            net.multyfora.easyponders.EasyPonders.LOGGER.error("EasyPonders: importing the Ponder scenes of {} failed",
                    anchorItem, e);
            net.minecraft.client.Minecraft.getInstance().gui.getChat().addMessage(
                    Component.literal("EasyPonders: could not import " + anchorItem + ": " + e.getMessage()));
        }
    }

    public static void openProject(String anchorItem) {
        if (Minecraft.getInstance().player == null) {
            return;
        }
        BuildWorldLink.pull(anchorItem);
        List<ProjectStore.LoadedProject> projects = ProjectStore.loadAll();
        String normalized = AnchorIds.normalize(anchorItem);
        for (int i = 0; i < projects.size(); i++) {
            if (AnchorIds.normalize(projects.get(i).project().anchorItem).equals(normalized)) {
                show(EditorShell.create(i));
                return;
            }
        }
        show(ProjectPicker.create());
    }

    public static void openTheme(Runnable onBack) {
        if (Minecraft.getInstance().player == null) {
            return;
        }
        EditorShell.clearKeyHandler();
        ThemeEditor.Screen screen = ThemeEditor.create(onBack);
        show(screen.ui(), screen.cancel());
    }

    public static void handle(StudioPayload payload) {
        switch (payload.action()) {
            case RELOAD_SCENES -> PonderBridge.reloadScenes();
            case OPEN_STUDIO -> open();
            case OPEN_PROJECT -> openProject(payload.argument());
            case IMPORT_PONDER -> importPonder(payload.argument());
            case RESET_FIRST_USE -> resetFirstUse();
            case OPEN_SETUP -> {
                PonderBridge.reloadScenes();
                openSetup(payload.argument());
            }
        }
    }

    private static void resetFirstUse() {
        int tutorials = FirstUse.reset();
        Minecraft.getInstance().gui.getChat().addMessage(Component.literal("[EasyPonders] Reset "
                + Theme.plural(tutorials, "tutorial") + " and the early development notice. "
                + "They show again the next time you open the studio."));
    }

    private static float drawScale = 1f;

    public static float drawScale() {
        return drawScale;
    }

    public static float uiRenderScale() {
        double actual = Math.max(1.0, Minecraft.getInstance().getWindow().getGuiScale());
        return (float) (net.multyfora.easyponders.Config.uiScale() / actual);
    }

    public static void show(com.lowdragmc.lowdraglib2.gui.ui.ModularUI ui) {
        Minecraft.getInstance().setScreen(new StudioScreen(ui,
                Component.translatable("easyponders.editor.title"), null));
    }

    public static void show(com.lowdragmc.lowdraglib2.gui.ui.ModularUI ui, Runnable onClose) {
        Minecraft.getInstance().setScreen(new StudioScreen(ui,
                Component.translatable("easyponders.editor.title"), onClose));
    }

    public static boolean isStudio(net.minecraft.client.gui.screens.Screen screen) {
        return screen instanceof StudioScreen;
    }

    private static final class StudioScreen extends ModularUIScreen implements com.rieno.guidedtutorials.client.TutorialHost {
        private static final String TUTORIAL_PREFIX = "tutorial/";

        private static int studioScale() {
            return net.multyfora.easyponders.Config.uiScale();
        }

        private final Runnable onClose;

        StudioScreen(com.lowdragmc.lowdraglib2.gui.ui.ModularUI ui, Component title,
                     Runnable onClose) {
            super(ui, title);
            this.onClose = onClose;
        }

        @Override
        public void onClose() {
            if (onClose != null) {
                onClose.run();
            } else {
                super.onClose();
            }
        }

        @Override
        public net.minecraft.resources.ResourceLocation tutorialScreenId() {
            String id = modularUI.ui.rootElement.getId();
            String page = Dialogs.isNoticeOpen() ? "notice"
                    : id != null && id.startsWith(TUTORIAL_PREFIX) ? id.substring(TUTORIAL_PREFIX.length()) : "other";
            return net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                    net.multyfora.easyponders.EasyPonders.MODID, "studio/" + page);
        }

        @Override
        public java.util.Map<String, com.rieno.guidedtutorials.client.TutorialRegion> tutorialTargets() {
            java.util.Map<String, com.rieno.guidedtutorials.client.TutorialRegion> targets = new java.util.LinkedHashMap<>();
            for (UIElement element : modularUI.getAllElements()) {
                String id = element.getId();
                if (id == null || !id.startsWith(TUTORIAL_PREFIX) || targets.containsKey(id) || !shown(element)) {
                    continue;
                }
                com.rieno.guidedtutorials.client.TutorialRegion region =
                        com.rieno.guidedtutorials.client.TutorialRenderTargets.transformed(element.getLocalToWorldPose(),
                                element.getPositionX(), element.getPositionY(),
                                element.getSizeWidth(), element.getSizeHeight())
                                .clip(width, height);
                if (!region.empty()) {
                    targets.put(id, region);
                }
            }
            return targets;
        }

        private static boolean shown(UIElement element) {
            for (UIElement at = element; at != null; at = at.getParent()) {
                if (!at.isVisible() || !at.isDisplayed() || at.getStyle().opacity() <= 0f) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public void init() {
            super.init();
            modularUI.init(virtualWidth(), virtualHeight());
            modularUI.ui.rootElement.addEventListener(UIEvents.MOUSE_DOWN, this::fixPointerScale, true);
            modularUI.ui.rootElement.addEventListener(UIEvents.DRAG_SOURCE_UPDATE, this::fixPointerScale, true);
        }

        private void fixPointerScale(UIEvent event) {
            if (!readsPoseLocally(event.target)) {
                return;
            }
            float scale = renderScale();
            if (scale == 1f) {
                return;
            }
            event.x *= scale;
            event.y *= scale;
            event.dragStartX *= scale;
            event.dragStartY *= scale;
        }

        private static boolean readsPoseLocally(UIElement element) {
            for (UIElement at = element; at != null; at = at.getParent()) {
                if (at instanceof TextField || at instanceof com.lowdragmc.lowdraglib2.gui.ui.elements.Scroller) {
                    return true;
                }
            }
            return false;
        }

        private int virtualWidth() {
            return (int) Math.max(1, minecraft.getWindow().getWidth() / (double) studioScale());
        }

        private int virtualHeight() {
            return (int) Math.max(1, minecraft.getWindow().getHeight() / (double) studioScale());
        }

        private float renderScale() {
            return uiRenderScale();
        }

        private double toVirtual(double coordinate) {
            return coordinate / renderScale();
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            var pose = graphics.pose();
            pose.pushPose();
            float scale = renderScale();
            pose.scale(scale, scale, 1f);
            drawScale = scale;
            try {
                super.render(graphics, mouseX, mouseY, partialTick);
            } finally {
                drawScale = 1f;
                pose.popPose();
            }
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            return super.mouseClicked(toVirtual(mouseX), toVirtual(mouseY), button);
        }

        @Override
        public boolean mouseReleased(double mouseX, double mouseY, int button) {
            return super.mouseReleased(toVirtual(mouseX), toVirtual(mouseY), button);
        }

        @Override
        public void mouseMoved(double mouseX, double mouseY) {
            super.mouseMoved(toVirtual(mouseX), toVirtual(mouseY));
        }

        @Override
        public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
            float scale = renderScale();
            return super.mouseDragged(toVirtual(mouseX), toVirtual(mouseY), button,
                    dragX / scale, dragY / scale);
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            return super.mouseScrolled(toVirtual(mouseX), toVirtual(mouseY), scrollX, scrollY);
        }

        @Override
        public void tick() {
            super.tick();
            modularUI.tick();
        }

        @Override
        public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            if (EditorShell.handleKey(keyCode, modifiers)) {
                return true;
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
    }
}
