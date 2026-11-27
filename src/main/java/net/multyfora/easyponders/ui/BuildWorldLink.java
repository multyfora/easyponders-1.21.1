package net.multyfora.easyponders.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.state.BlockState;
import net.multyfora.easyponders.EasyPonders;
import net.multyfora.easyponders.ponder.BuildWorlds;

import java.util.concurrent.TimeUnit;

final class BuildWorldLink {
    private static final long PULL_TIMEOUT_SECONDS = 10;

    private BuildWorldLink() {
    }

    static boolean available() {
        return server() != null;
    }

    private static MinecraftServer server() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player == null ? null : minecraft.getSingleplayerServer();
    }

    static int pull(String anchorItem) {
        MinecraftServer server = server();
        if (server == null || anchorItem == null || anchorItem.isBlank()) {
            return 0;
        }
        try {
            BuildWorlds.PullResult result = server.submit(() -> {
                try {
                    return BuildWorlds.pull(server, anchorItem);
                } catch (java.io.IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            }).get(PULL_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (result.outside() > 0) {
                Minecraft.getInstance().gui.getChat().addMessage(net.minecraft.network.chat.Component.literal(
                        "[EasyPonders] " + result.outside() + " block(s) in the build world sit below or in "
                                + "front of the scene's plate corner, outside the plot, and were not copied "
                                + "into the scene."));
            }
            return result.changed();
        } catch (Exception e) {
            EasyPonders.LOGGER.warn("EasyPonders: could not read the build world of {}", anchorItem, e);
            return -1;
        }
    }

    static void setBlock(String anchorItem, String sceneId, BlockPos relative, BlockState state) {
        MinecraftServer server = server();
        if (server == null) {
            return;
        }
        server.execute(() -> {
            try {
                BuildWorlds.setBlock(server, anchorItem, sceneId, relative, state);
            } catch (RuntimeException e) {
                EasyPonders.LOGGER.warn("EasyPonders: could not copy an edit into the build world", e);
            }
        });
    }

    static void enter(String anchorItem, String sceneId) {
        MinecraftServer server = server();
        Minecraft minecraft = Minecraft.getInstance();
        if (server == null || minecraft.player == null) {
            return;
        }
        java.util.UUID id = minecraft.player.getUUID();
        minecraft.setScreen(null);
        server.execute(() -> {
            var player = server.getPlayerList().getPlayer(id);
            if (player != null) {
                BuildWorlds.enter(player, anchorItem, sceneId);
            }
        });
    }

    static void leave() {
        MinecraftServer server = server();
        Minecraft minecraft = Minecraft.getInstance();
        if (server == null || minecraft.player == null) {
            return;
        }
        java.util.UUID id = minecraft.player.getUUID();
        minecraft.setScreen(null);
        server.execute(() -> {
            var player = server.getPlayerList().getPlayer(id);
            if (player != null) {
                BuildWorlds.leave(player);
            }
        });
    }

    static String currentAnchor() {
        MinecraftServer server = server();
        Minecraft minecraft = Minecraft.getInstance();
        if (server == null || !BuildWorlds.isBuildWorld(minecraft.level)) {
            return null;
        }
        java.util.UUID id = minecraft.player.getUUID();
        try {
            return server.submit(() -> {
                var player = server.getPlayerList().getPlayer(id);
                return player == null ? null : BuildWorlds.anchorAt(player);
            }).get(PULL_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            EasyPonders.LOGGER.warn("EasyPonders: could not tell which project's plot the player is on", e);
            return null;
        }
    }
}
