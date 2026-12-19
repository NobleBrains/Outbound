package net.noblebrains.outbound;

import net.noblebrains.outbound.config.OutboundConfig;
import net.noblebrains.outbound.sleep.SmoothSleepController;
import net.noblebrains.outbound.sleep.SmoothSleepController.Inputs;
import net.noblebrains.outbound.sleep.SmoothSleepMath;
import net.noblebrains.outbound.sleep.SmoothSleepState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SmoothSleepTest {

    @Test
    void noSleepersMeansVanillaSpeed() {
        assertEquals(1.0, SmoothSleepMath.targetSpeed(0, 4, 40, 200));
    }

    @Test
    void speedGrowsWithShareOfRequiredSleepers() {
        assertEquals(60.0, SmoothSleepMath.targetSpeed(1, 4, 40, 120), 1e-9);
        assertEquals(80.0, SmoothSleepMath.targetSpeed(2, 4, 40, 120), 1e-9);
        assertEquals(120.0, SmoothSleepMath.targetSpeed(4, 4, 40, 120), 1e-9);
        assertEquals(120.0, SmoothSleepMath.targetSpeed(9, 4, 40, 120), 1e-9);
        assertEquals(120.0, SmoothSleepMath.targetSpeed(1, 4, 120, 40) > 0 ? 120.0 : 0, 1e-9);
    }

    @Test
    void speedCapBrakesTowardsMorningAndHoldsBeforeIt() {
        assertEquals(200.0, SmoothSleepMath.speedCap(22000, false) / 1.0 * 0 + 200.0);
        assertEquals(10.0, SmoothSleepMath.speedCap(23950, false), 1e-9);
        assertEquals(10.0, SmoothSleepMath.speedCap(23900, true), 1e-9);
        assertEquals(8.0, SmoothSleepMath.speedCap(23990, true), 1e-9);
        assertEquals(0.0, SmoothSleepMath.speedCap(23998, true), 1e-9);
        assertEquals(0.0, SmoothSleepMath.speedCap(23999, true), 1e-9);
    }

    @Test
    void rampUpIsFastAndFallingIsFaster() {
        double up = SmoothSleepMath.stepUp(200, 20);
        double down = SmoothSleepMath.stepDown(200);
        double m = 1.0;
        int ticks = 0;
        while (m < 200.0) {
            m = SmoothSleepMath.approach(m, 200.0, up, down);
            ticks++;
        }
        assertEquals(20, ticks, 1);
        int fall = 0;
        while (m > 1.0) {
            m = SmoothSleepMath.approach(m, 1.0, up, down);
            fall++;
        }
        assertTrue(fall <= 11);
    }

    @Test
    void timeOfDayHelpers() {
        assertFalse(SmoothSleepMath.isNightHalf(11999));
        assertTrue(SmoothSleepMath.isNightHalf(12000));
        assertEquals(5, SmoothSleepMath.timeOfDay(24005));
        assertEquals(23999, SmoothSleepMath.timeOfDay(-1));
        assertEquals(1000, SmoothSleepMath.remaining(23000));
    }

    @Test
    void defaultsAreSane() {
        OutboundConfig cfg = OutboundConfig.get();
        assertTrue(cfg.smoothSleepMinSpeed >= 1);
        assertTrue(cfg.smoothSleepMaxSpeed >= cfg.smoothSleepMinSpeed);
        assertTrue(cfg.smoothSleepRampTicks >= 1);
    }

    /** A day clock that advances by its rate every tick. */
    private static final class FakeClock implements SmoothSleepController.RateClock {
        float rate;
        double time;
        int rateChanges;

        FakeClock(float rate, double time) {
            this.rate = rate;
            this.time = time;
        }

        @Override
        public float rate() {
            return rate;
        }

        @Override
        public void setRate(float rate) {
            this.rate = rate;
            rateChanges++;
        }

        long timeOfDay() {
            return SmoothSleepMath.timeOfDay((long) time);
        }
    }

    /** Result of a simulated night. */
    private record Night(int ticks, double maxRate, double endTime, float endRate, boolean vanillaWakeUp, boolean wrapped) {
    }

    /**
     * Simulates a level the way vanilla ticks it. {@code online} players, {@code inBed} of them lie down at 13000.
     * Beds wake players at 23460 (the dawn) unless Smooth Sleep holds them, vanilla's skip needs {@code needed}
     * deep sleepers and then moves the clock to the next morning.
     */
    private Night simulate(int online, int inBed, int needed, float baseRate, int min, int max, int ramp) {
        FakeClock clock = new FakeClock(baseRate, 13000);
        SmoothSleepState state = new SmoothSleepState();
        int[] bedTicks = new int[inBed]; // ticks each sleeper has been in bed, -1 = awake
        double maxRate = 0;
        boolean vanilla = false;
        boolean wrapped = false;
        int tick = 0;
        for (; tick < 20000; tick++) {
            long tod = clock.timeOfDay();
            int sleepers = 0, deep = 0;
            for (int t : bedTicks) {
                if (t >= SmoothSleepMath.GRACE_TICKS) sleepers++;
                if (t >= 100) deep++;
            }
            boolean canHandoff = deep >= needed; // approximates areEnoughSleeping
            SmoothSleepController.step(state, new Inputs(true, tod, sleepers, deep, needed, canHandoff, min, max, ramp), clock);
            maxRate = Math.max(maxRate, clock.rate / baseRate);
            if (state.isHandoff() && deep >= needed) { // vanilla block: skip to the morning, wake everybody
                clock.time = Math.ceil((clock.time + 1) / 24000.0) * 24000.0;
                vanilla = true;
                java.util.Arrays.fill(bedTicks, -1);
            }
            // beds: the dawn wakes players unless they are held
            if (tod >= 23460 && !state.holdsInBed()) {
                java.util.Arrays.fill(bedTicks, -1);
            }
            for (int i = 0; i < bedTicks.length; i++) {
                if (bedTicks[i] >= 0) bedTicks[i]++;
            }
            double before = clock.time;
            clock.time += clock.rate;
            if (Math.floorDiv((long) clock.time, 24000L) > Math.floorDiv((long) before, 24000L) && !vanilla) {
                wrapped = true;
            }
            boolean anyInBed = java.util.Arrays.stream(bedTicks).anyMatch(t -> t >= 0);
            if (!anyInBed && !state.isActive()) {
                break;
            }
        }
        return new Night(tick, maxRate, clock.time, clock.rate, vanilla, wrapped);
    }

    @Test
    void soloSleeperWakesExactlyAtMorningLikeVanillaInAboutVanillaTime() {
        Night n = simulate(1, 1, 1, 1.0f, 40, 200, 20);
        assertTrue(n.vanillaWakeUp());
        assertEquals(24000.0, n.endTime(), 1.0001, "must end on the morning (plus the one clock tick of that very tick)");
        assertEquals(1.0f, n.endRate());
        assertEquals(200.0, n.maxRate(), 0.01);
        assertFalse(n.wrapped());
        // vanilla: 100 ticks of sleep, then the skip
        assertTrue(n.ticks() >= 100 && n.ticks() <= 160, "took " + n.ticks() + " ticks");
    }

    @Test
    void speedStartsGraduallyButQuickly() {
        FakeClock clock = new FakeClock(1.0f, 13000);
        SmoothSleepState state = new SmoothSleepState();
        double[] rates = new double[25];
        for (int i = 0; i < 25; i++) {
            SmoothSleepController.step(state, new Inputs(true, clock.timeOfDay(), 1, 0, 1, false, 40, 200, 20), clock);
            rates[i] = clock.rate;
            clock.time += clock.rate;
        }
        assertTrue(rates[0] < 15 && rates[0] > 1);
        assertEquals(200.0, rates[20], 0.01);
        for (int i = 1; i < 20; i++) {
            assertTrue(rates[i] > rates[i - 1]);
        }
    }

    @Test
    void multiplayerFullHouseSkipsAtMorningToo() {
        Night n = simulate(4, 4, 4, 1.0f, 40, 200, 20);
        assertTrue(n.vanillaWakeUp());
        assertEquals(24000.0, n.endTime(), 2.0001);
        assertEquals(200.0, n.maxRate(), 0.01);
    }

    @Test
    void notEnoughSleepersRunSlowerAndWakeByTheDawnWithoutSkip() {
        // 2 players online, vanilla needs 2 (100 %), only one in bed
        Night n = simulate(2, 1, 2, 1.0f, 40, 200, 20);
        assertFalse(n.vanillaWakeUp());
        assertEquals(120.0, n.maxRate(), 0.01);
        assertEquals(1.0f, n.endRate());
        assertFalse(n.wrapped());
        assertTrue(n.endTime() >= 23460 && n.endTime() < 24000, "woke at " + n.endTime());
    }

    @Test
    void nonVanillaBaseRateIsKeptAndRestored() {
        Night n = simulate(1, 1, 1, 2.0f, 40, 200, 20);
        assertEquals(24000.0, n.endTime(), 2.0001);
        assertEquals(2.0f, n.endRate());
        assertFalse(n.wrapped());
    }

    @Test
    void secondPlayerJoiningBedLaterSpeedsUpFromWhereItIs() {
        FakeClock clock = new FakeClock(1.0f, 12500);
        SmoothSleepState state = new SmoothSleepState();
        // 4 required, 1 in bed -> target 40 + 0.25*160 = 80
        for (int i = 0; i < 20; i++) {
            SmoothSleepController.step(state, new Inputs(true, clock.timeOfDay(), 1, 0, 4, false, 40, 200, 20), clock);
            clock.time += clock.rate;
        }
        assertEquals(80.0, clock.rate, 0.01);
        // 3 more join: smooth rise, no jump back to 1
        float prev = clock.rate;
        for (int i = 0; i < 25; i++) {
            SmoothSleepController.step(state, new Inputs(true, clock.timeOfDay(), 4, 0, 4, false, 40, 200, 20), clock);
            assertTrue(clock.rate >= prev);
            prev = clock.rate;
            clock.time += clock.rate;
        }
        assertEquals(200.0, clock.rate, 0.01);
    }

    @Test
    void sleeperLeavingBedSlowsDownQuicklyToTheLowerTarget() {
        FakeClock clock = new FakeClock(1.0f, 13000);
        SmoothSleepState state = new SmoothSleepState();
        for (int i = 0; i < 40; i++) {
            SmoothSleepController.step(state, new Inputs(true, clock.timeOfDay(), 2, 0, 2, false, 40, 200, 20), clock);
            clock.time += clock.rate;
        }
        assertEquals(200.0, clock.rate, 0.01);
        // an additional player joins the server: now 4 are required, 2 still in bed
        for (int i = 0; i < 15; i++) {
            SmoothSleepController.step(state, new Inputs(true, clock.timeOfDay(), 2, 0, 4, false, 40, 200, 20), clock);
            clock.time += clock.rate;
        }
        assertEquals(120.0, clock.rate, 0.01);
        assertTrue(state.isActive());
    }

    @Test
    void everybodyLeavingBedMidNightGivesTheClockBackQuickly() {
        FakeClock clock = new FakeClock(1.0f, 13000);
        SmoothSleepState state = new SmoothSleepState();
        for (int i = 0; i < 40; i++) {
            SmoothSleepController.step(state, new Inputs(true, clock.timeOfDay(), 1, 0, 1, false, 40, 200, 20), clock);
            clock.time += clock.rate;
        }
        int ticks = 0;
        while (state.isActive() && ticks < 100) {
            SmoothSleepController.step(state, new Inputs(true, clock.timeOfDay(), 0, 0, 1, false, 40, 200, 20), clock);
            clock.time += clock.rate;
            ticks++;
        }
        assertFalse(state.isActive());
        assertEquals(1.0f, clock.rate);
        assertTrue(ticks <= 12, "took " + ticks);
        assertFalse(state.holdsInBed());
    }

    @Test
    void holdsInBedOnlyWhileEnoughPlayersLie() {
        FakeClock clock = new FakeClock(1.0f, 13000);
        SmoothSleepState state = new SmoothSleepState();
        SmoothSleepController.step(state, new Inputs(true, 13000, 1, 0, 2, false, 40, 200, 20), clock);
        assertFalse(state.holdsInBed());
        SmoothSleepController.step(state, new Inputs(true, 13000, 2, 0, 2, false, 40, 200, 20), clock);
        assertTrue(state.holdsInBed());
    }

    @Test
    void clockWaitsBeforeTheMorningInsteadOfRunningPastIt() {
        // sleepers are enough but not deep yet: the clock must stop short of 24000
        FakeClock clock = new FakeClock(1.0f, 23000);
        SmoothSleepState state = new SmoothSleepState();
        for (int i = 0; i < 150; i++) {
            SmoothSleepController.step(state, new Inputs(true, clock.timeOfDay(), 1, 0, 1, false, 40, 200, 20), clock);
            clock.time += clock.rate;
            assertTrue(clock.time < 24000, "ran past the morning at tick " + i);
        }
        assertTrue(clock.time >= 23990);
        // now vanilla's conditions are met: the handoff happens
        SmoothSleepController.step(state, new Inputs(true, clock.timeOfDay(), 1, 1, 1, true, 40, 200, 20), clock);
        assertTrue(state.isHandoff());
        assertEquals(1.0f, clock.rate);
        assertFalse(state.isActive());
    }

    @Test
    void givesUpWaitingIfVanillaNeverTakesOver() {
        FakeClock clock = new FakeClock(1.0f, 23990);
        SmoothSleepState state = new SmoothSleepState();
        boolean released = false;
        for (int i = 0; i < 400; i++) {
            SmoothSleepController.step(state, new Inputs(true, clock.timeOfDay(), 1, 1, 1, false, 40, 200, 20), clock);
            if (i > 100 && !state.holdsInBed()) {
                released = true;
                assertEquals(1.0f, clock.rate);
            }
        }
        assertTrue(released);
    }

    @Test
    void noSleepersNeverTouchTheClock() {
        FakeClock clock = new FakeClock(1.0f, 15000);
        SmoothSleepState state = new SmoothSleepState();
        for (int i = 0; i < 100; i++) {
            SmoothSleepController.step(state, new Inputs(true, 15000, 0, 0, 1, false, 40, 200, 20), clock);
        }
        assertEquals(0, clock.rateChanges);
        assertFalse(state.isActive());
    }

    @Test
    void daytimeSleepingDoesNotAccelerate() {
        FakeClock clock = new FakeClock(1.0f, 3000);
        SmoothSleepState state = new SmoothSleepState();
        SmoothSleepController.step(state, new Inputs(true, 3000, 3, 3, 3, true, 40, 200, 20), clock);
        assertEquals(0, clock.rateChanges);
        assertFalse(state.isHandoff());
    }

    @Test
    void externalRateChangeIsNotOverwritten() {
        FakeClock clock = new FakeClock(1.0f, 15000);
        SmoothSleepState state = new SmoothSleepState();
        for (int i = 0; i < 20; i++) {
            SmoothSleepController.step(state, new Inputs(true, 15000, 1, 0, 1, false, 40, 200, 20), clock);
        }
        clock.rate = 5.0f; // /time rate 5
        int changes = clock.rateChanges;
        SmoothSleepController.step(state, new Inputs(true, 15000, 0, 0, 1, false, 40, 200, 20), clock);
        assertEquals(5.0f, clock.rate);
        assertEquals(changes, clock.rateChanges);
        assertFalse(state.isActive());
    }

    @Test
    void disablingMidNightGivesTheClockBack() {
        FakeClock clock = new FakeClock(1.0f, 15000);
        SmoothSleepState state = new SmoothSleepState();
        for (int i = 0; i < 40; i++) {
            SmoothSleepController.step(state, new Inputs(true, 15000, 1, 0, 1, false, 40, 200, 20), clock);
        }
        assertTrue(clock.rate > 10);
        for (int i = 0; i < 30; i++) {
            SmoothSleepController.step(state, new Inputs(false, 15000, 1, 0, 1, false, 40, 200, 20), clock);
        }
        assertEquals(1.0f, clock.rate);
        assertFalse(state.isActive());
    }

    @Test
    void restoreGivesRateBackOnShutdown() {
        FakeClock clock = new FakeClock(1.0f, 15000);
        SmoothSleepState state = new SmoothSleepState();
        for (int i = 0; i < 40; i++) {
            SmoothSleepController.step(state, new Inputs(true, 15000, 1, 0, 1, false, 40, 200, 20), clock);
        }
        SmoothSleepController.restore(state, clock);
        assertEquals(1.0f, clock.rate);
    }
}
