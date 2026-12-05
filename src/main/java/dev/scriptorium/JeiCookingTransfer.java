package dev.scriptorium;

import java.util.Optional;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.crafting.*;
import net.neoforged.neoforge.network.PacketDistributor;

record JeiCookingTransfer<T extends AbstractCookingRecipe>(RecipeType<RecipeHolder<T>> type) implements IRecipeTransferHandler<ScribeMenu,RecipeHolder<T>> {
    public Class<ScribeMenu> getContainerClass() {return ScribeMenu.class;}
    public Optional<MenuType<ScribeMenu>> getMenuType(){return Optional.of(Workshop.PATTERN.get());}
    public RecipeType<RecipeHolder<T>> getRecipeType(){return type;}
    public IRecipeTransferError transferRecipe(ScribeMenu menu,RecipeHolder<T> recipe,IRecipeSlotsView slots,Player player,boolean max,boolean execute) {
        if(execute) PacketDistributor.sendToServer(new PageTransfer(menu.containerId,recipe.id(),false));
        return null;
    }
}
