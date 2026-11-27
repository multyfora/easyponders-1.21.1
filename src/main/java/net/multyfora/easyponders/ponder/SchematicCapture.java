package net.multyfora.easyponders.ponder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.multyfora.easyponders.EasyPonders;

import java.io.IOException;
import java.nio.file.Path;

public final class SchematicCapture {
    public static final int MAX_AXIS_HARD_LIMIT = 128;
    public static final double REACH = 10.0;

    private SchematicCapture() {
    }

    public static int maxAxis() {
        return Math.min(MAX_AXIS_HARD_LIMIT, net.multyfora.easyponders.Config.captureMaxAxis());
    }

    public static BlockPos raycastBlock(ServerPlayer player) {
        Level level = player.level();
        Vec3 eye = player.getEyePosition();
        Vec3 target = eye.add(player.getViewVector(1.0f).scale(REACH));
        BlockHitResult hit = level.clip(new ClipContext(
                eye, target, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : null;
    }

    public record CaptureResult(Path file, Vec3i size, BlockPos min) {
    }

    public static CaptureResult capture(ServerPlayer player, ServerLevel level, String name) throws IOException {
        BlockPos pos1 = CaptureSession.pos1(player.getUUID());
        BlockPos pos2 = CaptureSession.pos2(player.getUUID());
        if (pos1 == null || pos2 == null) {
            throw new IOException("Set both corners first: /easyponders pos1 and /easyponders pos2 while looking at blocks.");
        }
        if (!CaptureSession.matchesDimension(player.getUUID(), level.dimension())) {
            throw new IOException("Corners were picked in another dimension. Re-pick pos1/pos2 here.");
        }
        BlockPos min = new BlockPos(
                Math.min(pos1.getX(), pos2.getX()),
                Math.min(pos1.getY(), pos2.getY()),
                Math.min(pos1.getZ(), pos2.getZ()));
        BlockPos max = new BlockPos(
                Math.max(pos1.getX(), pos2.getX()),
                Math.max(pos1.getY(), pos2.getY()),
                Math.max(pos1.getZ(), pos2.getZ()));
        Vec3i size = new Vec3i(
                max.getX() - min.getX() + 1,
                max.getY() - min.getY() + 1,
                max.getZ() - min.getZ() + 1);
        int limit = maxAxis();
        if (size.getX() > limit || size.getY() > limit || size.getZ() > limit) {
            throw new IOException("Region " + size.getX() + "x" + size.getY() + "x" + size.getZ()
                    + " exceeds the " + limit + " blocks per axis limit.");
        }

        StructureTemplate template = new StructureTemplate();
        template.fillFromWorld(level, min, size, true, Blocks.STRUCTURE_VOID);
        CompoundTag tag = template.save(new CompoundTag());

        SchematicStore.ensureDirs();
        Path target = SchematicStore.structuresDir().resolve(safeFileName(name));
        Path part = target.resolveSibling(target.getFileName() + ".part");
        NbtIo.writeCompressed(tag, part);
        java.nio.file.Files.move(part, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        CaptureSession.clear(player.getUUID());
        EasyPonders.LOGGER.info("EasyPonders: captured {} ({}x{}x{}) -> {}",
                name, size.getX(), size.getY(), size.getZ(), target.getFileName());
        return new CaptureResult(target, size, min);
    }

    public static String safeFileName(String name) throws IOException {
        String trimmed = name == null ? "" : name.trim().replace('\\', '/');
        if (trimmed.isEmpty() || trimmed.equals(".") || trimmed.equals("..")
                || trimmed.contains("/") || trimmed.contains("\0")) {
            throw new IOException("Invalid capture name '" + name + "'. Use a plain name like 'mill_intro'.");
        }
        if (!trimmed.matches("[A-Za-z0-9_+.\\-]+")) {
            throw new IOException("Invalid capture name '" + name + "'. Allowed: letters, digits, _ + - .");
        }
        return trimmed.endsWith(".nbt") ? trimmed : trimmed + ".nbt";
    }
}
