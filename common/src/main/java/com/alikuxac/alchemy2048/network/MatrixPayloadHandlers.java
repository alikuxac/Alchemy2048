package com.alikuxac.alchemy2048.network;

import com.alikuxac.alchemy2048.core.Direction2048;
import com.alikuxac.alchemy2048.core.EnergyLogic;
import com.alikuxac.alchemy2048.menu.AlchemyMatrixMenu;
import com.alikuxac.alchemy2048.recipe.EvolutionTreeRecipe;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public final class MatrixPayloadHandlers {
    private MatrixPayloadHandlers() {}

    @Nullable
    private static AlchemyMatrixMenu validMenu(@Nullable ServerPlayer player) {
        return player != null && !player.level().isClientSide
                && player.containerMenu instanceof AlchemyMatrixMenu menu
                && menu.getBlockEntity() != null && menu.stillValid(player) ? menu : null;
    }

    public static void move(MoveGridPayload payload, @Nullable ServerPlayer player) {
        Direction2048 direction = Direction2048.fromId(payload.direction());
        if (direction == null) return;
        AlchemyMatrixMenu menu = validMenu(player);
        if (menu != null) menu.getBlockEntity().applyMove(direction, player);
    }

    public static void claim(ClaimPayload payload, @Nullable ServerPlayer player) {
        if (payload.mode() != ClaimPayload.MODE_HIGHEST && payload.mode() != ClaimPayload.MODE_ALL) return;
        AlchemyMatrixMenu menu = validMenu(player);
        if (menu == null) return;
        var blockEntity = menu.getBlockEntity();
        if (payload.mode() == ClaimPayload.MODE_HIGHEST) {
            blockEntity.claimHighest(player);
        } else if (!blockEntity.isGridEmpty()) {
            blockEntity.claimAll(player);
        }
        menu.getSlot(0).set(blockEntity.getStarterStack());
        menu.broadcastChanges();
    }

    public static void selectPreset(SelectPresetPayload payload, @Nullable ServerPlayer player) {
        if (payload.recipeId() == null || payload.slotIndex() < -1 || payload.slotIndex() >= 36) return;
        AlchemyMatrixMenu menu = validMenu(player);
        if (menu == null) return;
        var blockEntity = menu.getBlockEntity();
        if (!blockEntity.isGridEmpty()) return;
        var selected = player.serverLevel().getRecipeManager().byKey(payload.recipeId()).orElse(null);
        if (selected == null || !(selected.value() instanceof EvolutionTreeRecipe recipe) || !recipe.isValid()) return;
        if (blockEntity.getEnergyStorage().getEnergyStored() < EnergyLogic.getBaseCost()) {
            player.displayClientMessage(Component.translatable("message.alchemy2048.not_enough_fe", EnergyLogic.getBaseCost()), true);
            return;
        }

        var inventory = player.getInventory();
        int slot = payload.slotIndex();
        ItemStack stack = slot >= 0 ? inventory.getItem(slot) : ItemStack.EMPTY;
        if (stack.isEmpty() || !recipe.starter().test(stack)) {
            slot = -1;
            for (int i = 0; i < 36; i++) {
                ItemStack candidate = inventory.getItem(i);
                if (!candidate.isEmpty() && recipe.starter().test(candidate)) {
                    slot = i;
                    break;
                }
            }
        }
        if (slot < 0) return;
        ItemStack taken = inventory.removeItem(slot, 1);
        if (taken.isEmpty()) return;
        int menuSlot = slot < 9 ? 28 + slot : slot - 8;
        menu.getSlot(menuSlot).setChanged();
        blockEntity.setStarterStack(taken);
        menu.getSlot(0).set(taken);
        menu.broadcastChanges();
        player.inventoryMenu.broadcastChanges();
    }
}
