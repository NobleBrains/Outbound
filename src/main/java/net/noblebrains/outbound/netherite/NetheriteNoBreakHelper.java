package net.noblebrains.outbound.netherite;

import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Tool;
import net.noblebrains.outbound.config.OutboundConfig;

import java.util.List;
import java.util.Set;

public final class NetheriteNoBreakHelper {

    public static final String BROKEN_TAG = "outbound_broken";
    private static final Tool BROKEN_TOOL = new Tool(List.of(), 1.0f, 1, true);

    private static Set<Item> protectedItems;
    private static Set<Item> rightClickBlockTools;

    private static Set<Item> getProtectedItems() {
        if (protectedItems == null) {
            protectedItems = Set.of(
                    Items.NETHERITE_SWORD,
                    Items.NETHERITE_SPEAR,
                    Items.NETHERITE_PICKAXE,
                    Items.NETHERITE_AXE,
                    Items.NETHERITE_SHOVEL,
                    Items.NETHERITE_HOE,
                    Items.NETHERITE_HELMET,
                    Items.NETHERITE_CHESTPLATE,
                    Items.NETHERITE_LEGGINGS,
                    Items.NETHERITE_BOOTS,
                    Items.NETHERITE_HORSE_ARMOR,
                    Items.NETHERITE_NAUTILUS_ARMOR
            );
        }
        return protectedItems;
    }

    private static Set<Item> getRightClickBlockTools() {
        if (rightClickBlockTools == null) {
            rightClickBlockTools = Set.of(
                    Items.NETHERITE_AXE,
                    Items.NETHERITE_SHOVEL,
                    Items.NETHERITE_HOE
            );
        }
        return rightClickBlockTools;
    }

    private NetheriteNoBreakHelper() {
    }

    public static void register() {
        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (level.isClientSide() || player.hasInfiniteMaterials()) {
                return InteractionResult.PASS;
            }
            ItemStack stack = player.getItemInHand(hand);
            if (isBrokenEffectivelyDisabled(stack) && stack.is(Items.NETHERITE_SPEAR)) {
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.player;
            if (OutboundConfig.get().enableNetheriteNoBreak) {
                syncPlayerInventory(player);
            } else {
                restoreInventoryIfDisabled(player);
            }
        });
    }

    public static boolean isRightClickBlockTool(ItemStack stack) {
        return stack != null && !stack.isEmpty() && getRightClickBlockTools().contains(stack.getItem());
    }

    public static boolean isProtectedNetheriteItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return getProtectedItems().contains(stack.getItem()) && stack.isDamageableItem() && stack.getMaxDamage() > 1;
    }

    public static boolean isBrokenAtThreshold(int damage, int maxDamage) {
        return maxDamage > 1 && damage >= maxDamage - 1;
    }

    public static boolean isBrokenNetheriteItem(ItemStack stack) {
        return isProtectedNetheriteItem(stack) && isBrokenAtThreshold(stack.getDamageValue(), stack.getMaxDamage());
    }

    public static boolean isBrokenEffectivelyDisabled(ItemStack stack) {
        return OutboundConfig.get().enableNetheriteNoBreak && isBrokenNetheriteItem(stack);
    }

    public static boolean hasBrokenMarker(ItemStack stack) {
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null || customData.isEmpty()) {
            return false;
        }
        return customData.copyTag().getBooleanOr(BROKEN_TAG, false);
    }

    public static void syncBrokenState(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !isProtectedNetheriteItem(stack)) {
            return;
        }
        boolean shouldBeDisabled = OutboundConfig.get().enableNetheriteNoBreak && isBrokenNetheriteItem(stack);
        boolean hasMarker = hasBrokenMarker(stack);

        if (shouldBeDisabled) {
            if (!hasMarker) {
                applyBrokenComponents(stack);
            }
        } else if (hasMarker) {
            restoreOriginalComponents(stack);
        }
    }

    private static void applyBrokenComponents(ItemStack stack) {
        stack.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        if (stack.getItem().components().has(DataComponents.TOOL)) {
            stack.set(DataComponents.TOOL, BROKEN_TOOL);
        }
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(BROKEN_TAG, true));
    }

    private static void restoreOriginalComponents(ItemStack stack) {
        Item item = stack.getItem();
        ItemAttributeModifiers defaultModifiers = item.components().get(DataComponents.ATTRIBUTE_MODIFIERS);
        if (defaultModifiers != null) {
            stack.set(DataComponents.ATTRIBUTE_MODIFIERS, defaultModifiers);
        } else {
            stack.remove(DataComponents.ATTRIBUTE_MODIFIERS);
        }

        if (item.components().has(DataComponents.TOOL)) {
            Tool defaultTool = item.components().get(DataComponents.TOOL);
            if (defaultTool != null) {
                stack.set(DataComponents.TOOL, defaultTool);
            }
        }

        CustomData existing = stack.get(DataComponents.CUSTOM_DATA);
        if (existing != null) {
            CompoundTag updated = existing.copyTag();
            updated.remove(BROKEN_TAG);
            if (updated.isEmpty()) {
                stack.remove(DataComponents.CUSTOM_DATA);
            } else {
                stack.set(DataComponents.CUSTOM_DATA, CustomData.of(updated));
            }
        }
    }

    public static void syncPlayerInventory(Player player) {
        if (player == null) {
            return;
        }
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            syncBrokenState(inv.getItem(i));
        }
    }

    public static void restoreInventoryIfDisabled(Player player) {
        if (player == null) {
            return;
        }
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty() && hasBrokenMarker(stack)) {
                restoreOriginalComponents(stack);
            }
        }
    }
}
