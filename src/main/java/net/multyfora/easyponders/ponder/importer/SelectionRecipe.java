package net.multyfora.easyponders.ponder.importer;

import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public sealed interface SelectionRecipe {
    record Prim(String kind, int[] values) implements SelectionRecipe {
        @Override
        public boolean equals(Object other) {
            return other instanceof Prim prim && prim.kind.equals(kind) && Arrays.equals(prim.values, values);
        }

        @Override
        public int hashCode() {
            return kind.hashCode() * 31 + Arrays.hashCode(values);
        }
    }

    record Op(boolean add, SelectionRecipe other) {
    }

    record Compound(SelectionRecipe base, List<Op> ops) implements SelectionRecipe {
        Compound with(boolean add, SelectionRecipe other) {
            List<Op> next = new ArrayList<>(ops);
            next.add(new Op(add, other));
            return new Compound(base, List.copyOf(next));
        }
    }

    record Blocks(Set<BlockPos> positions) implements SelectionRecipe {
    }

    static Prim prim(String kind, int... values) {
        return new Prim(kind, values.clone());
    }

    static SelectionRecipe fromTo(int x1, int y1, int z1, int x2, int y2, int z2) {
        if (x1 == x2 && y1 == y2 && z1 == z2) {
            return prim("position", x1, y1, z1);
        }
        return prim("fromTo", Math.min(x1, x2), Math.min(y1, y2), Math.min(z1, z2),
                Math.max(x1, x2), Math.max(y1, y2), Math.max(z1, z2));
    }

    static SelectionRecipe of(Selection selection) {
        if (selection == null) {
            return prim("everywhere");
        }
        if (selection instanceof TrackedSelection tracked) {
            return tracked.recipe();
        }
        BoundingBox box = Reflect.simpleBounds(selection);
        if (box != null) {
            return fromTo(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
        }
        Set<BlockPos> positions = new LinkedHashSet<>();
        for (BlockPos pos : selection) {
            positions.add(pos.immutable());
        }
        return new Blocks(Set.copyOf(positions));
    }
}
