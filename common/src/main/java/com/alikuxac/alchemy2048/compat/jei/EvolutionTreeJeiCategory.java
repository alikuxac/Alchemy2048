package com.alikuxac.alchemy2048.compat.jei;

import com.alikuxac.alchemy2048.block.AlchemyMatrixBlock;
import com.alikuxac.alchemy2048.compat.EvolutionTreeDisplay;
import com.alikuxac.alchemy2048.recipe.EvolutionTreeRecipe;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

public final class EvolutionTreeJeiCategory implements IRecipeCategory<RecipeHolder<EvolutionTreeRecipe>> {
    private final IDrawable icon;

    public EvolutionTreeJeiCategory(IGuiHelper guiHelper) {
        icon = guiHelper.createDrawableItemStack(new ItemStack(AlchemyMatrixBlock.BLOCK.get()));
    }

    @Override
    public RecipeType<RecipeHolder<EvolutionTreeRecipe>> getRecipeType() {
        return AlchemyJeiPlugin.TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("recipe.alchemy2048.evolution_tree");
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public int getWidth() {
        return EvolutionTreeDisplay.WIDTH;
    }

    @Override
    public int getHeight() {
        return EvolutionTreeDisplay.HEIGHT;
    }

    @Override
    public ResourceLocation getRegistryName(RecipeHolder<EvolutionTreeRecipe> holder) {
        return holder.id();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<EvolutionTreeRecipe> holder, IFocusGroup focuses) {
        var recipe = holder.value();
        builder.addSlot(RecipeIngredientRole.INPUT, 4, 4).setStandardSlotBackground().addIngredients(recipe.starter());
        for (int i = 0; i < recipe.activeLadder().size(); i++) {
            int tier = i + 1;
            builder.addSlot(RecipeIngredientRole.OUTPUT, EvolutionTreeDisplay.tierX(i), EvolutionTreeDisplay.tierY(i))
                    .setStandardSlotBackground().addItemStack(recipe.getItemStackForTier(tier))
                    .addRichTooltipCallback((slot, tooltip) -> {
                        tooltip.add(Component.translatable("gui.alchemy2048.tier_tooltip", tier, 1 << tier));
                        tooltip.add(EvolutionTreeDisplay.tierEnergy(tier));
                    });
        }
    }

    @Override
    public void draw(RecipeHolder<EvolutionTreeRecipe> holder, IRecipeSlotsView slots, GuiGraphics graphics,
                     double mouseX, double mouseY) {
        EvolutionTreeDisplay.draw(graphics, holder.value());
    }
}
