package net.multyfora.easyponders.ponder;

import net.createmod.catnip.gui.element.ScreenElement;
import net.multyfora.easyponders.EasyPonders;

import java.lang.reflect.Field;

public final class ControlIcons {
    private static final String ALL_ICONS = "com.simibubi.create.foundation.gui.AllIcons";
    private static boolean warned;

    private ControlIcons() {
    }

    public static ScreenElement resolve(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        try {
            Class<?> owner = Class.forName(ALL_ICONS);
            Field field = owner.getField(name.trim());
            Object value = field.get(null);
            if (value instanceof ScreenElement element) {
                return element;
            }
            EasyPonders.LOGGER.warn("EasyPonders: AllIcons.{} is not a ScreenElement; ignoring", name);
        } catch (ReflectiveOperationException | LinkageError e) {
            if (!warned) {
                warned = true;
                EasyPonders.LOGGER.warn("EasyPonders: could not resolve control icon '{}' ({}); "
                        + "continuing without it", name, e.toString());
            }
        }
        return null;
    }
}
