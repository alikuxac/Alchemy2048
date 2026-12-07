package com.alikuxac.alchemy2048.forge.block.entity;

import com.alikuxac.alchemy2048.block.entity.AlchemyEnergyStorage;
import com.alikuxac.alchemy2048.block.entity.AlchemyMatrixBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.items.IItemHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class ForgeAlchemyMatrixBlockEntity extends AlchemyMatrixBlockEntity implements ICapabilityProvider {
    private final ForgeEnergyStorage forgeEnergy;
    private final LazyOptional<ForgeEnergyStorage> energyOptional;
    private final LazyOptional<IItemHandler> itemOptional;

    public ForgeAlchemyMatrixBlockEntity(BlockPos pos, BlockState blockState) {
        super(pos, blockState);
        this.forgeEnergy = new ForgeEnergyStorage(getEnergyStorage());
        this.energyOptional = LazyOptional.of(() -> forgeEnergy);
        this.itemOptional = LazyOptional.of(() -> new IItemHandler() {
            @Override public int getSlots() { return 1 + com.alikuxac.alchemy2048.block.entity.AutomationInventory.OUTPUT_SLOTS; }
            @Override public ItemStack getStackInSlot(int slot) {
                return slot == 0 ? getAutomationInventory().getInput() : getAutomationInventory().getOutput(slot - 1);
            }
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                return slot == 0 ? insertAutomationInput(stack, simulate) : stack;
            }
            @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return slot > 0 ? extractAutomationOutput(slot - 1, amount, simulate) : ItemStack.EMPTY;
            }
            @Override public int getSlotLimit(int slot) { return slot == 0 ? getAutomationInventory().getInput().getMaxStackSize() : 64; }
            @Override public boolean isItemValid(int slot, ItemStack stack) { return slot == 0 && !ItemStack.matches(stack, insertAutomationInput(stack, true)); }
        });
    }

    @NotNull
    @Override
    public <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ENERGY) {
            return energyOptional.cast();
        }
        if (cap == ForgeCapabilities.ITEM_HANDLER) return itemOptional.cast();
        return LazyOptional.empty();
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        energyOptional.invalidate();
        itemOptional.invalidate();
    }

    private static final class ForgeEnergyStorage implements IEnergyStorage {
        private final AlchemyEnergyStorage delegate;

        ForgeEnergyStorage(AlchemyEnergyStorage delegate) {
            this.delegate = delegate;
        }

        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            return delegate.receiveEnergy(maxReceive, simulate);
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            return delegate.extractEnergy(maxExtract, simulate);
        }

        @Override
        public int getEnergyStored() {
            return delegate.getEnergyStored();
        }

        @Override
        public int getMaxEnergyStored() {
            return delegate.getMaxEnergyStored();
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return delegate.canReceive();
        }
    }
}
