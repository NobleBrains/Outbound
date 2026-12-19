package net.noblebrains.outbound.sleep;

/** The Smooth Sleep state machine, free of Minecraft types so whole nights can be simulated in tests. */
public final class SmoothSleepController {

    /** Access to the rate of the level's day clock. */
    public interface RateClock {
        float rate();

        void setRate(float rate);
    }

    /**
     * What the level looks like this tick.
     *
     * @param allowed      feature on, time advances, vanilla would let players skip the night
     * @param sleepers     players that have been in bed for a moment (they speed the clock up)
     * @param deepSleepers players that have been in bed long enough for vanilla's skip
     * @param needed       sleepers vanilla needs for a skip, from the sleeping percentage
     * @param canHandoff   vanilla's own sleeping check ({@code areEnoughSleeping}) is fulfilled
     */
    public record Inputs(boolean allowed, long timeOfDay, int sleepers, int deepSleepers, int needed, boolean canHandoff,
                         int minSpeed, int maxSpeed, int rampTicks) {
    }

    private SmoothSleepController() {
    }

    /**
     * Runs one tick. At the end of a night with enough sleepers the clock is given back and
     * {@link SmoothSleepState#isHandoff()} is set: vanilla then moves the clock to the morning, wakes everybody and
     * clears the weather in the same tick, exactly as without this mod.
     */
    public static void step(SmoothSleepState state, Inputs in, SmoothSleepController.RateClock clock) {
        state.handoff = false;
        if (state.active && clock.rate() != state.lastRate) {
            // Somebody else changed the rate (e.g. /time rate); leave it alone.
            state.reset();
        }
        boolean night = in.allowed() && SmoothSleepMath.isNightHalf(in.timeOfDay());
        int sleepers = night ? in.sleepers() : 0;
        if (!state.active && sleepers == 0) {
            return;
        }
        if (!state.active) {
            state.active = true;
            state.baseRate = clock.rate();
            state.lastRate = clock.rate();
            state.multiplier = 1.0;
        }

        double maxSpeed = Math.max(1, in.maxSpeed());
        double minSpeed = Math.max(1, in.minSpeed());
        double ceiling = Math.max(maxSpeed, minSpeed);
        long left = SmoothSleepMath.remaining(in.timeOfDay());
        boolean enough = night && sleepers >= in.needed();
        state.holdInBed = enough;

        if (enough && in.deepSleepers() >= in.needed() && in.canHandoff() && left <= SmoothSleepMath.HANDOFF_REMAINING) {
            clock.setRate(state.baseRate);
            state.reset();
            state.handoff = true;
            return;
        }
        if (enough && left <= SmoothSleepMath.HANDOFF_REMAINING && ++state.handoffWaitTicks > SmoothSleepMath.HANDOFF_TIMEOUT_TICKS) {
            // Vanilla does not take over (should not happen); let everybody wake up by the dawn instead of waiting forever.
            clock.setRate(state.baseRate);
            state.reset();
            return;
        }

        double target = SmoothSleepMath.targetSpeed(sleepers, in.needed(), minSpeed, maxSpeed);
        double m = SmoothSleepMath.approach(state.multiplier, target,
                SmoothSleepMath.stepUp(ceiling, Math.max(1, in.rampTicks())),
                SmoothSleepMath.stepDown(ceiling));
        if (sleepers > 0) {
            m = Math.min(m, SmoothSleepMath.speedCap(in.timeOfDay(), enough) / Math.max(state.baseRate, 1e-6f));
        }
        state.multiplier = m;

        // Nobody in bed any more and the clock is back to normal speed, or the next morning already came.
        if (sleepers == 0 && (m <= 1.0001 || !night)) {
            clock.setRate(state.baseRate);
            state.reset();
            return;
        }
        float rate = (float) (state.baseRate * m);
        if (rate != state.lastRate) {
            clock.setRate(rate);
            state.lastRate = rate;
        }
    }

    /** Gives the clock back if Smooth Sleep still holds it. */
    public static void restore(SmoothSleepState state, RateClock clock) {
        if (state.active && clock.rate() == state.lastRate) {
            clock.setRate(state.baseRate);
        }
        state.reset();
        state.handoff = false;
    }
}
