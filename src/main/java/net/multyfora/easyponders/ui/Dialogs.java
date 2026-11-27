package net.multyfora.easyponders.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class Dialogs {
    private static ConfirmPopup popup;

    private Dialogs() {
    }

    public static void attach(ConfirmPopup attached) {
        popup = attached;
    }

    public static boolean isOpen() {
        return popup != null && popup.isOpen();
    }

    public static boolean isNoticeOpen() {
        return popup != null && popup.isNotice();
    }

    public static void notice(String message, Runnable onDismiss) {
        if (popup != null) {
            popup.notice(message, onDismiss);
        }
    }

    public static void close() {
        if (popup != null) {
            popup.close();
        }
    }

    public static void confirm(String message, Runnable onConfirm) {
        if (popup != null) {
            popup.show(message, onConfirm);
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        Screen parent = minecraft.screen;
        if (parent == null) {
            return;
        }
        minecraft.setScreen(new ConfirmScreen(accepted -> {
            minecraft.setScreen(parent);
            if (accepted) {
                onConfirm.run();
            }
        }, Component.literal("Confirm"), Component.literal(message)));
    }
}
