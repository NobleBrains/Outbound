package net.noblebrains.outbound.sleep;

/** Per-level bookkeeping of a running smooth sleep. All fields are only touched on the server thread. */
public final class SmoothSleepState {
    boolean active;
    /** Clock rate before Smooth Sleep touched it, restored at the end. */
    float baseRate = 1.0f;
    /** Rate Smooth Sleep set last; a different rate means somebody else (e.g. /time rate) changed it. */
    float lastRate = 1.0f;
    double multiplier = 1.0;
    /** Enough players are in bed for vanilla's wake-up, so they must not be woken by the dawn on the way there. */
    boolean holdInBed;
    /** Set for the tick in which vanilla's own wake-up and skip to the morning takes over. */
    boolean handoff;
    int handoffWaitTicks;

    public boolean isActive() {
        return active;
    }

    public boolean holdsInBed() {
        return holdInBed;
    }

    public boolean isHandoff() {
        return handoff;
    }

    void reset() {
        active = false;
        multiplier = 1.0;
        holdInBed = false;
        handoffWaitTicks = 0;
    }
}
