package net.multyfora.easyponders.ui;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.multyfora.easyponders.EasyPonders;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ThemePalette {
    public static final int VERSION = 1;

    public record Token(String id, String group, String label, String doc) {
    }

    private static final List<Token> TOKENS = List.of(
            new Token("backdrop", "Surfaces", "Backdrop",
                    "The window behind everything; every panel sits on it."),
            new Token("panel_bg", "Surfaces", "Panel",
                    "The standard container surface: side panels, cards."),
            new Token("panel_bg_alt", "Surfaces", "Panel alt",
                    "A panel on a panel, one step brighter."),
            new Token("raised", "Surfaces", "Raised",
                    "Floating chrome: menus, scrollers with elevated content."),
            new Token("inset_bg", "Surfaces", "Inset",
                    "Wells: text fields, the scroller backdrop."),
            new Token("border", "Surfaces", "Border",
                    "The hairline around panels and controls."),
            new Token("border_soft", "Surfaces", "Border soft",
                    "A quieter edge for surfaces that should not read as boxes."),
            new Token("scroll_track", "Surfaces", "Scroll rail",
                    "A scroller's track."),
            new Token("scroll_thumb", "Surfaces", "Scroll thumb",
                    "The brightest thing on the chrome."),

            new Token("accent", "Accent", "Accent",
                    "Selection, focus, and the primary action."),
            new Token("accent_hover", "Accent", "Accent hover",
                    "The accent under the pointer."),
            new Token("accent_pressed", "Accent", "Accent pressed",
                    "The accent while held."),
            new Token("accent_border", "Accent", "Accent border",
                    "A shade deeper than the fill, so a filled button keeps its edge."),
            new Token("accent_subtle", "Accent", "Accent subtle",
                    "Selected surfaces: the accent as a tint, not the accent."),

            new Token("run", "Run", "Run",
                    "Preview and Pick, the secondary action beside the accent."),
            new Token("run_hover", "Run", "Run hover",
                    "The run colour under the pointer."),
            new Token("run_pressed", "Run", "Run pressed",
                    "The run colour while held."),
            new Token("run_border", "Run", "Run border",
                    "The run colour's deeper edge."),

            new Token("step_scene", "Step types", "Scene",
                    "Timeline and palette tint for scene instructions."),
            new Token("step_blocks", "Step types", "Blocks",
                    "Timeline tint for block instructions."),
            new Token("step_text", "Step types", "Text",
                    "Timeline tint for text instructions."),
            new Token("step_overlay", "Step types", "Overlay",
                    "Timeline tint for overlay instructions."),
            new Token("step_effect", "Step types", "Effect",
                    "Timeline tint for effect instructions."),
            new Token("step_idle", "Step types", "Idle",
                    "Timeline tint for waits."),
            new Token("step_camera", "Step types", "Camera",
                    "Timeline tint for camera instructions."),
            new Token("step_debug", "Step types", "Debug",
                    "Timeline tint for debug instructions."),
            new Token("step_entity", "Step types", "Entity",
                    "Timeline and palette tint for entities, birbs and carts."),
            new Token("step_create", "Step types", "Create",
                    "Timeline and palette tint for Create-specific instructions."),
            new Token("step_custom", "Step types", "Custom",
                    "Timeline and palette tint for custom code and flow control."),

            new Token("keyframe", "Timeline", "Keyframe",
                    "Ponder's keyframe marker fill."),
            new Token("keyframe_border", "Timeline", "Keyframe border",
                    "The keyframe marker's edge."),

            new Token("ok", "Semantics", "OK",
                    "Validation success."),
            new Token("warn", "Semantics", "Warning",
                    "Validation warning and the debug viewport mode."),
            new Token("danger", "Semantics", "Danger",
                    "Errors and destructive actions."),
            new Token("danger_hover", "Semantics", "Danger hover",
                    "The danger colour under the pointer."),
            new Token("danger_border", "Semantics", "Danger border",
                    "The danger colour's deeper edge."),
            new Token("info", "Semantics", "Info",
                    "Informational status messages."),

            new Token("neutral", "Controls", "Neutral",
                    "A standard button's resting face."),
            new Token("neutral_hover", "Controls", "Neutral hover",
                    "A standard button under the pointer."),
            new Token("neutral_pressed", "Controls", "Neutral pressed",
                    "A standard button while held."),
            new Token("selected", "Controls", "Selected",
                    "The face of a chosen chip or row."),
            new Token("selected_hover", "Controls", "Selected hover",
                    "A chosen row under the pointer."),
            new Token("selected_border", "Controls", "Selected border",
                    "The edge that marks the chosen thing."),
            new Token("disabled", "Controls", "Disabled",
                    "The face of a control that cannot be used."),
            new Token("disabled_border", "Controls", "Disabled border",
                    "A disabled control's edge."),

            new Token("text_primary", "Text", "Primary",
                    "The text you read first."),
            new Token("text_secondary", "Text", "Secondary",
                    "Supporting text and captions."),
            new Token("text_muted", "Text", "Muted",
                    "Hints and form labels."),
            new Token("text_disabled", "Text", "Disabled",
                    "The caption of a disabled control."),
            new Token("text_on_accent", "Text", "On accent",
                    "The caption on a filled accent or danger button."),

            new Token("glow_neutral", "Depth", "Hover edge",
                    "The border a neutral control takes on under the pointer."),
            new Token("wash", "Depth", "Wash",
                    "Translucent hover and press washes on bare chrome."),
            new Token("glyph", "Depth", "Glyph",
                    "Button icons and empty-state marks."),

            new Token("axis_x", "Viewport", "Axis X",
                    "The orientation gizmo's X arrow."),
            new Token("axis_y", "Viewport", "Axis Y",
                    "The orientation gizmo's Y arrow."),
            new Token("axis_z", "Viewport", "Axis Z",
                    "The orientation gizmo's Z arrow."),
            new Token("scrim", "Viewport", "Scrim",
                    "The dimmer behind the command palette."),
            new Token("scrim_dialog", "Viewport", "Dialog scrim",
                    "The dimmer behind a confirmation popup.")
    );

    private static final Map<String, Integer> DEFAULTS = buildDefaults();

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final LinkedHashMap<String, Integer> colors = new LinkedHashMap<>();
    private String name;

    private ThemePalette() {
    }

    public static List<Token> tokens() {
        return TOKENS;
    }

    public static ThemePalette defaults() {
        ThemePalette palette = new ThemePalette();
        palette.colors.putAll(DEFAULTS);
        palette.name = "Default";
        return palette;
    }

    public static int defaultOf(String id) {
        Integer value = DEFAULTS.get(id);
        if (value == null) {
            throw new IllegalArgumentException("Unknown theme colour: " + id);
        }
        return value;
    }

    private static Map<String, Integer> buildDefaults() {
        Map<String, Integer> map = new LinkedHashMap<>();
        map.put("backdrop", 0xFF0E0E11);
        map.put("panel_bg", 0xFF18171B);
        map.put("panel_bg_alt", 0xFF1E1D21);
        map.put("raised", 0xFF1E1D21);
        map.put("inset_bg", 0xFF0E0E11);
        map.put("border", 0xFF2A292E);
        map.put("border_soft", 0xFF222125);
        map.put("scroll_track", 0xFF18171B);
        map.put("scroll_thumb", 0xFF2D2C31);

        map.put("accent", 0xFF7F7DE8);
        map.put("accent_hover", 0xFF9694FF);
        map.put("accent_pressed", 0xFF6C6AD0);
        map.put("accent_border", 0xFF5F5DBA);
        map.put("accent_subtle", 0xFF222135);

        map.put("run", 0xFF7FA9D6);
        map.put("run_hover", 0xFF93BBE6);
        map.put("run_pressed", 0xFF6C96C2);
        map.put("run_border", 0xFF5A82AD);

        map.put("step_scene", 0xFF8C8AF0);
        map.put("step_blocks", 0xFF8FC4A0);
        map.put("step_text", 0xFFE0B4C5);
        map.put("step_overlay", 0xFFB49AE6);
        map.put("step_effect", 0xFFE88A80);
        map.put("step_idle", 0xFF66646E);
        map.put("step_camera", 0xFF8DB6E3);
        map.put("step_debug", 0xFF7C7A84);
        map.put("step_entity", 0xFFE0A688);
        map.put("step_create", 0xFFD4B67E);
        map.put("step_custom", 0xFF7FC2C2);

        map.put("keyframe", 0xFFD4B67E);
        map.put("keyframe_border", 0xFF96804F);

        map.put("ok", 0xFF8FC4A0);
        map.put("warn", 0xFFE0B4C5);
        map.put("danger", 0xFFE88A80);
        map.put("danger_hover", 0xFFF09A90);
        map.put("danger_border", 0xFFB86E66);
        map.put("info", 0xFF8C8AF0);

        map.put("neutral", 0xFF252428);
        map.put("neutral_hover", 0xFF2D2C31);
        map.put("neutral_pressed", 0xFF1E1D21);
        map.put("selected", 0xFF29282D);
        map.put("selected_hover", 0xFF302F34);
        map.put("selected_border", 0xFF3E3D44);
        map.put("disabled", 0xFF1C1B1F);
        map.put("disabled_border", 0xFF222125);

        map.put("text_primary", 0xFFD9D6DC);
        map.put("text_secondary", 0xFFA09DA6);
        map.put("text_muted", 0xFF7E7C86);
        map.put("text_disabled", 0xFF57565C);
        map.put("text_on_accent", 0xFF16163A);

        map.put("glow_neutral", 0xFF55535B);
        map.put("wash", 0xFFFFFFFF);
        map.put("glyph", 0xFFA09DA6);

        map.put("axis_x", 0xFFE88A80);
        map.put("axis_y", 0xFF8FC4A0);
        map.put("axis_z", 0xFF8DB6E3);
        map.put("scrim", 0x99000000);
        map.put("scrim_dialog", 0x88000000);

        for (Token token : TOKENS) {
            if (!map.containsKey(token.id())) {
                throw new IllegalStateException("Theme token has no default: " + token.id());
            }
        }
        if (map.size() != TOKENS.size()) {
            throw new IllegalStateException("Theme defaults and tokens disagree in count");
        }
        return Collections.unmodifiableMap(map);
    }

    private static final int[] NAVY = {
            0xFF0A0E1A, 0xFF111726, 0xFF161D30, 0xFF1A2236, 0xFF080B14, 0xFF232B42, 0xFF1A2135,
            0xFF080B14, 0xFF323C58,
            0xFF3B82F6, 0xFF5B96F8, 0xFF2F6BD0, 0xFF2C64C4, 0xFF16213B,
            0xFF38BDF8, 0xFF5CCBFB, 0xFF2AA0D6, 0xFF1E7BA8,
            0xFF3B82F6, 0xFF22C55E, 0xFFA855F7, 0xFF06B6D4, 0xFFF59E0B, 0xFF64748B, 0xFF60A5FA,
            0xFF94A3B8, 0xFFF472B6, 0xFFE08A4C, 0xFFA3E635,
            0xFFFFEEDD, 0xFFC9B49B,
            0xFF34D399, 0xFFF59E0B, 0xFFEF4444, 0xFFF87171, 0xFFB91C1C, 0xFF3B82F6,
            0xFF1A2236, 0xFF212C46, 0xFF151C2C, 0xFF16213B, 0xFF1C2A4A, 0xFF3B82F6, 0xFF141A28,
            0xFF1E2536,
            0xFFE6E9F2, 0xFF9AA3B8, 0xFF7C869C, 0xFF5B647A, 0xFFFFFFFF,
            0xFFAEBACC, 0xFFFFFFFF, 0xFFFFFFFF,
            0xFFF87171, 0xFF4ADE80, 0xFF60A5FA, 0x99000000, 0x88000000
    };

    private static final int[] WORKSHOP = {
            0xFF121110, 0xFF191816, 0xFF1F1E1B, 0xFF262421, 0xFF0D0C0B, 0xFF34312C, 0xFF26241F,
            0xFF0D0C0B, 0xFF403C35, 0xFFE2B45E, 0xFFECC57A, 0xFFC99A45, 0xFFA57D35, 0xFF2A2417,
            0xFF5FB3A1, 0xFF79C5B4, 0xFF4C9787, 0xFF3D7D70, 0xFF8EA3DB, 0xFF8DC07A, 0xFFB49BE3,
            0xFF6CC0C0, 0xFFE8806A, 0xFF7E786E, 0xFF7FB8E6, 0xFFA39E95, 0xFFE08AA6, 0xFFD4A276,
            0xFFBFC56A, 0xFFFFEEDD, 0xFFC9B49B, 0xFF8DC07A, 0xFFE9944A, 0xFFE05A4E, 0xFFEA7B70,
            0xFFA83A31, 0xFF8EA3DB, 0xFF22201D, 0xFF2B2925, 0xFF1B1A17, 0xFF2A2417, 0xFF332B1B,
            0xFFE2B45E, 0xFF1A1917, 0xFF24221F, 0xFFECE5D8, 0xFFABA393, 0xFF8A8274, 0xFF5F594F,
            0xFF17140F, 0xFFCFC3AE, 0xFFFFF6E6, 0xFFEDE5D6, 0xFFE8776A, 0xFF8DC07A, 0xFF7FA8E6,
            0x99000000, 0x88000000
    };

    private static final int[] BLENDER = {
            0xFF161616, 0xFF303030, 0xFF3D3D3D, 0xFF181818, 0xFF1D1D1D, 0xFF3D3D3D, 0xFF282828,
            0xFF282828, 0xFF545454, 0xFF4772B3, 0xFF5680C2, 0xFF3D649E, 0xFF3A5D91, 0xFF1D314D,
            0xFF53992E, 0xFF60A836, 0xFF47852A, 0xFF3A6E22, 0xFF74A2FF, 0xFF00D4A3, 0xFFF1DC55,
            0xFF8D59DA, 0xFFCC6670, 0xFF808080, 0xFF5DB6EA, 0xFFCCCCCC, 0xFFE19658, 0xFFCCAD63,
            0xFFC673B8, 0xFFFFBE33, 0xFF000000, 0xFF7BCC7B, 0xFFF1A355, 0xFFE2605B, 0xFFE87570,
            0xFFB34B47, 0xFF5DB6EA, 0xFF545454, 0xFF656565, 0xFF474747, 0xFF334D80, 0xFF3B5689,
            0xFF4772B3, 0xFF424242, 0xFF383838, 0xFFE6E6E6, 0xFFA6A6A6, 0xFF8C8C8C, 0xFF737373,
            0xFFFFFFFF, 0xFFB3B3B3, 0xFFFFFFFF, 0xFFE6E6E6, 0xFFFF3352, 0xFF8BDC00, 0xFF2890FF,
            0x99000000, 0x88000000
    };

    private static final Map<String, int[]> RETIRED =
            Map.of("Navy", NAVY, "Workshop", WORKSHOP, "Blender", BLENDER);

    public static ThemePalette retired(String name) {
        int[] colors = RETIRED.get(name);
        if (colors == null) {
            throw new IllegalArgumentException("Unknown retired palette: " + name);
        }
        ThemePalette palette = defaults();
        for (int i = 0; i < TOKENS.size(); i++) {
            palette.set(TOKENS.get(i).id(), colors[i]);
        }
        palette.name = name;
        return palette;
    }

    public static String retiredDefaultOf(JsonObject root) {
        if (root == null || !root.has("name") || !root.get("name").isJsonPrimitive()
                || !"Default".equals(root.get("name").getAsString())) {
            return null;
        }
        JsonElement colorsElement = root.get("colors");
        if (colorsElement == null || !colorsElement.isJsonObject()) {
            return null;
        }
        JsonObject colors = colorsElement.getAsJsonObject();
        for (Map.Entry<String, int[]> retired : RETIRED.entrySet()) {
            if (matches(colors, retired.getValue())) {
                return retired.getKey();
            }
        }
        return null;
    }

    private static boolean matches(JsonObject colors, int[] palette) {
        for (int i = 0; i < TOKENS.size(); i++) {
            JsonElement value = colors.get(TOKENS.get(i).id());
            if (value == null) {
                continue;
            }
            try {
                if (parse(value.getAsString()) != palette[i]) {
                    return false;
                }
            } catch (RuntimeException e) {
                return false;
            }
        }
        return true;
    }

    public String name() {
        return name == null || name.isBlank() ? "Default" : name;
    }

    public void setName(String value) {
        this.name = value == null ? "" : value.trim();
    }

    public int get(String id) {
        Integer value = colors.get(id);
        return value == null ? defaultOf(id) : value;
    }

    public void set(String id, int argb) {
        if (DEFAULTS.containsKey(id)) {
            colors.put(id, argb);
        }
    }

    public void reset(String id) {
        if (DEFAULTS.containsKey(id)) {
            colors.put(id, defaultOf(id));
        }
    }

    public void resetAll() {
        colors.clear();
        colors.putAll(DEFAULTS);
    }

    public boolean isDefault(String id) {
        return get(id) == defaultOf(id);
    }

    public boolean isAllDefault() {
        for (String id : DEFAULTS.keySet()) {
            if (!isDefault(id)) {
                return false;
            }
        }
        return true;
    }

    public ThemePalette copy() {
        ThemePalette copy = new ThemePalette();
        copy.colors.putAll(colors);
        copy.name = name;
        return copy;
    }

    public static String format(int argb) {
        return String.format(Locale.ROOT, "#%08x", argb);
    }

    public static int parse(String text) {
        if (text == null) {
            throw new IllegalArgumentException("colour is null");
        }
        String hex = text.trim();
        if (hex.startsWith("#")) {
            hex = hex.substring(1);
        }
        if (!hex.matches("[0-9a-fA-F]{6}|[0-9a-fA-F]{8}")) {
            throw new IllegalArgumentException("not a colour: " + text);
        }
        long value = Long.parseLong(hex, 16);
        if (hex.length() == 6) {
            value |= 0xFF000000L;
        }
        return (int) value;
    }

    public static boolean isColor(String text) {
        try {
            parse(text);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public JsonObject toJson() {
        JsonObject root = new JsonObject();
        root.addProperty("version", VERSION);
        root.addProperty("name", name());
        JsonObject colors = new JsonObject();
        for (Token token : TOKENS) {
            colors.addProperty(token.id(), format(get(token.id())));
        }
        root.add("colors", colors);
        return root;
    }

    public static ThemePalette fromJson(JsonObject root) {
        ThemePalette palette = defaults();
        if (root == null) {
            return palette;
        }
        if (root.has("name") && root.get("name").isJsonPrimitive()) {
            palette.setName(root.get("name").getAsString());
        }
        JsonElement colorsElement = root.get("colors");
        if (colorsElement == null || !colorsElement.isJsonObject()) {
            return palette;
        }
        JsonObject colors = colorsElement.getAsJsonObject();
        for (Map.Entry<String, JsonElement> entry : colors.entrySet()) {
            String id = entry.getKey();
            if (!DEFAULTS.containsKey(id)) {
                EasyPonders.LOGGER.warn("EasyPonders: theme colour '{}' is not known to this build; ignored", id);
                continue;
            }
            try {
                palette.set(id, parse(entry.getValue().getAsString()));
            } catch (RuntimeException e) {
                EasyPonders.LOGGER.warn("EasyPonders: theme colour '{}' is not a colour; default kept", id);
            }
        }
        return palette;
    }

    public static ThemePalette load(Path file) throws IOException {
        String json = Files.readString(file, StandardCharsets.UTF_8);
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            return fromJson(root);
        } catch (RuntimeException e) {
            throw new IOException("Invalid theme JSON: " + file.getFileName(), e);
        }
    }

    public void save(Path file) throws IOException {
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path part = file.resolveSibling(file.getFileName() + ".part");
        Files.writeString(part, GSON.toJson(toJson()), StandardCharsets.UTF_8);
        Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
    }

    public static List<Token> group(String group) {
        List<Token> result = new ArrayList<>();
        for (Token token : TOKENS) {
            if (token.group().equals(group)) {
                result.add(token);
            }
        }
        return result;
    }

    public static List<String> groups() {
        List<String> result = new ArrayList<>();
        for (Token token : TOKENS) {
            if (!result.contains(token.group())) {
                result.add(token.group());
            }
        }
        return result;
    }
}
