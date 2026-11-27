package net.multyfora.easyponders.ponder.importer;

import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.scene.Selection;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.element.ElementLinkImpl;
import net.createmod.ponder.foundation.instruction.PonderInstruction;
import net.createmod.ponder.foundation.instruction.TickingInstruction;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.multyfora.easyponders.EasyPonders;

import java.lang.reflect.Field;
import java.util.List;
import java.util.UUID;

final class Reflect {
    private Reflect() {
    }

    static Field field(Class<?> owner, String name) {
        for (Class<?> type = owner; type != null && type != Object.class; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
            } catch (RuntimeException e) {
                return null;
            }
        }
        return null;
    }

    static Object get(Object target, String name) {
        if (target == null) {
            return null;
        }
        Field field = field(target.getClass(), name);
        if (field == null) {
            return null;
        }
        try {
            return field.get(target);
        } catch (IllegalAccessException | RuntimeException e) {
            return null;
        }
    }

    static <T> T get(Object target, String name, Class<T> type) {
        Object value = get(target, name);
        return type.isInstance(value) ? type.cast(value) : null;
    }

    @SuppressWarnings("unchecked")
    static List<PonderInstruction> schedule(PonderScene scene) {
        Object value = get(scene, "schedule");
        if (value instanceof List<?> list) {
            return (List<PonderInstruction>) list;
        }
        throw new IllegalStateException("Ponder's scene schedule is not readable; this Ponder version "
                + "is not supported by the importer");
    }

    static BoundingBox simpleBounds(Selection selection) {
        if (!selection.getClass().getName().endsWith("SelectionImpl$Simple")) {
            return null;
        }
        return get(selection, "bb", BoundingBox.class);
    }

    static int totalTicks(TickingInstruction instruction) {
        Field field = field(TickingInstruction.class, "totalTicks");
        try {
            return field == null ? -1 : field.getInt(instruction);
        } catch (IllegalAccessException | RuntimeException e) {
            return -1;
        }
    }

    static boolean retarget(ElementLink<?> link, UUID target) {
        if (!(link instanceof ElementLinkImpl<?>) || target == null || target.equals(link.getId())) {
            return false;
        }
        Field field = field(ElementLinkImpl.class, "id");
        if (field == null) {
            return false;
        }
        try {
            field.set(link, target);
            return true;
        } catch (IllegalAccessException | RuntimeException e) {
            EasyPonders.LOGGER.warn("EasyPonders: could not retarget an imported element link", e);
            return false;
        }
    }
}
