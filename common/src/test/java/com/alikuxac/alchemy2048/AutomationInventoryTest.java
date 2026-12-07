package com.alikuxac.alchemy2048;

import com.alikuxac.alchemy2048.block.entity.AutomationInventory;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AutomationInventoryTest {
    private static HolderLookup.Provider registries;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }

    @Test
    void outputInsertionAndExtractionRespectSimulationAndStackLimits() {
        AutomationInventory inventory = new AutomationInventory();
        ItemStack diamonds = new ItemStack(Items.DIAMOND, 70);

        assertTrue(inventory.insertOutput(diamonds, true).isEmpty());
        assertTrue(inventory.getOutput(0).isEmpty());
        assertTrue(inventory.insertOutput(diamonds, false).isEmpty());
        assertEquals(64, inventory.getOutput(0).getCount());
        assertEquals(6, inventory.getOutput(1).getCount());

        assertEquals(64, inventory.extractOutput(0, 64, true).getCount());
        assertEquals(64, inventory.getOutput(0).getCount());
        assertEquals(64, inventory.extractOutput(0, 64, false).getCount());
        assertTrue(inventory.extractOutput(0, 1, false).isEmpty());
    }

    @Test
    void inputCannotBeExtractedThroughTheExternalInventoryApi() {
        AutomationInventory inventory = new AutomationInventory();
        inventory.setInput(new ItemStack(Items.COBBLESTONE));

        assertTrue(inventory.extractInput(1, false).isEmpty());
        assertTrue(inventory.getInput().is(Items.COBBLESTONE));
        assertTrue(inventory.getOutput(0).isEmpty());
    }

    @Test
    void serializedBuffersRoundTripAndLegacyTagsLoadEmpty() {
        AutomationInventory inventory = new AutomationInventory();
        inventory.setInput(new ItemStack(Items.COBBLESTONE, 12));
        inventory.insertOutput(new ItemStack(Items.DIAMOND, 3), false);

        AutomationInventory loaded = new AutomationInventory();
        loaded.load(inventory.save(registries), registries);
        assertEquals(12, loaded.getInput().getCount());
        assertEquals(3, loaded.getOutput(0).getCount());

        loaded.load(new net.minecraft.nbt.CompoundTag(), registries);
        assertTrue(loaded.getInput().isEmpty());
        assertTrue(loaded.getOutput(0).isEmpty());
    }

    @Test
    void outputCapacityCheckAccountsForEveryRewardBeforeAnyAreInserted() {
        AutomationInventory inventory = new AutomationInventory();
        for (int i = 0; i < AutomationInventory.OUTPUT_SLOTS; i++) {
            assertTrue(inventory.insertOutput(new ItemStack(Items.DIAMOND, 64), false).isEmpty());
        }
        assertFalse(inventory.canFitAll(java.util.List.of(new ItemStack(Items.DIAMOND))));
        assertEquals(64, inventory.getOutput(15).getCount());
    }
}
