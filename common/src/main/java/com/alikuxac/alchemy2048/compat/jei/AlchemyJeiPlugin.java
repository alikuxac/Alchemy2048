package com.alikuxac.alchemy2048.compat.jei;

import com.alikuxac.alchemy2048.block.AlchemyMatrixBlock;
import com.alikuxac.alchemy2048.compat.EvolutionTreeDisplay;
import com.alikuxac.alchemy2048.recipe.EvolutionTreeRecipe;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;

@JeiPlugin
public final class AlchemyJeiPlugin implements IModPlugin {
    public static final RecipeType<RecipeHolder<EvolutionTreeRecipe>> TYPE =
            RecipeType.createRecipeHolderType(EvolutionTreeDisplay.ID);

    @Override
    public ResourceLocation getPluginUid() {
        return EvolutionTreeDisplay.ID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new EvolutionTreeJeiCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null) {
            registration.addRecipes(TYPE, EvolutionTreeDisplay.recipes(connection.getRecipeManager()));
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(AlchemyMatrixBlock.BLOCK.get(), TYPE);
    }
}
