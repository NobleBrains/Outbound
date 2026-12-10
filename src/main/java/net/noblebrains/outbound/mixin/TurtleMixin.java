package net.noblebrains.outbound.mixin;

import net.noblebrains.outbound.leash.LeashProxyEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.turtle.Turtle;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Objects;

@Mixin(Turtle.class)
public abstract class TurtleMixin {
    @Inject(method = "readAdditionalSaveData", at = @At("RETURN"))
    private void outbound$onReadCustomData(CallbackInfo info) {
        Turtle self = (Turtle) (Object) this;

        MinecraftServer server = self.level().getServer();
        if (server == null) return;

        // Cleans up leash proxies saved by older versions (before LeashProxyEntity#shouldBeSaved returned false).
        // getPlayersTeam looks up the team this entity belongs to; getPlayerTeam would look up a team *named* after it.
        Scoreboard scoreboard = server.getScoreboard();
        PlayerTeam team = scoreboard.getPlayersTeam(self.getScoreboardName());
        if (team != null && Objects.equals(team.getName(), LeashProxyEntity.TEAM_NAME)) {
            scoreboard.removePlayerFromTeam(self.getScoreboardName(), team);
            self.setPermanentlyInvulnerable(false);
            self.setHealth(0.0F);
            self.remove(Entity.RemovalReason.DISCARDED);
        }
    }
}
