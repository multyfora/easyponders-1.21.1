package net.multyfora.easyponders.ponder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;

public final class BasePlateSchematics {
    public static final int MIN_SIZE = 1;
    public static final int MAX_SIZE = 64;

    private BasePlateSchematics() {
    }

    public static final String WHITE_CONCRETE = "minecraft:white_concrete";
    public static final String SNOW_BLOCK = "minecraft:snow_block";

    public static int clampSize(int size) {
        return Math.max(MIN_SIZE, Math.min(MAX_SIZE, size));
    }

    public static String plateMaterialName(int x, int z) {
        return (x + z) % 2 == 0 ? WHITE_CONCRETE : SNOW_BLOCK;
    }

    public static int plateMaterialIndex(int x, int z) {
        return (x + z) % 2;
    }

    public static BlockState plateState(int x, int z) {
        ResourceLocation id = ResourceLocation.parse(plateMaterialName(x, z));
        return BuiltInRegistries.BLOCK.get(id).defaultBlockState();
    }

    public static BlockState[] plateMaterials() {
        return new BlockState[]{
                BuiltInRegistries.BLOCK.get(ResourceLocation.parse(WHITE_CONCRETE)).defaultBlockState(),
                BuiltInRegistries.BLOCK.get(ResourceLocation.parse(SNOW_BLOCK)).defaultBlockState(),
        };
    }

    public static String nameFor(int size) {
        return "baseplate_" + clampSize(size);
    }

    public static Path ensure(int size) throws IOException {
        int clamped = clampSize(size);
        SchematicStore.ensureDirs();
        Path target = SchematicStore.structuresDir().resolve(nameFor(clamped) + ".nbt");
        if (Files.isRegularFile(target)) {
            return target;
        }
        write(clamped, target);
        return target;
    }

    public static Map<BlockPos, BlockState> plateBlocks(int size) {
        int clamped = clampSize(size);
        Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
        for (int x = 0; x < clamped; x++) {
            for (int z = 0; z < clamped; z++) {
                blocks.put(new BlockPos(x, 0, z), plateState(x, z));
            }
        }
        return blocks;
    }

    public static CompoundTag buildTag(int size) {
        int clamped = clampSize(size);
        ListTag palette = new ListTag();
        for (String name : new String[]{WHITE_CONCRETE, SNOW_BLOCK}) {
            CompoundTag entry = new CompoundTag();
            entry.putString("Name", name);
            palette.add(entry);
        }

        ListTag blocks = new ListTag();
        for (int x = 0; x < clamped; x++) {
            for (int z = 0; z < clamped; z++) {
                CompoundTag block = new CompoundTag();
                block.put("pos", intList(x, 0, z));
                block.putInt("state", plateMaterialIndex(x, z));
                blocks.add(block);
            }
        }

        CompoundTag tag = new CompoundTag();
        tag.put("size", intList(clamped, 1, clamped));
        tag.put("palette", palette);
        tag.put("blocks", blocks);
        tag.put("entities", new ListTag());
        return NbtUtils.addCurrentDataVersion(tag);
    }

    public static boolean plateSizeDiffers(ProjectModel.SceneDef scene, int size) {
        if (scene == null) {
            return false;
        }
        int[] current = scene.basePlate != null && scene.basePlate.length == 3
                ? scene.basePlate : new int[]{0, 0, 5};
        return current[2] != clampSize(size)
                || !nameFor(clampSize(size)).equals(scene.schematic);
    }

    public static void applyPlate(ProjectModel.SceneDef scene, int size) {
        if (scene == null) {
            return;
        }
        int clamped = clampSize(size);
        int[] current = scene.basePlate != null && scene.basePlate.length == 3
                ? scene.basePlate : new int[]{0, 0, 5};
        scene.basePlate = new int[]{current[0], current[1], clamped};
        scene.schematic = nameFor(clamped);
    }

    public static void resizePlate(ProjectModel.SceneDef scene, int size) throws IOException {
        if (!plateSizeDiffers(scene, size)) {
            return;
        }
        ensure(clampSize(size));
        applyPlate(scene, size);
    }

    private static ListTag intList(int x, int y, int z) {
        ListTag list = new ListTag();
        list.add(IntTag.valueOf(x));
        list.add(IntTag.valueOf(y));
        list.add(IntTag.valueOf(z));
        return list;
    }

    public static Path write(int size, Path target) throws IOException {
        CompoundTag tag = buildTag(size);

        Path partial = target.resolveSibling(target.getFileName() + ".part");
        Files.createDirectories(target.getParent());
        NbtIo.writeCompressed(tag, partial);
        Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING);
        return target;
    }
}
