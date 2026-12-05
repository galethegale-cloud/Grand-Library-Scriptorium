package dev.scriptorium;
import java.util.Optional;
import mezz.jei.api.*;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.builder.IClickableIngredientFactory;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.registration.*;
import mezz.jei.api.runtime.IClickableIngredient;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

@JeiPlugin
public final class JeiSupport implements IModPlugin {
    @Override public ResourceLocation getPluginUid(){return Scriptorium.id("library");}
    @Override public void registerGuiHandlers(IGuiHandlerRegistration registry){
        registry.addGuiContainerHandler(CatalogueScreen.class,new IGuiContainerHandler<CatalogueScreen>(){
            @Override public Optional<? extends IClickableIngredient<?>> getClickableIngredientUnderMouse(IClickableIngredientFactory factory,CatalogueScreen screen,double x,double y){
                ItemStack row=screen.ingredientAt(x,y);return row.isEmpty()?Optional.empty():factory.createBuilder(row).buildWithArea((int)x,(int)y,1,1);
            }
        });
        registry.addGuiContainerHandler(AtlasScreen.class,new IGuiContainerHandler<AtlasScreen>(){
            @Override public Optional<? extends IClickableIngredient<?>> getClickableIngredientUnderMouse(IClickableIngredientFactory f,AtlasScreen s,double x,double y){
                var stack=s.mapAt(x,y);return stack.isEmpty()?Optional.empty():f.createBuilder(stack).buildWithArea((int)x,(int)y,1,1);
            }
        });
        registry.addRecipeClickArea(LibraryCraftScreen.class,90,32,22,16,RecipeTypes.CRAFTING);
        registry.addRecipeClickArea(ScribeScreen.class,76,52,24,23,RecipeTypes.CRAFTING);
        registry.addRecipeClickArea(CraftingDeskScreen.class,21,94,25,16,RecipeTypes.CRAFTING);
    }
    @Override public void registerRecipeTransferHandlers(IRecipeTransferRegistration registry){
        registry.addRecipeTransferHandler(new JeiCookingTransfer<>(RecipeTypes.SMELTING),RecipeTypes.SMELTING);
        registry.addRecipeTransferHandler(new JeiCookingTransfer<>(RecipeTypes.BLASTING),RecipeTypes.BLASTING);
        registry.addRecipeTransferHandler(new JeiCookingTransfer<>(RecipeTypes.SMOKING),RecipeTypes.SMOKING);
        registry.addRecipeTransferHandler(new JeiPageTransfer<>(LibraryCraftMenu.class,Workshop.CRAFT),RecipeTypes.CRAFTING);
        registry.addRecipeTransferHandler(new JeiPageTransfer<>(ScribeMenu.class,Workshop.PATTERN),RecipeTypes.CRAFTING);
        registry.addRecipeTransferHandler(new JeiPageTransfer<>(CraftingCatalogueMenu.class,NewContent.CRAFT_MENU),RecipeTypes.CRAFTING);
    }
}
