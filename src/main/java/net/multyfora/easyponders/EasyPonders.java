package net.multyfora.easyponders;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.multyfora.easyponders.command.EasyPondersCommands;
import net.multyfora.easyponders.network.StudioPayload;
import net.multyfora.easyponders.ponder.CaptureSession;
import net.multyfora.easyponders.ui.EditorOpener;
import org.slf4j.Logger;

@Mod(EasyPonders.MODID)
public class EasyPonders {
    public static final String MODID = "easyponders";
    public static final Logger LOGGER = LogUtils.getLogger();

    public EasyPonders(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(EasyPonders::registerPayloads);

        NeoForge.EVENT_BUS.register(this);

        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        LOGGER.info("EasyPonders ready - projects in config/{}/projects", MODID);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar(MODID)
                .optional()
                .playToClient(StudioPayload.TYPE, StudioPayload.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() -> {
                            if (FMLEnvironment.dist.isClient()) {
                                EditorOpener.handle(payload);
                            }
                        }));
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        LOGGER.info("EasyPonders server starting (/easyponders for commands)");
    }

    @SubscribeEvent
    public void onServerStarted(net.neoforged.neoforge.event.server.ServerStartedEvent event) {
        net.multyfora.easyponders.ponder.BuildWorlds.ensureAll(event.getServer());
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        EasyPondersCommands.register(event);
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        CaptureSession.clearAll();
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        CaptureSession.clear(event.getEntity().getUUID());
    }
}
