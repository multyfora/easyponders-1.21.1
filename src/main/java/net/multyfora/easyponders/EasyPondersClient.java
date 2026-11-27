package net.multyfora.easyponders;

import com.mojang.blaze3d.platform.InputConstants;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.client.KeyMapping;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import net.multyfora.easyponders.ponder.EasyPondersPonderPlugin;
import net.multyfora.easyponders.ponder.LangInjector;
import net.multyfora.easyponders.ponder.ProjectStore;
import net.multyfora.easyponders.ui.EditorOpener;
import org.lwjgl.glfw.GLFW;

@Mod(value = EasyPonders.MODID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = EasyPonders.MODID, value = Dist.CLIENT)
public class EasyPondersClient {
    public static final KeyMapping OPEN_EDITOR_KEY = new KeyMapping(
            "key.easyponders.open_editor",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_P,
            "key.categories.easyponders");

    public EasyPondersClient(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        NeoForge.EVENT_BUS.addListener(this::onClientTick);
        NeoForge.EVENT_BUS.addListener(net.multyfora.easyponders.ui.Theme::paintTooltip);
    }

    @SubscribeEvent
    static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(OPEN_EDITOR_KEY);
    }

    @SubscribeEvent
    static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources ->
                LangInjector.injectProjects(ProjectStore.loadAll()));
    }

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            net.multyfora.easyponders.ui.ThemeStore.loadActive()
                    .ifPresent(net.multyfora.easyponders.ui.Theme::apply);
            PonderIndex.addPlugin(new EasyPondersPonderPlugin());
            EasyPonders.LOGGER.info("Registered EasyPonders Ponder plugin");
        });
    }

    private void onClientTick(ClientTickEvent.Post event) {
        while (OPEN_EDITOR_KEY.consumeClick()) {
            if (net.minecraft.client.Minecraft.getInstance().screen == null) {
                EditorOpener.open();
            }
        }
    }
}
