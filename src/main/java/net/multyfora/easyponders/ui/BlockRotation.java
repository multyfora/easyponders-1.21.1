package net.multyfora.easyponders.ui;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class BlockRotation {
    private BlockRotation() {
    }

    static <T> T nextValue(Collection<T> values, T current) {
        if (current == null) {
            return null;
        }
        List<T> list = values instanceof List<T> asList ? asList : new ArrayList<>(values);
        int index = list.indexOf(current);
        if (index < 0) {
            return null;
        }
        return list.get((index + 1) % list.size());
    }

    static BlockState turned(BlockState state) {
        DirectionProperty facing = facingOf(state);
        if (facing == null) {
            return null;
        }
        Direction next = nextValue(facing.getPossibleValues(), state.getValue(facing));
        return next == null ? null : state.setValue(facing, next);
    }

    static BlockState cycled(BlockState state, String property) {
        Property<?> found = propertyOf(state, property);
        return found == null ? null : advanced(state, found);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static BlockState advanced(BlockState state, Property<?> property) {
        Property raw = property;
        Property.Value current = raw.value(state);
        Comparable next = (Comparable) nextValue((Collection) raw.getPossibleValues(), current.value());
        return next == null ? null : (BlockState) state.setValue(raw, next);
    }

    static List<String> stateNames(BlockState state) {
        List<String> names = new ArrayList<>(state.getProperties().size());
        for (Property<?> property : state.getProperties()) {
            names.add(property.getName());
        }
        return names;
    }

    static String stateOf(BlockState state, String property) {
        Property<?> found = propertyOf(state, property);
        return found == null ? null : found.value(state).toString();
    }

    static <T> T allowedValue(Collection<T> allowed, T first, T second) {
        if (allowed.contains(first)) {
            return first;
        }
        return allowed.contains(second) ? second : null;
    }

    static BlockState placed(BlockState state, Direction face, Direction toward) {
        EnumProperty<Direction.Axis> axis = axisOf(state);
        if (axis != null) {
            Direction.Axis want = allowedValue(axis.getPossibleValues(), face.getAxis(), toward.getAxis());
            if (want == null || state.getValue(axis) == want) {
                return null;
            }
            return state.setValue(axis, want);
        }
        DirectionProperty facing = facingOf(state);
        if (facing == null) {
            return null;
        }
        Direction want = allowedValue(facing.getPossibleValues(), face, toward);
        if (want == null || state.getValue(facing) == want) {
            return null;
        }
        return state.setValue(facing, want);
    }

    static Direction points(BlockState state) {
        EnumProperty<Direction.Axis> axis = axisOf(state);
        if (axis != null) {
            return Direction.fromAxisAndDirection(state.getValue(axis), Direction.AxisDirection.POSITIVE);
        }
        DirectionProperty facing = facingOf(state);
        return facing == null ? null : state.getValue(facing);
    }

    static String describeChange(BlockState before, BlockState after) {
        Map<String, String> was = valuesOf(before);
        List<String> parts = new ArrayList<>();
        for (Property<?> property : after.getProperties()) {
            String now = property.value(after).toString();
            String from = was.getOrDefault(property.getName(), property.getName() + "=?");
            if (!from.equals(now)) {
                parts.add(from + " -> " + now);
            }
        }
        return parts.isEmpty() ? null : String.join(", ", parts);
    }

    private static Map<String, String> valuesOf(BlockState state) {
        Map<String, String> values = new LinkedHashMap<>();
        for (Property<?> property : state.getProperties()) {
            values.put(property.getName(), property.value(state).toString());
        }
        return values;
    }

    private static Property<?> propertyOf(BlockState state, String name) {
        for (Property<?> property : state.getProperties()) {
            if (property.getName().equals(name)) {
                return property;
            }
        }
        return null;
    }

    private static EnumProperty<Direction.Axis> axisOf(BlockState state) {
        for (Property<?> property : state.getProperties()) {
            if (property.getName().equals("axis") && property instanceof EnumProperty<?> candidate
                    && candidate.getPossibleValues().stream().anyMatch(value -> value instanceof Direction.Axis)) {
                @SuppressWarnings("unchecked")
                EnumProperty<Direction.Axis> axis = (EnumProperty<Direction.Axis>) property;
                return axis;
            }
        }
        return null;
    }

    private static DirectionProperty facingOf(BlockState state) {
        for (Property<?> property : state.getProperties()) {
            if (property instanceof DirectionProperty facing && facing.getName().equals("facing")) {
                return facing;
            }
        }
        return null;
    }
}
