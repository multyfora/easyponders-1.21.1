package net.multyfora.easyponders.ponder;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

public final class BlockProperties {
    public static final String SET = "SET_PROPERTY";
    public static final String CYCLE = "CYCLE_PROPERTY";
    public static final String KEEP = "KEEP_PROPERTIES_CHANGE_BLOCK";

    private BlockProperties() {
    }

    public static Property<?> find(BlockState state, String name) {
        if (state == null || name == null || name.isBlank()) {
            return null;
        }
        return state.getBlock().getStateDefinition().getProperty(name.trim());
    }

    public static BlockState cycle(BlockState state, String name) {
        Property<?> property = find(state, name);
        return property == null ? state : state.cycle(property);
    }

    public static BlockState set(BlockState state, String name, String value) {
        Property<?> property = find(state, name);
        if (property == null) {
            return state;
        }
        return setValue(state, property, value);
    }

    private static <T extends Comparable<T>> BlockState setValue(BlockState state, Property<T> property, String value) {
        return property.getValue(value).map(parsed -> state.setValue(property, parsed)).orElse(state);
    }

    public static BlockState keepProperties(BlockState state, BlockState target) {
        BlockState out = target;
        for (Property<?> property : state.getProperties()) {
            if (out.hasProperty(property)) {
                out = copy(out, property, state);
            }
        }
        return out;
    }

    private static <T extends Comparable<T>> BlockState copy(BlockState out, Property<T> property, BlockState from) {
        return out.setValue(property, from.getValue(property));
    }

    public static BlockState apply(BlockState state, String op, String property, String value, BlockState target) {
        if (op == null) {
            return state;
        }
        return switch (op) {
            case SET -> set(state, property, value);
            case KEEP -> target == null ? state : keepProperties(state, target);
            default -> cycle(state, property);
        };
    }

    public static Block targetOf(BlockState state) {
        return state == null ? null : state.getBlock();
    }
}
