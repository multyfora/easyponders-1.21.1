package net.multyfora.easyponders.ponder.importer;

import net.createmod.ponder.api.ParticleEmitter;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.scene.Selection;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.PonderSceneBuilder;
import net.createmod.ponder.foundation.instruction.KeyframeInstruction;
import net.createmod.ponder.foundation.instruction.PonderInstruction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public final class ImportRecorder {
    private static ImportRecorder active;

    final PonderScene scene;
    List<PonderInstruction> schedule;
    final List<Call> calls = new ArrayList<>();
    final Map<ElementLink<?>, String> linkNames = new IdentityHashMap<>();
    final Map<String, ElementLink<?>> linksByName = new LinkedHashMap<>();
    final Map<ParticleEmitter, Emitter> emitters = new IdentityHashMap<>();
    final Map<PonderInstruction, Call> owners = new IdentityHashMap<>();
    private final Map<PonderSceneBuilder, Wrappers> wrappers = new IdentityHashMap<>();
    private final Map<String, Integer> counters = new HashMap<>();
    private int depth;
    private Call open;

    public static final class Call {
        public final String method;
        public final Object[] args;
        public final List<PonderInstruction> instructions = new ArrayList<>();
        public Object result;

        Call(String method, Object[] args) {
            this.method = method;
            this.args = args;
        }

        public Object arg(int index) {
            return index < args.length ? args[index] : null;
        }
    }

    public record Emitter(boolean withinBlockSpace, ParticleOptions data, Vec3 motion) {
    }

    private record Wrappers(RecordingWorld world, RecordingOverlay overlay,
                            RecordingEffects effects, RecordingSpecial special) {
    }

    private ImportRecorder(PonderScene scene) {
        this.scene = scene;
        this.schedule = Reflect.schedule(scene);
    }

    public static ImportRecorder record(PonderScene scene, Runnable body) {
        ImportRecorder previous = active;
        ImportRecorder session = new ImportRecorder(scene);
        active = session;
        try {
            body.run();
        } finally {
            active = previous;
        }
        return session;
    }

    public static boolean recording() {
        return active != null;
    }

    public static TrackedSelectionUtil select(net.createmod.ponder.api.scene.SelectionUtil real) {
        return active == null || real == null || real instanceof TrackedSelectionUtil
                ? null : new TrackedSelectionUtil(real);
    }

    public static RecordingWorld world(PonderSceneBuilder builder) {
        Wrappers wrappers = wrappersFor(builder);
        return wrappers == null ? null : wrappers.world();
    }

    public static RecordingOverlay overlay(PonderSceneBuilder builder) {
        Wrappers wrappers = wrappersFor(builder);
        return wrappers == null ? null : wrappers.overlay();
    }

    public static RecordingEffects effects(PonderSceneBuilder builder) {
        Wrappers wrappers = wrappersFor(builder);
        return wrappers == null ? null : wrappers.effects();
    }

    public static RecordingSpecial special(PonderSceneBuilder builder) {
        Wrappers wrappers = wrappersFor(builder);
        return wrappers == null ? null : wrappers.special();
    }

    private static Wrappers wrappersFor(PonderSceneBuilder builder) {
        ImportRecorder session = active;
        if (session == null || builder == null || builder.getScene() != session.scene) {
            return null;
        }
        Wrappers existing = session.wrappers.get(builder);
        if (existing != null) {
            return existing;
        }
        RecordingBuilder outer = new RecordingBuilder(builder, session);
        Wrappers made = new Wrappers(new RecordingWorld(outer, session), new RecordingOverlay(outer, session),
                new RecordingEffects(outer, session), new RecordingSpecial(outer, session));
        session.wrappers.put(builder, made);
        session.wrappers.put(outer, made);
        return made;
    }

    void run(String method, Runnable body, Object... args) {
        Call call = enter(method, args);
        try {
            body.run();
        } finally {
            exit(call, null, null);
        }
    }

    <T> T get(String method, Supplier<T> body, Object... args) {
        return get(method, null, body, args);
    }

    <T> T get(String method, String linkPrefix, Supplier<T> body, Object... args) {
        Call call = enter(method, args);
        T result = null;
        try {
            result = body.get();
            return result;
        } finally {
            exit(call, result, linkPrefix);
        }
    }

    void detach(int mark) {
        List<PonderInstruction> live = schedule;
        List<PonderInstruction> added = live.subList(Math.min(mark, live.size()), live.size());
        schedule = new ArrayList<>(added);
        added.clear();
    }

    void claim(PonderInstruction instruction) {
        if (open != null && !(instruction instanceof KeyframeInstruction) && !owners.containsKey(instruction)) {
            owners.put(instruction, open);
            open.instructions.add(instruction);
        }
    }

    void emitter(ParticleEmitter emitter, boolean withinBlockSpace, ParticleOptions data, Vec3 motion) {
        if (emitter != null) {
            emitters.put(emitter, new Emitter(withinBlockSpace, data, motion));
        }
    }

    private Call enter(String method, Object[] args) {
        depth++;
        if (depth > 1) {
            return null;
        }
        Object[] snapshot = new Object[args.length];
        for (int i = 0; i < args.length; i++) {
            snapshot[i] = args[i] instanceof Selection selection ? SelectionRecipe.of(selection) : args[i];
        }
        open = new Call(method, snapshot);
        return open;
    }

    private void exit(Call call, Object result, String linkPrefix) {
        depth--;
        if (call == null) {
            return;
        }
        open = null;
        call.result = result;
        if (result instanceof ElementLink<?> link && linkPrefix != null && !linkNames.containsKey(link)) {
            int next = counters.merge(linkPrefix, 1, Integer::sum);
            String name = linkPrefix + next;
            linkNames.put(link, name);
            linksByName.put(name, link);
        }
        calls.add(call);
    }
}
