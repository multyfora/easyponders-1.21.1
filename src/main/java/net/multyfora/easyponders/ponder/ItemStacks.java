package net.multyfora.easyponders.ponder;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.multyfora.easyponders.EasyPonders;

public final class ItemStacks {
    private ItemStacks() {
    }

    public static String id(String raw) {
        String spec = raw == null ? "" : raw.trim();
        CompoundTag tag = snbt(spec);
        if (tag != null) {
            return tag.getString("id");
        }
        int space = spec.indexOf(' ');
        return space < 0 ? spec : spec.substring(0, space).trim();
    }

    public static int count(String raw) {
        String spec = raw == null ? "" : raw.trim();
        CompoundTag tag = snbt(spec);
        if (tag != null) {
            return Math.max(1, tag.contains("count") ? tag.getInt("count") : 1);
        }
        int space = spec.indexOf(' ');
        if (space < 0) {
            return 1;
        }
        try {
            return Math.max(1, Integer.parseInt(spec.substring(space + 1).trim()));
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    public static String format(String id, int count) {
        return count > 1 ? id + " " + count : id;
    }

    public static boolean isSnbt(String raw) {
        return raw != null && raw.trim().startsWith("{");
    }

    private static CompoundTag snbt(String spec) {
        if (!spec.startsWith("{")) {
            return null;
        }
        try {
            return TagParser.parseTag(spec);
        } catch (Exception e) {
            return null;
        }
    }

    public static ItemStack parse(String raw) {
        CompoundTag tag = snbt(raw == null ? "" : raw.trim());
        if (tag != null) {
            try {
                return ItemStack.parseOptional(Registries.provider(), tag);
            } catch (RuntimeException e) {
                EasyPonders.LOGGER.warn("EasyPonders: unreadable item stack '{}'; using its id", raw);
                return parseId(tag.getString("id"));
            }
        }
        int count = count(raw);
        ItemStack stack = parseId(id(raw));
        if (!stack.isEmpty() && count > 1) {
            stack.setCount(Math.min(count, stack.getMaxStackSize()));
        }
        return stack;
    }

    private static ItemStack parseId(String raw) {
        String spec = raw == null ? "" : raw.trim();
        if (spec.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (!spec.contains(":")) {
            spec = "minecraft:" + spec;
        }
        ResourceLocation id = ResourceLocation.tryParse(spec);
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) {
            EasyPonders.LOGGER.warn("EasyPonders: unknown item '{}'; using an empty stack", raw);
            return ItemStack.EMPTY;
        }
        Item item = BuiltInRegistries.ITEM.get(id);
        if (item == Items.AIR && !id.getPath().equals("air")) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(item);
    }

    private static final class Registries {
        static HolderLookup.Provider provider() {
            if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                HolderLookup.Provider client = Client.provider();
                if (client != null) {
                    return client;
                }
            }
            return RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        }
    }

    private static final class Client {
        static HolderLookup.Provider provider() {
            var level = net.minecraft.client.Minecraft.getInstance().level;
            return level == null ? null : level.registryAccess();
        }
    }
}
