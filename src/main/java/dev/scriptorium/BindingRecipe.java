package dev.scriptorium;
import net.minecraft.core.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

final class BindingRecipe extends CustomRecipe{
    BindingRecipe(CraftingBookCategory c){super(c);}
    private ItemStack result(CraftingInput in){
        ItemStack original=ItemStack.EMPTY;int goldPage=0,metal=0;Item material=null;
        for(ItemStack s:in.items())if(!s.isEmpty()){
            if(s.getItem() instanceof Compendium){if(!original.isEmpty())return ItemStack.EMPTY;original=s;}
            else if(s.is(NewContent.GNOSIS.get()))goldPage++;
            else {if(material!=null && material!=s.getItem())return ItemStack.EMPTY;material=s.getItem();metal++;}
        }
        if(!(original.getItem() instanceof Compendium b) || b.tier>=3 || goldPage!=1 || metal!=4)return ItemStack.EMPTY;
        var upgrades=new Item[]{Items.IRON_INGOT,Items.GOLD_INGOT,Items.DIAMOND};
        if(material!=upgrades[b.tier])return ItemStack.EMPTY;
        return original.transmuteCopy(NewContent.BAGS.get(b.tier+1).get(),1);
    }
    @Override public boolean matches(CraftingInput in,Level l){return !result(in).isEmpty();}
    @Override public ItemStack assemble(CraftingInput in,HolderLookup.Provider r){return result(in);}
    @Override public boolean canCraftInDimensions(int w,int h){return w*h>=6;}
    @Override public RecipeSerializer<?> getSerializer(){return NewContent.BIND.get();}
}
