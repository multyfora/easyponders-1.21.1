package net.multyfora.easyponders.ponder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.BorderChangeListener;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.multyfora.easyponders.EasyPonders;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class BuildWorlds {
    public static final int FLOOR_Y = 64;
    public static final int PLOT_SIZE = 80;
    public static final int PLOT_HEIGHT = 64;
    public static final int PLOT_SPACING = 128;

    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(
            Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(EasyPonders.MODID, "build_world"));
    private static final ResourceKey<DimensionType> DIMENSION_TYPE = ResourceKey.create(
            Registries.DIMENSION_TYPE, ResourceLocation.fromNamespaceAndPath(EasyPonders.MODID, "build_world"));
    private static final String RETURN_TAG = EasyPonders.MODID + ".return";

    private BuildWorlds() {
    }

    private static ResourceKey<Level> legacyDimensionKey(String anchorItem) {
        ResourceLocation anchor = AnchorIds.parseLenient(anchorItem);
        String path = anchor.getNamespace().equals("minecraft")
                ? anchor.getPath() : anchor.getNamespace() + "/" + anchor.getPath();
        String clean = path.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_./-]", "_");
        return ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(EasyPonders.MODID, clean));
    }

    public static boolean isBuildWorld(Level level) {
        return level != null && level.dimension().equals(DIMENSION);
    }

    private static boolean isOurs(ResourceKey<Level> dimension) {
        return dimension.location().getNamespace().equals(EasyPonders.MODID);
    }

    public static String anchorAt(ServerPlayer player) {
        if (!isBuildWorld(player.level())) {
            return null;
        }
        int row = Math.floorDiv(player.getBlockZ() + (PLOT_SPACING - PLOT_SIZE) / 2, PLOT_SPACING);
        for (Map.Entry<String, Integer> entry : layout(level(player.server)).rows.entrySet()) {
            if (entry.getValue() == row) {
                ProjectModel project = load(entry.getKey());
                return project == null ? null : project.anchorItem;
            }
        }
        return null;
    }

    public static void ensureAll(MinecraftServer server) {
        for (ProjectStore.LoadedProject loaded : ProjectStore.loadAll()) {
            try {
                migrateLegacy(server, loaded.project());
                ensure(server, loaded.project());
            } catch (RuntimeException e) {
                EasyPonders.LOGGER.warn("EasyPonders: could not prepare the build world plots of {}",
                        loaded.project().anchorItem, e);
            }
        }
    }

    public static ServerLevel ensure(MinecraftServer server, ProjectModel project) {
        ServerLevel level = level(server);
        Layout layout = layout(level);
        String key = AnchorIds.normalize(project.anchorItem);
        int row = layout.rowOf(key);
        Plots plots = layout.plots(key);
        for (ProjectModel.SceneDef scene : project.scenes) {
            if (!plots.initialized.containsKey(scene.id)) {
                BlockPos origin = plotOrigin(row, plots.indexOf(scene.id));
                fillPlot(level, scene, origin);
                plots.initialized.put(scene.id, true);
                plots.setDirty();
            }
        }
        return level;
    }

    private static ServerLevel level(MinecraftServer server) {
        ServerLevel level = server.getLevel(DIMENSION);
        if (level == null) {
            throw new IllegalStateException("the " + DIMENSION.location() + " dimension is missing");
        }
        return level;
    }

    private static void migrateLegacy(MinecraftServer server, ProjectModel project) {
        ServerLevel shared = level(server);
        Layout layout = layout(shared);
        String key = AnchorIds.normalize(project.anchorItem);
        ResourceKey<Level> legacyKey = legacyDimensionKey(project.anchorItem);
        if (layout.migrated.contains(key) || !Files.isDirectory(server.storageSource.getDimensionPath(legacyKey))) {
            return;
        }
        ServerLevel legacy = server.getLevel(legacyKey);
        if (legacy == null) {
            legacy = create(server, legacyKey);
        }
        Plots old = legacy.getDataStorage().get(
                new SavedData.Factory<>(Plots::new, Plots::load, null), EasyPonders.MODID + "_plots");
        int row = layout.rowOf(key);
        Plots plots = layout.plots(key);
        int moved = 0;
        if (old != null) {
            for (Map.Entry<String, Integer> scene : old.index.entrySet()) {
                if (!Boolean.TRUE.equals(old.initialized.get(scene.getKey()))) {
                    continue;
                }
                CompoundTag captured = capture(legacy, plotOrigin(0, scene.getValue()));
                place(shared, captured, plotOrigin(row, plots.indexOf(scene.getKey())));
                plots.initialized.put(scene.getKey(), true);
                plots.setDirty();
                moved++;
            }
        }
        layout.migrated.add(key);
        layout.setDirty();
        EasyPonders.LOGGER.info("EasyPonders: moved {} plot(s) of {} from {} into {}",
                moved, project.anchorItem, legacyKey.location(), DIMENSION.location());
    }

    private static ServerLevel create(MinecraftServer server, ResourceKey<Level> key) {
        var registries = server.registryAccess();
        var dimensionType = registries.registryOrThrow(Registries.DIMENSION_TYPE).getHolderOrThrow(DIMENSION_TYPE);
        var voidBiome = registries.registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.THE_VOID);
        FlatLevelGeneratorSettings settings = new FlatLevelGeneratorSettings(Optional.empty(), voidBiome, List.of());
        LevelStem stem = new LevelStem(dimensionType, new FlatLevelSource(settings));
        ServerLevel overworld = server.overworld();
        ServerLevel level = new ServerLevel(server, server.executor, server.storageSource,
                new DerivedLevelData(server.getWorldData(), server.getWorldData().overworldData()),
                key, stem, server.progressListenerFactory.create(0), false,
                BiomeManager.obfuscateSeed(server.getWorldData().worldGenOptions().seed()),
                List.of(), false, overworld.getRandomSequences());
        overworld.getWorldBorder().addListener(
                new BorderChangeListener.DelegateBorderChangeListener(level.getWorldBorder()));
        server.forgeGetWorldMap().put(key, level);
        server.markWorldsDirty();
        NeoForge.EVENT_BUS.post(new LevelEvent.Load(level));
        EasyPonders.LOGGER.info("EasyPonders: loaded legacy build world {}", key.location());
        return level;
    }

    private static BlockPos plotOrigin(int row, int index) {
        return new BlockPos(index * PLOT_SPACING, FLOOR_Y, row * PLOT_SPACING);
    }

    private static BlockPos plotOrigin(ServerLevel level, String anchorItem, String sceneId) {
        Layout layout = layout(level);
        String key = AnchorIds.normalize(anchorItem);
        return plotOrigin(layout.rowOf(key), layout.plots(key).indexOf(sceneId));
    }

    public static boolean insidePlot(BlockPos relative) {
        return relative.getX() >= 0 && relative.getX() < PLOT_SIZE
                && relative.getY() >= 0 && relative.getY() < PLOT_HEIGHT
                && relative.getZ() >= 0 && relative.getZ() < PLOT_SIZE;
    }

    private static void fillPlot(ServerLevel level, ProjectModel.SceneDef scene, BlockPos origin) {
        String ref = scene.schematic == null ? "" : scene.schematic.trim();
        Path file = ref.isEmpty() ? null : SchematicStore.resolve(ref);
        if (file != null) {
            try {
                place(level, NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()), origin);
                return;
            } catch (IOException | RuntimeException e) {
                EasyPonders.LOGGER.warn("EasyPonders: could not place '{}' in the build world; using a plate", ref, e);
            }
        }
        int size = scene.basePlate != null && scene.basePlate.length == 3 && scene.basePlate[2] > 0
                ? scene.basePlate[2] : net.multyfora.easyponders.Config.basePlateSize();
        for (Map.Entry<BlockPos, BlockState> entry : BasePlateSchematics.plateBlocks(size).entrySet()) {
            level.setBlock(origin.offset(entry.getKey()), entry.getValue(), Block.UPDATE_CLIENTS);
        }
    }

    private static void place(ServerLevel level, CompoundTag structure, BlockPos origin) {
        StructureTemplate template = level.getStructureManager().readStructure(structure);
        template.placeInWorld(level, origin, origin, new StructurePlaceSettings(), level.getRandom(),
                Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        linkBelts(level, origin);
    }

    private static void linkBelts(ServerLevel level, BlockPos origin) {
        List<BlockPos> box = new java.util.ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(origin,
                origin.offset(PLOT_SIZE - 1, PLOT_HEIGHT - 1, PLOT_SIZE - 1))) {
            if (!level.getBlockState(pos).isAir()) {
                box.add(pos.immutable());
            }
        }
        BeltChains.link(level, box);
    }

    public static void setBlock(MinecraftServer server, String anchorItem, String sceneId,
                                BlockPos relative, BlockState state) {
        ProjectModel project = load(anchorItem);
        if (project == null) {
            return;
        }
        ServerLevel level = ensure(server, project);
        BlockPos at = plotOrigin(level, anchorItem, sceneId).offset(relative);
        level.setBlock(at, state == null ? Blocks.AIR.defaultBlockState() : state, Block.UPDATE_ALL);
    }

    public record PullResult(int changed, int outside) {
    }

    public static PullResult pull(MinecraftServer server, String anchorItem) throws IOException {
        ProjectModel project = load(anchorItem);
        if (project == null) {
            return new PullResult(0, 0);
        }
        ServerLevel level = ensure(server, project);
        HolderGetter<Block> blocks = level.holderLookup(Registries.BLOCK);
        int changed = 0;
        int outside = 0;
        boolean relinked = false;
        for (ProjectModel.SceneDef scene : project.scenes) {
            BlockPos origin = plotOrigin(level, anchorItem, scene.id);
            outside += countOutside(level, origin);
            CompoundTag captured = capture(level, origin);
            String ref = scene.schematic == null ? "" : scene.schematic.trim();
            Path current = ref.isEmpty() ? null : SchematicStore.resolve(ref);
            if (sameBlocks(captured, current, blocks)) {
                continue;
            }
            String name = SchematicCapture.safeFileName(
                    AnchorIds.parseLenient(anchorItem).getPath() + "_" + scene.id);
            SchematicStore.ensureDirs();
            Path target = SchematicStore.structuresDir().resolve(name);
            Path part = target.resolveSibling(target.getFileName() + ".part");
            NbtIo.writeCompressed(captured, part);
            Files.move(part, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            String newRef = name.substring(0, name.length() - ".nbt".length());
            if (!newRef.equals(ref)) {
                scene.schematic = newRef;
                relinked = true;
            }
            changed++;
        }
        if (relinked) {
            ProjectStore.save(project.anchorItem, project);
        }
        return new PullResult(changed, outside);
    }

    private static final int STRAY_MARGIN = 8;

    private static int countOutside(ServerLevel level, BlockPos origin) {
        int count = 0;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = -STRAY_MARGIN; x < PLOT_SIZE; x++) {
            for (int z = -STRAY_MARGIN; z < PLOT_SIZE; z++) {
                for (int y = -STRAY_MARGIN; y < PLOT_HEIGHT; y++) {
                    if (x >= 0 && y >= 0 && z >= 0) {
                        continue;
                    }
                    at.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
                    if (!level.getBlockState(at).isAir()) {
                        count++;
                    }
                }
            }
        }
        return count;
    }

    static CompoundTag capture(ServerLevel level, BlockPos origin) {
        int maxX = -1;
        int maxY = -1;
        int maxZ = -1;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = 0; x < PLOT_SIZE; x++) {
            for (int z = 0; z < PLOT_SIZE; z++) {
                for (int y = 0; y < PLOT_HEIGHT; y++) {
                    at.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
                    if (!level.getBlockState(at).isAir()) {
                        maxX = Math.max(maxX, x);
                        maxY = Math.max(maxY, y);
                        maxZ = Math.max(maxZ, z);
                    }
                }
            }
        }
        Vec3i size = new Vec3i(maxX + 1, maxY + 1, maxZ + 1);
        StructureTemplate template = new StructureTemplate();
        if (maxX >= 0) {
            template.fillFromWorld(level, origin, size, false, Blocks.STRUCTURE_VOID);
        }
        CompoundTag tag = template.save(new CompoundTag());
        relocateControllers(tag, origin);
        return tag;
    }

    private static void relocateControllers(CompoundTag structure, BlockPos origin) {
        for (Tag element : structure.getList("blocks", Tag.TAG_COMPOUND)) {
            CompoundTag nbt = ((CompoundTag) element).getCompound("nbt");
            if (nbt.contains("Controller", Tag.TAG_INT_ARRAY)) {
                int[] c = nbt.getIntArray("Controller");
                if (c.length == 3) {
                    nbt.putIntArray("Controller", new int[]{
                            c[0] - origin.getX(), c[1] - origin.getY(), c[2] - origin.getZ()});
                }
            }
        }
    }

    private static boolean sameBlocks(CompoundTag captured, Path file, HolderGetter<Block> blocks) {
        if (file == null) {
            return false;
        }
        try {
            CompoundTag existing = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            return solidBlocks(captured, blocks).equals(solidBlocks(existing, blocks));
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    private static Map<BlockPos, BlockState> solidBlocks(CompoundTag structure, HolderGetter<Block> blocks) {
        ListTag paletteTag = structure.getList("palette", Tag.TAG_COMPOUND);
        if (paletteTag.isEmpty() && structure.contains("palettes", Tag.TAG_LIST)) {
            ListTag palettes = structure.getList("palettes", Tag.TAG_LIST);
            if (!palettes.isEmpty() && palettes.get(0) instanceof ListTag first) {
                paletteTag = first;
            }
        }
        BlockState[] palette = new BlockState[paletteTag.size()];
        for (int i = 0; i < palette.length; i++) {
            palette[i] = NbtUtils.readBlockState(blocks, paletteTag.getCompound(i));
        }
        Map<BlockPos, BlockState> result = new HashMap<>();
        for (Tag element : structure.getList("blocks", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) element;
            int index = entry.getInt("state");
            var pos = entry.getList("pos", Tag.TAG_INT);
            if (index >= 0 && index < palette.length && pos.size() == 3 && !palette[index].isAir()) {
                result.put(new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2)), palette[index]);
            }
        }
        return result;
    }

    public static void enter(ServerPlayer player, String anchorItem, String sceneId) {
        ProjectModel project = load(anchorItem);
        if (project == null) {
            return;
        }
        ServerLevel level = ensure(player.server, project);
        if (!isOurs(player.level().dimension())) {
            CompoundTag back = new CompoundTag();
            back.putString("dimension", player.level().dimension().location().toString());
            back.putDouble("x", player.getX());
            back.putDouble("y", player.getY());
            back.putDouble("z", player.getZ());
            back.putFloat("yaw", player.getYRot());
            back.putFloat("pitch", player.getXRot());
            player.getPersistentData().put(RETURN_TAG, back);
        }
        String id = sceneId == null || sceneId.isBlank()
                ? (project.scenes.isEmpty() ? "" : project.scenes.get(0).id) : sceneId;
        BlockPos origin = plotOrigin(level, project.anchorItem, id);
        int width = plateSize(project, id);
        player.teleportTo(level, origin.getX() + width / 2.0, origin.getY() + 1, origin.getZ() + 0.5, 0f, 35f);
    }

    public static void leave(ServerPlayer player) {
        CompoundTag back = player.getPersistentData().getCompound(RETURN_TAG);
        MinecraftServer server = player.server;
        ServerLevel target = null;
        if (back.contains("dimension")) {
            ResourceLocation id = ResourceLocation.tryParse(back.getString("dimension"));
            ResourceKey<Level> key = id == null ? null : ResourceKey.create(Registries.DIMENSION, id);
            target = key == null || isOurs(key) ? null : server.getLevel(key);
        }
        if (target == null) {
            target = server.overworld();
            BlockPos spawn = target.getSharedSpawnPos();
            player.teleportTo(target, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, 0f, 0f);
        } else {
            player.teleportTo(target, back.getDouble("x"), back.getDouble("y"), back.getDouble("z"),
                    back.getFloat("yaw"), back.getFloat("pitch"));
        }
        player.getPersistentData().remove(RETURN_TAG);
    }

    private static int plateSize(ProjectModel project, String sceneId) {
        for (ProjectModel.SceneDef scene : project.scenes) {
            if (scene.id.equals(sceneId) && scene.basePlate != null && scene.basePlate.length == 3
                    && scene.basePlate[2] > 0) {
                return scene.basePlate[2];
            }
        }
        return net.multyfora.easyponders.Config.basePlateSize();
    }

    private static ProjectModel load(String anchorItem) {
        String normalized = AnchorIds.normalize(anchorItem);
        for (ProjectStore.LoadedProject loaded : ProjectStore.loadAll()) {
            if (AnchorIds.normalize(loaded.project().anchorItem).equals(normalized)) {
                return loaded.project();
            }
        }
        return null;
    }

    private static Layout layout(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(Layout::new, Layout::load, null), EasyPonders.MODID + "_layout");
    }

    static final class Layout extends SavedData {
        final Map<String, Integer> rows = new LinkedHashMap<>();
        final Map<String, Plots> projects = new HashMap<>();
        final Set<String> migrated = new HashSet<>();

        int rowOf(String anchor) {
            Integer existing = rows.get(anchor);
            if (existing != null) {
                return existing;
            }
            int next = rows.values().stream().mapToInt(Integer::intValue).max().orElse(-1) + 1;
            rows.put(anchor, next);
            setDirty();
            return next;
        }

        Plots plots(String anchor) {
            return projects.computeIfAbsent(anchor, a -> new Plots());
        }

        @Override
        public boolean isDirty() {
            return super.isDirty() || projects.values().stream().anyMatch(SavedData::isDirty);
        }

        static Layout load(CompoundTag tag, HolderLookup.Provider registries) {
            Layout layout = new Layout();
            CompoundTag projects = tag.getCompound("projects");
            for (String anchor : projects.getAllKeys()) {
                CompoundTag project = projects.getCompound(anchor);
                layout.rows.put(anchor, project.getInt("row"));
                layout.projects.put(anchor, Plots.load(project, registries));
                if (project.getBoolean("migrated")) {
                    layout.migrated.add(anchor);
                }
            }
            return layout;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            CompoundTag projects = new CompoundTag();
            rows.forEach((anchor, row) -> {
                CompoundTag project = plots(anchor).save(new CompoundTag(), registries);
                project.putInt("row", row);
                project.putBoolean("migrated", migrated.contains(anchor));
                projects.put(anchor, project);
                plots(anchor).setDirty(false);
            });
            tag.put("projects", projects);
            return tag;
        }
    }

    static final class Plots extends SavedData {
        final Map<String, Integer> index = new LinkedHashMap<>();
        final Map<String, Boolean> initialized = new HashMap<>();

        int indexOf(String sceneId) {
            Integer existing = index.get(sceneId);
            if (existing != null) {
                return existing;
            }
            int next = index.values().stream().mapToInt(Integer::intValue).max().orElse(-1) + 1;
            index.put(sceneId, next);
            setDirty();
            return next;
        }

        static Plots load(CompoundTag tag, HolderLookup.Provider registries) {
            Plots plots = new Plots();
            CompoundTag scenes = tag.getCompound("scenes");
            for (String id : scenes.getAllKeys()) {
                plots.index.put(id, scenes.getInt(id));
            }
            CompoundTag placed = tag.getCompound("placed");
            for (String id : placed.getAllKeys()) {
                plots.initialized.put(id, placed.getBoolean(id));
            }
            return plots;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            CompoundTag scenes = new CompoundTag();
            index.forEach(scenes::putInt);
            tag.put("scenes", scenes);
            CompoundTag placed = new CompoundTag();
            initialized.forEach(placed::putBoolean);
            tag.put("placed", placed);
            return tag;
        }
    }
}
