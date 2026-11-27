package net.multyfora.easyponders.ponder.importer;

import net.createmod.ponder.api.registration.StoryBoardEntry;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.resources.ResourceLocation;
import net.multyfora.easyponders.EasyPonders;
import net.multyfora.easyponders.ponder.AnchorIds;
import net.multyfora.easyponders.ponder.ProjectModel;
import net.multyfora.easyponders.ponder.ProjectStore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class PonderSources {
    private static final List<StoryBoardEntry> HIDDEN = new ArrayList<>();
    private static final Map<StoryBoardEntry, String> KEYS = new IdentityHashMap<>();

    private PonderSources() {
    }

    public record Source(String key, StoryBoardEntry entry, boolean hidden) {
        public ResourceLocation component() {
            return entry.getComponent();
        }

        public String namespace() {
            return entry.getNamespace();
        }

        public ResourceLocation schematic() {
            return entry.getSchematicLocation();
        }
    }

    public static List<Source> all() {
        List<StoryBoardEntry> registered = registered();
        if (!KEYS.keySet().containsAll(registered)) {
            assignKeys(registered);
        }
        List<Source> sources = new ArrayList<>();
        for (StoryBoardEntry entry : registered) {
            sources.add(new Source(KEYS.get(entry), entry, false));
        }
        for (StoryBoardEntry entry : HIDDEN) {
            sources.add(new Source(KEYS.get(entry), entry, true));
        }
        return sources;
    }

    public static List<Source> forComponent(String anchorItem) {
        String normalized = AnchorIds.normalize(anchorItem);
        List<Source> matches = new ArrayList<>();
        for (Source source : all()) {
            if (AnchorIds.normalize(source.component().toString()).equals(normalized)) {
                matches.add(source);
            }
        }
        return matches;
    }

    public static Optional<Source> byKey(String key) {
        if (key == null || key.isBlank()) {
            return Optional.empty();
        }
        for (Source source : all()) {
            if (key.equals(source.key())) {
                return Optional.of(source);
            }
        }
        return Optional.empty();
    }

    public static Map<ResourceLocation, Integer> components() {
        Map<ResourceLocation, Integer> counts = new LinkedHashMap<>();
        for (Source source : all()) {
            counts.merge(source.component(), 1, Integer::sum);
        }
        return counts;
    }

    public static void hideReplaced() {
        HIDDEN.clear();
        KEYS.clear();
        List<StoryBoardEntry> registered = registered();
        assignKeys(registered);
        Set<String> replaced = replacedKeys();
        if (replaced.isEmpty()) {
            return;
        }
        try {
            Iterator<Map.Entry<ResourceLocation, StoryBoardEntry>> it =
                    PonderIndex.getSceneAccess().getRegisteredEntries().iterator();
            while (it.hasNext()) {
                StoryBoardEntry entry = it.next().getValue();
                String key = KEYS.get(entry);
                if (key != null && replaced.contains(key)) {
                    it.remove();
                    HIDDEN.add(entry);
                }
            }
        } catch (RuntimeException e) {
            EasyPonders.LOGGER.warn("EasyPonders: could not hide the Ponder scenes imported projects replace", e);
        }
        if (!HIDDEN.isEmpty()) {
            EasyPonders.LOGGER.info("EasyPonders: {} original Ponder scene(s) replaced by imported projects",
                    HIDDEN.size());
        }
    }

    private static Set<String> replacedKeys() {
        Set<String> keys = new HashSet<>();
        for (ProjectStore.LoadedProject loaded : ProjectStore.loadAll()) {
            for (ProjectModel.SceneDef scene : loaded.project().scenes) {
                if (scene != null && scene.replacesOriginal && scene.importedFrom != null
                        && !scene.importedFrom.isBlank()) {
                    keys.add(scene.importedFrom);
                }
            }
        }
        return keys;
    }

    private static List<StoryBoardEntry> registered() {
        List<StoryBoardEntry> entries = new ArrayList<>();
        for (Map.Entry<ResourceLocation, StoryBoardEntry> entry
                : PonderIndex.getSceneAccess().getRegisteredEntries()) {
            if (!EasyPonders.MODID.equals(entry.getValue().getNamespace())) {
                entries.add(entry.getValue());
            }
        }
        return entries;
    }

    private static void assignKeys(List<StoryBoardEntry> entries) {
        Map<String, Integer> seen = new HashMap<>();
        for (StoryBoardEntry entry : entries) {
            String base = entry.getComponent() + "|" + entry.getNamespace() + "|" + entry.getSchematicLocation();
            int n = seen.merge(base, 1, Integer::sum) - 1;
            KEYS.put(entry, base + "|" + n);
        }
    }
}
