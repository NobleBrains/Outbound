package net.noblebrains.outbound.sleep;

/** Implemented by {@code ServerLevel} through a mixin. */
public interface SmoothSleepAccess {
    SmoothSleepState outbound$getSmoothSleepState();
}
