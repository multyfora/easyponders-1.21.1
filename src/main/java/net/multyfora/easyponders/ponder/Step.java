package net.multyfora.easyponders.ponder;

import com.google.gson.JsonObject;

import java.util.List;

public class Step {
    public String type = "";
    public int ticks = 0;
    public int track = 0;
    public List<Step> children;
    public boolean blocking = false;
    public int wait = 0;
    public boolean keyframe = false;
    public boolean enabled = true;
    public JsonObject params = new JsonObject();

    public Step() {
    }

    public Step(String type) {
        this.type = type;
    }

    public static Step idle(int ticks) {
        Step step = new Step(InstructionRegistry.SCENE_IDLE);
        step.ticks = ticks;
        return step;
    }

    public String stringParam(String name, String fallback) {
        if (params.has(name) && params.get(name).isJsonPrimitive()) {
            return params.get(name).getAsString();
        }
        return fallback;
    }

    public int intParam(String name, int fallback) {
        try {
            if (params.has(name) && params.get(name).isJsonPrimitive()) {
                return params.get(name).getAsInt();
            }
        } catch (NumberFormatException | UnsupportedOperationException ignored) {
        }
        return fallback;
    }

    public boolean boolParam(String name, boolean fallback) {
        if (params.has(name) && params.get(name).isJsonPrimitive()) {
            try {
                return params.get(name).getAsBoolean();
            } catch (UnsupportedOperationException ignored) {
            }
        }
        return fallback;
    }

    public double doubleParam(String name, double fallback) {
        try {
            if (params.has(name) && params.get(name).isJsonPrimitive()) {
                return params.get(name).getAsDouble();
            }
        } catch (NumberFormatException | UnsupportedOperationException ignored) {
        }
        return fallback;
    }

    public int[] intArrayParam(String name, int[] fallback) {
        if (params.has(name) && params.get(name).isJsonArray()) {
            var array = params.getAsJsonArray(name);
            if (array.size() != fallback.length) {
                return fallback;
            }
            int[] result = new int[fallback.length];
            try {
                for (int i = 0; i < result.length; i++) {
                    result[i] = array.get(i).getAsInt();
                }
                return result;
            } catch (NumberFormatException | UnsupportedOperationException ignored) {
                return fallback;
            }
        }
        double[] parsed = parseVectorString(name);
        if (parsed == null || parsed.length != fallback.length) {
            return fallback;
        }
        int[] result = new int[fallback.length];
        for (int i = 0; i < result.length; i++) {
            result[i] = (int) parsed[i];
        }
        return result;
    }

    public double[] doubleArrayParam(String name, double[] fallback) {
        if (params.has(name) && params.get(name).isJsonArray()) {
            var array = params.getAsJsonArray(name);
            if (array.size() != fallback.length) {
                return fallback;
            }
            double[] result = new double[fallback.length];
            try {
                for (int i = 0; i < result.length; i++) {
                    result[i] = array.get(i).getAsDouble();
                }
                return result;
            } catch (NumberFormatException | UnsupportedOperationException ignored) {
                return fallback;
            }
        }
        double[] parsed = parseVectorString(name);
        return parsed != null && parsed.length == fallback.length ? parsed : fallback;
    }

    private double[] parseVectorString(String name) {
        if (!params.has(name) || !params.get(name).isJsonPrimitive()) {
            return null;
        }
        String raw = params.get(name).getAsString().trim();
        if (raw.startsWith("[")) {
            raw = raw.substring(1);
        }
        if (raw.endsWith("]")) {
            raw = raw.substring(0, raw.length() - 1);
        }
        if (raw.isBlank()) {
            return null;
        }
        String[] parts = raw.trim().split("[,\\s]+");
        double[] out = new double[parts.length];
        try {
            for (int i = 0; i < parts.length; i++) {
                out[i] = Double.parseDouble(parts[i].trim());
            }
        } catch (NumberFormatException e) {
            return null;
        }
        return out;
    }
}
