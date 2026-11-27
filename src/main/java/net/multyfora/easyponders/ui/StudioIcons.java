package net.multyfora.easyponders.ui;

import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class StudioIcons {
    private static final ResourceLocation SHEET =
            ResourceLocation.fromNamespaceAndPath("easyponders", "textures/gui/icons.png");

    public static final int CELL = 16;

    public static final int COUNT = 27;

    private static final Map<String, Integer> SLOTS = new HashMap<>();

    static {
        SLOTS.put("showPlate", 0);
        SLOTS.put("configurePlate", 1);
        SLOTS.put("keyframe", 2);
        SLOTS.put("lazyKeyframe", 3);
        SLOTS.put("idleTicks", 4);
        SLOTS.put("idleSeconds", 5);
        SLOTS.put("rotateCamera", 6);
        SLOTS.put("markFinished", 7);
        SLOTS.put("showIndependentSection", 8);
        SLOTS.put("hideSection", 9);
        SLOTS.put("showSection", 10);
        SLOTS.put("setBlock", 11);
        SLOTS.put("replaceBlocks", 12);
        SLOTS.put("destroyBlock", 13);
        SLOTS.put("toggleRedstone", 14);
        SLOTS.put("text", 15);
        SLOTS.put("controlsHint", 16);
        SLOTS.put("particles", 17);
        SLOTS.put("debug", 18);
        SLOTS.put("undo", 19);
        SLOTS.put("redo", 20);
        SLOTS.put("outline", 21);
        SLOTS.put("line", 22);
        SLOTS.put("kineticSpeed", 23);
        SLOTS.put("save", 24);
        SLOTS.put("delete", 25);
        SLOTS.put("preview", 26);
    }

    public static final Set<String> UI_SLOTS =
            Set.of("undo", "redo", "save", "delete", "preview");

    private static final Map<Integer, SpriteTexture> CACHE = new HashMap<>();

    public static final IGuiTexture fallback = slot(13);

    private StudioIcons() {
    }

    public static SpriteTexture slot(int index) {
        return CACHE.computeIfAbsent(index, i -> SpriteTexture.of(SHEET)
                .setSprite((i % COUNT) * CELL, 0, CELL, CELL));
    }

    public static IGuiTexture of(String name) {
        Integer index = SLOTS.get(name);
        return index == null ? fallback : slot(index);
    }

    public static boolean has(String name) {
        return SLOTS.containsKey(name);
    }

    public static List<String> slotNames() {
        return SLOTS.entrySet().stream()
                .sorted(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .toList();
    }
}
