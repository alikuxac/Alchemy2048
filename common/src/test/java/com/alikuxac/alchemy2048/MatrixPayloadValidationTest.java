package com.alikuxac.alchemy2048;

import com.alikuxac.alchemy2048.block.entity.AlchemyMatrixBlockEntity;
import com.alikuxac.alchemy2048.config.ServerConfig;
import com.alikuxac.alchemy2048.core.Direction2048;
import com.alikuxac.alchemy2048.menu.AlchemyMatrixMenu;
import com.alikuxac.alchemy2048.network.ClaimPayload;
import com.alikuxac.alchemy2048.network.MatrixPayloadHandlers;
import com.alikuxac.alchemy2048.network.MoveGridPayload;
import com.alikuxac.alchemy2048.network.SelectPresetPayload;
import com.alikuxac.alchemy2048.recipe.EvolutionTreeRecipe;
import com.alikuxac.alchemy2048.recipe.ModRecipeTypes;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sun.misc.Unsafe;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

class MatrixPayloadValidationTest {
    private static Unsafe allocator;
    private static HolderLookup.Provider registries;
    private static RecipeHolder<EvolutionTreeRecipe> recipe;
    private static Supplier<BlockEntityType<AlchemyMatrixBlockEntity>> previousType;
    private static Supplier<MenuType<AlchemyMatrixMenu>> previousMenuType;
    private static Supplier<RecipeType<EvolutionTreeRecipe>> previousRecipeType;
    private TestLevel level;
    private TestEntity entity;
    private TestPlayer player;
    private AlchemyMatrixMenu menu;

