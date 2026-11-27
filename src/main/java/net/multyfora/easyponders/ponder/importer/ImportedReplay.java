package net.multyfora.easyponders.ponder.importer;

import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.instruction.PonderInstruction;
import net.multyfora.easyponders.EasyPonders;
import net.multyfora.easyponders.ponder.ProjectModel;
import net.multyfora.easyponders.ponder.Step;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

public final class ImportedReplay {
    private static final Map<PonderScene, Map<String, Optional<ImportRecorder>>> RECORDINGS = new WeakHashMap<>();

    private ImportedReplay() {
    }

    public static void play(ProjectModel.SceneDef sceneDef, Step step, SceneBuilder scene,
            Map<String, ElementLink<?>> links) {
        String key = step.stringParam("source", "");
        Optional<ImportRecorder> recording = RECORDINGS
                .computeIfAbsent(scene.getScene(), s -> new HashMap<>())
                .computeIfAbsent(key, k -> record(k, scene.getScene()));
        if (recording.isEmpty()) {
            return;
        }
        ImportRecorder rec = recording.get();
        int from = step.intParam("from", -1);
        int to = step.intParam("to", -1);
        if (from < 0 || to <= from || to > rec.schedule.size()) {
            EasyPonders.LOGGER.warn("EasyPonders: imported step in scene '{}' points past the original "
                    + "scene ({} instructions); the source mod may have changed. Skipping it",
                    sceneDef.id, rec.schedule.size());
            return;
        }
        String check = step.stringParam("check", "");
        if (!check.isEmpty() && !rec.schedule.get(from).getClass().getName().equals(check)) {
            EasyPonders.LOGGER.warn("EasyPonders: imported step in scene '{}' expected {} at {} but found {}; "
                    + "the source mod changed this scene. Skipping it",
                    sceneDef.id, check, from, rec.schedule.get(from).getClass().getName());
            return;
        }

        for (Map.Entry<String, ElementLink<?>> ours : links.entrySet()) {
            ElementLink<?> original = rec.linksByName.get(ours.getKey());
            if (original != null && original != ours.getValue()) {
                Reflect.retarget(original, ours.getValue().getId());
            }
        }

        String label = step.stringParam("label", "imported");
        for (int k = from; k < to; k++) {
            PonderInstruction instruction = rec.schedule.get(k);
            scene.addInstruction(new SafeInstruction(instruction, label));
        }

        String produced = step.stringParam("link", "").trim();
        if (!produced.isEmpty()) {
            ElementLink<?> link = rec.linksByName.get(produced);
            if (link != null) {
                links.put(produced, link);
            }
        }
    }

    private static Optional<ImportRecorder> record(String key, PonderScene into) {
        Optional<PonderSources.Source> source = PonderSources.byKey(key);
        if (source.isEmpty()) {
            EasyPonders.LOGGER.warn("EasyPonders: the Ponder scene '{}' an imported step replays is not "
                    + "registered (is its mod installed?); skipping its imported steps", key);
            return Optional.empty();
        }
        try {
            return Optional.of(PonderImporter.recordInto(source.get(), into));
        } catch (RuntimeException e) {
            EasyPonders.LOGGER.warn("EasyPonders: could not record '{}' to replay its imported steps", key, e);
            return Optional.empty();
        }
    }
}
