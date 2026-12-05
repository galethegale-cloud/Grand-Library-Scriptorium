package dev.scriptorium;
import java.util.Optional;
import java.util.function.Supplier;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.transfer.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.crafting.*;
import net.neoforged.neoforge.network.PacketDistributor;
final class JeiPageTransfer<M extends AbstractContainerMenu> implements IRecipeTransferHandler<M,RecipeHolder<CraftingRecipe>>{
 final Class<M> type;final Supplier<MenuType<M>> menu;
 JeiPageTransfer(Class<M> t,Supplier<MenuType<M>> m){type=t;menu=m;}
 public Class<? extends M> getContainerClass(){return type;}public Optional<MenuType<M>> getMenuType(){return Optional.of(menu.get());}
 public mezz.jei.api.recipe.RecipeType<RecipeHolder<CraftingRecipe>> getRecipeType(){return RecipeTypes.CRAFTING;}
 public IRecipeTransferError transferRecipe(M m,RecipeHolder<CraftingRecipe> r,IRecipeSlotsView view,Player p,boolean max,boolean execute){if(execute)PacketDistributor.sendToServer(new PageTransfer(m.containerId,r.id(),max));return null;}
}
