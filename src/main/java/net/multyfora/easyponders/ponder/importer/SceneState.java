package net.multyfora.easyponders.ponder.importer;

import net.createmod.ponder.foundation.PonderScene;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.Map;

final class SceneState {
    private SceneState() {
    }

    static Map<Field, Object> save(PonderScene scene) {
        Map<Field, Object> saved = new HashMap<>();
        for (Class<?> type = scene.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || Modifier.isFinal(field.getModifiers())
                        || !plain(field.getType())) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    saved.put(field, field.get(scene));
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                }
            }
        }
        return saved;
    }

    static void restore(PonderScene scene, Map<Field, Object> saved) {
        for (Map.Entry<Field, Object> entry : saved.entrySet()) {
            try {
                entry.getKey().set(scene, entry.getValue());
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
    }

    private static boolean plain(Class<?> type) {
        return type.isPrimitive() || type == String.class || Number.class.isAssignableFrom(type)
                || type == Boolean.class || type == ResourceLocation.class || type == Vec3.class || type.isEnum();
    }
}
