package net.multyfora.easyponders.ponder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class TimelineClock {
    public record Placement(int stepIndex, int startTick, int endTick, int ownTicks, int waitTicks, boolean idle) {
    }

    private final List<Placement> placements;
    private final Map<Integer, Placement> byStep;
    private final int totalTicks;

    private TimelineClock(List<Placement> placements, int totalTicks) {
        this.placements = List.copyOf(placements);
        this.totalTicks = totalTicks;
        this.byStep = new LinkedHashMap<>();
        for (Placement placement : placements) {
            byStep.put(placement.stepIndex(), placement);
        }
    }

    public static TimelineClock of(ProjectModel.SceneDef scene) {
        List<Placement> placements = new ArrayList<>();
        int clock = 0;
        if (scene != null && scene.steps != null) {
            for (int i = 0; i < scene.steps.size(); i++) {
                Step step = scene.steps.get(i);
                if (step == null || !step.enabled) {
                    continue;
                }
                int start = clock;
                int own = ownTicks(step);
                int wait = effectiveWait(step);
                placements.add(new Placement(i, start, start + own, own, wait, isIdle(step)));
                clock += idleDuration(step) + wait;
            }
        }
        return new TimelineClock(placements, clock);
    }

    public int totalTicks() {
        return totalTicks;
    }

    public List<Placement> placements() {
        return placements;
    }

    public int stepStartTick(int stepIndex) {
        Placement placement = byStep.get(stepIndex);
        return placement == null ? 0 : placement.startTick();
    }

    public int stepEndTick(int stepIndex) {
        Placement placement = byStep.get(stepIndex);
        return placement == null ? 0 : placement.endTick();
    }

    public int stepIndexAt(int tick) {
        int last = -1;
        for (Placement placement : placements) {
            if (tick >= placement.startTick() && tick < placement.endTick()) {
                return placement.stepIndex();
            }
            if (placement.startTick() <= tick) {
                last = placement.stepIndex();
            }
        }
        return last;
    }

    public static boolean isIdle(Step step) {
        return step != null && (InstructionRegistry.SCENE_IDLE.equals(step.type)
                || InstructionRegistry.SCENE_IDLE_SECONDS.equals(step.type));
    }

    public static int ownTicks(Step step) {
        if (step == null || !step.enabled) {
            return 0;
        }
        return Math.max(0, step.ticks);
    }

    public static int animationTicks(Step step) {
        if (step.boolParam("instant", false)) {
            return 0;
        }
        return Math.max(1, step.ticks > 0 ? step.ticks : 20);
    }

    public static int idleDuration(Step step) {
        if (step == null) {
            return 0;
        }
        if (InstructionRegistry.SCENE_IDLE.equals(step.type)) {
            return Math.max(0, step.ticks > 0 ? step.ticks : step.intParam("ticks", 20));
        }
        if (InstructionRegistry.SCENE_IDLE_SECONDS.equals(step.type)) {
            return Math.max(0, step.intParam("seconds", 1)) * 20;
        }
        return 0;
    }

    public static int effectiveWait(Step step) {
        if (step == null || !step.enabled) {
            return 0;
        }
        if (step.wait > 0) {
            return step.wait;
        }
        if (step.blocking && step.ticks > 0 && !isIdle(step)
                && !InstructionRegistry.carriesOwnDuration(step.type)) {
            return step.ticks;
        }
        return 0;
    }
}
