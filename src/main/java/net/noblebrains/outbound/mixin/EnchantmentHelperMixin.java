package net.noblebrains.outbound.mixin;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.noblebrains.outbound.netherite.NetheriteNoBreakHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EnchantmentHelper.class)
public class EnchantmentHelperMixin {

    @Inject(
            method = "getItemEnchantmentLevel",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void outbound$disableBrokenEnchantmentLevel(
            Holder<Enchantment> enchantment,
            ItemInstance item,
            CallbackInfoReturnable<Integer> cir
    ) {
        if (item instanceof ItemStack stack
                && NetheriteNoBreakHelper.isBrokenEffectivelyDisabled(stack)
                && !enchantment.is(Enchantments.MENDING)) {
            cir.setReturnValue(0);
        }
    }

    @Inject(
            method = "has",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void outbound$disableBrokenEnchantmentHas(
            ItemStack stack,
            DataComponentType<?> componentType,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (NetheriteNoBreakHelper.isBrokenEffectivelyDisabled(stack)
                && componentType != EnchantmentEffectComponents.REPAIR_WITH_XP) {
            cir.setReturnValue(false);
        }
    }

    @ModifyVariable(
            method = "runIterationOnItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/enchantment/EnchantmentHelper$EnchantmentVisitor;)V",
            at = @At("HEAD"),
            argsOnly = true
    )
    private static EnchantmentHelper.EnchantmentVisitor outbound$filterBrokenItemEnchants(
            EnchantmentHelper.EnchantmentVisitor visitor,
            ItemStack stack
    ) {
        if (!NetheriteNoBreakHelper.isBrokenEffectivelyDisabled(stack)) {
            return visitor;
        }
        return (enchantment, level) -> {
            if (enchantment.is(Enchantments.MENDING)) {
                visitor.accept(enchantment, level);
            }
        };
    }

    @ModifyVariable(
            method = "runIterationOnItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/EquipmentSlot;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/enchantment/EnchantmentHelper$EnchantmentInSlotVisitor;)V",
            at = @At("HEAD"),
            argsOnly = true
    )
    private static EnchantmentHelper.EnchantmentInSlotVisitor outbound$filterBrokenEquipmentEnchants(
            EnchantmentHelper.EnchantmentInSlotVisitor visitor,
            ItemStack stack,
            EquipmentSlot slot,
            LivingEntity entity
    ) {
        if (!NetheriteNoBreakHelper.isBrokenEffectivelyDisabled(stack)) {
            return visitor;
        }
        return (enchantment, level, itemInSlot) -> {
            if (enchantment.is(Enchantments.MENDING)) {
                visitor.accept(enchantment, level, itemInSlot);
            }
        };
    }
}
