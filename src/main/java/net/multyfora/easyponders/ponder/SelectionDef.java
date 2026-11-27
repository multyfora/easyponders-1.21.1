package net.multyfora.easyponders.ponder;

import com.google.gson.JsonObject;

public class SelectionDef {
    public String name = "";
    public String kind = "layersFrom";
    public JsonObject params = new JsonObject();

    public SelectionDef() {
    }

    public SelectionDef(String name, String kind) {
        this.name = name;
        this.kind = kind;
    }

    public static SelectionDef layersFrom(String name, int from) {
        SelectionDef def = new SelectionDef(name, "layersFrom");
        def.params.addProperty("from", from);
        return def;
    }

    public boolean isBase() {
        return ProjectModel.SceneDef.BASE.equals(name);
    }

    public String baseName() {
        try {
            if (params.has("base") && params.get("base").isJsonPrimitive()) {
                return params.get("base").getAsString();
            }
        } catch (RuntimeException ignored) {
        }
        return "";
    }

    public com.google.gson.JsonArray opsArray() {
        if (params.has("ops")) {
            com.google.gson.JsonElement element = params.get("ops");
            if (element.isJsonArray()) {
                return element.getAsJsonArray();
            }
            if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
                try {
                    com.google.gson.JsonElement parsed =
                            com.google.gson.JsonParser.parseString(element.getAsString());
                    if (parsed.isJsonArray()) {
                        return parsed.getAsJsonArray();
                    }
                } catch (RuntimeException ignored) {
                }
            }
        }
        return new com.google.gson.JsonArray();
    }

    public static int[] cuboidSpan(int[] size) {
        int[] span = new int[3];
        for (int axis = 0; axis < 3; axis++) {
            span[axis] = Math.max(0, size[axis] - 1);
        }
        return span;
    }
}
