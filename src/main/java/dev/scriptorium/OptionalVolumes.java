package dev.scriptorium;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
final class OptionalVolumes{
    static boolean loaded(String mod){return ModList.get().isLoaded(mod);}
    static final boolean IRON=loaded("irons_spellbooks"),MEK=loaded("mekanism"),ARS=loaded("ars_nouveau");
    static void init(){if(IRON)IronBridge.families();if(MEK)Volumes.family("chemical","chemical_volume",t->new OptionalResource("chemical","mB",t));if(ARS)Volumes.family("source","source_volume",t->new OptionalResource("source","Source",t));}
    static boolean enabled(String k){
        if(k.startsWith("school")||k.equals("spellbook"))return IRON&&LibraryConfig.on(LibraryConfig.SPELLS)&&(!LibraryConfig.SCHOOL_SWITCHES.containsKey(k)||LibraryConfig.on(LibraryConfig.SCHOOL_SWITCHES.get(k)));
        if(k.equals("chemical"))return MEK&&LibraryConfig.on(LibraryConfig.CHEM);
        if(k.equals("source"))return ARS&&LibraryConfig.on(LibraryConfig.SOURCE);
        return true;
    }
    static boolean spellbook(ItemStack s){return IRON&&enabled("spellbook")&&IronBridge.isBook(s);}
    static boolean schoolMatches(ItemStack book,ItemStack scroll){return IRON&&enabled("spellbook")&&IronBridge.matches(book,scroll);}
}
