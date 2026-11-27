package net.multyfora.easyponders.ponder.importer;

import net.createmod.catnip.outliner.Outline;
import net.createmod.catnip.outliner.Outliner;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.Iterator;

public final class TrackedSelection implements Selection {
    private final Selection delegate;
    private SelectionRecipe recipe;

    TrackedSelection(Selection delegate, SelectionRecipe recipe) {
        this.delegate = delegate;
        this.recipe = recipe;
    }

    SelectionRecipe recipe() {
        return recipe;
    }

    @Override
    public Selection add(Selection other) {
        return combine(true, other);
    }

    @Override
    public Selection substract(Selection other) {
        return combine(false, other);
    }

    private Selection combine(boolean add, Selection other) {
        SelectionRecipe otherRecipe = SelectionRecipe.of(other);
        Selection result = add ? delegate.add(other) : delegate.substract(other);
        SelectionRecipe.Compound combined = recipe instanceof SelectionRecipe.Compound compound
                ? compound.with(add, otherRecipe)
                : new SelectionRecipe.Compound(recipe, java.util.List.of()).with(add, otherRecipe);
        if (result == delegate) {
            recipe = combined;
            return this;
        }
        return new TrackedSelection(result, combined);
    }

    @Override
    public Selection copy() {
        return new TrackedSelection(delegate.copy(), recipe);
    }

    @Override
    public Vec3 getCenter() {
        return delegate.getCenter();
    }

    @Override
    public Outline.OutlineParams makeOutline(Outliner outliner, Object slot) {
        return delegate.makeOutline(outliner, slot);
    }

    @Override
    public boolean test(BlockPos pos) {
        return delegate.test(pos);
    }

    @Override
    public Iterator<BlockPos> iterator() {
        return delegate.iterator();
    }
}
