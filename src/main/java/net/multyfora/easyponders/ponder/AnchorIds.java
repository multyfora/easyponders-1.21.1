package net.multyfora.easyponders.ponder;

import net.minecraft.resources.ResourceLocation;

public final class AnchorIds {
    private AnchorIds() {
    }

    public static ResourceLocation parseLenient(String raw) {
        String trimmed = raw == null ? "" : raw.trim().toLowerCase(java.util.Locale.ROOT);
        ResourceLocation parsed = ResourceLocation.tryParse(trimmed);
        if (parsed != null) {
            return parsed;
        }
        ResourceLocation namespaced = ResourceLocation.tryParse("minecraft:" + trimmed);
        if (namespaced != null) {
            return namespaced;
        }
        return ResourceLocation.parse(trimmed);
    }

    public static String normalize(String raw) {
        try {
            return parseLenient(raw).toString();
        } catch (RuntimeException e) {
            return raw == null ? "" : raw.trim();
        }
    }
}
