package net.multyfora.easyponders.ponder;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.multyfora.easyponders.EasyPonders;

import java.util.ArrayList;
import java.util.List;

public final class NbtEdits {
    private NbtEdits() {
    }

    public record Edit(String path, String type, String value) {
    }

    public static List<Edit> rows(Step step) {
        List<Edit> edits = new ArrayList<>();
        if (step == null) {
            return edits;
        }
        JsonElement element = step.params.get("edits");
        JsonArray array = null;
        if (element != null && element.isJsonArray()) {
            array = element.getAsJsonArray();
        } else if (element != null && element.isJsonPrimitive()
                && element.getAsJsonPrimitive().isString()) {
            String raw = element.getAsString().trim();
            if (!raw.isEmpty()) {
                try {
                    JsonElement parsed = JsonParser.parseString(raw);
                    if (parsed.isJsonArray()) {
                        array = parsed.getAsJsonArray();
                    }
                } catch (RuntimeException e) {
                    EasyPonders.LOGGER.warn("EasyPonders: nbtEdits is not valid JSON: {}", raw);
                }
            }
        }
        if (array == null) {
            return edits;
        }
        for (JsonElement item : array) {
            if (!item.isJsonObject()) {
                continue;
            }
            JsonObject row = item.getAsJsonObject();
            String path = row.has("path") ? row.get("path").getAsString() : "";
            String type = row.has("type") ? row.get("type").getAsString() : "string";
            String value = row.has("value") && !row.get("value").isJsonNull()
                    ? row.get("value").getAsString() : "";
            if (!path.isBlank()) {
                edits.add(new Edit(path.trim(), type.trim().toLowerCase(java.util.Locale.ROOT), value));
            }
        }
        return edits;
    }

    public static void apply(CompoundTag root, Step step) {
        for (Edit edit : rows(step)) {
            try {
                put(root, edit);
            } catch (RuntimeException e) {
                EasyPonders.LOGGER.warn("EasyPonders: could not apply NBT edit {}={} ({})",
                        edit.path(), edit.value(), e.getMessage());
            }
        }
    }

    public static void applySnbt(CompoundTag root, String snbt) {
        if (snbt == null || snbt.isBlank()) {
            return;
        }
        try {
            CompoundTag parsed = TagParser.parseTag(snbt.trim());
            root.merge(parsed);
        } catch (Exception e) {
            EasyPonders.LOGGER.warn("EasyPonders: invalid SNBT '{}' ({})", snbt, e.getMessage());
        }
    }

    private static void put(CompoundTag root, Edit edit) {
        CompoundTag owner = root;
        String[] parts = edit.path().split("\\.");
        for (int i = 0; i < parts.length - 1; i++) {
            owner = owner.getCompound(parts[i]);
        }
        String key = parts[parts.length - 1];
        switch (edit.type()) {
            case "byte" -> owner.putByte(key, (byte) Integer.parseInt(edit.value()));
            case "short" -> owner.putShort(key, (short) Integer.parseInt(edit.value()));
            case "int" -> owner.putInt(key, Integer.parseInt(edit.value()));
            case "long" -> owner.putLong(key, Long.parseLong(edit.value()));
            case "float" -> owner.putFloat(key, Float.parseFloat(edit.value()));
            case "double" -> owner.putDouble(key, Double.parseDouble(edit.value()));
            case "boolean", "bool" -> owner.putBoolean(key, Boolean.parseBoolean(edit.value()));
            default -> owner.putString(key, edit.value());
        }
    }
}
