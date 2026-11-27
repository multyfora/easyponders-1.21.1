package net.multyfora.easyponders.ponder;

public final class TextSlots {
    private TextSlots() {
    }

    public static int count(Step step) {
        if (step == null || !step.enabled || step.type == null) {
            return 0;
        }
        if (InstructionRegistry.OVERLAY_TEXT.equals(step.type)) {
            return step.boolParam("shared", false) ? 0 : 1;
        }
        if (InstructionRegistry.OVERLAY_OUTLINE.equals(step.type)
                && !step.stringParam("text", "").isBlank()) {
            return 1;
        }
        return 0;
    }

    public static String textOf(Step step) {
        return step == null ? "" : step.stringParam("text", "");
    }
}
