package dev.scriptorium;
import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
final class VolumeRecipe extends CustomRecipe{
    VolumeRecipe(CraftingBookCategory c){super(c);}
    ItemStack result(CraftingInput in){
        List<ItemStack> books=new ArrayList<>();int gnosis=0;Item sample=null;
        for(ItemStack s:in.items())if(!s.isEmpty()){
            if(s.getItem() instanceof Volume)books.add(s);
            else if(s.is(NewContent.GNOSIS.get()))gnosis++;
            else if(sample==null)sample=s.getItem();else return ItemStack.EMPTY;
        }
        if(books.isEmpty())return ItemStack.EMPTY;
        Volume volume=(Volume)books.getFirst().getItem();
        if(books.size()==1&&gnosis==0&&sample==null)return volume.blank();
        if(!OptionalVolumes.enabled(volume.kind)||gnosis!=1||sample==null||volume instanceof EndlessItemVolume||volume instanceof EndlessFluidVolume)return ItemStack.EMPTY;
        if(books.size()==1 && volume.kind.equals("item")&&volume.tier==0&&StorageVolume.inscription(books.getFirst())==null){
            var id=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(sample).toString();
            if(id.equals("mekanism:ingot_osmium")&&OptionalVolumes.enabled("chemical"))return new ItemStack(Volumes.at("chemical",0));
            if(id.equals("ars_nouveau:source_gem")&&OptionalVolumes.enabled("source"))return new ItemStack(Volumes.at("source",0));
            if(OptionalVolumes.enabled("spellbook"))for(ItemStack s:in.items())if(s.getItem()==sample){
                String school=IronBridge.school(s);if(!school.isEmpty()){String kind=IronBridge.family(school);if(!OptionalVolumes.enabled(kind))return ItemStack.EMPTY;
                    var out=new ItemStack(Volumes.at(kind,0));Atlases.edit(out,t->t.putString("School",school));Atlases.add(out,s,1,64,false);return out;}
            }
        }
        if(books.size()==1 && volume.tier==3 && Volumes.endless() && Volumes.END.containsKey(sample)){
            var result=Volumes.END.get(sample).get();boolean isFluid=result instanceof EndlessFluidVolume;
            if(isFluid!=volume.kind.equals("fluid")||!isFluid&&!volume.kind.equals("item"))return ItemStack.EMPTY;
            var data=StorageVolume.inscription(books.getFirst());
            if(data!=null&&data.count()>0||volume instanceof ResourceVolume r&&r.amount(books.getFirst())>0)return ItemStack.EMPTY;
            return new ItemStack(result);
        }
        if(!Volumes.TYPES.containsKey(volume.kind)||books.size()!=4||volume.tier==3||books.stream().anyMatch(s->s.getItem()!=volume))return ItemStack.EMPTY;
        Item catalyst=switch(volume.tier){case 0->Items.DIAMOND;case 1->Items.DIAMOND_BLOCK;default->Items.NETHERITE_INGOT;};
        if(sample!=catalyst)return ItemStack.EMPTY;
        return volume.combine(books,Volumes.at(volume.kind,volume.tier+1));
    }
    @Override public boolean matches(CraftingInput in,Level l){return !result(in).isEmpty();}
    @Override public ItemStack assemble(CraftingInput in,HolderLookup.Provider r){return result(in);}
    @Override public boolean canCraftInDimensions(int w,int h){return w*h>0;}
    @Override public RecipeSerializer<?> getSerializer(){return Volumes.RECIPE.get();}
}
