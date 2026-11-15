package net.noblebrains.outbound.mixin;

import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.noblebrains.outbound.config.OutboundConfig;
import net.noblebrains.outbound.netherite.NetheriteNoBreakHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Consumer;

@Mixin(ItemStack.class)
public abstract class ItemStackMixin {

    @Inject(
            method = "applyDamage",
            at = @At("HEAD"),
            cancellable = true
    )
    private void outbound$preventNetheriteBreak(int newDamage, ServerPlayer player, Consumer<ItemStack> onBreak, CallbackInfo ci) {
        ItemStack self = (ItemStack) (Object) this;
        if (!OutboundConfig.get().enableNetheriteNoBreak || !NetheriteNoBreakHelper.isProtectedNetheriteItem(self)) {
            return;
        }

        int brokenDamage = self.getMaxDamage() - 1;
        if (newDamage < brokenDamage) {
            return;
        }

        boolean wasAlreadyBroken = self.getDamageValue() >= brokenDamage;
        if (player != null) {
            CriteriaTriggers.ITEM_DURABILITY_CHANGED.trigger(player, self, brokenDamage);
        }
        self.setDamageValue(brokenDamage);

        if (!wasAlreadyBroken && player != null) {
            player.level().playSound(
                    null,
                    player.getX(),
                    player.getY(),
                    player.getZ(),
                    SoundEvents.ITEM_BREAK,
                    SoundSource.PLAYERS,
                    0.8f,
                    0.9f
            );
        }
        ci.cancel();
    }

    @Inject(
            method = "useOn",
            at = @At("HEAD"),
            cancellable = true
    )
    private void outbound$disableBrokenToolUseOn(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        ItemStack self = (ItemStack) (Object) this;
        if (NetheriteNoBreakHelper.isBrokenEffectivelyDisabled(self) && NetheriteNoBreakHelper.isRightClickBlockTool(self)) {
            cir.setReturnValue(InteractionResult.PASS);
        }
    }

    @Inject(
            method = "setDamageValue",
            at = @At("RETURN")
    )
    private void outbound$syncNetheriteBrokenState(int damage, CallbackInfo ci) {
        ItemStack self = (ItemStack) (Object) this;
        NetheriteNoBreakHelper.syncBrokenState(self);
    }
}
