package com.alikuxac.alchemy2048.compat;

import com.alikuxac.alchemy2048.Alchemy2048Common;
import com.alikuxac.alchemy2048.config.ServerConfig;
import com.alikuxac.alchemy2048.core.EnergyLogic;
import com.alikuxac.alchemy2048.recipe.EvolutionTreeRecipe;
import com.alikuxac.alchemy2048.recipe.ModRecipeTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;

import java.util.List;

public final class EvolutionTreeDisplay {
    public static final ResourceLocation ID = Alchemy2048Common.id(ModRecipeTypes.EVOLUTION_TREE_ID);
    public static final int WIDTH = 174;
    public static final int HEIGHT = 164;
    private static final int TEXT_COLOR = 0x202020;

    private EvolutionTreeDisplay() {}

    public static List<RecipeHolder<EvolutionTreeRecipe>> recipes(RecipeManager manager) {
        return manager.getAllRecipesFor(ModRecipeTypes.EVOLUTION_TREE_TYPE.get()).stream()
                .filter(holder -> holder.value().isValid()).toList();
    }

    public static int tierX(int index) {
        return 4 + index % 6 * 30;
    }

    public static int tierY(int index) {
        return 46 + index / 6 * 40;
    }

    public static Component energyText(EvolutionTreeRecipe recipe) {
        return Component.translatable("recipe.alchemy2048.energy",
                EnergyLogic.calculateMoveCost((byte) 1),
                EnergyLogic.calculateMoveCost((byte) recipe.activeLadder().size()));
    }

    public static Component lossText() {
        return Component.translatable("recipe.alchemy2048.loss", Math.round(ServerConfig.gachaFailRate * 100));
    }

    public static Component tierEnergy(int tier) {
        return Component.translatable("recipe.alchemy2048.tier_energy", EnergyLogic.calculateMoveCost((byte) tier));
    }

    public static void draw(GuiGraphics graphics, EvolutionTreeRecipe recipe) {
        var font = Minecraft.getInstance().font;
        graphics.drawString(font, Component.translatable("recipe.alchemy2048.starter"), 28, 9, TEXT_COLOR, false);
        graphics.drawString(font, Component.translatable("gui.alchemy2048.progression_ladder"), 4, 30, TEXT_COLOR, false);
        for (int i = 0; i < recipe.activeLadder().size(); i++) {
            String value = Integer.toString(1 << (i + 1));
            graphics.drawString(font, value, tierX(i) + 8 - font.width(value) / 2, tierY(i) + 21, TEXT_COLOR, false);
        }
        graphics.drawString(font, energyText(recipe), 4, 126, TEXT_COLOR, false);
        graphics.drawString(font, lossText(), 4, 138, TEXT_COLOR, false);
        graphics.drawString(font, Component.translatable("recipe.alchemy2048.victory"), 4, 150, TEXT_COLOR, false);
    }
}
