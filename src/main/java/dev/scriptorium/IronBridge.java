package dev.scriptorium;
import java.util.*;
import io.redspace.ironsspellbooks.api.item.*;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import net.minecraft.world.item.*;

final class IronBridge {
    static final List<String> SCHOOLS=List.of("fire","ice","lightning","holy","ender","blood","evocation","nature","eldritch");
    static void families(){for(String school:SCHOOLS)Volumes.family("school_"+school,school+"_spell_volume",t->new AtlasVolume("school_"+school,t));
        Volumes.family("school_other","scholastic_volume",t->new AtlasVolume("school_other",t));}
    static boolean isBook(ItemStack s){return s.getItem() instanceof ISpellbook;}
    static int capacity(ItemStack s){return ISpellContainer.get(s).getMaxSpellCount();}
    static SpellData spell(ItemStack s){return s.getItem() instanceof IScroll?ISpellContainer.get(s).getSpellAtIndex(0):SpellData.EMPTY;}
    static String school(ItemStack s){var d=spell(s);return d==null||d==SpellData.EMPTY||d.getLevel()<=0?"":d.getSpell().getSchoolType().getId().toString();}
    static String family(String id){if(id.startsWith("irons_spellbooks:")&&SCHOOLS.contains(id.substring("irons_spellbooks:".length())))return "school_"+id.substring("irons_spellbooks:".length());return "school_other";}
    static boolean matches(ItemStack book,ItemStack s){String id=school(s);if(id.isEmpty())return false;
        String kind=((Volume)book.getItem()).kind;return kind.equals(family(id))&&(!kind.equals("school_other")||id.equals(Atlases.tag(book).getString("School")));}
    static ItemStack scroll(SpellSlot d){var s=new ItemStack(ItemRegistry.SCROLL.get());ISpellContainer.createScrollContainer(d.getSpell(),d.getLevel(),s);return s;}
    static List<Inscription> pages(ItemStack book){var m=new LinkedHashMap<ItemKey,Integer>();for(var d:ISpellContainer.get(book).getActiveSpells())
        if(!d.isLocked())m.merge(new ItemKey(scroll(d)),1,Integer::sum);return m.entrySet().stream().map(e->new Inscription(e.getKey(),e.getValue())).toList();}
    static int insert(ItemStack book,ItemStack s,int limit,boolean sim){
        var d=spell(s);if(d==null||d==SpellData.EMPTY||d.getLevel()<1||limit<=0)return 0;
        var c=ISpellContainer.get(book).mutableCopy();int slot=c.getNextAvailableIndex();
        if(slot<0||!c.addSpellAtIndex(d.getSpell(),d.getLevel(),slot,false))return 0;
        // A real spellbook only preserves spell and level. Reject custom scroll components it cannot represent.
        var check=c.getActiveSpells().stream().filter(x->x.index()==slot).findFirst().orElse(null);
        if(check==null||!ItemStack.isSameItemSameComponents(s,scroll(check)))return 0;
        if(!sim)ISpellContainer.set(book,c.toImmutable());return 1;
    }
    static ItemStack take(ItemStack book,ItemKey key,int limit,boolean sim){
        if(limit<=0)return ItemStack.EMPTY;var c=ISpellContainer.get(book).mutableCopy();
        for(var slot:c.getActiveSpells())if(!slot.isLocked()){var item=scroll(slot);if(key.equals(new ItemKey(item))&&c.removeSpellAtIndex(slot.index())){
            if(!sim)ISpellContainer.set(book,c.toImmutable());return item;}}
        return ItemStack.EMPTY;
    }
}
