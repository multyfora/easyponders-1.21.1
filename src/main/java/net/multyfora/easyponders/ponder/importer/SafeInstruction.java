package net.multyfora.easyponders.ponder.importer;

import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.instruction.PonderInstruction;
import net.multyfora.easyponders.EasyPonders;

final class SafeInstruction extends PonderInstruction {
    private static final java.util.Set<String> WARNED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private final PonderInstruction delegate;
    private final String label;
    private boolean failed;

    SafeInstruction(PonderInstruction delegate, String label) {
        this.delegate = delegate;
        this.label = label;
    }

    @Override
    public boolean isBlocking() {
        return !failed && delegate.isBlocking();
    }

    @Override
    public void reset(PonderScene scene) {
        failed = false;
        guard(() -> delegate.reset(scene));
    }

    @Override
    public boolean isComplete() {
        if (failed) {
            return true;
        }
        try {
            return delegate.isComplete();
        } catch (RuntimeException e) {
            fail(e);
            return true;
        }
    }

    @Override
    public void onScheduled(PonderScene scene) {
        guard(() -> delegate.onScheduled(scene));
    }

    @Override
    public void tick(PonderScene scene) {
        if (!failed) {
            guard(() -> delegate.tick(scene));
        }
    }

    private void guard(Runnable body) {
        try {
            body.run();
        } catch (RuntimeException e) {
            fail(e);
        }
    }

    private void fail(RuntimeException e) {
        if (failed) {
            return;
        }
        failed = true;
        if (WARNED.add(label + "|" + e.getClass().getName() + "|" + e.getMessage())) {
            EasyPonders.LOGGER.warn("EasyPonders: imported instruction '{}' failed in the edited scene; "
                    + "skipping it", label, e);
        }
    }
}
