package net.multyfora.easyponders.ponder;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.multyfora.easyponders.EasyPonders;

public final class BlockStates {
    private BlockStates() {
    }

    public static BlockState parse(String raw) {
        return parse(null, raw);
    }

    public static BlockState parse(HolderLookup.Provider provider, String raw) {
        String spec = normalize(raw);
        if (spec.isEmpty()) {
            return Blocks.STONE.defaultBlockState();
        }
        try {
            HolderLookup<Block> lookup = provider != null
                    ? provider.lookupOrThrow(Registries.BLOCK)
                    : BuiltInRegistries.BLOCK.asLookup();
            return BlockStateParser.parseForBlock(lookup, spec, false).blockState();
        } catch (CommandSyntaxException | RuntimeException strictFailure) {
            BlockState lenient = lenient(spec);
            if (lenient != null) {
                EasyPonders.LOGGER.warn("EasyPonders: block state '{}' is not exact ({}); "
                        + "using {} with unknown properties dropped",
                        raw, strictFailure.getMessage(), lenient);
                return lenient;
            }
        }
        EasyPonders.LOGGER.warn("EasyPonders: unknown block in '{}'; using stone", raw);
        return Blocks.STONE.defaultBlockState();
    }

    public static String normalize(String raw) {
        String spec = raw == null ? "" : raw.trim();
        if (spec.isEmpty()) {
            return "";
        }
        int bracket = spec.indexOf('[');
        String id = bracket < 0 ? spec : spec.substring(0, bracket);
        if (!id.contains(":")) {
            id = "minecraft:" + id;
        }
        return bracket < 0 ? id : id + spec.substring(bracket);
    }

    public static String baseId(String raw) {
        String spec = normalize(raw);
        int bracket = spec.indexOf('[');
        return bracket < 0 ? spec : spec.substring(0, bracket);
    }

    private static BlockState lenient(String spec) {
        int bracket = spec.indexOf('[');
        String id = bracket < 0 ? spec : spec.substring(0, bracket);
        ResourceLocation key = ResourceLocation.tryParse(id);
        if (key == null || !BuiltInRegistries.BLOCK.containsKey(key)) {
            return null;
        }
        Block block = BuiltInRegistries.BLOCK.get(key);
        BlockState state = block.defaultBlockState();
        if (bracket < 0 || !spec.endsWith("]")) {
            return state;
        }
        String body = spec.substring(bracket + 1, spec.length() - 1);
        for (String pair : body.split(",")) {
            String[] kv = pair.split("=", 2);
            if (kv.length != 2) {
                continue;
            }
            String name = kv[0].trim();
            String value = kv[1].trim();
            Property<?> property = block.getStateDefinition().getProperty(name);
            if (property == null) {
                EasyPonders.LOGGER.warn("EasyPonders: block '{}' has no property '{}'; dropping it", id, name);
                continue;
            }
            state = withValue(state, property, value);
        }
        return state;
    }

    private static <T extends Comparable<T>> BlockState withValue(BlockState state, Property<T> property, String value) {
        return property.getValue(value)
                .map(parsed -> state.setValue(property, parsed))
                .orElseGet(() -> {
                    EasyPonders.LOGGER.warn("EasyPonders: property '{}' has no value '{}'; keeping {}",
                            property.getName(), value, state.getValue(property));
                    return state;
                });
    }
}
