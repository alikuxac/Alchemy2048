package com.alikuxac.alchemy2048.block.entity;

import com.alikuxac.alchemy2048.block.AlchemyMatrixBlock;
import com.alikuxac.alchemy2048.config.ServerConfig;
import com.alikuxac.alchemy2048.core.Direction2048;
import com.alikuxac.alchemy2048.core.EnergyLogic;
import com.alikuxac.alchemy2048.core.Grid2048Logic;
import com.alikuxac.alchemy2048.core.MatrixRedstoneControl;
import com.alikuxac.alchemy2048.menu.AlchemyMatrixMenu;
import com.alikuxac.alchemy2048.recipe.EvolutionTreeRecipe;
import com.alikuxac.alchemy2048.recipe.ModRecipeTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class AlchemyMatrixBlockEntity extends BlockEntity implements MenuProvider {
    public static final int DATA_COUNT = 27;
    public static final int THERMAL = 1;
    public static final int CRYO = 2;
    public static final int SPATIAL = 4;
    public static Supplier<BlockEntityType<AlchemyMatrixBlockEntity>> TYPE;

    public static BiFunction<BlockPos, BlockState, AlchemyMatrixBlockEntity> FACTORY = AlchemyMatrixBlockEntity::new;
    public static Consumer<AlchemyMatrixBlockEntity> CLIENT_TICK = blockEntity -> {};

    private final byte[] grid = new byte[Grid2048Logic.CELL_COUNT];
    private final SimpleContainer catalysts = new SimpleContainer(2);
    private final AutomationInventory automationInventory = new AutomationInventory();
    private int lockedCell = -1;
    private int lockedSlides = 0;
    private int selectedSwapCell = -1;
    private final List<ResourceLocation> savedLadder = new ArrayList<>();
    private ItemStack starterStack = ItemStack.EMPTY;
    private ItemStack displayStack = ItemStack.EMPTY;
    private int score = 0;
    private boolean gameOver = false;
    private boolean gameOverRescueUsed = false;
    private boolean safeEjectMode = false;
    @Nullable
    private UUID activePlayerUUID = null;
    @Nullable
    private UUID boardOwnerUUID = null;
    private final Map<UUID, Integer> playerMoves = new HashMap<>();
    private final Random random = new Random();
    private boolean isInitializing = false;
    private MatrixRedstoneControl redstoneControl = new MatrixRedstoneControl();
    private long lastSuccessfulMoveTick = Long.MIN_VALUE;
    private boolean automationControlled;
    private boolean pendingAutomationHarvest;

    private final AlchemyEnergyStorage energyStorage = new AlchemyEnergyStorage(
            EnergyLogic::getCapacity,
            EnergyLogic::getMaxReceive,
            this::onEnergyChanged
    );

    protected final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            if (index >= 0 && index < Grid2048Logic.CELL_COUNT) {
                return grid[index];
            } else if (index == 16) {
                return score;
            } else if (index == 17) {
                return gameOver ? 1 : 0;
            } else if (index == 18) {
                return energyStorage.getEnergyStored() & 0xFFFF;
            } else if (index == 19) {
                return (energyStorage.getEnergyStored() >> 16) & 0xFFFF;
            } else if (index == 20) {
                return energyStorage.getMaxEnergyStored() & 0xFFFF;
            } else if (index == 21) {
                return (energyStorage.getMaxEnergyStored() >> 16) & 0xFFFF;
            } else if (index == 22) {
                return EnergyLogic.calculateMoveCost(Grid2048Logic.getMaxTier(grid));
            } else if (index == 23) {
                return getModifierFlags();
            } else if (index == 24) {
                return lockedCell;
            } else if (index == 25) {
                return lockedSlides;
            } else if (index == 26) {
                return selectedSwapCell;
            }
            return 0;
        }

        @Override
        public void set(int index, int value) {
            if (index >= 0 && index < Grid2048Logic.CELL_COUNT) {
                grid[index] = (byte) value;
            } else if (index == 16) {
                score = value;
            } else if (index == 17) {
                gameOver = (value != 0);
            }
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public AlchemyMatrixBlockEntity(BlockPos pos, BlockState blockState) {
        super(TYPE.get(), pos, blockState);
        catalysts.addListener(container -> {
            selectedSwapCell = -1;
            setChanged();
        });
    }

    public SimpleContainer getCatalysts() {
        return catalysts;
    }

    public static boolean isCatalyst(ItemStack stack) {
        return stack.is(Items.BLAZE_POWDER) || stack.is(Items.PACKED_ICE)
                || stack.is(Items.ENDER_PEARL) || stack.is(Items.CHORUS_FRUIT);
    }

    private int findCatalyst(int modifier) {
        for (int i = 0; i < catalysts.getContainerSize(); i++) {
            ItemStack stack = catalysts.getItem(i);
            boolean matches = switch (modifier) {
                case THERMAL -> stack.is(Items.BLAZE_POWDER);
                case CRYO -> stack.is(Items.PACKED_ICE);
                case SPATIAL -> stack.is(Items.ENDER_PEARL) || stack.is(Items.CHORUS_FRUIT);
                default -> false;
            };
            if (matches) return i;
        }
        return -1;
    }

    private int getModifierFlags() {
        return (findCatalyst(THERMAL) >= 0 ? THERMAL : 0)
                | (findCatalyst(CRYO) >= 0 ? CRYO : 0)
                | (findCatalyst(SPATIAL) >= 0 && (!gameOver || !gameOverRescueUsed) ? SPATIAL : 0);
    }

    public boolean lockTile(int cell) {
        if (cell < 0 || cell >= grid.length) return false;
        byte[] preview = previewGrid();
        if (preview == null || preview[cell] == 0) return false;
        int nextLock = Arrays.equals(grid, preview) ? lockedCell : -1;
        int slot = findCatalyst(CRYO);
        if (nextLock != cell && (nextLock >= 0 || slot < 0)) return false;
        migrateGridIfNeeded();
        if (lockedCell == cell) {
            clearBoardModifiers();
            updateGameOver();
            setChanged();
            return true;
        }
        catalysts.removeItem(slot, 1);
        lockedCell = cell;
        lockedSlides = 3;
        updateGameOver();
        setChanged();
        return true;
    }

    public boolean selectSwapTile(int cell) {
        int slot = findCatalyst(SPATIAL);
        if (slot < 0 || cell < 0 || cell >= grid.length) return false;
        byte[] preview = previewGrid();
        if (preview == null) return false;
        boolean remapped = !Arrays.equals(grid, preview);
        int nextLock = remapped ? -1 : lockedCell;
        int selection = remapped ? -1 : selectedSwapCell;
        if ((!Grid2048Logic.canMove(preview, nextLock) && gameOverRescueUsed)
                || preview[cell] == 0 || cell == nextLock
                || (selection >= 0 && selection != cell && preview[selection] == preview[cell])) return false;
        migrateGridIfNeeded();
        if (selectedSwapCell == cell) {
            selectedSwapCell = -1;
        } else if (selectedSwapCell < 0) {
            selectedSwapCell = cell;
        } else {
            int from = selectedSwapCell;
            gameOverRescueUsed |= gameOver;
            byte tier = grid[from];
            grid[from] = grid[cell];
            grid[cell] = tier;
            catalysts.removeItem(slot, 1);
            selectedSwapCell = -1;
            score = Grid2048Logic.calculateScore(grid);
            updateGameOver();
        }
        setChanged();
        return true;
    }

    private void clearBoardModifiers() {
        lockedCell = -1;
        lockedSlides = 0;
        selectedSwapCell = -1;
    }

    private void updateGameOver() {
        gameOver = !isGridEmpty() && !Grid2048Logic.canMove(grid, lockedCell);
    }

    private byte[] previewGrid() {
        if (level != null && level.isClientSide) return null;
        Optional<RecipeHolder<EvolutionTreeRecipe>> match = getActiveRecipe();
        if (starterStack.isEmpty() || match.isEmpty() || !match.get().value().isValid()) return null;
        byte[] preview = grid.clone();
        if (level != null) EvolutionTreeRecipe.remapGrid(preview, savedLadder, match.get().value());
        return preview;
    }

    private boolean canUseMenu(Player player) {
        return player.containerMenu instanceof AlchemyMatrixMenu menu
                && menu.getBlockEntity() == this && menu.stillValid(player);
    }

    private void spawnTile() {
        int slot = findCatalyst(THERMAL);
        int cost = EnergyLogic.getBaseCost();
        boolean thermal = slot >= 0 && energyStorage.getEnergyStored() >= cost;
        if (Grid2048Logic.spawnRandomTile(grid, random, thermal) >= 0 && thermal) {
            energyStorage.consume(cost);
            catalysts.removeItem(slot, 1);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AlchemyMatrixBlockEntity blockEntity) {
        blockEntity.tickAutomation(level, pos);
        boolean displayChanged = blockEntity.updateDisplayStack();
        boolean lit = !blockEntity.isGridEmpty();
        if (state.getValue(AlchemyMatrixBlock.LIT) != lit) {
            level.setBlock(pos, state.setValue(AlchemyMatrixBlock.LIT, lit), Block.UPDATE_ALL);
        } else if (displayChanged) {
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, AlchemyMatrixBlockEntity blockEntity) {
        CLIENT_TICK.accept(blockEntity);
    }

    public ItemStack getDisplayStack() {
        return displayStack;
    }

    private boolean updateDisplayStack() {
        int tier = Grid2048Logic.getMaxTier(grid);
        Item item = null;
        if (tier > 0 && tier <= savedLadder.size()) {
            ResourceLocation id = savedLadder.get(tier - 1);
            if (BuiltInRegistries.ITEM.containsKey(id)) {
                item = BuiltInRegistries.ITEM.get(id);
            }
        }
        if (item == null || item == Items.AIR) {
            if (displayStack.isEmpty()) return false;
            displayStack = ItemStack.EMPTY;
        } else {
            if (displayStack.is(item)) return false;
            displayStack = new ItemStack(item);
        }
        return true;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.put("DisplayItem", displayStack.saveOptional(registries));
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void onEnergyChanged() {
        setChanged();
        if (this.level != null && !this.level.isClientSide && !starterStack.isEmpty() && isGridEmpty() && !isInitializing) {
            initGridIfMatchingRecipe();
        }
    }

    public AlchemyEnergyStorage getEnergyStorage() {
        return energyStorage;
    }

    public AutomationInventory getAutomationInventory() { return automationInventory; }

    public ItemStack insertAutomationInput(ItemStack stack, boolean simulate) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        Optional<RecipeHolder<EvolutionTreeRecipe>> recipe = findRecipeFor(stack);
        if (recipe.isEmpty() || (!starterStack.isEmpty() && !recipe.get().value().starter().test(starterStack))) return stack.copy();
        ItemStack existing = automationInventory.getInput();
        if (!existing.isEmpty() && !ItemStack.isSameItemSameComponents(existing, stack)) return stack.copy();
        int room = existing.isEmpty() ? stack.getMaxStackSize() : existing.getMaxStackSize() - existing.getCount();
        int amount = Math.min(room, stack.getCount());
        if (amount <= 0) return stack.copy();
        if (!simulate) {
            automationInventory.setInput(existing.isEmpty()
                    ? stack.copyWithCount(amount) : existing.copyWithCount(existing.getCount() + amount));
            setChanged();
        }
        return stack.copyWithCount(stack.getCount() - amount);
    }

    public ItemStack extractAutomationOutput(int slot, int amount, boolean simulate) {
        ItemStack extracted = automationInventory.extractOutput(slot, amount, simulate);
        if (!simulate && !extracted.isEmpty()) setChanged();
        return extracted;
    }

    private boolean hasOpenMenu(ServerLevel level) {
        if (activePlayerUUID == null) return false;
        Player player = level.getPlayerByUUID(activePlayerUUID);
        if (player == null || !player.isAlive()
                || player.distanceToSqr(worldPosition.getX() + .5, worldPosition.getY() + .5, worldPosition.getZ() + .5)
                > ServerConfig.mutexDistanceBlocks * ServerConfig.mutexDistanceBlocks) {
            activePlayerUUID = null;
            return false;
        }
        return player.containerMenu instanceof AlchemyMatrixMenu menu && menu.getBlockEntity() == this;
    }

    private void tickAutomation(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        int risingEdges = redstoneControl.update(MatrixRedstoneControl.readSignals(level, pos));

        boolean menuOpen = hasOpenMenu(serverLevel);
        if (pendingAutomationHarvest && !menuOpen) {
            if (harvestToOutput()) pendingAutomationHarvest = false;
        }
        if (menuOpen) return;

        if (isGridEmpty() && !automationInventory.getInput().isEmpty()) startAutomatedGame();
        if (gameOver && automationControlled) {
            if (harvestToOutput()) automationControlled = false;
            return;
        }
        if (risingEdges == 0 || isGridEmpty()) return;

        Direction2048[] directions = {Direction2048.UP, Direction2048.DOWN, Direction2048.LEFT, Direction2048.RIGHT};
        for (int i = 0; i < directions.length; i++) {
            if ((risingEdges & (1 << i)) != 0 && applyMove(directions[i], null, true)) break;
        }
    }

    private void startAutomatedGame() {
        ItemStack input = automationInventory.getInput();
        if (input.isEmpty() || this.level == null || energyStorage.getEnergyStored() < EnergyLogic.getBaseCost()) return;
        starterStack = input.copyWithCount(1);
        initGridIfMatchingRecipe();
        if (!isGridEmpty()) {
            input.shrink(1);
            automationInventory.setInput(input);
            automationControlled = true;
            setChanged();
        } else {
            starterStack = ItemStack.EMPTY;
        }
    }

    private boolean harvestToOutput() {
        if (level == null || level.isClientSide || isGridEmpty() || safeEjectMode) return false;
        migrateGridIfNeeded();
        if (safeEjectMode) return false;
        Optional<RecipeHolder<EvolutionTreeRecipe>> match = getActiveRecipe();
        EvolutionTreeRecipe recipe = match.map(RecipeHolder::value).orElse(null);
        int winTier = Math.min((int) Grid2048Logic.WIN_TIER,
                recipe != null ? recipe.activeLadder().size() : Grid2048Logic.WIN_TIER);
        boolean applyGachaFail = Grid2048Logic.getMaxTier(grid) < winTier;
        List<ItemStack> rewards = new ArrayList<>(grid.length);
        for (byte tier : grid) {
            if (tier <= 0) {
                rewards.add(ItemStack.EMPTY);
                continue;
            }
            ItemStack reward = recipe != null ? recipe.getItemStackForTier(tier) : ItemStack.EMPTY;
            if (reward.isEmpty() && tier - 1 < savedLadder.size()) {
                ResourceLocation id = savedLadder.get(tier - 1);
                if (BuiltInRegistries.ITEM.containsKey(id)) reward = new ItemStack(BuiltInRegistries.ITEM.get(id));
            }
            if (reward.isEmpty()) return false;
            rewards.add(reward);
        }
        if (!automationInventory.canFitAll(rewards)) return false;
        for (int i = 0; i < grid.length; i++) {
            if (grid[i] == 0) continue;
            if (applyGachaFail && random.nextDouble() < ServerConfig.gachaFailRate) {
                grid[i] = 0;
                continue;
            }
            ItemStack reward = rewards.get(i);
            automationInventory.insertOutput(reward, false);
            grid[i] = 0;
        }
        score = 0;
        gameOver = false;
        safeEjectMode = false;
        starterStack = ItemStack.EMPTY;
        savedLadder.clear();
        gameOverRescueUsed = false;
        clearBoardModifiers();
        setChanged();
        return true;
    }

    public byte[] getGrid() {
        return grid;
    }

    public int getScore() {
        return score;
    }

    public boolean isGameOver() {
        return gameOver;
    }

    public ItemStack getStarterStack() {
        return starterStack;
    }

    public void setStarterStack(ItemStack stack) {
        this.starterStack = stack.copy();
        setChanged();

        if (this.level != null && !this.level.isClientSide) {
            if (!starterStack.isEmpty()) {
                if (isGridEmpty()) {
                    initGridIfMatchingRecipe();
                } else {
                    migrateGridIfNeeded();
                }
            }
        }
    }

    public boolean isGridEmpty() {
        for (byte b : grid) {
            if (b != 0) return false;
        }
        return true;
    }

    public boolean isSafeEjectMode() {
        return safeEjectMode;
    }

    public boolean canPlayerAccess(Player player) {
        if (player == null) return false;
        if (activePlayerUUID == null || activePlayerUUID.equals(player.getUUID())) {
            this.activePlayerUUID = player.getUUID();
            return true;
        }
        if (this.level instanceof ServerLevel serverLevel) {
            Player existing = serverLevel.getPlayerByUUID(activePlayerUUID);
            double maxDistSq = ServerConfig.mutexDistanceBlocks * ServerConfig.mutexDistanceBlocks;
            if (existing == null || !existing.isAlive() || existing.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5) > maxDistSq) {
                this.activePlayerUUID = player.getUUID();
                return true;
            }
        }
        return false;
    }

    public void onPlayerClosedMenu(Player player) {
        if (player != null && player.getUUID().equals(this.activePlayerUUID)) {
            this.activePlayerUUID = null;
            this.selectedSwapCell = -1;
            setChanged();
        }
    }

    public Optional<RecipeHolder<EvolutionTreeRecipe>> getActiveRecipe() {
        return findRecipeFor(this.starterStack);
    }

    protected Optional<RecipeHolder<EvolutionTreeRecipe>> findRecipeFor(ItemStack stack) {
        if (this.level == null || stack.isEmpty()) {
            return Optional.empty();
        }
        List<RecipeHolder<EvolutionTreeRecipe>> recipes = this.level.getRecipeManager()
                .getRecipesFor(ModRecipeTypes.EVOLUTION_TREE_TYPE.get(), new SingleRecipeInput(stack), this.level);
        return recipes.stream()
                .filter(r -> r.value().isValid())
                .max(Comparator.comparingInt(a -> a.value().priority()));
    }

    public void migrateGridIfNeeded() {
        if (this.level == null || this.level.isClientSide || starterStack.isEmpty() || isGridEmpty()) {
            return;
        }

        Optional<RecipeHolder<EvolutionTreeRecipe>> match = getActiveRecipe();
        if (match.isEmpty() || !match.get().value().isValid()) {
            if (!isGridEmpty()) {
                this.safeEjectMode = true;
                setChanged();
            }
            return;
        }

        this.safeEjectMode = false;
        EvolutionTreeRecipe recipe = match.get().value();

        boolean remapped = EvolutionTreeRecipe.remapGrid(grid, savedLadder, recipe);
        if (remapped) {
            clearBoardModifiers();
            this.score = Grid2048Logic.calculateScore(grid);
            setChanged();
        }
        boolean wasGameOver = gameOver;
        updateGameOver();
        if (wasGameOver != gameOver) setChanged();

        syncSavedLadder(recipe);
    }

    private void syncSavedLadder(EvolutionTreeRecipe recipe) {
        savedLadder.clear();
        for (Item item : recipe.activeLadder()) {
            savedLadder.add(BuiltInRegistries.ITEM.getKey(item));
        }
    }

    private void initGridIfMatchingRecipe() {
        if (this.level == null || isInitializing) return;

        Optional<RecipeHolder<EvolutionTreeRecipe>> match = getActiveRecipe();

        if (match.isPresent() && match.get().value().isValid()) {
            int initCost = EnergyLogic.getBaseCost();
            if (this.energyStorage.getEnergyStored() < initCost) {
                return;
            }
            isInitializing = true;
            try {
                if (!this.energyStorage.consume(initCost)) {
                    return;
                }
                spawnTile();
                spawnTile();
                this.gameOver = false;
                this.gameOverRescueUsed = false;
                this.safeEjectMode = false;
                this.score = Grid2048Logic.calculateScore(grid);
                if (this.boardOwnerUUID == null && this.activePlayerUUID != null) {
                    this.boardOwnerUUID = this.activePlayerUUID;
                }
                syncSavedLadder(match.get().value());
                setChanged();
            } finally {
                isInitializing = false;
            }
        }
    }

    public boolean applyMove(Direction2048 direction) {
        Player player = null;
        if (this.activePlayerUUID != null && this.level instanceof ServerLevel sl) {
            player = sl.getPlayerByUUID(this.activePlayerUUID);
        }
        return applyMove(direction, player);
    }

    public boolean applyMove(Direction2048 direction, @Nullable Player player) {
        return applyMove(direction, player, false);
    }

    private boolean applyMove(Direction2048 direction, @Nullable Player player, boolean automated) {
        if (direction == null || starterStack.isEmpty() || pendingAutomationHarvest
                || (player != null && !canUseMenu(player))) {
            return false;
        }

        long now = level == null ? Long.MIN_VALUE : level.getGameTime();
        if (lastSuccessfulMoveTick != Long.MIN_VALUE && now - lastSuccessfulMoveTick < 2) return false;

        Optional<RecipeHolder<EvolutionTreeRecipe>> match = getActiveRecipe();
        if (match.isEmpty() || !match.get().value().isValid()) {
            return false;
        }

        byte[] preview = previewGrid();
        if (preview == null) return false;
        int nextLock = Arrays.equals(grid, preview) ? lockedCell : -1;
        int moveCost = EnergyLogic.calculateMoveCost(Grid2048Logic.getMaxTier(preview));
        if (this.energyStorage.getEnergyStored() < moveCost) {
            return false;
        }

        EvolutionTreeRecipe recipe = match.get().value();
        int starterSlot = -1;
        ItemStack automationStarter = ItemStack.EMPTY;
        if (automated) {
            automationStarter = automationInventory.getInput();
            if (automationStarter.isEmpty() || !recipe.starter().test(automationStarter)) return false;
        } else if (player != null && !player.getAbilities().instabuild) {
            var inv = player.getInventory();
            for (int i = 0; i < 36; i++) {
                ItemStack s = inv.getItem(i);
                if (!s.isEmpty() && recipe.starter().test(s)) {
                    starterSlot = i;
                    break;
                }
            }
            if (starterSlot == -1) {
                player.displayClientMessage(Component.translatable("gui.alchemy2048.missing_starter"), true);
                return false;
            }
        }

        int occupiedBefore = 0;
        for (byte tier : preview) {
            if (tier > 0) occupiedBefore++;
        }
        boolean moved = Grid2048Logic.slideAndMerge(preview, direction, nextLock);
        if (moved) {
            migrateGridIfNeeded();
            System.arraycopy(preview, 0, grid, 0, grid.length);
            lastSuccessfulMoveTick = now;
            automationControlled = automated;
            selectedSwapCell = -1;
            if (lockedSlides > 0 && --lockedSlides == 0) {
                lockedCell = -1;
            }
            int occupiedAfter = 0;
            for (byte tier : grid) {
                if (tier > 0) occupiedAfter++;
            }
            if (this.level instanceof ServerLevel serverLevel) {
                serverLevel.playSound(null, worldPosition,
                        occupiedAfter < occupiedBefore ? SoundEvents.PISTON_CONTRACT : SoundEvents.PISTON_EXTEND,
                        SoundSource.BLOCKS, 0.25f, occupiedAfter < occupiedBefore ? 1.2f : 0.9f);
            }
            if (automated) {
                automationStarter.shrink(1);
                automationInventory.setInput(automationStarter);
            } else if (player != null && !player.getAbilities().instabuild && starterSlot != -1) {
                player.getInventory().removeItem(starterSlot, 1);
                if (player.containerMenu instanceof AlchemyMatrixMenu menu) {
                    int menuSlotIndex = (starterSlot < 9) ? (28 + starterSlot) : (starterSlot - 8);
                    if (menuSlotIndex >= 0 && menuSlotIndex < menu.slots.size()) {
                        menu.getSlot(menuSlotIndex).setChanged();
                    }
                    menu.broadcastChanges();
                }
                player.inventoryMenu.broadcastChanges();
            }

            if (this.activePlayerUUID != null) {
                playerMoves.merge(this.activePlayerUUID, 1, Integer::sum);
            }
            this.energyStorage.consume(moveCost);
            this.score = Grid2048Logic.calculateScore(grid);

            byte maxTier = Grid2048Logic.getMaxTier(grid);
            int winTier = Math.min((int) Grid2048Logic.WIN_TIER, match.get().value().activeLadder().size());

            if (maxTier >= winTier) {
                updateGameOver();
                boolean fullyClaimed = automated ? (pendingAutomationHarvest = true)
                        : claimAll(player, false);
                if (this.level instanceof ServerLevel serverLevel) {
                    serverLevel.playSound(null, worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 1.0f, 1.0f);
                }
                if (player != null) {
                    player.displayClientMessage(Component.translatable(fullyClaimed
                            ? "message.alchemy2048.victory"
                            : "message.alchemy2048.victory_partial"), true);
                }
                setChanged();
                return true;
            }

            spawnTile();
            this.score = Grid2048Logic.calculateScore(grid);
            updateGameOver();
            if (gameOver) {
                if (automated) pendingAutomationHarvest = true;
                if (player != null) {
                    player.displayClientMessage(Component.translatable("message.alchemy2048.game_over"), true);
                }
                if (this.level instanceof ServerLevel serverLevel) {
                    serverLevel.playSound(null, worldPosition, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 1.0f, 0.8f);
                }
            }
            setChanged();
        }
        return moved;
    }

    public void claimHighest(@Nullable Player player) {
        if (level == null || level.isClientSide || (player != null && !canUseMenu(player))) return;
        if (isClaimBlockedByMissingRecipe(player)) return;

        migrateGridIfNeeded();

        byte maxTier = Grid2048Logic.getMaxTier(grid);
        if (maxTier <= 0) return;

        Optional<RecipeHolder<EvolutionTreeRecipe>> match = getActiveRecipe();

        ItemStack itemStack = ItemStack.EMPTY;
        if (match.isPresent() && match.get().value().isValid()) {
            itemStack = match.get().value().getItemStackForTier(maxTier);
        } else if (maxTier - 1 < savedLadder.size()) {
            ResourceLocation id = savedLadder.get(maxTier - 1);
            if (BuiltInRegistries.ITEM.containsKey(id)) {
                itemStack = new ItemStack(BuiltInRegistries.ITEM.get(id));
            }
        }

        if (!itemStack.isEmpty()) {
            if (player != null) {
                Component itemName = itemStack.getHoverName();
                if (!giveOrDropClaimedItem(player, itemStack)) {
                    return;
                }
                player.displayClientMessage(Component.translatable("message.alchemy2048.claimed_highest", itemName), true);
            } else {
                Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), itemStack);
            }
            if (this.level instanceof ServerLevel serverLevel) {
                serverLevel.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 1.0f, 1.0f);
            }
            for (int i = 0; i < grid.length; i++) {
                grid[i] = 0;
            }
            this.score = 0;
            this.gameOver = false;
            this.safeEjectMode = false;
            this.starterStack = ItemStack.EMPTY;
            this.savedLadder.clear();
            this.gameOverRescueUsed = false;
            this.automationControlled = false;
            this.pendingAutomationHarvest = false;
            clearBoardModifiers();
            setChanged();
        }
    }

    private boolean isClaimBlockedByMissingRecipe(@Nullable Player player) {
        if (getActiveRecipe().filter(match -> match.value().isValid()).isPresent()) {
            return false;
        }
        if (player != null) {
            player.displayClientMessage(Component.translatable("message.alchemy2048.recipe_missing"), true);
        }
        return true;
    }

    public boolean claimAll(@Nullable Player player) {
        return claimAll(player, true);
    }

    public boolean claimAll(@Nullable Player player, boolean applyGachaFail) {
        if (level == null || level.isClientSide || (player != null && !canUseMenu(player))) return false;
        if (isGridEmpty()) return false;
        if (isClaimBlockedByMissingRecipe(player)) return false;

        migrateGridIfNeeded();

        Optional<RecipeHolder<EvolutionTreeRecipe>> match = getActiveRecipe();
        EvolutionTreeRecipe recipe = match.map(RecipeHolder::value).orElse(null);
        clearBoardModifiers();

        boolean isCreative = player != null && player.getAbilities().instabuild;
        boolean shouldApplyGacha = applyGachaFail && !isCreative && ServerConfig.gachaFailRate > 0.0;

        int claimedCount = 0;
        int failedCount = 0;
        boolean allClaimed = true;

        for (int i = 0; i < grid.length; i++) {
            if (grid[i] > 0) {
                byte tier = grid[i];
                ItemStack stack = ItemStack.EMPTY;
                if (recipe != null && recipe.isValid()) {
                    stack = recipe.getItemStackForTier(tier);
                } else if (tier - 1 < savedLadder.size()) {
                    ResourceLocation id = savedLadder.get(tier - 1);
                    if (BuiltInRegistries.ITEM.containsKey(id)) {
                        stack = new ItemStack(BuiltInRegistries.ITEM.get(id));
                    }
                }

                if (stack.isEmpty()) {
                    allClaimed = false;
                    continue;
                }

                if (shouldApplyGacha && random.nextDouble() < ServerConfig.gachaFailRate) {
                    failedCount++;
                    grid[i] = 0;
                    continue;
                }

                if (player != null) {
                    if (!giveOrDropClaimedItem(player, stack)) {
                        allClaimed = false;
                        continue;
                    }
                } else {
                    Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), stack);
                }
                claimedCount++;
                grid[i] = 0;
            }
        }

        if (failedCount > 0) {
            if (player != null) {
                player.displayClientMessage(Component.translatable("message.alchemy2048.claim_all_gacha_fail", failedCount), true);
            }
            if (this.level instanceof ServerLevel serverLevel) {
                serverLevel.playSound(null, worldPosition, SoundEvents.ITEM_BREAK, SoundSource.BLOCKS, 1.0f, 0.9f);
            }
        }

        if (claimedCount > 0) {
            if (failedCount == 0 && player != null) {
                player.displayClientMessage(Component.translatable("message.alchemy2048.all_claimed"), true);
            }
            if (this.level instanceof ServerLevel serverLevel) {
                serverLevel.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 1.0f, 1.0f);
            }
        }

        if (allClaimed) {
            this.gameOverRescueUsed = false;
            this.score = 0;
            this.gameOver = false;
            this.safeEjectMode = false;
            this.starterStack = ItemStack.EMPTY;
            this.savedLadder.clear();
            this.automationControlled = false;
            this.pendingAutomationHarvest = false;
        } else {
            this.score = Grid2048Logic.calculateScore(grid);
            updateGameOver();
        }
        setChanged();
        return allClaimed;
    }

    private boolean giveOrDropClaimedItem(Player player, ItemStack stack) {
        boolean isOwner = (boardOwnerUUID == null || boardOwnerUUID.equals(player.getUUID()));
        if (!isOwner) {
            if (ServerConfig.enableContributionRatio) {
                int moves = playerMoves.getOrDefault(player.getUUID(), 0);
                int totalMoves = playerMoves.values().stream().mapToInt(Integer::intValue).sum();
                if (totalMoves > 0 && (double) moves / totalMoves < 0.2) {
                    player.displayClientMessage(Component.translatable("message.alchemy2048.low_contribution"), true);
                }
            } else {
                if (random.nextDouble() < ServerConfig.coopTaxRatio) {
                    player.displayClientMessage(Component.translatable("message.alchemy2048.coop_fee_applied"), true);
                    return false;
                }
            }
        }
        giveOrDropItem(player, stack);
        return true;
    }

    public void resetGrid() {
        this.gameOverRescueUsed = false;
        clearBoardModifiers();
        for (int i = 0; i < grid.length; i++) {
            grid[i] = 0;
        }
        this.score = 0;
        this.gameOver = false;
        this.safeEjectMode = false;
        this.savedLadder.clear();
        initGridIfMatchingRecipe();
        setChanged();
    }

    private void giveOrDropItem(Player player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    public void dropInventoryAndRemnants(Level level, BlockPos pos) {
        this.gameOverRescueUsed = false;
        Containers.dropContents(level, pos, catalysts);
        catalysts.clearContent();
        for (int slot = 0; slot < AutomationInventory.OUTPUT_SLOTS; slot++) {
            ItemStack stack = automationInventory.extractOutput(slot, Integer.MAX_VALUE, false);
            if (!stack.isEmpty()) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
        }
        ItemStack input = automationInventory.getInput();
        if (!input.isEmpty()) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), input);
        automationInventory.clear();
        clearBoardModifiers();
        if (!starterStack.isEmpty()) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), starterStack);
            starterStack = ItemStack.EMPTY;
        }
        EvolutionTreeRecipe recipe = null;
        if (savedLadder.isEmpty()) {
            recipe = getActiveRecipe().map(RecipeHolder::value).orElse(null);
        }
        for (int i = 0; i < grid.length; i++) {
            byte tier = grid[i];
            if (tier > 0) {
                ItemStack stack = ItemStack.EMPTY;
                if (tier - 1 < savedLadder.size()) {
                    ResourceLocation id = savedLadder.get(tier - 1);
                    if (BuiltInRegistries.ITEM.containsKey(id)) {
                        stack = new ItemStack(BuiltInRegistries.ITEM.get(id));
                    }
                } else if (recipe != null) {
                    stack = recipe.getItemStackForTier(tier);
                }
                if (!stack.isEmpty()) {
                    Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
                }
                grid[i] = 0;
            }
        }
        this.score = 0;
        this.gameOver = false;
        this.safeEjectMode = false;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putByteArray("Grid", grid);
        tag.putInt("Score", score);
        tag.putBoolean("GameOver", gameOver);
        tag.putBoolean("GameOverRescueUsed", gameOverRescueUsed);
        tag.putBoolean("SafeEject", safeEjectMode);
        tag.put("AutomationInventory", automationInventory.save(registries));
        tag.putBoolean("AutomationControlled", automationControlled);
        tag.putBoolean("PendingAutomationHarvest", pendingAutomationHarvest);
        tag.putInt("Energy", energyStorage.getEnergyStored());
        for (int i = 0; i < catalysts.getContainerSize(); i++) {
            tag.put("Catalyst" + i, catalysts.getItem(i).saveOptional(registries));
        }
        tag.putInt("LockedCell", lockedCell);
        tag.putInt("LockedSlides", lockedSlides);
        if (boardOwnerUUID != null) {
            tag.putUUID("BoardOwner", boardOwnerUUID);
        }
        if (!starterStack.isEmpty()) {
            tag.put("Starter", starterStack.save(registries));
        }
        if (!savedLadder.isEmpty()) {
            ListTag ladderTag = new ListTag();
            for (ResourceLocation loc : savedLadder) {
                ladderTag.add(StringTag.valueOf(loc.toString()));
            }
            tag.put("Ladder", ladderTag);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("DisplayItem", Tag.TAG_COMPOUND)) {
            displayStack = ItemStack.parseOptional(registries, tag.getCompound("DisplayItem"));
            return;
        }
        isInitializing = true;
        try {
            automationInventory.load(tag.getCompound("AutomationInventory"), registries);
            automationControlled = tag.getBoolean("AutomationControlled");
            pendingAutomationHarvest = tag.getBoolean("PendingAutomationHarvest");
            redstoneControl = new MatrixRedstoneControl();
            lastSuccessfulMoveTick = Long.MIN_VALUE;
            Arrays.fill(grid, (byte) 0);
            if (tag.contains("Grid")) {
                byte[] loaded = tag.getByteArray("Grid");
                System.arraycopy(loaded, 0, grid, 0, Math.min(loaded.length, grid.length));
            }
            for (int i = 0; i < grid.length; i++) {
                if (grid[i] < 0) grid[i] = 0;
            }
            for (int i = 0; i < catalysts.getContainerSize(); i++) {
                catalysts.setItem(i, ItemStack.parseOptional(registries, tag.getCompound("Catalyst" + i)));
            }
            clearBoardModifiers();
            int cell = tag.getInt("LockedCell");
            int slides = tag.getInt("LockedSlides");
            if (cell >= 0 && cell < grid.length && grid[cell] > 0 && slides > 0 && slides <= 3) {
                lockedCell = cell;
                lockedSlides = slides;
            }
            score = Grid2048Logic.calculateScore(grid);
            updateGameOver();
            gameOverRescueUsed = tag.getBoolean("GameOverRescueUsed");
            safeEjectMode = tag.getBoolean("SafeEject");
            boardOwnerUUID = tag.hasUUID("BoardOwner") ? tag.getUUID("BoardOwner") : null;
            activePlayerUUID = null;
            playerMoves.clear();
            energyStorage.setEnergy(tag.getInt("Energy"));
            if (tag.contains("Starter")) {
                starterStack = ItemStack.parseOptional(registries, tag.getCompound("Starter"));
            } else {
                starterStack = ItemStack.EMPTY;
            }
            savedLadder.clear();
            if (tag.contains("Ladder", Tag.TAG_LIST)) {
                ListTag ladderTag = tag.getList("Ladder", Tag.TAG_STRING);
                for (int i = 0; i < ladderTag.size(); i++) {
                    ResourceLocation loc = ResourceLocation.tryParse(ladderTag.getString(i));
                    if (loc != null) {
                        savedLadder.add(loc);
                    }
                }
            }
        } finally {
            isInitializing = false;
        }
        updateDisplayStack();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.alchemy2048.alchemy_matrix");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new AlchemyMatrixMenu(containerId, playerInventory, this, this.dataAccess);
    }
}

