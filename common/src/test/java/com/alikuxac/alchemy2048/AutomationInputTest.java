package com.alikuxac.alchemy2048;

import com.alikuxac.alchemy2048.block.entity.AlchemyMatrixBlockEntity;
import com.alikuxac.alchemy2048.recipe.EvolutionTreeRecipe;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

class AutomationInputTest {
    private static RecipeHolder<EvolutionTreeRecipe> recipe;
    private static Supplier<BlockEntityType<AlchemyMatrixBlockEntity>> previousType;

    @BeforeAll
    @SuppressWarnings("unchecked")
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        previousType = AlchemyMatrixBlockEntity.TYPE;
        AlchemyMatrixBlockEntity.TYPE = () -> (BlockEntityType<AlchemyMatrixBlockEntity>) (BlockEntityType<?>) BlockEntityType.FURNACE;
        recipe = new RecipeHolder<>(ResourceLocation.parse("alchemy2048:input_test"), new EvolutionTreeRecipe(
                Ingredient.of(Items.COBBLESTONE), List.of("cobblestone", "stone", "smooth_stone", "deepslate",
                "iron_ingot", "gold_ingot", "redstone", "lapis_lazuli", "diamond", "emerald", "netherite_ingot")
                .stream().map(id -> ResourceLocation.parse("minecraft:" + id)).toList()));
        assertTrue(recipe.value().isValid());
    }

    @AfterAll
    static void restoreType() { AlchemyMatrixBlockEntity.TYPE = previousType; }

    @Test
    void firstHopperInsertionStoresTheActualItemInsteadOfDiscardingIt() {
        var entity = new TestEntity();
        var offered = new ItemStack(Items.COBBLESTONE, 8);
        assertTrue(entity.insertAutomationInput(offered, false).isEmpty());
        assertTrue(entity.getAutomationInventory().getInput().is(Items.COBBLESTONE));
        assertEquals(8, entity.getAutomationInventory().getInput().getCount());
        assertEquals(8, offered.getCount());
        assertTrue(entity.getStarterStack().isEmpty(), "Insertion alone must not start or charge a game");
    }

    @Test
    void simulatedHopperInsertionPreservesInventoryEnergyAndBoard() {
        var entity = new TestEntity();
        entity.getEnergyStorage().setEnergy(100);
        assertTrue(entity.insertAutomationInput(new ItemStack(Items.COBBLESTONE, 8), true).isEmpty());
        assertTrue(entity.getAutomationInventory().getInput().isEmpty());
        assertEquals(100, entity.getEnergyStorage().getEnergyStored());
        assertTrue(entity.isGridEmpty());
    }

    @Test
    void repeatedHopperInsertionsMergeAndReturnOnlyTheOverflow() {
        var entity = new TestEntity();
        assertTrue(entity.insertAutomationInput(new ItemStack(Items.COBBLESTONE, 60), false).isEmpty());
        var overflow = entity.insertAutomationInput(new ItemStack(Items.COBBLESTONE, 8), false);
        assertTrue(overflow.is(Items.COBBLESTONE));
        assertEquals(4, overflow.getCount());
        assertEquals(64, entity.getAutomationInventory().getInput().getCount());
        assertEquals(1, entity.insertAutomationInput(new ItemStack(Items.COBBLESTONE), true).getCount());
    }

    @Test
    void invalidStarterIsReturnedUnchanged() {
        var entity = new TestEntity();
        var rejected = entity.insertAutomationInput(new ItemStack(Items.DIAMOND, 3), false);
        assertTrue(rejected.is(Items.DIAMOND));
        assertEquals(3, rejected.getCount());
        assertTrue(entity.getAutomationInventory().getInput().isEmpty());
    }

    private static class TestEntity extends AlchemyMatrixBlockEntity {
        TestEntity() { super(BlockPos.ZERO, Blocks.FURNACE.defaultBlockState()); }

        @Override
        protected Optional<RecipeHolder<EvolutionTreeRecipe>> findRecipeFor(ItemStack stack) {
            return recipe.value().starter().test(stack) ? Optional.of(recipe) : Optional.empty();
        }
    }
}
