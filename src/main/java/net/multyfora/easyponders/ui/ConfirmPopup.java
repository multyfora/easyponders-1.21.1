package net.multyfora.easyponders.ui;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import dev.vfyjxf.taffy.style.AlignItems;
import dev.vfyjxf.taffy.style.FlexDirection;
import net.minecraft.network.chat.Component;
import org.appliedenergistics.yoga.YogaJustify;

public class ConfirmPopup {
    private static final float CARD_WIDTH = 300f;

    private final UIElement backdrop = new UIElement();
    private final UIElement card = new UIElement();
    private final Label message = new Label();
    private final UIElement noticeLayer = new UIElement();
    private final Label noticeMessage = Theme.paragraph("", Theme.TEXT_SECONDARY, Horizontal.CENTER);
    private Runnable onConfirm;
    private Runnable onDismiss;
    private boolean open;
    private boolean notice;

    public ConfirmPopup() {
        backdrop.layout(l -> {
            l.positionType(dev.vfyjxf.taffy.style.TaffyPosition.ABSOLUTE);
            l.left(0);
            l.top(0);
            l.right(0);
            l.bottom(0);
        });
        Theme.transition(backdrop, com.lowdragmc.lowdraglib2.gui.ui.style.PropertyRegistry.BACKGROUND,
                Theme.MOTION_HOVER, com.lowdragmc.lowdraglib2.math.interpolate.Eases.QUAD_OUT);
        backdrop.style(s -> s.backgroundTexture(
                Theme.face(0x00000000, 0x00000000, 0f)));
        backdrop.addEventListener(UIEvents.MOUSE_DOWN, e -> {
            close();
            e.stopPropagation();
        }, false);
        backdrop.setDisplay(false);

        card.layout(l -> {
            l.flexDirection(FlexDirection.COLUMN);
            l.alignItems(AlignItems.FLEX_START);
            l.gapAll(Theme.GAP_MD);
            l.paddingAll(Theme.GAP_LG);
            l.width(CARD_WIDTH);
            l.flexShrink(0);
            l.positionType(dev.vfyjxf.taffy.style.TaffyPosition.ABSOLUTE);
            l.top(50f);
        });
        card.style(s -> s.backgroundTexture(Theme.panel(Theme.PANEL_BG_ALT)));
        card.addEventListener(UIEvents.LAYOUT_CHANGED, e -> {
            UIElement parent = card.getParent();
            if (parent == null) {
                return;
            }
            float x = Math.max(0f, (parent.getContentWidth() - card.getSizeWidth()) / 2f);
            if (Math.abs(card.getPositionX() - x) >= 0.5f) {
                card.getLayout().left(x);
            }
        }, true);
        message.textStyle(ts -> ts.textColor(Theme.TEXT_SECONDARY).textShadow(false).textAlignVertical(com.lowdragmc.lowdraglib2.gui.ui.data.Vertical.CENTER)
                .textWrap(com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap.WRAP)
                .textAlignHorizontal(com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal.LEFT)
                .adaptiveHeight(true));
        message.layout(l -> {
            l.width(CARD_WIDTH - Theme.GAP_LG * 2f);
            l.flexShrink(0);
            l.heightAuto();
        });
        card.addChild(message);

        Button cancel = Theme.button("Cancel", e -> close(), Theme.Kind.NEUTRAL);
        Button confirm = Theme.button("Confirm", e -> {
            Runnable action = onConfirm;
            close();
            if (action != null) {
                action.run();
            }
        }, Theme.Kind.DANGER);
        UIElement row = Theme.row(Theme.GAP_SM, AlignItems.CENTER, cancel, confirm);
        row.layout(l -> {
            l.widthPercent(100);
            l.justifyContent(YogaJustify.FLEX_END);
        });
        card.addChild(row);
        card.setDisplay(false);

        buildNotice();
    }

    private void buildNotice() {
        noticeLayer.layout(l -> {
            l.positionType(dev.vfyjxf.taffy.style.TaffyPosition.ABSOLUTE);
            l.left(0);
            l.top(0);
            l.right(0);
            l.bottom(0);
            l.flexDirection(FlexDirection.COLUMN);
            l.alignItems(AlignItems.CENTER);
            l.justifyContent(YogaJustify.CENTER);
        });
        noticeLayer.style(s -> s.backgroundTexture(Theme.face(Theme.SCRIM_DIALOG, 0x00000000, 0f)));
        noticeLayer.addEventListener(UIEvents.MOUSE_DOWN, e -> {
            close();
            e.stopPropagation();
        }, false);

        UIElement noticeCard = new UIElement();
        noticeCard.layout(l -> {
            l.flexDirection(FlexDirection.COLUMN);
            l.alignItems(AlignItems.CENTER);
            l.justifyContent(YogaJustify.CENTER);
            l.gapAll(Theme.GAP_LG * 2f);
            l.paddingAll(Theme.GAP_LG * 3f);
            l.widthPercent(80);
            l.heightPercent(75);
        });
        noticeCard.style(s -> s.backgroundTexture(Theme.panel(Theme.PANEL_BG_ALT)));
        noticeCard.addEventListener(UIEvents.MOUSE_DOWN, UIEvent::stopPropagation, false);

        Label heading = Theme.pixel("Early development", Theme.TEXT_PRIMARY, 18f);
        noticeMessage.textStyle(ts -> ts.fontSize(12f));
        noticeMessage.layout(l -> {
            l.alignSelf(AlignItems.CENTER);
            l.widthPercent(80);
        });
        Button acknowledge = Theme.button("Got it", e -> close(), Theme.Kind.PRIMARY);
        noticeCard.addChildren(heading, noticeMessage, acknowledge);
        noticeLayer.addChild(noticeCard);
        noticeLayer.setDisplay(false);
    }

    public UIElement noticeLayer() {
        return noticeLayer;
    }

    public UIElement backdrop() {
        return backdrop;
    }

    public UIElement card() {
        return card;
    }

    public boolean isOpen() {
        return open;
    }

    public boolean isNotice() {
        return open && notice;
    }

    public void show(String text, Runnable confirm) {
        this.onConfirm = confirm;
        this.open = true;
        message.setText(Component.literal(text));
        backdrop.setDisplay(true);
        card.setDisplay(true);
        backdrop.style(s -> s.backgroundTexture(
                Theme.face(Theme.SCRIM_DIALOG, 0x00000000, 0f)));
    }

    public void notice(String text, Runnable dismiss) {
        this.onConfirm = null;
        this.onDismiss = dismiss;
        this.open = true;
        this.notice = true;
        noticeMessage.setText(Component.literal(text));
        noticeLayer.setDisplay(true);
    }

    public void close() {
        Runnable dismiss = onDismiss;
        this.open = false;
        this.notice = false;
        this.onConfirm = null;
        this.onDismiss = null;
        backdrop.style(s -> s.backgroundTexture(
                Theme.face(0x00000000, 0x00000000, 0f)));
        backdrop.setDisplay(false);
        card.setDisplay(false);
        noticeLayer.setDisplay(false);
        if (dismiss != null) {
            dismiss.run();
        }
    }
}
