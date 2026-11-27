package net.multyfora.easyponders.ponder;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class TrackFlattener {
    private static final Gson GSON = new GsonBuilder().create();

    private TrackFlattener() {
    }

    private record Event(int originalIndex, Step step, int track, int localStart, int globalStart) {
    }

    private static final class BarrierEvent {
        final String name;
        final int track;
        final int localStart;

        BarrierEvent(String name, int track, int localStart) {
            this.name = name;
            this.track = track;
            this.localStart = localStart;
        }
    }

    public static boolean hasTracks(ProjectModel.SceneDef scene) {
        if (scene == null || scene.steps == null) {
            return false;
        }
        for (Step step : scene.steps) {
            if (step == null || !step.enabled) {
                continue;
            }
            if (step.track != 0 || InstructionRegistry.FLOW_BARRIER.equals(step.type)) {
                return true;
            }
        }
        return false;
    }

    public static ProjectModel.SceneDef flatten(ProjectModel.SceneDef scene) {
        if (!hasTracks(scene)) {
            return scene;
        }
        List<Event> events = new ArrayList<>();
        List<BarrierEvent> barriers = new ArrayList<>();
        Map<Integer, Integer> offsetByTrack = new LinkedHashMap<>();

        for (int i = 0; i < scene.steps.size(); i++) {
            Step step = scene.steps.get(i);
            if (step == null || !step.enabled) {
                continue;
            }
            int track = Math.max(0, step.track);
            int localStart = offsetByTrack.computeIfAbsent(track, key -> 0);
            if (InstructionRegistry.FLOW_BARRIER.equals(step.type)) {
                barriers.add(new BarrierEvent(step.stringParam("name", "barrier"), track, localStart));
                continue;
            }
            events.add(new Event(i, step, track, localStart, localStart));
            offsetByTrack.put(track, localStart
                    + TimelineClock.idleDuration(step) + TimelineClock.effectiveWait(step));
        }

        Map<Integer, Integer> trackOffset = new LinkedHashMap<>();
        if (!barriers.isEmpty()) {
            Map<String, Integer> firstBarrierTime = new LinkedHashMap<>();
            for (BarrierEvent barrier : barriers) {
                firstBarrierTime.merge(barrier.name, barrier.localStart, Math::min);
            }
            List<String> names = new ArrayList<>(firstBarrierTime.keySet());
            names.sort(Comparator.comparingInt(firstBarrierTime::get));
            for (String name : names) {
                int global = Integer.MIN_VALUE;
                for (BarrierEvent barrier : barriers) {
                    if (!barrier.name.equals(name)) {
                        continue;
                    }
                    int offset = trackOffset.getOrDefault(barrier.track, 0);
                    global = Math.max(global, barrier.localStart + offset);
                }
                for (BarrierEvent barrier : barriers) {
                    if (barrier.name.equals(name)) {
                        trackOffset.put(barrier.track, global - barrier.localStart);
                    }
                }
            }
        }

        List<Event> placed = new ArrayList<>();
        for (Event event : events) {
            int global = event.localStart() + trackOffset.getOrDefault(event.track(), 0);
            placed.add(new Event(event.originalIndex(), event.step(), event.track(), event.localStart(), global));
        }
        placed.sort(Comparator.comparingInt(Event::globalStart)
                .thenComparingInt(Event::track)
                .thenComparingInt(Event::originalIndex));

        List<Step> linear = new ArrayList<>();
        List<Integer> intervals = new ArrayList<>();
        int clock = 0;
        int i = 0;
        while (i < placed.size() || !intervals.isEmpty()) {
            int nextEvent = i < placed.size() ? placed.get(i).globalStart() : Integer.MAX_VALUE;
            int nextInterval = intervals.stream().mapToInt(Integer::intValue).min().orElse(Integer.MAX_VALUE);
            int next = Math.min(nextEvent, nextInterval);
            if (next == Integer.MAX_VALUE) {
                break;
            }
            if (next > clock) {
                linear.add(Step.idle(next - clock));
                clock = next;
            }
            for (int end = intervals.size() - 1; end >= 0; end--) {
                if (intervals.get(end) <= clock) {
                    intervals.remove(end);
                }
            }
            while (i < placed.size() && placed.get(i).globalStart() <= clock) {
                Event event = placed.get(i++);
                int idle = TimelineClock.idleDuration(event.step());
                int wait = TimelineClock.effectiveWait(event.step());
                if (idle > 0) {
                    intervals.add(clock + idle + wait);
                } else {
                    linear.add(event.step());
                    if (wait > 0) {
                        intervals.add(clock + wait);
                    }
                }
            }
        }

        ProjectModel.SceneDef copy = GSON.fromJson(GSON.toJson(scene), ProjectModel.SceneDef.class);
        copy.steps = linear;
        return copy;
    }
}
