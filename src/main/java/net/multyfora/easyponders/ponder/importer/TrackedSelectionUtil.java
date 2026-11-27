package net.multyfora.easyponders.ponder.importer;

import net.createmod.ponder.api.scene.Selection;
import net.createmod.ponder.api.scene.SelectionUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;

public record TrackedSelectionUtil(SelectionUtil real) implements SelectionUtil {
    @Override
    public Selection everywhere() {
        return new TrackedSelection(real.everywhere(), SelectionRecipe.prim("everywhere"));
    }

    @Override
    public Selection position(int x, int y, int z) {
        return new TrackedSelection(real.position(x, y, z), SelectionRecipe.prim("position", x, y, z));
    }

    @Override
    public Selection position(BlockPos pos) {
        return position(pos.getX(), pos.getY(), pos.getZ());
    }

    @Override
    public Selection fromTo(int x, int y, int z, int x2, int y2, int z2) {
        return new TrackedSelection(real.fromTo(x, y, z, x2, y2, z2),
                SelectionRecipe.fromTo(x, y, z, x2, y2, z2));
    }

    @Override
    public Selection fromTo(BlockPos from, BlockPos to) {
        return fromTo(from.getX(), from.getY(), from.getZ(), to.getX(), to.getY(), to.getZ());
    }

    @Override
    public Selection column(int x, int z) {
        return new TrackedSelection(real.column(x, z), SelectionRecipe.prim("column", x, z));
    }

    @Override
    public Selection layer(int y) {
        return new TrackedSelection(real.layer(y), SelectionRecipe.prim("layer", y));
    }

    @Override
    public Selection layersFrom(int y) {
        return new TrackedSelection(real.layersFrom(y), SelectionRecipe.prim("layersFrom", y));
    }

    @Override
    public Selection layers(int y, int height) {
        return new TrackedSelection(real.layers(y, height), SelectionRecipe.prim("layers", y, height));
    }

    @Override
    public Selection cuboid(BlockPos origin, Vec3i size) {
        BlockPos end = origin.offset(size);
        return new TrackedSelection(real.cuboid(origin, size), SelectionRecipe.fromTo(
                origin.getX(), origin.getY(), origin.getZ(), end.getX(), end.getY(), end.getZ()));
    }
}
