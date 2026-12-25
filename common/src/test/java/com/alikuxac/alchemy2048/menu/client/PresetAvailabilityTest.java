package com.alikuxac.alchemy2048.menu.client;

import com.alikuxac.alchemy2048.recipe.EvolutionTreeRecipe;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PresetAvailabilityTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void refreshUsesCurrentCountsSlotsAndReplacementRecipes() {
        Inventory inventory = new Inventory(null);
        inventory.setItem(0, new ItemStack(Items.OAK_LOG, 8));
        inventory.setItem(12, new ItemStack(Items.OAK_LOG, 3));
        inventory.setItem(4, new ItemStack(Items.DIRT, 20));
        var wood = recipe("wood", Ingredient.of(Items.OAK_LOG));
        var dirt = recipe("dirt", Ingredient.of(Items.DIRT));
        var first = AlchemyMatrixScreen.findAvailablePresets(List.of(wood, dirt), inventory);
        assertSame(dirt, first.getFirst().recipeHolder());
        assertEquals(11, first.get(1).count());
        assertEquals(0, first.get(1).inventorySlot());
        assertEquals(1, first.get(1).displayStack().getCount());
        assertEquals(8, inventory.getItem(0).getCount());

        inventory.setItem(0, ItemStack.EMPTY);
        inventory.setItem(12, ItemStack.EMPTY);
        inventory.setItem(6, new ItemStack(Items.OAK_LOG, 32));
        var replacement = recipe("wood", Ingredient.of(Items.OAK_LOG));
        var refreshed = AlchemyMatrixScreen.findAvailablePresets(List.of(replacement, dirt), inventory);
        assertSame(replacement, refreshed.getFirst().recipeHolder());
        assertEquals(32, refreshed.getFirst().count());
        assertEquals(6, refreshed.getFirst().inventorySlot());

        inventory.setItem(6, ItemStack.EMPTY);
        var missing = AlchemyMatrixScreen.findAvailablePresets(List.of(replacement), inventory).getFirst();
        assertEquals(0, missing.count());
        assertEquals(-1, missing.inventorySlot());
        assertTrue(missing.displayStack().is(Items.OAK_LOG));
        assertTrue(AlchemyMatrixScreen.findAvailablePresets(List.of(), inventory).isEmpty());
    }

    @Test
    void invalidRecipesAreNotOffered() {
        var invalid = new RecipeHolder<>(ResourceLocation.parse("alchemy2048:invalid"),
                new EvolutionTreeRecipe(Ingredient.of(Items.DIRT), List.of()));
        assertTrue(AlchemyMatrixScreen.findAvailablePresets(List.of(invalid), new Inventory(null)).isEmpty());
    }

    private static RecipeHolder<EvolutionTreeRecipe> recipe(String id, Ingredient starter) {
        var ladder = List.of(Items.COBBLESTONE, Items.STONE, Items.SMOOTH_STONE, Items.DEEPSLATE,
                Items.IRON_INGOT, Items.GOLD_INGOT, Items.REDSTONE, Items.LAPIS_LAZULI,
                Items.DIAMOND, Items.EMERALD, Items.NETHERITE_INGOT);
        return new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath("alchemy2048", id),
                new EvolutionTreeRecipe(starter, ladder.stream().map(BuiltInRegistries.ITEM::getKey).toList()));
    }
}
