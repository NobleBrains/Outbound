package net.noblebrains.outbound.sleep;

/**
 * Pure calculations for Smooth Sleep, kept free of Minecraft types so they can be unit tested.
 * "Speed" is a multiplier of the clock's normal rate, so 1.0 is vanilla speed.
 */
public final class SmoothSleepMath {

    /** Length of a full day in clock ticks. */
    public static final long DAY_LENGTH = 24000L;
    /** Acceleration only happens in the night half of the day, matching where vanilla beds are usable. */
    public static final long NIGHT_HALF_START = 12000L;
    /** Ticks a player has to lie in bed before they count for the acceleration. */
    public static final int GRACE_TICKS = 20;
    /** Braking: the speed may not exceed the remaining clock ticks divided by this, so the morning is reached smoothly. */
    public static final double BRAKE_DIVISOR = 10.0;
    /** The braking never goes below this speed (clock ticks per tick). */
    public static final double BRAKE_FLOOR = 10.0;
    /** When this few clock ticks are left, the clock is handed over to vanilla's wake-up. */
    public static final long HANDOFF_REMAINING = 24L;
    /** The clock is stopped this far before the morning while waiting for the handoff, never running past it. */
    public static final long HOLD_MARGIN = 2L;
    /** Ticks to wait at the end for the handoff before giving up (everybody wakes up normally). */
    public static final int HANDOFF_TIMEOUT_TICKS = 200;

    private SmoothSleepMath() {
    }

    public static long timeOfDay(long clockTime) {
        return Math.floorMod(clockTime, DAY_LENGTH);
    }

    public static boolean isNightHalf(long timeOfDay) {
        return timeOfDay >= NIGHT_HALF_START;
    }

    /** Clock ticks until the next morning (time of day 0). */
    public static long remaining(long timeOfDay) {
        return DAY_LENGTH - timeOfDay;
    }

    /**
     * Speed the clock should be heading for, from the share of required sleepers that is in bed.
     * With the vanilla required amount asleep (or more) this is {@code maxSpeed}, with fewer it lies between.
     */
    public static double targetSpeed(int sleepers, int sleepersNeeded, double minSpeed, double maxSpeed) {
        if (sleepers <= 0) {
            return 1.0;
        }
        double lo = Math.max(1.0, Math.min(minSpeed, maxSpeed));
        double hi = Math.max(1.0, Math.max(minSpeed, maxSpeed));
        double share = Math.min(1.0, (double) sleepers / Math.max(1, sleepersNeeded));
        return lo + (hi - lo) * share;
    }

    /**
     * Highest speed (clock ticks per tick) that still lets the clock arrive smoothly at the morning.
     * With {@code holding} (a vanilla wake-up is about to follow) it falls to 0 shortly before the morning, so the
     * clock waits there instead of running past it.
     */
    public static double speedCap(long timeOfDay, boolean holding) {
        long left = remaining(timeOfDay);
        double cap = Math.max(BRAKE_FLOOR, left / BRAKE_DIVISOR);
        if (holding) {
            cap = Math.min(cap, Math.max(0L, left - HOLD_MARGIN));
        }
        return cap;
    }

    /** Moves {@code current} towards {@code target} by at most {@code stepUp} (rising) or {@code stepDown} (falling). */
    public static double approach(double current, double target, double stepUp, double stepDown) {
        if (current < target) {
            return Math.min(target, current + stepUp);
        }
        return Math.max(target, current - stepDown);
    }

    /** Multiplier gained per tick so that {@code maxSpeed} is reached after about {@code rampTicks}. */
    public static double stepUp(double maxSpeed, int rampTicks) {
        return Math.max(0.0, Math.max(1.0, maxSpeed) - 1.0) / Math.max(1, rampTicks);
    }

    /** Falling takes about half a second, so nobody who gets up is left with a runaway clock. */
    public static double stepDown(double maxSpeed) {
        return Math.max(1.0, Math.max(1.0, maxSpeed) - 1.0) / 10.0;
    }
}
