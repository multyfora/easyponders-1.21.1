package net.multyfora.easyponders.ponder;

import net.createmod.ponder.foundation.PonderScene;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

public final class StepCallbacks {
    private StepCallbacks() {
    }

    public record Callback(String id, String javaRef, BiConsumer<PonderScene, String> run) {
    }

    private static final Map<String, Callback> BY_ID = new LinkedHashMap<>();

    public static synchronized void register(String id, String javaRef, BiConsumer<PonderScene, String> run) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("a callback id must not be blank");
        }
        BY_ID.put(id, new Callback(id, javaRef == null ? "" : javaRef, run));
    }

    public static synchronized Callback get(String id) {
        return id == null ? null : BY_ID.get(id);
    }

    public static synchronized List<String> ids() {
        return List.copyOf(BY_ID.keySet());
    }
}
