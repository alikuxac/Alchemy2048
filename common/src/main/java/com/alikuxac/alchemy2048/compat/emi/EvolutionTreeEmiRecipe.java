package com.alikuxac.alchemy2048.compat.emi;

import com.alikuxac.alchemy2048.compat.EvolutionTreeDisplay;
import com.alikuxac.alchemy2048.recipe.EvolutionTreeRecipe;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.List;

public final class EvolutionTreeEmiRecipe implements EmiRecipe {
    private final RecipeHolder<EvolutionTreeRecipe> holder;
    private final List<EmiIngredient> inputs;
    private final List<EmiStack> outputs;

    public EvolutionTreeEmiRecipe(RecipeHolder<EvolutionTreeRecipe> holder) {
        this.holder = holder;
        inputs = List.of(EmiIngredient.of(holder.value().starter()));
        outputs = holder.value().activeLadder().stream().map(EmiStack::of).toList();
    }

    @Override
    public EmiRecipeCategory getCategory() {
        return AlchemyEmiPlugin.CATEGORY;
    }

    @Override
    public ResourceLocation getId() {
        return holder.id();
    }

    @Override
    public RecipeHolder<?> getBackingRecipe() {
        return holder;
    }

    @Override
    public List<EmiIngredient> getInputs() {
        return inputs;
    }

    @Override
    public List<EmiStack> getOutputs() {
        return outputs;
    }

    @Override
    public boolean supportsRecipeTree() {
        // A puzzle has no fixed input count or guaranteed set of outputs.
        return false;
    }

    @Override
    public int getDisplayWidth() {
        return EvolutionTreeDisplay.WIDTH;
    }

    @Override
    public int getDisplayHeight() {
        return EvolutionTreeDisplay.HEIGHT;
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        widgets.addDrawable(0, 0, getDisplayWidth(), getDisplayHeight(),
                (graphics, mouseX, mouseY, delta) -> EvolutionTreeDisplay.draw(graphics, holder.value()));
        widgets.addSlot(inputs.getFirst(), 3, 3);
        for (int i = 0; i < outputs.size(); i++) {
            int tier = i + 1;
            widgets.addSlot(outputs.get(i), EvolutionTreeDisplay.tierX(i) - 1, EvolutionTreeDisplay.tierY(i) - 1)
                    .recipeContext(this)
                    .appendTooltip(Component.translatable("gui.alchemy2048.tier_tooltip", tier, 1 << tier))
                    .appendTooltip(() -> ClientTooltipComponent.create(
                            EvolutionTreeDisplay.tierEnergy(tier).getVisualOrderText()));
        }
    }
}
