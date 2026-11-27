package net.multyfora.easyponders.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.multyfora.easyponders.EasyPonders;

public record StudioPayload(Action action, String argument) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<StudioPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(EasyPonders.MODID, "studio_action"));

    private static final StreamCodec<ByteBuf, Action> ACTION_CODEC = ByteBufCodecs.VAR_INT
            .map(StudioPayload::actionFor, Action::ordinal);

    public static final StreamCodec<RegistryFriendlyByteBuf, StudioPayload> STREAM_CODEC =
            StreamCodec.<RegistryFriendlyByteBuf, StudioPayload, Action, String>composite(
                    ACTION_CODEC,
                    StudioPayload::action,
                    ByteBufCodecs.STRING_UTF8,
                    StudioPayload::argument,
                    StudioPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static Action actionFor(int index) {
        return Action.values()[clamp(index, Action.values().length)];
    }

    private static int clamp(int value, int max) {
        return value < 0 || value >= max ? 0 : value;
    }

    public enum Action {
        RELOAD_SCENES,
        OPEN_STUDIO,
        OPEN_PROJECT,
        OPEN_SETUP,
        IMPORT_PONDER,
        RESET_FIRST_USE
    }

    public static StudioPayload reload() {
        return new StudioPayload(Action.RELOAD_SCENES, "");
    }

    public static StudioPayload openStudio() {
        return new StudioPayload(Action.OPEN_STUDIO, "");
    }

    public static StudioPayload openProject(String anchorItem) {
        return new StudioPayload(Action.OPEN_PROJECT, anchorItem == null ? "" : anchorItem);
    }

    public static StudioPayload importPonder(String anchorItem) {
        return new StudioPayload(Action.IMPORT_PONDER, anchorItem == null ? "" : anchorItem);
    }

    public static StudioPayload resetFirstUse() {
        return new StudioPayload(Action.RESET_FIRST_USE, "");
    }

    public static StudioPayload openSetup(String anchorItem) {
        return new StudioPayload(Action.OPEN_SETUP, anchorItem == null ? "" : anchorItem);
    }
}
