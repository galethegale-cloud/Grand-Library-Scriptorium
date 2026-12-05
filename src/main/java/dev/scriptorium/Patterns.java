package dev.scriptorium;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.*;
final class Patterns {
    static boolean inscribe(CraftingCatalogueMenu menu,Player p){
        var lib=menu.index;var input=menu.grid.asCraftInput();var recipe=lib.level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,input,lib.level);
        if(recipe.isEmpty())return false;
        var leaf=p.getInventory().items.stream().filter(s->ProcessPattern.blank(s)).findFirst().orElse(ItemStack.EMPTY);
        if(leaf.isEmpty()){AtlasResearch.message(p,"Carry a blank Pattern Leaf to record this recipe.");return false;}
        write(leaf,recipe.get(),input,lib.level);p.getInventory().setChanged();AtlasResearch.message(p,"Pattern inscribed.");return true;
    }
    static void write(ItemStack leaf,RecipeHolder<CraftingRecipe> recipe,CraftingInput input,net.minecraft.server.level.ServerLevel level){
        var out=recipe.value().assemble(input,level.registryAccess());if(out.isEmpty())return;
        var slots=NonNullList.withSize(10,ItemStack.EMPTY);for(int i=0;i<input.size();i++)slots.set(i,input.getItem(i).copyWithCount(1));slots.set(9,out.copy());
        leaf.set(DataComponents.CONTAINER,ItemContainerContents.fromItems(slots));
        Atlases.edit(leaf,t->{t.putString("Recipe",recipe.id().toString());t.putInt("Width",input.width());t.putInt("Height",input.height());});
        leaf.set(DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Pattern: "+out.getHoverName().getString()));
    }
    static ItemStack output(ItemStack leaf){var c=leaf.getOrDefault(DataComponents.CONTAINER,ItemContainerContents.EMPTY);return c.getSlots()>9?c.getStackInSlot(9):ItemStack.EMPTY;}
    static CraftingInput input(ItemStack leaf){var t=Atlases.tag(leaf);int w=t.getInt("Width"),h=t.getInt("Height");var c=leaf.getOrDefault(DataComponents.CONTAINER,ItemContainerContents.EMPTY);
        if(w<1||w>3||h<1||h>3||c.getSlots()<10)return CraftingInput.EMPTY;var l=new ArrayList<ItemStack>();for(int i=0;i<w*h;i++)l.add(c.getStackInSlot(i).copyWithCount(1));return CraftingInput.of(w,h,l);}
}
