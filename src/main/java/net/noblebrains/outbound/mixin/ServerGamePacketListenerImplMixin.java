package net.noblebrains.outbound.mixin;

import net.noblebrains.outbound.config.OutboundConfig;
import net.noblebrains.outbound.shulker.ShulkerPickItemHelper;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public class ServerGamePacketListenerImplMixin {

    @Shadow
    public ServerPlayer player;

    @Redirect(
            method = "handlePlayerKnownMovement",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerPlayer;resetLastActionTime()V"
            )
    )
    private void outbound$onlyResetOnActiveMovementInput(ServerPlayer player) {
        if (!OutboundConfig.get().enableAfkSystem || !player.getLastClientInput().equals(Input.EMPTY)) {
            player.resetLastActionTime();
        }
    }

    /**
     * Runs before vanilla pick-item logic. Vanilla builds its {@code ClientboundSetHeldSlotPacket} from the
     * selected slot *before* calling {@code send}, so changing the selected slot at that point leaves the client
     * on a stale slot. Instead, when an item is pulled out of a Shulker Box we sync the slot and inventory
     * ourselves and skip the vanilla path (which would have found nothing anyway).
     */
    @Inject(method = "tryPickItem", at = @At("HEAD"), cancellable = true)
    private void outbound$tryPickFromShulkerBox(ItemStack stack, CallbackInfo ci) {
        if (!stack.isItemEnabled(this.player.level().enabledFeatures())) {
            return;
        }
        if (ShulkerPickItemHelper.tryPickFromShulkerBox(this.player, stack)) {
            this.player.connection.send(new ClientboundSetHeldSlotPacket(this.player.getInventory().getSelectedSlot()));
            this.player.inventoryMenu.broadcastChanges();
            ci.cancel();
        }
    }
}
