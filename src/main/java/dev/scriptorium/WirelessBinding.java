package dev.scriptorium;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
final class WirelessBinding extends CustomRecipe {
    WirelessBinding(CraftingBookCategory c){super(c);}
    ItemStack result(CraftingInput in){ItemStack bag=ItemStack.EMPTY;int wither=0,warden=0,metal=0;
        for(var s:in.items())if(!s.isEmpty()){
            if(s.getItem() instanceof Compendium comp&&comp.tier==3&&bag.isEmpty()&&!Wireless.enabled(s))bag=s;
            else if(s.is(Items.NETHERITE_INGOT))metal++;
            else if(s.getItem() instanceof AtlasVolume v&&v.kind.equals("creature")){switch(Atlases.tag(s).getString("Subject")){case "minecraft:wither"->wither++;case "minecraft:warden"->warden++;default->{return ItemStack.EMPTY;}}}
            else return ItemStack.EMPTY;
        }
        if(bag.isEmpty()||metal!=1||warden!=1||wither!=1)return ItemStack.EMPTY;
        var result=bag.copyWithCount(1);Atlases.edit(result,t->t.putBoolean("Wireless",true));return result;
    }
    public boolean matches(CraftingInput in,Level l){return !result(in).isEmpty();}
    public ItemStack assemble(CraftingInput in,HolderLookup.Provider r){return result(in);}
    public boolean canCraftInDimensions(int w,int h){return w*h>=4;}
    public RecipeSerializer<?> getSerializer(){return Atlases.WIRELESS.get();}
}
