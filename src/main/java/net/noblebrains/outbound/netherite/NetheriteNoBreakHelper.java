package net.noblebrains.outbound.netherite;

import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.noblebrains.outbound.OutboundMod;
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
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public final class NetheriteNoBreakHelper {

    public static final String BROKEN_TAG = "outbound_broken";
    public static final String ORIGINAL_ATTRIBUTES_TAG = "outbound_original_attributes";
    public static final String ORIGINAL_TOOL_TAG = "outbound_original_tool";
    private static final String REMOVED_SUFFIX = "_removed";
    private static final Tool BROKEN_TOOL = new Tool(List.of(), 1.0f, 1, true);

    private static volatile HolderLookup.Provider registries;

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
        // Registry access is needed to (de)serialize Tool components (block holder sets) for backups.
        ServerLifecycleEvents.SERVER_STARTING.register(server -> registries = server.registryAccess());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> registries = null);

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
        boolean hasDefaultTool = stack.getItem().components().has(DataComponents.TOOL);

        // Back up customized components (e.g. from commands or datapacks) so repairing restores them exactly.
        CompoundTag backup = new CompoundTag();
        backupIfCustomized(stack, DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.CODEC, ORIGINAL_ATTRIBUTES_TAG, backup);
        if (hasDefaultTool) {
            backupIfCustomized(stack, DataComponents.TOOL, Tool.CODEC, ORIGINAL_TOOL_TAG, backup);
        }

        stack.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        if (hasDefaultTool) {
            stack.set(DataComponents.TOOL, BROKEN_TOOL);
        }
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.merge(backup);
            tag.putBoolean(BROKEN_TAG, true);
        });
    }

    private static void restoreOriginalComponents(ItemStack stack) {
        CustomData existingData = stack.get(DataComponents.CUSTOM_DATA);
        CompoundTag data = existingData != null ? existingData.copyTag() : new CompoundTag();

        restoreComponent(stack, DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.CODEC, ORIGINAL_ATTRIBUTES_TAG, data);
        if (stack.getItem().components().has(DataComponents.TOOL)) {
            restoreComponent(stack, DataComponents.TOOL, Tool.CODEC, ORIGINAL_TOOL_TAG, data);
        }

        CustomData existing = stack.get(DataComponents.CUSTOM_DATA);
        if (existing != null) {
            CompoundTag updated = existing.copyTag();
            updated.remove(BROKEN_TAG);
            updated.remove(ORIGINAL_ATTRIBUTES_TAG);
            updated.remove(ORIGINAL_ATTRIBUTES_TAG + REMOVED_SUFFIX);
            updated.remove(ORIGINAL_TOOL_TAG);
            updated.remove(ORIGINAL_TOOL_TAG + REMOVED_SUFFIX);
            if (updated.isEmpty()) {
                stack.remove(DataComponents.CUSTOM_DATA);
            } else {
                stack.set(DataComponents.CUSTOM_DATA, CustomData.of(updated));
            }
        }
    }

    private static DynamicOps<Tag> ops() {
        HolderLookup.Provider lookup = registries;
        return lookup != null ? RegistryOps.create(NbtOps.INSTANCE, lookup) : NbtOps.INSTANCE;
    }

    /**
     * Stores the stack's current value of {@code type} under {@code key} if it differs from the item default.
     * A component that was explicitly removed from the stack is recorded with a "_removed" flag.
     */
    private static <T> void backupIfCustomized(ItemStack stack, DataComponentType<T> type, Codec<T> codec, String key, CompoundTag out) {
        T current = stack.get(type);
        T defaultValue = stack.getItem().components().get(type);
        if (Objects.equals(current, defaultValue)) {
            return;
        }
        if (current == null) {
            out.putBoolean(key + REMOVED_SUFFIX, true);
            return;
        }
        codec.encodeStart(ops(), current)
                .resultOrPartial(error -> OutboundMod.LOGGER.warn("Could not back up {} of broken Netherite item: {}", key, error))
                .ifPresent(encoded -> out.put(key, encoded));
    }

    /**
     * Restores {@code type} from the backup under {@code key}, falling back to the item default.
     */
    private static <T> void restoreComponent(ItemStack stack, DataComponentType<T> type, Codec<T> codec, String key, CompoundTag data) {
        if (data.getBooleanOr(key + REMOVED_SUFFIX, false)) {
            stack.remove(type);
            return;
        }
        Tag saved = data.get(key);
        if (saved != null) {
            Optional<T> decoded = codec.parse(ops(), saved)
                    .resultOrPartial(error -> OutboundMod.LOGGER.warn("Could not restore {} of repaired Netherite item: {}", key, error));
            if (decoded.isPresent()) {
                stack.set(type, decoded.get());
                return;
            }
        }
        T defaultValue = stack.getItem().components().get(type);
        if (defaultValue != null) {
            stack.set(type, defaultValue);
        } else {
            stack.remove(type);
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
