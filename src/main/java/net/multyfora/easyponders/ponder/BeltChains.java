package net.multyfora.easyponders.ponder;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltPart;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.multyfora.easyponders.EasyPonders;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class BeltChains {
    private static final int MAX_CHAIN = 1000;

    private BeltChains() {
    }

    public static int link(Level level, Iterable<BlockPos> positions) {
        Set<BlockPos> done = new HashSet<>();
        int linked = 0;
        for (BlockPos pos : positions) {
            if (done.contains(pos) || !needsLink(level, pos)) {
                continue;
            }
            try {
                BlockPos start = chainStart(level, pos);
                List<BlockPos> chain = BeltBlock.getBeltChain(level, start);
                for (int i = 0; i < chain.size(); i++) {
                    BlockPos segment = chain.get(i);
                    done.add(segment);
                    if (level.getBlockEntity(segment) instanceof BeltBlockEntity belt) {
                        belt.setController(start);
                        belt.beltLength = chain.size();
                        belt.index = i;
                        belt.setChanged();
                        linked++;
                    }
                }
            } catch (RuntimeException e) {
                EasyPonders.LOGGER.warn("EasyPonders: could not link the belt at {}", pos, e);
            }
        }
        if (linked > 0) {
            EasyPonders.LOGGER.info("EasyPonders: linked {} belt segment(s) that had no block-entity data",
                    linked);
        }
        return linked;
    }

    private static boolean needsLink(Level level, BlockPos pos) {
        return AllBlocks.BELT.has(level.getBlockState(pos))
                && level.getBlockEntity(pos) instanceof BeltBlockEntity belt
                && (belt.getController() == null || belt.beltLength <= 0 || belt.getControllerBE() == null);
    }

    private static BlockPos chainStart(Level level, BlockPos pos) {
        BlockPos current = pos;
        for (int guard = 0; guard < MAX_CHAIN; guard++) {
            BlockState state = level.getBlockState(current);
            if (state.getValue(BeltBlock.PART) == BeltPart.START) {
                return current;
            }
            BlockPos previous = BeltBlock.nextSegmentPosition(state, current, false);
            if (previous == null || !AllBlocks.BELT.has(level.getBlockState(previous))) {
                return current;
            }
            current = previous;
        }
        return current;
    }
}
