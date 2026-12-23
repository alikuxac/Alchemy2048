package com.alikuxac.alchemy2048;

import com.alikuxac.alchemy2048.block.entity.AlchemyMatrixBlockEntity;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Set;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

class AlchemyMatrixDisplayTest {
    private static HolderLookup.Provider registries;
    private static Supplier<BlockEntityType<AlchemyMatrixBlockEntity>> previousType;

    @BeforeAll
    @SuppressWarnings("unchecked")
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        previousType = AlchemyMatrixBlockEntity.TYPE;
        AlchemyMatrixBlockEntity.TYPE = () -> (BlockEntityType<AlchemyMatrixBlockEntity>) (BlockEntityType<?>) BlockEntityType.FURNACE;
    }

    @AfterAll
    static void restoreEntityType() {
        AlchemyMatrixBlockEntity.TYPE = previousType;
    }

    @Test
    void fullLoadCachesHighestSavedTierAndReusesUnchangedStack() {
        TestBlockEntity entity = newEntity();
        entity.loadForTest(savedState(grid(1, 3, 2), "minecraft:cobblestone", "minecraft:iron_ingot", "minecraft:diamond"));
        ItemStack display = entity.getDisplayStack();
        assertTrue(display.is(Items.DIAMOND));

        entity.loadForTest(savedState(grid(1, 3, 2), "minecraft:cobblestone", "minecraft:iron_ingot", "minecraft:diamond"));
        assertSame(display, entity.getDisplayStack(), "Unchanged display item should retain its cached stack");

        entity.loadForTest(savedState(grid(1, 3, 2), "minecraft:cobblestone", "minecraft:iron_ingot", "minecraft:gold_ingot"));
        assertTrue(entity.getDisplayStack().is(Items.GOLD_INGOT));
        assertNotSame(display, entity.getDisplayStack(), "A changed display item should replace the cached stack");
    }

    @Test
    void fullLoadClearsDisplayForEmptyGridUnknownTierUnknownItemAndAir() {
        TestBlockEntity entity = newEntity();
        entity.loadForTest(savedState(grid(1), "minecraft:cobblestone"));
        assertTrue(entity.getDisplayStack().is(Items.COBBLESTONE));

        entity.loadForTest(savedState(grid(), "minecraft:cobblestone"));
        assertTrue(entity.getDisplayStack().isEmpty());

        entity.loadForTest(savedState(grid(2), "minecraft:cobblestone"));
        assertTrue(entity.getDisplayStack().isEmpty(), "Tier beyond the saved ladder has no display item");

        entity.loadForTest(savedState(grid(1), "missingmod:missing_item"));
        assertTrue(entity.getDisplayStack().isEmpty(), "An unregistered saved ladder item has no display item");

        entity.loadForTest(savedState(grid(1), "minecraft:air"));
        assertTrue(entity.getDisplayStack().isEmpty(), "AIR is not a display item");
    }

    @Test
    void displayOnlyUpdatePreservesGameplayDataAndFullSaveExcludesDisplay() {
        TestBlockEntity entity = newEntity();
        CompoundTag persisted = savedState(grid(1, 3), "minecraft:cobblestone", "minecraft:iron_ingot", "minecraft:diamond");
        entity.loadForTest(persisted);
        CompoundTag before = entity.saveForTest();
        assertTrue(entity.getDisplayStack().is(Items.DIAMOND));

        CompoundTag updateTag = entity.getUpdateTag(registries);
        assertEquals(Set.of("DisplayItem"), updateTag.getAllKeys());
        assertTrue(ItemStack.parseOptional(registries, updateTag.getCompound("DisplayItem")).is(Items.DIAMOND));

        CompoundTag displayOnly = new CompoundTag();
        displayOnly.put("DisplayItem", new ItemStack(Items.GOLD_INGOT).saveOptional(registries));
        entity.loadForTest(displayOnly);

        assertArrayEquals(before.getByteArray("Grid"), entity.getGrid());
        assertEquals(before.getInt("Score"), entity.getScore());
        assertEquals(before.getBoolean("GameOver"), entity.isGameOver());
        assertEquals(456, entity.getEnergyStorage().getEnergyStored());
        assertTrue(entity.getStarterStack().is(Items.OAK_LOG));
        assertTrue(entity.getDisplayStack().is(Items.GOLD_INGOT));

        CompoundTag after = entity.saveForTest();
        assertArrayEquals(before.getByteArray("Grid"), after.getByteArray("Grid"));
        assertEquals(before.getList("Ladder", Tag.TAG_STRING), after.getList("Ladder", Tag.TAG_STRING));
        assertEquals(before.getCompound("Starter"), after.getCompound("Starter"));
        assertFalse(after.contains("DisplayItem"), "Display cache must not be persisted with gameplay data");

        entity.loadForTest(persisted);
        assertTrue(entity.getDisplayStack().is(Items.DIAMOND), "Full load derives display again from the saved ladder");

        displayOnly.put("DisplayItem", new CompoundTag());
        entity.loadForTest(displayOnly);
        assertTrue(entity.getDisplayStack().isEmpty(), "An empty display update removes the hovering item");
        assertArrayEquals(before.getByteArray("Grid"), entity.getGrid());
    }

    @Test
    void recordingBufferPreservesVertexAttributesAcrossGrowth() throws ReflectiveOperationException {
        Class<?> type = Class.forName("com.alikuxac.alchemy2048.client.AlchemyMatrixRenderer$RecordingBuffer");
        Constructor<?> constructor = type.getDeclaredConstructor();
        constructor.setAccessible(true);
        VertexConsumer buffer = (VertexConsumer) constructor.newInstance();
        for (int i = 0; i < 40; i++) {
            buffer.addVertex(i, i + 1, i + 2).setColor(0x12345678)
                    .setUv(0.25f, 0.75f).setOverlay(0x00030002).setLight(0x00050004)
                    .setNormal(0, 1, 0);
        }

        float[] vertices = (float[]) field(buffer, "vertices");
        int[] attributes = (int[]) field(buffer, "attributes");
        assertEquals(40, field(buffer, "count"));
        for (int i = 0; i < 40; i++) {
            assertArrayEquals(new float[]{i, i + 1, i + 2, 0.25f, 0.75f, 0, 1, 0},
                    Arrays.copyOfRange(vertices, i * 8, (i + 1) * 8));
            assertArrayEquals(new int[]{0x12345678, 0x00030002, 0x00050004},
                    Arrays.copyOfRange(attributes, i * 3, (i + 1) * 3));
        }
    }

    private static Object field(Object target, String name) throws ReflectiveOperationException {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    private static TestBlockEntity newEntity() {
        return new TestBlockEntity(BlockPos.ZERO, Blocks.FURNACE.defaultBlockState());
    }

    private static byte[] grid(int... tiers) {
        byte[] grid = new byte[16];
        for (int i = 0; i < tiers.length; i++) {
            grid[i] = (byte) tiers[i];
        }
        return grid;
    }

    private static CompoundTag savedState(byte[] grid, String... ladder) {
        CompoundTag tag = new CompoundTag();
        tag.putByteArray("Grid", grid);
        tag.putInt("Score", 123);
        tag.putBoolean("GameOver", true);
        tag.putInt("Energy", 456);
        tag.put("Starter", new ItemStack(Items.OAK_LOG).save(registries));
        ListTag ladderTag = new ListTag();
        for (String item : ladder) {
            ladderTag.add(StringTag.valueOf(item));
        }
        tag.put("Ladder", ladderTag);
        return tag;
    }

    private static final class TestBlockEntity extends AlchemyMatrixBlockEntity {
        private TestBlockEntity(BlockPos pos, BlockState state) {
            super(pos, state);
        }

        private void loadForTest(CompoundTag tag) {
            loadAdditional(tag, registries);
        }

        private CompoundTag saveForTest() {
            CompoundTag tag = new CompoundTag();
            saveAdditional(tag, registries);
            return tag;
        }
    }
}