    @BeforeAll
    @SuppressWarnings("unchecked")
    static void bootstrap() throws ReflectiveOperationException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        var field = Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        allocator = (Unsafe) field.get(null);
        previousType = AlchemyMatrixBlockEntity.TYPE;
        previousMenuType = AlchemyMatrixMenu.TYPE;
        previousRecipeType = ModRecipeTypes.EVOLUTION_TREE_TYPE;
        AlchemyMatrixBlockEntity.TYPE = () -> (BlockEntityType<AlchemyMatrixBlockEntity>) (BlockEntityType<?>) BlockEntityType.FURNACE;
        AlchemyMatrixMenu.TYPE = () -> (MenuType<AlchemyMatrixMenu>) (MenuType<?>) MenuType.GENERIC_9x3;
        RecipeType<EvolutionTreeRecipe> type = ModRecipeTypes.createType();
        ModRecipeTypes.EVOLUTION_TREE_TYPE = () -> type;
        recipe = new RecipeHolder<>(ResourceLocation.parse("alchemy2048:validation"), new EvolutionTreeRecipe(
                Ingredient.of(Items.COBBLESTONE), List.of("cobblestone", "stone", "smooth_stone", "deepslate",
                "iron_ingot", "gold_ingot", "redstone", "lapis_lazuli", "diamond", "emerald", "netherite_ingot")
                .stream().map(id -> ResourceLocation.parse("minecraft:" + id)).toList()));
    }

    @AfterAll
    static void restoreTypes() {
        AlchemyMatrixBlockEntity.TYPE = previousType;
        AlchemyMatrixMenu.TYPE = previousMenuType;
        ModRecipeTypes.EVOLUTION_TREE_TYPE = previousRecipeType;
        ServerConfig.resetForTests();
    }

    @BeforeEach
    void setup() throws ReflectiveOperationException {
        ServerConfig.resetForTests();
        // Only world identity, recipes, time and player state are needed by these server actions.
        level = (TestLevel) allocator.allocateInstance(TestLevel.class);
        level.recipes = new RecipeManager(registries);
        level.recipes.replaceRecipes(List.of(recipe));
        entity = new TestEntity();
        entity.getGrid()[0] = 1;
        entity.getGrid()[1] = 2;
        entity.getGrid()[5] = 3;
        entity.setStarterStack(new ItemStack(Items.COBBLESTONE));
        entity.getEnergyStorage().setEnergy(10_000);
        entity.getAutomationInventory().insertOutput(new ItemStack(Items.DIAMOND), false);
        entity.setLevel(level);
        level.entity = entity;
        player = (TestPlayer) allocator.allocateInstance(TestPlayer.class);
        player.world = level;
        player.alive = true;
        player.id = UUID.randomUUID();
        player.abilities = new Abilities();
        player.inventory = new Inventory(player);
        player.inventory.setItem(0, new ItemStack(Items.COBBLESTONE, 8));
        var inventoryMenu = Player.class.getDeclaredField("inventoryMenu");
        inventoryMenu.setAccessible(true);
        inventoryMenu.set(player, new InventoryMenu(player.inventory, true, player));
        menu = new AlchemyMatrixMenu(1, player.inventory, entity, entity.dataAccessForTest());
        player.containerMenu = menu;
    }

    @Test
    void invalidPlayersMenusAndPositionsCannotMoveClaimResetStartOrUseCatalysts() throws ReflectiveOperationException {
        for (boolean empty : List.of(false, true)) {
            for (int invalid = 0; invalid < 8; invalid++) {
                setup();
                if (empty) Arrays.fill(entity.getGrid(), (byte) 0);
                entity.getCatalysts().setItem(0, new ItemStack(Items.PACKED_ICE));
                entity.getCatalysts().setItem(1, new ItemStack(Items.ENDER_PEARL));
                switch (invalid) {
                    case 0 -> player.distance = 65;
                    case 1 -> player.alive = false;
                    case 2 -> player.spectator = true;
                    case 3 -> player.world = (TestLevel) allocator.allocateInstance(TestLevel.class);
                    case 4 -> entity.setRemoved();
                    case 5 -> level.entity = null;
                    case 6 -> player.containerMenu = player.inventoryMenu;
                    case 7 -> {
                        TestPlayer other = (TestPlayer) allocator.allocateInstance(TestPlayer.class);
                        other.id = UUID.randomUUID();
                        other.alive = true;
                        level.occupant = other;
                        assertTrue(entity.canPlayerAccess(other));
                    }
                }
                assertUnchanged(() -> {
                    MatrixPayloadHandlers.move(new MoveGridPayload((byte) 3), player);
                    MatrixPayloadHandlers.claim(new ClaimPayload(ClaimPayload.MODE_HIGHEST), player);
                    MatrixPayloadHandlers.claim(new ClaimPayload(ClaimPayload.MODE_ALL), player);
                    MatrixPayloadHandlers.selectPreset(new SelectPresetPayload(recipe.id(), 0), player);
                    assertFalse(menu.clickMenuButton(player, 0));
                    assertFalse(menu.clickMenuButton(player, 16));
                    assertFalse(entity.applyMove(Direction2048.DOWN, player));
                    entity.claimHighest(player);
                    assertFalse(entity.claimAll(player));
                });
            }
        }
    }

    @Test
    void malformedPayloadsAndInvalidCatalystTargetsDoNotMutateState() {
        Arrays.fill(entity.getGrid(), (byte) 0);
        assertUnchanged(() -> {
            MatrixPayloadHandlers.move(new MoveGridPayload((byte) 1), null);
            MatrixPayloadHandlers.claim(new ClaimPayload(ClaimPayload.MODE_ALL), null);
            MatrixPayloadHandlers.selectPreset(new SelectPresetPayload(recipe.id(), 0), null);
            for (byte value : new byte[]{-1, 4, 127}) {
                MatrixPayloadHandlers.move(new MoveGridPayload(value), player);
                MatrixPayloadHandlers.claim(new ClaimPayload(value == -1 ? value : (byte) (value + 2)), player);
            }
            MatrixPayloadHandlers.selectPreset(new SelectPresetPayload(recipe.id(), -2), player);
            MatrixPayloadHandlers.selectPreset(new SelectPresetPayload(recipe.id(), 36), player);
            assertFalse(menu.clickMenuButton(player, -1));
            assertFalse(menu.clickMenuButton(player, 32));
            assertFalse(entity.lockTile(15));
            assertFalse(entity.selectSwapTile(15));
        });
    }

    @Test
    void missingRecipesResourcesAndBlockedMovesDoNotCommitRecipeRemaps() {
        CompoundTag tag = entity.save();
        tag.putByteArray("Grid", new byte[]{2});
        ListTag ladder = new ListTag();
        ladder.add(StringTag.valueOf("minecraft:cobblestone"));
        ladder.add(StringTag.valueOf("removed:item"));
        tag.put("Ladder", ladder);
        entity.load(tag);
        assertUnchanged(() -> {
            MatrixPayloadHandlers.move(new MoveGridPayload((byte) 0), player);
            assertFalse(entity.lockTile(0));
            assertFalse(entity.selectSwapTile(0));
        });
        player.inventory.clearContent();
        assertUnchanged(() -> MatrixPayloadHandlers.move(new MoveGridPayload((byte) 1), player));
        player.inventory.setItem(0, new ItemStack(Items.COBBLESTONE, 8));
        entity.getEnergyStorage().setEnergy(0);
        assertUnchanged(() -> MatrixPayloadHandlers.move(new MoveGridPayload((byte) 1), player));
        level.recipes.replaceRecipes(List.of());
        assertUnchanged(() -> {
            MatrixPayloadHandlers.claim(new ClaimPayload(ClaimPayload.MODE_ALL), player);
            MatrixPayloadHandlers.claim(new ClaimPayload(ClaimPayload.MODE_HIGHEST), player);
        });
    }

    @Test
    void invalidPresetOrMissingStarterOrEnergyCannotStartAGame() {
        Arrays.fill(entity.getGrid(), (byte) 0);
        assertUnchanged(() -> MatrixPayloadHandlers.selectPreset(
                new SelectPresetPayload(ResourceLocation.parse("alchemy2048:missing"), 0), player));
        var invalid = new RecipeHolder<>(ResourceLocation.parse("alchemy2048:invalid"),
                new EvolutionTreeRecipe(Ingredient.of(Items.COBBLESTONE), List.of(ResourceLocation.parse("minecraft:stone"))));
        level.recipes.replaceRecipes(List.of(invalid));
        assertUnchanged(() -> MatrixPayloadHandlers.selectPreset(new SelectPresetPayload(invalid.id(), 0), player));
        level.recipes.replaceRecipes(List.of(recipe));
        player.inventory.clearContent();
        assertUnchanged(() -> MatrixPayloadHandlers.selectPreset(new SelectPresetPayload(recipe.id(), 0), player));
        player.inventory.setItem(0, new ItemStack(Items.COBBLESTONE, 8));
        entity.getEnergyStorage().setEnergy(0);
        assertUnchanged(() -> MatrixPayloadHandlers.selectPreset(new SelectPresetPayload(recipe.id(), 0), player));
    }

    @Test
    void validRequestsStillStartAndMoveWithTheExistingInventoryFallback() {
        player.distance = 64;
        Arrays.fill(entity.getGrid(), (byte) 0);
        MatrixPayloadHandlers.selectPreset(new SelectPresetPayload(recipe.id(), 12), player);
        assertFalse(entity.isGridEmpty());
        assertEquals(7, player.inventory.getItem(0).getCount());
        int energy = entity.getEnergyStorage().getEnergyStored();
        Arrays.fill(entity.getGrid(), (byte) 0);
        entity.getGrid()[0] = 1;
        MatrixPayloadHandlers.move(new MoveGridPayload((byte) 1), player);
        assertTrue(entity.getEnergyStorage().getEnergyStored() < energy);
        assertEquals(6, player.inventory.getItem(0).getCount());
        assertUnchanged(() -> MatrixPayloadHandlers.move(new MoveGridPayload((byte) 0), player));
    }

    private void assertUnchanged(Runnable action) {
        CompoundTag before = entity.save();
        List<ItemStack> inventory = player.inventory.items.stream().map(ItemStack::copy).toList();
        action.run();
        assertEquals(before, entity.save(), "Board, output, catalysts and FE must be unchanged");
        for (int i = 0; i < inventory.size(); i++) {
            assertTrue(ItemStack.matches(inventory.get(i), player.inventory.getItem(i)), "Inventory slot " + i);
        }
    }

    private static class TestEntity extends AlchemyMatrixBlockEntity {
        TestEntity() { super(BlockPos.ZERO, Blocks.FURNACE.defaultBlockState()); }
        @Override public void setChanged() { }
        net.minecraft.world.inventory.ContainerData dataAccessForTest() { return dataAccess; }
        CompoundTag save() { CompoundTag tag = new CompoundTag(); saveAdditional(tag, registries); return tag; }
        void load(CompoundTag tag) { loadAdditional(tag, registries); }
    }

    private static class TestLevel extends ServerLevel {
        TestEntity entity;
        TestPlayer occupant;
        RecipeManager recipes;
        private TestLevel() { super(null, null, null, null, null, null, null, false, 0, List.of(), false, null); }
        @Override public BlockEntity getBlockEntity(BlockPos pos) { return entity; }
        @Override public RecipeManager getRecipeManager() { return recipes; }
        @Override public long getGameTime() { return 0; }
        @Override public ServerPlayer getPlayerByUUID(UUID id) { return occupant; }
        @Override public void playSound(Player player, BlockPos pos, SoundEvent sound, SoundSource source, float volume, float pitch) { }
    }

    private static class TestPlayer extends ServerPlayer {
        TestLevel world;
        Inventory inventory;
        Abilities abilities;
        UUID id;
        boolean alive;
        boolean spectator;
        double distance;
        private TestPlayer() { super(null, null, null, ClientInformation.createDefault()); }
        @Override public Level level() { return world; }
        @Override public boolean isAlive() { return alive; }
        @Override public boolean isSpectator() { return spectator; }
        @Override public double distanceToSqr(double x, double y, double z) { return distance; }
        @Override public UUID getUUID() { return id; }
        @Override public Inventory getInventory() { return inventory; }
        @Override public Abilities getAbilities() { return abilities; }
        @Override public void displayClientMessage(Component message, boolean overlay) { }
    }
}
