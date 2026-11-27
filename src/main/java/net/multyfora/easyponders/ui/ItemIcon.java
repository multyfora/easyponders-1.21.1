package net.multyfora.easyponders.ui;

import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.util.DrawerHelper;
import net.minecraft.world.item.ItemStack;

public final class ItemIcon extends UIElement {
    private ItemStack stack = ItemStack.EMPTY;

    private ItemIcon(ItemStack stack) {
        this.stack = stack;
        layout(l -> {
            l.flexShrink(0);
        });
    }

    public static ItemIcon of(ItemStack stack, float size) {
        ItemIcon icon = new ItemIcon(stack);
        icon.layout(l -> {
            l.width(size);
            l.height(size);
            l.flexShrink(0);
        });
        return icon;
    }

    public ItemIcon stack(ItemStack stack) {
        this.stack = stack;
        return this;
    }

    @Override
    public void drawBackgroundAdditional(GUIContext guiContext) {
        if (stack.isEmpty()) {
            return;
        }
        float width = getContentWidth();
        float height = getContentHeight();
        if (width <= 0 || height <= 0) {
            return;
        }
        guiContext.pose.pushPose();
        guiContext.pose.scale(width / 16f, height / 16f, 1f);
        guiContext.pose.translate(getContentX() * 16f / width, getContentY() * 16f / height, -200f);
        DrawerHelper.drawItemStack(guiContext.graphics, stack, 0, 0, guiContext.elementColor, null);
        guiContext.pose.popPose();
    }
}
