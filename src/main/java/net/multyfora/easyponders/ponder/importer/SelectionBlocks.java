package net.multyfora.easyponders.ponder.importer;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class SelectionBlocks {
    private SelectionBlocks() {
    }

    static Set<BlockPos> of(SelectionRecipe recipe, BoundingBox bounds) {
        Set<BlockPos> out = new LinkedHashSet<>();
        switch (recipe) {
            case SelectionRecipe.Prim prim -> {
                int[] v = prim.values();
                int xs = bounds.getXSpan();
                int ys = bounds.getYSpan();
                int zs = bounds.getZSpan();
                switch (prim.kind()) {
                    case "position" -> box(out, v[0], v[1], v[2], v[0], v[1], v[2]);
                    case "fromTo" -> box(out, v[0], v[1], v[2], v[3], v[4], v[5]);
                    case "column" -> box(out, v[0], 1, v[1], v[0], 1 + ys, v[1]);
                    case "layer" -> box(out, 0, v[0], 0, xs - 1, v[0], zs - 1);
                    case "layersFrom" -> box(out, 0, v[0], 0, xs - 1, ys - 1, zs - 1);
                    case "layers" -> box(out, 0, v[0], 0, xs - 1, v[0] + Math.min(ys - v[0], v[1]) - 1, zs - 1);
                    default -> box(out, bounds.minX(), bounds.minY(), bounds.minZ(),
                            bounds.maxX(), bounds.maxY(), bounds.maxZ());
                }
            }
            case SelectionRecipe.Compound compound -> {
                out.addAll(of(compound.base(), bounds));
                for (SelectionRecipe.Op op : compound.ops()) {
                    Set<BlockPos> other = of(op.other(), bounds);
                    if (op.add()) {
                        out.addAll(other);
                    } else {
                        out.removeAll(other);
                    }
                }
            }
            case SelectionRecipe.Blocks blocks -> out.addAll(blocks.positions());
        }
        return out;
    }

    private static void box(Set<BlockPos> out, int x1, int y1, int z1, int x2, int y2, int z2) {
        for (BlockPos pos : BlockPos.betweenClosed(Math.min(x1, x2), Math.min(y1, y2), Math.min(z1, z2),
                Math.max(x1, x2), Math.max(y1, y2), Math.max(z1, z2))) {
            out.add(pos.immutable());
        }
    }

    static List<SelectionRecipe> boxes(Set<BlockPos> positions) {
        List<BlockPos> order = new ArrayList<>(positions);
        order.sort(Comparator.<BlockPos>comparingInt(BlockPos::getY)
                .thenComparingInt(BlockPos::getZ).thenComparingInt(BlockPos::getX));
        Set<BlockPos> claimed = new HashSet<>();
        List<SelectionRecipe> boxes = new ArrayList<>();
        for (BlockPos start : order) {
            if (claimed.contains(start)) {
                continue;
            }
            int x0 = start.getX();
            int y0 = start.getY();
            int z0 = start.getZ();
            int x1 = x0;
            while (free(positions, claimed, x1 + 1, y0, z0)) {
                x1++;
            }
            int z1 = z0;
            while (rowFree(positions, claimed, x0, x1, y0, z1 + 1)) {
                z1++;
            }
            int y1 = y0;
            while (faceFree(positions, claimed, x0, x1, y1 + 1, z0, z1)) {
                y1++;
            }
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    for (int x = x0; x <= x1; x++) {
                        claimed.add(new BlockPos(x, y, z));
                    }
                }
            }
            boxes.add(SelectionRecipe.fromTo(x0, y0, z0, x1, y1, z1));
        }
        return boxes;
    }

    private static boolean free(Set<BlockPos> positions, Set<BlockPos> claimed, int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        return positions.contains(pos) && !claimed.contains(pos);
    }

    private static boolean rowFree(Set<BlockPos> positions, Set<BlockPos> claimed, int x0, int x1, int y, int z) {
        for (int x = x0; x <= x1; x++) {
            if (!free(positions, claimed, x, y, z)) {
                return false;
            }
        }
        return true;
    }

    private static boolean faceFree(Set<BlockPos> positions, Set<BlockPos> claimed,
            int x0, int x1, int y, int z0, int z1) {
        for (int z = z0; z <= z1; z++) {
            if (!rowFree(positions, claimed, x0, x1, y, z)) {
                return false;
            }
        }
        return true;
    }
}
