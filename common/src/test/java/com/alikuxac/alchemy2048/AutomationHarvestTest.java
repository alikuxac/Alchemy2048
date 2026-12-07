package com.alikuxac.alchemy2048;

import com.alikuxac.alchemy2048.block.entity.AlchemyMatrixBlockEntity;
import com.alikuxac.alchemy2048.config.ServerConfig;
import com.alikuxac.alchemy2048.recipe.EvolutionTreeRecipe;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import sun.misc.Unsafe;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

class AutomationHarvestTest {
    private static Supplier<BlockEntityType<AlchemyMatrixBlockEntity>> previousType;
    private static ServerLevel level;

    @BeforeAll
    @SuppressWarnings("unchecked")
    static void bootstrap() throws ReflectiveOperationException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        previousType = AlchemyMatrixBlockEntity.TYPE;
        AlchemyMatrixBlockEntity.TYPE = () -> (BlockEntityType<AlchemyMatrixBlockEntity>) (BlockEntityType<?>) BlockEntityType.FURNACE;
        // Harvesting only reads the server-side flag; no running world is needed.
        var field = Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        level = (ServerLevel) ((Unsafe) field.get(null)).allocateInstance(ServerLevel.class);
    }

    @AfterAll
    static void restoreType() { AlchemyMatrixBlockEntity.TYPE = previousType; }

    @AfterEach
    void resetConfig() { ServerConfig.resetForTests(); }

    @Test
    void victoriesKeepEveryRewardEvenWhenLossChanceIsOneHundredPercent() throws ReflectiveOperationException {
        ServerConfig.gachaFailRate = 1;
        for (int tiers : List.of(4, 10, 11)) {
            var entity = new TestEntity(tiers);
            entity.getGrid()[0] = (byte) tiers;
            entity.getGrid()[1] = 1;
            assertTrue(harvest(entity));
            assertEquals(2, entity.getAutomationInventory().getOutput(0).getCount()
                    + entity.getAutomationInventory().getOutput(1).getCount(), "Winning ladder size: " + tiers);
            assertTrue(entity.isGridEmpty());
        }
    }

    @Test
    void unfinishedBoardsStillApplyTheLossPenalty() throws ReflectiveOperationException {
        ServerConfig.gachaFailRate = 1;
        var entity = new TestEntity(10);
        entity.getGrid()[0] = 9;
        assertTrue(harvest(entity));
        assertTrue(entity.getAutomationInventory().getOutput(0).isEmpty());
        assertTrue(entity.isGridEmpty());
    }

    private static boolean harvest(TestEntity entity) throws ReflectiveOperationException {
        var method = AlchemyMatrixBlockEntity.class.getDeclaredMethod("harvestToOutput");
        method.setAccessible(true);
        return (boolean) method.invoke(entity);
    }

    private static class TestEntity extends AlchemyMatrixBlockEntity {
        private final RecipeHolder<EvolutionTreeRecipe> recipe;

        TestEntity(int tiers) {
            super(BlockPos.ZERO, Blocks.FURNACE.defaultBlockState());
            var ladder = new ArrayList<>(List.of("cobblestone", "stone", "smooth_stone", "deepslate",
                    "iron_ingot", "gold_ingot", "redstone", "lapis_lazuli", "diamond", "emerald", "netherite_ingot")
                    .stream().map(id -> ResourceLocation.parse("minecraft:" + id)).toList());
            for (int i = tiers; i < ladder.size(); i++) ladder.set(i, ResourceLocation.parse("missing:item_" + i));
            recipe = new RecipeHolder<>(ResourceLocation.parse("alchemy2048:harvest_test"),
                    new EvolutionTreeRecipe(Ingredient.of(Items.COBBLESTONE), ladder));
            assertTrue(recipe.value().isValid());
            assertEquals(tiers, recipe.value().activeLadder().size());
            getGrid()[0] = 1;
            setStarterStack(new ItemStack(Items.COBBLESTONE));
            setLevel(AutomationHarvestTest.level);
        }

        @Override public Optional<RecipeHolder<EvolutionTreeRecipe>> getActiveRecipe() { return Optional.of(recipe); }
        @Override public void setChanged() { }
    }
}
