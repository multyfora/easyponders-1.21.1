package net.multyfora.easyponders.ponder;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CaptureSession {
    private record Corner(ResourceKey<Level> dimension, BlockPos pos) {
    }

    private record Corners(Corner first, Corner second) {
        Corners withFirst(Corner corner) {
            return new Corners(corner, second);
        }

        Corners withSecond(Corner corner) {
            return new Corners(first, corner);
        }
    }

    private static final Map<UUID, Corners> CORNERS = new ConcurrentHashMap<>();

    private CaptureSession() {
    }

    public static void setPos1(UUID player, ResourceKey<Level> dimension, BlockPos pos) {
        Corner corner = new Corner(dimension, pos);
        CORNERS.compute(player, (id, corners) -> corners == null
                ? new Corners(corner, null)
                : corners.withFirst(corner));
    }

    public static void setPos2(UUID player, ResourceKey<Level> dimension, BlockPos pos) {
        Corner corner = new Corner(dimension, pos);
        CORNERS.compute(player, (id, corners) -> corners == null
                ? new Corners(null, corner)
                : corners.withSecond(corner));
    }

    public static BlockPos pos1(UUID player) {
        Corners corners = CORNERS.get(player);
        return corners == null || corners.first() == null ? null : corners.first().pos();
    }

    public static BlockPos pos2(UUID player) {
        Corners corners = CORNERS.get(player);
        return corners == null || corners.second() == null ? null : corners.second().pos();
    }

    public static ResourceKey<Level> dimension1(UUID player) {
        Corners corners = CORNERS.get(player);
        return corners == null || corners.first() == null ? null : corners.first().dimension();
    }

    public static ResourceKey<Level> dimension2(UUID player) {
        Corners corners = CORNERS.get(player);
        return corners == null || corners.second() == null ? null : corners.second().dimension();
    }

    public static boolean matchesDimension(UUID player, ResourceKey<Level> dimension) {
        ResourceKey<Level> first = dimension1(player);
        ResourceKey<Level> second = dimension2(player);
        return first != null && second != null && first.equals(dimension) && second.equals(dimension);
    }

    public static void clear(UUID player) {
        CORNERS.remove(player);
    }

    public static void clearAll() {
        CORNERS.clear();
    }
}
