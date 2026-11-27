package net.multyfora.easyponders;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue DEFAULT_BASE_PLATE_SIZE = BUILDER
            .comment("Base plate size (blocks per side) used for new projects and for the",
                    "viewport's placeholder plate when a scene has no schematic.",
                    "Ponder itself accepts larger values; this only sets the default.")
            .defineInRange("studio.defaultBasePlateSize", 5, 1, 64);

    public static final ModConfigSpec.BooleanValue AUTO_HOT_RELOAD = BUILDER
            .comment("Re-register Ponder scenes automatically when the studio saves.",
                    "Turn off if you only want changes applied on game start.")
            .define("studio.autoHotReload", true);

    public static final ModConfigSpec.BooleanValue CONFIRM_DESTRUCTIVE = BUILDER
            .comment("Ask for confirmation before deleting scenes, steps, selections or projects.")
            .define("studio.confirmDestructive", true);

    public static final ModConfigSpec.IntValue CAPTURE_MAX_AXIS = BUILDER
            .comment("Maximum capture extent per axis, in blocks, for /easyponders capture.",
                    "Ponder scenes are dioramas; very large captures stall the dummy level.")
            .defineInRange("capture.maxAxisSize", 48, 1, 128);

    public static final ModConfigSpec.BooleanValue VERBOSE_COMPILER = BUILDER
            .comment("Log schematic staging, placement and block counts for every scene.",
                    "Useful when a staged .nbt does not appear in preview.")
            .define("logging.verboseCompiler", false);

    public static final ModConfigSpec.IntValue UI_SCALE = BUILDER
            .comment("The studio's own interface scale, independent of the game's GUI scale.",
                    "2 is the design size; 1 fits more on a small window, 3 is larger and",
                    "easier to read on a high-resolution display.")
            .defineInRange("studio.uiScale", 2, 1, 4);

    public static final ModConfigSpec.ConfigValue<String> EXPORT_NAMESPACE = BUILDER
            .comment("Namespace a Java export uses for its scenes, schematics and lang keys.",
                    "Empty picks the first anchor namespace that is not minecraft or create,",
                    "and falls back to easyponders_export.")
            .define("export.javaNamespace", "");

    public static final ModConfigSpec.ConfigValue<String> EXPORT_PACKAGE = BUILDER
            .comment("Java package for exported classes. Empty means <namespace>.ponder.")
            .define("export.javaPackage", "");

    static final ModConfigSpec SPEC = BUILDER.build();

    private Config() {
    }

    public static int basePlateSize() {
        return Math.max(1, readInt(DEFAULT_BASE_PLATE_SIZE));
    }

    public static int captureMaxAxis() {
        return Math.max(1, readInt(CAPTURE_MAX_AXIS));
    }

    public static boolean autoHotReload() {
        return readBool(AUTO_HOT_RELOAD);
    }

    public static boolean confirmDestructive() {
        return readBool(CONFIRM_DESTRUCTIVE);
    }

    public static boolean verboseCompiler() {
        return readBool(VERBOSE_COMPILER);
    }

    public static int uiScale() {
        return Math.max(1, Math.min(4, readInt(UI_SCALE)));
    }

    public static String exportNamespace() {
        return readString(EXPORT_NAMESPACE);
    }

    public static String exportPackage() {
        return readString(EXPORT_PACKAGE);
    }

    private static String readString(ModConfigSpec.ConfigValue<String> value) {
        try {
            return value.get().trim();
        } catch (IllegalStateException e) {
            return value.getDefault().trim();
        }
    }

    private static int readInt(ModConfigSpec.IntValue value) {
        try {
            return value.getAsInt();
        } catch (IllegalStateException e) {
            return value.getDefault();
        }
    }

    private static boolean readBool(ModConfigSpec.BooleanValue value) {
        try {
            return value.getAsBoolean();
        } catch (IllegalStateException e) {
            return value.getDefault();
        }
    }
}
