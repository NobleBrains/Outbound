package net.noblebrains.outbound.mixin;

import net.noblebrains.outbound.afk.AfkHelper;
import net.noblebrains.outbound.afk.AfkPlayer;
import net.noblebrains.outbound.sleep.SmoothSleepAccess;
import net.noblebrains.outbound.sleep.SmoothSleepHelper;
import net.noblebrains.outbound.sleep.SmoothSleepState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.SleepStatus;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.List;
import java.util.function.BooleanSupplier;

@Mixin(ServerLevel.class)
public class ServerLevelMixin implements SmoothSleepAccess {

    @Shadow
    @Final
    private SleepStatus sleepStatus;

    @Unique
    private final SmoothSleepState outbound$smoothSleep = new SmoothSleepState();

    @Override
    public SmoothSleepState outbound$getSmoothSleepState() {
        return outbound$smoothSleep;
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void outbound$smoothSleepTick(BooleanSupplier hasTimeLeft, CallbackInfo ci) {
        SmoothSleepHelper.tick((ServerLevel) (Object) this, sleepStatus, outbound$smoothSleep);
    }

    /** Smooth Sleep replaces vanilla's instant skip to the morning. */
    @Redirect(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/players/SleepStatus;areEnoughSleeping(I)Z"
            )
    )
    private boolean outbound$holdBackInstantNightSkip(SleepStatus status, int percentage) {
        if (SmoothSleepHelper.suppressesVanillaSkip((ServerLevel) (Object) this, outbound$smoothSleep)) {
            return false;
        }
        return status.areEnoughSleeping(percentage);
    }

    @ModifyArg(
            method = "updateSleepingPlayerList",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/players/SleepStatus;update(Ljava/util/List;)Z"
            ),
            index = 0
    )
    private List<ServerPlayer> outbound$filterAfkPlayersForSleepStatus(List<ServerPlayer> players) {
        if (!AfkHelper.isAfkSystemEnabled() || players == null || players.isEmpty()) {
            return players;
        }
        return players.stream()
                .filter(player -> {
                    boolean isAfk = player instanceof AfkPlayer afkPlayer && afkPlayer.outbound$isAfk();
                    return !AfkHelper.shouldIgnoreForSleep(player.isSpectator(), player.isSleeping(), isAfk);
                })
                .toList();
    }
}
