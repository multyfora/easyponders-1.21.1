package net.multyfora.easyponders.ui;

import net.minecraft.core.BlockPos;
import net.multyfora.easyponders.ponder.SelectionDef;

public record RegionBox(BlockPos min, BlockPos max) {
    public RegionBox {
        BlockPos a = min.immutable();
        BlockPos b = max.immutable();
        min = new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()),
                Math.min(a.getZ(), b.getZ()));
        max = new BlockPos(Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()),
                Math.max(a.getZ(), b.getZ()));
    }

    public static RegionBox between(BlockPos a, BlockPos b) {
        return new RegionBox(new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()),
                Math.min(a.getZ(), b.getZ())), new BlockPos(Math.max(a.getX(), b.getX()),
                Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ())));
    }

    public static RegionBox of(SelectionDef def) {
        if (def == null) {
            return null;
        }
        return switch (def.kind) {
            case "position" -> at(ints(def, "pos", new int[]{0, 1, 0}));
            case "fromTo" -> between(pos(ints(def, "from", new int[]{0, 0, 0})),
                    pos(ints(def, "to", new int[]{1, 1, 1})));
            case "column" -> {
                int x = integer(def, "x", 0);
                int z = integer(def, "z", 0);
                yield new RegionBox(new BlockPos(x, 0, z), new BlockPos(x, Integer.MAX_VALUE, z));
            }
            case "layer" -> {
                int y = integer(def, "layer", 1);
                yield new RegionBox(new BlockPos(Integer.MIN_VALUE, y, Integer.MIN_VALUE),
                        new BlockPos(Integer.MAX_VALUE, y, Integer.MAX_VALUE));
            }
            case "layers" -> {
                int from = integer(def, "from", 1);
                int to = integer(def, "to", 1);
                yield new RegionBox(new BlockPos(Integer.MIN_VALUE, Math.min(from, to), Integer.MIN_VALUE),
                        new BlockPos(Integer.MAX_VALUE, Math.max(from, to), Integer.MAX_VALUE));
            }
            case "layersFrom" -> new RegionBox(new BlockPos(Integer.MIN_VALUE, integer(def, "from", 1),
                    Integer.MIN_VALUE), new BlockPos(Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE));
            case "cuboid" -> {
                int[] at = ints(def, "pos", new int[]{0, 0, 0});
                int[] size = ints(def, "size", new int[]{1, 1, 1});
                yield new RegionBox(new BlockPos(at[0], at[1], at[2]),
                        new BlockPos(at[0] + Math.max(1, size[0]) - 1,
                                at[1] + Math.max(1, size[1]) - 1,
                                at[2] + Math.max(1, size[2]) - 1));
            }
            default -> null;
        };
    }

    public SelectionDef toSelection(String name) {
        SelectionDef def = new SelectionDef(name, "cuboid");
        def.params.add("pos", array(min.getX(), min.getY(), min.getZ()));
        def.params.add("size", array(sizeX(), sizeY(), sizeZ()));
        return def;
    }

    public int sizeX() {
        return max.getX() - min.getX() + 1;
    }

    public int sizeY() {
        return max.getY() - min.getY() + 1;
    }

    public int sizeZ() {
        return max.getZ() - min.getZ() + 1;
    }

    public boolean contains(BlockPos pos) {
        return pos.getX() >= min.getX() && pos.getX() <= max.getX()
                && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }

    public String describe() {
        boolean whole = min.getX() == Integer.MIN_VALUE && min.getY() == Integer.MIN_VALUE
                && min.getZ() == Integer.MIN_VALUE;
        if (whole) {
            return "the whole structure";
        }
        if (openY() && (openX() || openZ())) {
            if (min.getY() <= 0) {
                return "every layer up";
            }
            return "every layer from " + min.getY() + " up";
        }
        if (openX() && openZ()) {
            if (min.getY() == max.getY()) {
                return "layer " + min.getY() + " · full width and depth";
            }
            return "layers " + min.getY() + "–" + max.getY() + " · full width and depth";
        }
        if (openX()) {
            return "layer " + min.getY() + " · full width";
        }
        if (openZ()) {
            return "layer " + min.getY() + " · full depth";
        }
        if (openY()) {
            return "every layer up · " + Theme.plural(sizeX() * sizeZ(), "column");
        }
        return sizeX() + " × " + sizeY() + " × " + sizeZ() + " · "
                + Theme.plural(sizeX() * sizeY() * sizeZ(), "block");
    }

    public String describeAt() {
        if (min.getX() == Integer.MIN_VALUE || min.getZ() == Integer.MIN_VALUE) {
            return describe();
        }
        return "at " + min.getX() + ", " + min.getY() + ", " + min.getZ() + " · " + describe();
    }

    private boolean openX() {
        return min.getX() == Integer.MIN_VALUE && max.getX() == Integer.MAX_VALUE;
    }

    private boolean openY() {
        return max.getY() == Integer.MAX_VALUE;
    }

    private boolean openZ() {
        return min.getZ() == Integer.MIN_VALUE && max.getZ() == Integer.MAX_VALUE;
    }

    private static RegionBox at(int[] pos) {
        return new RegionBox(pos(pos), pos(pos));
    }

    private static BlockPos pos(int[] v) {
        return new BlockPos(v[0], v[1], v[2]);
    }

    private static com.google.gson.JsonArray array(int x, int y, int z) {
        var array = new com.google.gson.JsonArray();
        array.add(x);
        array.add(y);
        array.add(z);
        return array;
    }

    private static int[] ints(SelectionDef def, String name, int[] fallback) {
        int[] out = fallback.clone();
        try {
            if (def.params != null && def.params.has(name) && def.params.get(name).isJsonArray()) {
                var array = def.params.getAsJsonArray(name);
                for (int i = 0; i < out.length && i < array.size(); i++) {
                    out[i] = array.get(i).getAsInt();
                }
            }
        } catch (RuntimeException ignored) {
        }
        return out;
    }

    private static int integer(SelectionDef def, String name, int fallback) {
        try {
            if (def.params != null && def.params.has(name)) {
                return def.params.get(name).getAsInt();
            }
        } catch (RuntimeException ignored) {
        }
        return fallback;
    }
}
