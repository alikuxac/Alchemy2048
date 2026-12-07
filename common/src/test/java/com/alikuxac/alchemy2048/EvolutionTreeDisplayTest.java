package com.alikuxac.alchemy2048;

import com.alikuxac.alchemy2048.compat.EvolutionTreeDisplay;
import com.alikuxac.alchemy2048.config.ServerConfig;
import com.alikuxac.alchemy2048.recipe.EvolutionTreeRecipe;
import com.alikuxac.alchemy2048.recipe.ModRecipeTypes;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

class EvolutionTreeDisplayTest {
    private static Supplier<RecipeType<EvolutionTreeRecipe>> previousType;

    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        previousType = ModRecipeTypes.EVOLUTION_TREE_TYPE;
        RecipeType<EvolutionTreeRecipe> type = ModRecipeTypes.createType();
        ModRecipeTypes.EVOLUTION_TREE_TYPE = () -> type;
    }

    @AfterAll
    static void restoreType() {
        ModRecipeTypes.EVOLUTION_TREE_TYPE = previousType;
    }

    @AfterEach
    void resetConfig() {
        ServerConfig.resetForTests();
    }

    @Test
    void commonStartupLoadsWithoutEitherViewer() throws Exception {
        URL classes = Alchemy2048Common.class.getProtectionDomain().getCodeSource().getLocation();
        try (var loader = new URLClassLoader(new URL[]{classes}, getClass().getClassLoader()) {
            @Override
            protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (name.startsWith("mezz.jei.") || name.startsWith("dev.emi.")) {
                    throw new ClassNotFoundException(name);
                }
                if (!name.startsWith("com.alikuxac.alchemy2048.")) {
                    return super.loadClass(name, resolve);
                }
                Class<?> loaded = findLoadedClass(name);
                if (loaded == null) loaded = findClass(name);
                if (resolve) resolveClass(loaded);
                return loaded;
            }
        }) {
            assertThrows(ClassNotFoundException.class, () -> loader.loadClass("mezz.jei.api.IModPlugin"));
            assertThrows(ClassNotFoundException.class, () -> loader.loadClass("dev.emi.emi.api.EmiPlugin"));
            Class<?> common = Class.forName(Alchemy2048Common.class.getName(), true, loader);
            common.getMethod("init").invoke(null);
            for (Class<?> type : List.of(EvolutionTreeRecipe.class, ModRecipeTypes.class,
                    com.alikuxac.alchemy2048.block.entity.AlchemyMatrixBlockEntity.class)) {
                assertDoesNotThrow(() -> Class.forName(type.getName(), true, loader).getDeclaredMethods());
            }
        }
    }

    @Test
    void usesSyncedRecipesIncludingCustomTreesAndReflectsReloads() throws Exception {
        var ops = RegistryOps.create(JsonOps.INSTANCE,
                RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        List<RecipeHolder<?>> recipes = new ArrayList<>();
        for (String preset : List.of("dirt", "stone", "wood")) {
            try (var reader = new InputStreamReader(getClass().getResourceAsStream(
                    "/data/alchemy2048/recipe/" + preset + "_progression.json"), StandardCharsets.UTF_8)) {
                var recipe = EvolutionTreeRecipe.Serializer.CODEC.codec()
                        .parse(ops, JsonParser.parseReader(reader)).getOrThrow();
                assertTrue(recipe.isValid());
                recipes.add(new RecipeHolder<>(Alchemy2048Common.id(preset), recipe));
            }
        }
        var ladder = ((EvolutionTreeRecipe) recipes.getFirst().value()).rawLadder();
        var custom = new RecipeHolder<>(ResourceLocation.parse("modpack:custom"),
                new EvolutionTreeRecipe(Ingredient.of(Items.DIAMOND), ladder));
        recipes.add(custom);
        recipes.add(new RecipeHolder<>(ResourceLocation.parse("modpack:disabled"),
                new EvolutionTreeRecipe(Ingredient.EMPTY, ladder)));

        RecipeManager manager = new RecipeManager(RegistryAccess.EMPTY);
        manager.replaceRecipes(recipes);
        var displayed = EvolutionTreeDisplay.recipes(manager);
        assertEquals(4, displayed.size());
        assertTrue(displayed.contains(custom));
        assertEquals(ladder, displayed.stream().filter(r -> r.id().equals(custom.id()))
                .findFirst().orElseThrow().value().rawLadder());

        manager.replaceRecipes(List.of(custom));
        assertEquals(List.of(custom), EvolutionTreeDisplay.recipes(manager));
        manager.replaceRecipes(List.of());
        assertTrue(EvolutionTreeDisplay.recipes(manager).isEmpty());
    }

    @Test
    void displaysCurrentEnergyCostsAndLossChance() {
        var recipe = new EvolutionTreeRecipe(Ingredient.of(Items.DIRT),
                Collections.nCopies(11, ResourceLocation.parse("minecraft:stone")));
        assertArrayEquals(new Object[]{20, 20480},
                ((TranslatableContents) EvolutionTreeDisplay.energyText(recipe).getContents()).getArgs());

        ServerConfig.baseEnergyCost = 37;
        ServerConfig.energyCapacity = 1000;
        ServerConfig.gachaFailRate = 0.25;
        assertArrayEquals(new Object[]{37, 1000},
                ((TranslatableContents) EvolutionTreeDisplay.energyText(recipe).getContents()).getArgs());
        assertArrayEquals(new Object[]{25L},
                ((TranslatableContents) EvolutionTreeDisplay.lossText().getContents()).getArgs());

        ServerConfig.gachaFailRate = 0;
        assertArrayEquals(new Object[]{0L},
                ((TranslatableContents) EvolutionTreeDisplay.lossText().getContents()).getArgs());
    }
}
