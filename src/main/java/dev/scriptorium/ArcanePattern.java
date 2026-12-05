package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.*;

final class ArcanePattern {
    static boolean is(ItemStack s){return s.is(Bindery.LEAF.get())&&Atlases.tag(s).getBoolean("ArcanePattern");}
    static ItemStack input(ItemStack leaf){var c=leaf.getOrDefault(DataComponents.CONTAINER,ItemContainerContents.EMPTY);return c.getSlots()==10?c.getStackInSlot(0):ItemStack.EMPTY;}
    static ItemStack output(ItemStack leaf){
        return successfulOutput(input(leaf),Patterns.output(leaf));
    }
    /** Readers also normalize leaves written before reinforced books carried their final item key. */
    static ItemStack successfulOutput(ItemStack input,ItemStack output){
        if(!Arcana.book(input)||!output.is(Items.ENCHANTED_BOOK))return output;
        var before=EnchantmentHelper.getEnchantmentsForCrafting(input);
        for(var entry:EnchantmentHelper.getEnchantmentsForCrafting(output).entrySet()){
            var spell=entry.getKey();int rank=entry.getIntValue();
            if(rank>spell.value().getMaxLevel()&&rank>before.getLevel(spell)){
                var result=output.copy();ArcaneStation.reinforce(result);return result;
            }
        }
        return output;
    }
    static boolean write(ItemStack leaf,ItemStack before,ItemStack after){
        if(!ProcessPattern.blank(leaf)||before.isEmpty()||after.isEmpty()||EnchantmentHelper.getEnchantmentsForCrafting(after).isEmpty())return false;
        var slots=NonNullList.withSize(10,ItemStack.EMPTY);slots.set(0,before.copyWithCount(1));
        var out=before.is(Items.BOOK)?before.transmuteCopy(Items.ENCHANTED_BOOK,1):before.copyWithCount(1);
        // Only the enchantments are transferred from the reference sample.
        var changes=EnchantmentHelper.getEnchantmentsForCrafting(after);
        EnchantmentHelper.updateEnchantments(out,v->changes.entrySet().forEach(e->v.set(e.getKey(),Math.max(v.getLevel(e.getKey()),e.getIntValue()))));
        if(ItemStack.isSameItemSameComponents(before,out))return false;
        out=successfulOutput(before,out);
        slots.set(9,out);leaf.set(DataComponents.CONTAINER,ItemContainerContents.fromItems(slots));Atlases.edit(leaf,t->t.putBoolean("ArcanePattern",true));
        leaf.set(DataComponents.CUSTOM_NAME,Component.literal("Enchantment pattern • ").append(out.getHoverName()));return true;
    }
    record Price(int xp,int gnosis,boolean fragile){}
    static Price price(ArcaneStation s,ItemStack input,ItemStack output){
        var have=EnchantmentHelper.getEnchantmentsForCrafting(input);int xp=0,g=0;
        var result=input.is(Items.BOOK)?input.transmuteCopy(Items.ENCHANTED_BOOK,1):input.copyWithCount(1);boolean above=false;
        for(var e:EnchantmentHelper.getEnchantmentsForCrafting(output).entrySet()){
            var ench=e.getKey();int old=have.getLevel(ench),level=e.getIntValue();if(level<=old)continue;
            if(!s.learned.contains(ench.getRegisteredName())||level>Arcana.cap(ench)||!Arcana.supports(s,result,ench))return null;
            xp+=Arcana.cost(level)-Arcana.cost(old);if(level>ench.value().getMaxLevel()){g++;above=true;}result=Arcana.inscribed(result,ench,level);
        }
        boolean fragile=above&&Arcana.book(input);
        if(fragile)ArcaneStation.reinforce(result);
        return xp>0&&ItemStack.isSameItemSameComponents(result,successfulOutput(input,output))?new Price(xp,g,fragile):null;
    }
}
