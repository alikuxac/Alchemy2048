package com.alikuxac.alchemy2048.compat.emi;

import com.alikuxac.alchemy2048.block.AlchemyMatrixBlock;
import com.alikuxac.alchemy2048.compat.EvolutionTreeDisplay;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.network.chat.Component;

@EmiEntrypoint
public final class AlchemyEmiPlugin implements EmiPlugin {
    public static final EmiRecipeCategory CATEGORY = new EmiRecipeCategory(
            EvolutionTreeDisplay.ID, EmiStack.of(AlchemyMatrixBlock.BLOCK.get())) {
        @Override
        public Component getName() {
            return Component.translatable("recipe.alchemy2048.evolution_tree");
        }
    };

    @Override
    public void register(EmiRegistry registry) {
        registry.addCategory(CATEGORY);
        registry.addWorkstation(CATEGORY, EmiStack.of(AlchemyMatrixBlock.BLOCK.get()));
        for (var holder : EvolutionTreeDisplay.recipes(registry.getRecipeManager())) {
            registry.addRecipe(new EvolutionTreeEmiRecipe(holder));
        }
    }
}
