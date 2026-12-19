package net.noblebrains.outbound.sleep;

import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.SleepStatus;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import net.noblebrains.outbound.config.OutboundConfig;
import net.noblebrains.outbound.sleep.SmoothSleepController.RateClock;

import java.util.Optional;

/**
 * Smooth Sleep: instead of vanilla's jump to the morning, the day clock of the level is sped up while players
 * sleep, so the sky runs through the rest of the night. The speed rises gradually, grows with the share of
 * sleeping players, and is lowered again before sunrise. Players wake up by themselves once it gets bright.
 */
public final class SmoothSleepHelper {

    private SmoothSleepHelper() {
    }

    /**
     * Whether the vanilla instant night skip has to be held back for this level right now. It is let through
     * at the end of an accelerated night (the handoff) and for sleeping through daytime thunderstorms.
     */
    public static boolean suppressesVanillaSkip(ServerLevel level, SmoothSleepState state) {
        if (!OutboundConfig.get().enableSmoothSleep || !canAccelerate(level) || state.isHandoff()) {
            return false;
        }
        long timeOfDay = SmoothSleepMath.timeOfDay(level.getDefaultClockTime());
        // The first ticks after a morning are guarded too, so a skip can never jump over a whole day.
        return SmoothSleepMath.isNightHalf(timeOfDay) || timeOfDay < SmoothSleepMath.GRACE_TICKS * 10L || state.isActive();
    }

    private static boolean canAccelerate(ServerLevel level) {
        Optional<Holder<WorldClock>> clock = level.dimensionType().defaultClock();
        return clock.isPresent()
                && !level.clockManager().getInstance(clock.get()).isPaused()
                && level.getGameRules().get(GameRules.ADVANCE_TIME)
                && level.canSleepThroughNights();
    }

    /** Whether sleeping players of this level must not be woken by the dawn (vanilla's wake-up follows soon). */
    public static boolean holdsInBed(Level level) {
        return level instanceof ServerLevel serverLevel
                && ((SmoothSleepAccess) serverLevel).outbound$getSmoothSleepState().holdsInBed();
    }

    /** Called once at the start of every level tick. */
    public static void tick(ServerLevel level, SleepStatus sleepStatus, SmoothSleepState state) {
        Optional<Holder<WorldClock>> clockHolder = level.dimensionType().defaultClock();
        if (clockHolder.isEmpty()) {
            return;
        }
        OutboundConfig cfg = OutboundConfig.get();
        ServerClockManager clocks = level.clockManager();
        RateClock clock = rateClock(clocks, clockHolder.get());

        boolean allowed = cfg.enableSmoothSleep && canAccelerate(level);
        int sleepers = 0;
        int deepSleepers = 0;
        if (allowed) {
            for (ServerPlayer player : level.players()) {
                if (player.isSleeping() && player.getSleepTimer() >= SmoothSleepMath.GRACE_TICKS) {
                    sleepers++;
                    if (player.isSleepingLongEnough()) {
                        deepSleepers++;
                    }
                }
            }
        }
        int percentage = level.getGameRules().get(GameRules.PLAYERS_SLEEPING_PERCENTAGE);
        var inputs = new SmoothSleepController.Inputs(allowed, SmoothSleepMath.timeOfDay(level.getDefaultClockTime()),
                sleepers, deepSleepers, sleepStatus.sleepersNeeded(percentage), sleepStatus.areEnoughSleeping(percentage),
                cfg.smoothSleepMinSpeed, cfg.smoothSleepMaxSpeed, cfg.smoothSleepRampTicks);
        SmoothSleepController.step(state, inputs, clock);
    }

    /** Gives the clock back, used when the server stops. */
    public static void restore(ServerLevel level, SmoothSleepState state) {
        Optional<Holder<WorldClock>> clock = level.dimensionType().defaultClock();
        if (clock.isPresent()) {
            SmoothSleepController.restore(state, rateClock(level.clockManager(), clock.get()));
        }
    }

    private static RateClock rateClock(ServerClockManager clocks, Holder<WorldClock> clock) {
        return new RateClock() {
            @Override
            public float rate() {
                return clocks.getInstance(clock).rate();
            }

            @Override
            public void setRate(float rate) {
                clocks.setRate(clock, rate);
            }
        };
    }
}
