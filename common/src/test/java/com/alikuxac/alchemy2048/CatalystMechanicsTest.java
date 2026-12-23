package com.alikuxac.alchemy2048;

import com.alikuxac.alchemy2048.block.entity.AlchemyMatrixBlockEntity;
import com.alikuxac.alchemy2048.config.ServerConfig;
import com.alikuxac.alchemy2048.core.Direction2048;
import com.alikuxac.alchemy2048.menu.AlchemyMatrixMenu;
import com.alikuxac.alchemy2048.recipe.EvolutionTreeRecipe;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sun.misc.Unsafe;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

class CatalystMechanicsTest {
    private static HolderLookup.Provider registries;
    private static RecipeHolder<EvolutionTreeRecipe> recipe;
    private static Supplier<BlockEntityType<AlchemyMatrixBlockEntity>> previousType;
    private static Supplier<MenuType<AlchemyMatrixMenu>> previousMenuType;

    @BeforeAll
    @SuppressWarnings("unchecked")
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        previousType = AlchemyMatrixBlockEntity.TYPE;
        previousMenuType = AlchemyMatrixMenu.TYPE;
        AlchemyMatrixBlockEntity.TYPE = () -> (BlockEntityType<AlchemyMatrixBlockEntity>) (BlockEntityType<?>) BlockEntityType.FURNACE;
        AlchemyMatrixMenu.TYPE = () -> (MenuType<AlchemyMatrixMenu>) (MenuType<?>) MenuType.GENERIC_9x3;
        recipe = new RecipeHolder<>(ResourceLocation.parse("alchemy2048:test"), new EvolutionTreeRecipe(
                Ingredient.of(Items.COBBLESTONE), List.of("cobblestone", "stone", "smooth_stone", "deepslate",
                "iron_ingot", "gold_ingot", "redstone", "lapis_lazuli", "diamond", "emerald", "netherite_ingot")
                .stream().map(id -> ResourceLocation.parse("minecraft:" + id)).toList()));
        assertTrue(recipe.value().isValid());
    }

    @AfterAll
    static void restoreTypes() {
        AlchemyMatrixBlockEntity.TYPE = previousType;
        AlchemyMatrixMenu.TYPE = previousMenuType;
    }

    @BeforeEach
    void resetConfig() {
        ServerConfig.resetForTests();
    }

    @Test
    void cryoConsumesOnceAndExpiresAfterThreeSuccessfulSlides() {
        TestEntity entity = newEntity();
        entity.getCatalysts().setItem(0, new ItemStack(Items.PACKED_ICE, 2));
        assertFalse(entity.lockTile(-1));
        assertFalse(entity.lockTile(16));
        assertFalse(entity.lockTile(15));
        assertTrue(entity.lockTile(0));
        assertEquals(1, entity.getCatalysts().getItem(0).getCount());
        assertFalse(entity.lockTile(1), "Only one tile can be frozen at a time");
        assertEquals(3, entity.data().get(25));
        for (Direction2048 direction : List.of(Direction2048.DOWN, Direction2048.RIGHT, Direction2048.UP)) {
            assertTrue(entity.applyMove(direction));
            assertEquals(1, entity.getGrid()[0]);
        }
        assertEquals(-1, entity.data().get(24));
        assertEquals(0, entity.data().get(25));
    }

    @Test
    void blockedSlideDoesNotSpendResourcesOrThawAndLockCanBeCancelled() {
        TestEntity entity = newEntity();
        java.util.Arrays.fill(entity.getGrid(), (byte) 0);
        entity.getGrid()[0] = 1;
        entity.getGrid()[4] = 2;
        entity.getCatalysts().setItem(0, new ItemStack(Items.PACKED_ICE));
        entity.getCatalysts().setItem(1, new ItemStack(Items.BLAZE_POWDER));
        assertTrue(entity.lockTile(0));
        assertFalse(entity.applyMove(Direction2048.LEFT));
        assertEquals(3, entity.data().get(25));
        assertEquals(10_000, entity.getEnergyStorage().getEnergyStored());
        assertEquals(1, entity.getCatalysts().getItem(1).getCount());
        assertTrue(entity.lockTile(0), "A player can release a lock even after the ice is consumed");
        assertEquals(-1, entity.data().get(24));
    }

    @Test
    void cryoRecomputesGameOverWhenTheOnlyMergeIsFrozenAndWhenReleased() {
        TestEntity entity = newEntity();
        byte[] board = {1, 1, 3, 4, 2, 3, 4, 5, 3, 4, 5, 6, 4, 5, 6, 7};
        System.arraycopy(board, 0, entity.getGrid(), 0, board.length);
        entity.getCatalysts().setItem(0, new ItemStack(Items.PACKED_ICE));
        assertTrue(entity.lockTile(0));
        assertTrue(entity.isGameOver());
        assertFalse(entity.applyMove(Direction2048.LEFT));
        assertEquals(3, entity.data().get(25));
        assertTrue(entity.lockTile(0));
        assertFalse(entity.isGameOver());
        assertTrue(entity.applyMove(Direction2048.LEFT));
    }

    @Test
    void moveChecksGameOverAfterCryoExpiresAndAfterTheNewTileSpawns() {
        for (int slides : List.of(1, 2)) {
            TestEntity entity = newEntity();
            CompoundTag tag = entity.save();
            tag.putByteArray("Grid", new byte[]{1, 0, 3, 4, 1, 2, 3, 4, 2, 3, 4, 5, 3, 4, 5, 6});
            tag.putInt("LockedCell", 0);
            tag.putInt("LockedSlides", slides);
            entity.load(tag);
            assertTrue(entity.applyMove(Direction2048.LEFT));
            assertEquals(slides > 1, entity.isGameOver());
            assertEquals(slides - 1, entity.data().get(25));
            assertEquals(slides > 1 ? 0 : -1, entity.data().get(24));
        }
    }

    @Test
    void savesDeriveGameOverFromTheBoardAndValidatedLockAndClearReusedState() {
        TestEntity entity = newEntity();
        CompoundTag tag = entity.save();
        tag.putByteArray("Grid", new byte[]{1, 1, 3, 4, 2, 3, 4, 5, 3, 4, 5, 6, 4, 5, 6, 7});
        tag.remove("GameOver");
        tag.putInt("LockedCell", 0);
        tag.putInt("LockedSlides", 3);
        entity.load(tag);
        assertTrue(entity.isGameOver(), "Old saves need no new game-over data");
        for (int slides : List.of(0, -1, 4)) {
            tag.putInt("LockedSlides", slides);
            tag.putBoolean("GameOver", true);
            entity.load(tag);
            assertFalse(entity.isGameOver(), "Invalid or expired locks must not block the merge");
            assertEquals(-1, entity.data().get(24));
        }
        tag.putInt("LockedSlides", 3);
        for (int cell : List.of(-1, 16)) {
            tag.putInt("LockedCell", cell);
            entity.load(tag);
            assertFalse(entity.isGameOver());
            assertEquals(-1, entity.data().get(24));
        }
        tag.putInt("LockedCell", 0);
        tag.putByteArray("Grid", new byte[]{-1, 2});
        entity.load(tag);
        assertEquals(-1, entity.data().get(24));
        assertEquals(2, entity.getGrid()[1]);
        assertEquals(4, entity.getScore());
        entity.load(new CompoundTag());
        assertTrue(entity.isGridEmpty());
        assertFalse(entity.isGameOver());
        assertEquals(0, entity.getEnergyStorage().getEnergyStored());
    }

    @Test
    void recipeRemapRecomputesGameOverAndClearsCryo() throws ReflectiveOperationException {
        TestEntity entity = newEntity();
        CompoundTag tag = entity.save();
        tag.putByteArray("Grid", new byte[]{1, 2, 1, 2, 2, 1, 2, 1, 1, 2, 1, 2, 2, 1, 2, 1});
        ListTag ladder = new ListTag();
        ladder.add(StringTag.valueOf("minecraft:cobblestone"));
        ladder.add(StringTag.valueOf("removed:stone"));
        tag.put("Ladder", ladder);
        tag.putInt("LockedCell", 0);
        tag.putInt("LockedSlides", 3);
        entity.load(tag);
        assertTrue(entity.isGameOver());
        var field = Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        entity.setLevel((ServerLevel) ((Unsafe) field.get(null)).allocateInstance(ServerLevel.class));
        entity.migrateGridIfNeeded();
        assertFalse(entity.isGameOver());
        assertEquals(-1, entity.data().get(24));
        assertEquals(32, entity.getScore());
    }

    @Test
    void thermalChargesOnePowderAndBaseEnergyPerSpawnAndFallsBackWhenUnpowered() {
        TestEntity entity = newEntity();
        entity.getCatalysts().setItem(0, new ItemStack(Items.BLAZE_POWDER, 2));
        entity.getEnergyStorage().setEnergy(100);
        assertTrue(entity.applyMove(Direction2048.DOWN));
        assertEquals(0, entity.getEnergyStorage().getEnergyStored(), "Tier 3 slide costs 80 FE, thermal spawn 20 FE");
        assertEquals(1, entity.getCatalysts().getItem(0).getCount());

        entity = newEntity();
        entity.getCatalysts().setItem(1, new ItemStack(Items.BLAZE_POWDER));
        entity.getEnergyStorage().setEnergy(80);
        assertTrue(entity.applyMove(Direction2048.DOWN));
        assertEquals(0, entity.getEnergyStorage().getEnergyStored());
        assertEquals(1, entity.getCatalysts().getItem(1).getCount(), "Unboosted spawn must not consume powder");
    }

    @Test
    void spatialSwapRequiresTwoDifferentOccupiedUnlockedTilesAndOneCatalyst() {
        for (var item : List.of(Items.ENDER_PEARL, Items.CHORUS_FRUIT)) {
            TestEntity entity = newEntity();
            entity.getCatalysts().setItem(1, new ItemStack(item, 2));
            byte[] before = entity.getGrid().clone();
            assertFalse(entity.selectSwapTile(-1));
            assertFalse(entity.selectSwapTile(16));
            assertFalse(entity.selectSwapTile(15));
            assertTrue(entity.selectSwapTile(0));
            assertArrayEquals(before, entity.getGrid());
            assertEquals(2, entity.getCatalysts().getItem(1).getCount());
            assertTrue(entity.selectSwapTile(1));
            assertEquals(2, entity.getGrid()[0]);
            assertEquals(1, entity.getGrid()[1]);
            assertEquals(1, entity.getCatalysts().getItem(1).getCount());
            assertEquals(10_000, entity.getEnergyStorage().getEnergyStored());
            assertEquals(-1, entity.data().get(26));
        }
    }

    @Test
    void spatialSwapRecoversGameOverAndCannotMoveFrozenTilesOrSpendRemovedItems() {
        TestEntity entity = newEntity();
        CompoundTag tag = entity.save();
        tag.putByteArray("Grid", new byte[]{1, 2, 1, 2, 2, 1, 2, 1, 1, 2, 1, 2, 2, 1, 2, 1});
        tag.putBoolean("GameOver", true);
        entity.load(tag);
        entity.getCatalysts().setItem(0, new ItemStack(Items.ENDER_PEARL));
        assertTrue(entity.selectSwapTile(0));
        assertTrue(entity.selectSwapTile(1));
        assertFalse(entity.isGameOver());
        assertTrue(entity.getCatalysts().isEmpty());
        assertFalse(entity.selectSwapTile(0));

        entity = newEntity();
        entity.getCatalysts().setItem(0, new ItemStack(Items.PACKED_ICE));
        entity.getCatalysts().setItem(1, new ItemStack(Items.ENDER_PEARL));
        assertTrue(entity.lockTile(0));
        assertFalse(entity.selectSwapTile(0));
        assertTrue(entity.selectSwapTile(1));
        entity.getCatalysts().removeItem(1, 1);
        assertFalse(entity.selectSwapTile(5));
        assertEquals(2, entity.getGrid()[1]);
        assertEquals(3, entity.getGrid()[5]);
    }

    @Test
    void spatialSwapDoesNotCountAMergeThatIsStillBlockedByCryo() {
        TestEntity entity = newEntity();
        byte[] board = {1, 2, 3, 4, 2, 3, 4, 5, 3, 4, 5, 6, 4, 5, 6, 1};
        System.arraycopy(board, 0, entity.getGrid(), 0, board.length);
        entity.getCatalysts().setItem(0, new ItemStack(Items.PACKED_ICE));
        entity.getCatalysts().setItem(1, new ItemStack(Items.ENDER_PEARL));
        assertTrue(entity.lockTile(0));
        assertTrue(entity.selectSwapTile(1));
        assertTrue(entity.selectSwapTile(15));
        assertTrue(entity.isGameOver());
        assertTrue(entity.lockTile(0));
        assertFalse(entity.isGameOver());
    }

    @Test
    void gameOverRescueIsSharedByBothCatalystsAndSurvivesReloadUntilReset() {
        TestEntity entity = newEntity();
        makeGameOver(entity);
        entity.getCatalysts().setItem(0, new ItemStack(Items.ENDER_PEARL, 3));
        entity.getCatalysts().setItem(1, new ItemStack(Items.CHORUS_FRUIT, 3));
        assertTrue(entity.selectSwapTile(0));
        assertTrue(entity.selectSwapTile(1));
        assertFalse(entity.isGameOver());
        assertEquals(2, entity.getCatalysts().getItem(0).getCount());

        makeGameOver(entity);
        byte[] before = entity.getGrid().clone();
        assertFalse(entity.selectSwapTile(0), "A second Game Over in the same round cannot be rescued");
        assertArrayEquals(before, entity.getGrid());
        assertEquals(2, entity.getCatalysts().getItem(0).getCount());
        AlchemyMatrixMenu menu = new AlchemyMatrixMenu(1, new Inventory(null), entity, entity.data());
        assertFalse(menu.hasModifier(AlchemyMatrixBlockEntity.SPATIAL), "The client must stop offering a spent rescue");

        TestEntity loaded = newEntity();
        loaded.load(entity.save());
        loaded.getCatalysts().removeItem(0, 2);
        assertFalse(loaded.selectSwapTile(0), "Reloading or switching to chorus fruit cannot restore the rescue");
        assertEquals(3, loaded.getCatalysts().getItem(1).getCount());
        loaded.resetGrid();
        makeGameOver(loaded);
        assertTrue(loaded.selectSwapTile(0));
        assertTrue(loaded.selectSwapTile(1));
        assertFalse(loaded.isGameOver());
        assertEquals(2, loaded.getCatalysts().getItem(1).getCount());
    }

    @Test
    void normalSwapsAndCancelledOrInvalidSelectionsDoNotSpendTheGameOverRescue() {
        TestEntity entity = newEntity();
        entity.getCatalysts().setItem(0, new ItemStack(Items.ENDER_PEARL, 4));
        assertTrue(entity.selectSwapTile(0));
        assertTrue(entity.selectSwapTile(1));
        assertTrue(entity.selectSwapTile(0));
        assertTrue(entity.selectSwapTile(1));
        assertEquals(2, entity.getCatalysts().getItem(0).getCount());
        makeGameOver(entity);
        assertTrue(entity.selectSwapTile(0));
        assertTrue(entity.selectSwapTile(0), "Cancelling the first selection costs nothing");
        assertTrue(entity.selectSwapTile(0));
        assertFalse(entity.selectSwapTile(2), "Equal tiers are not a completed swap");
        assertEquals(2, entity.getCatalysts().getItem(0).getCount());
        assertTrue(entity.selectSwapTile(1));
        assertFalse(entity.isGameOver());
        assertEquals(1, entity.getCatalysts().getItem(0).getCount());
    }

    @Test
    void aRescueThatLeavesNoValidMovesStillSpendsTheOnlyAttempt() {
        TestEntity entity = newEntity();
        CompoundTag tag = entity.save();
        tag.putByteArray("Grid", new byte[]{1, 2, 3, 4, 2, 3, 4, 1, 3, 4, 1, 2, 4, 1, 2, 3});
        tag.putBoolean("GameOver", true);
        entity.load(tag);
        entity.getCatalysts().setItem(0, new ItemStack(Items.ENDER_PEARL, 2));
        assertTrue(entity.selectSwapTile(0));
        assertTrue(entity.selectSwapTile(15));
        assertTrue(entity.isGameOver());
        assertEquals(1, entity.getCatalysts().getItem(0).getCount());
        assertFalse(entity.selectSwapTile(0), "The rescue is an attempt, not a guarantee of recovery");
        assertEquals(1, entity.getCatalysts().getItem(0).getCount());
    }

    private static void makeGameOver(TestEntity entity) {
        CompoundTag tag = entity.save();
        tag.putByteArray("Grid", new byte[]{1, 2, 1, 2, 2, 1, 2, 1, 1, 2, 1, 2, 2, 1, 2, 1});
        tag.putBoolean("GameOver", true);
        entity.load(tag);
    }

    @Test
    void catalystsAndLockSurviveSaveWhileOldSavesAndResetClearModifierState() {
        TestEntity entity = newEntity();
        entity.getCatalysts().setItem(0, new ItemStack(Items.PACKED_ICE, 3));
        entity.getCatalysts().setItem(1, new ItemStack(Items.ENDER_PEARL, 4));
        assertTrue(entity.lockTile(0));
        TestEntity loaded = newEntity();
        loaded.load(entity.save());
        assertEquals(2, loaded.getCatalysts().getItem(0).getCount());
        assertEquals(4, loaded.getCatalysts().getItem(1).getCount());
        assertEquals(0, loaded.data().get(24));
        assertEquals(3, loaded.data().get(25));
        loaded.resetGrid();
        assertEquals(-1, loaded.data().get(24));
        assertEquals(4, loaded.getCatalysts().getItem(1).getCount(), "Reset retains unused catalysts");
        loaded.load(new CompoundTag());
        assertTrue(loaded.getCatalysts().isEmpty());
        assertEquals(-1, loaded.data().get(24));
    }

    @Test
    void menuShiftClickUsesCatalystsWithoutChangingExistingInventoryIndices() {
        TestEntity entity = newEntity();
        Inventory inventory = new Inventory(null);
        inventory.setItem(9, new ItemStack(Items.BLAZE_POWDER, 8));
        AlchemyMatrixMenu menu = new AlchemyMatrixMenu(1, inventory, entity, entity.data());
        assertTrue(menu.getSlot(1).getItem().is(Items.BLAZE_POWDER));
        assertFalse(menu.quickMoveStack(null, 1).isEmpty());
        assertTrue(inventory.getItem(9).isEmpty());
        assertEquals(8, entity.getCatalysts().getItem(0).getCount());
        assertTrue(menu.hasModifier(AlchemyMatrixBlockEntity.THERMAL));
        assertFalse(menu.quickMoveStack(null, 37).isEmpty());
        assertTrue(entity.getCatalysts().isEmpty());
        assertFalse(menu.hasModifier(AlchemyMatrixBlockEntity.THERMAL));
        inventory.setItem(10, new ItemStack(Items.DIAMOND));
        assertFalse(menu.quickMoveStack(null, 2).isEmpty());
        assertTrue(menu.getSlot(28).getItem().is(Items.DIAMOND), "Non-catalysts still transfer to the hotbar");
        entity.getCatalysts().setItem(0, new ItemStack(Items.PACKED_ICE));
        entity.getCatalysts().setItem(1, new ItemStack(Items.ENDER_PEARL));
        assertTrue(menu.hasModifier(AlchemyMatrixBlockEntity.CRYO | AlchemyMatrixBlockEntity.SPATIAL));
        assertTrue(entity.lockTile(0));
        assertEquals(0, menu.getLockedCell());
        assertEquals(3, menu.getLockedSlides());
        assertFalse(menu.hasModifier(AlchemyMatrixBlockEntity.CRYO));
        assertTrue(entity.selectSwapTile(1));
        assertEquals(1, menu.getSelectedSwapCell());
        entity.getCatalysts().removeItem(1, 1);
        assertEquals(-1, menu.getSelectedSwapCell());
        assertFalse(menu.hasModifier(AlchemyMatrixBlockEntity.SPATIAL));
        assertFalse(menu.getSlot(37).mayPlace(new ItemStack(Items.DIAMOND)));
        assertFalse(menu.clickMenuButton(null, -1));
        assertFalse(menu.clickMenuButton(null, 32));
        assertEquals(27, entity.data().getCount());
    }

    private static TestEntity newEntity() {
        TestEntity entity = new TestEntity();
        entity.getGrid()[0] = 1;
        entity.getGrid()[1] = 2;
        entity.getGrid()[5] = 3;
        entity.getEnergyStorage().setEnergy(10_000);
        entity.setStarterStack(new ItemStack(Items.COBBLESTONE));
        return entity;
    }

    private static class TestEntity extends AlchemyMatrixBlockEntity {
        TestEntity() { super(BlockPos.ZERO, Blocks.FURNACE.defaultBlockState()); }
        @Override public Optional<RecipeHolder<EvolutionTreeRecipe>> getActiveRecipe() { return Optional.of(recipe); }
        @Override public void setChanged() { }
        ContainerData data() { return dataAccess; }
        CompoundTag save() { CompoundTag tag = new CompoundTag(); saveAdditional(tag, registries); return tag; }
        void load(CompoundTag tag) { loadAdditional(tag, registries); }
    }
}
