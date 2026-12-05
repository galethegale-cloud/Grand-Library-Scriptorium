package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.*;

final class FamiliarRunes {
    enum Rune {
        HASTE(3,true), BURDEN(3,true), DISCERNMENT(1,true), RECALL(1,true), CONSERVATION(1,true), ACQUISITION(3,true),
        DILIGENCE(3,false), MULTITASKING(2,false), SCHOLARSHIP(3,false), SUBSTITUTION(1,false), FORESIGHT(1,false);
        final int max;final boolean worm;
        final ResourceKey<Enchantment> key;
        Rune(int max,boolean worm){this.max=max;this.worm=worm;key=ResourceKey.create(Registries.ENCHANTMENT,Scriptorium.id(name().toLowerCase(Locale.ROOT)));}
    }
    final FamiliarWorker worker;
    final List<ItemStack> manuscripts=new ArrayList<>();
    FamiliarRunes(FamiliarWorker worker){this.worker=worker;}
    int rank(Rune rune){return (worker.runeBits()>>>(2*rune.ordinal()))&3;}
    private boolean accepts(Rune r){return r.worm==(worker instanceof BookWorm);}
    void set(Rune r,int value){
        if(!accepts(r))return;
        int shift=2*r.ordinal();worker.runeBits((worker.runeBits()&~(3<<shift))|(Math.clamp(value,0,r.max)<<shift));
    }
    Holder<Enchantment> holder(Rune r){return worker.mob().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(r.key);}
    void imprint(ItemStack item){
        var list=new ItemEnchantments.Mutable(item.getOrDefault(DataComponents.ENCHANTMENTS,ItemEnchantments.EMPTY));
        for(var r:Rune.values())if(rank(r)>0)list.set(holder(r),rank(r));
        item.set(DataComponents.ENCHANTMENTS,list.toImmutable());
        Atlases.edit(item,t->t.putBoolean("FamiliarInscribed",true));
    }
    void restore(ItemStack item){
        var list=item.getOrDefault(DataComponents.ENCHANTMENTS,ItemEnchantments.EMPTY);
        if(Atlases.tag(item).getBoolean("FamiliarInscribed"))worker.runeBits(0);
        for(var r:Rune.values())if(accepts(r))set(r,Math.max(rank(r),list.getLevel(holder(r))));
    }
    InteractionResult book(Player p,InteractionHand hand){
        var item=p.getItemInHand(hand);
        if(!item.is(Items.ENCHANTED_BOOK))return InteractionResult.PASS;
        if(worker.mob().level().isClientSide())return InteractionResult.SUCCESS;
        if(!p.mayBuild() || !p.getUUID().equals(worker.familiarOwner())){AtlasResearch.message(p,"Only the assigned owner can enchant this familiar.");return InteractionResult.CONSUME;}
        var list=item.getOrDefault(DataComponents.STORED_ENCHANTMENTS,ItemEnchantments.EMPTY);
        var rest=new ItemEnchantments.Mutable(list);boolean applied=false;
        for(var r:Rune.values()){
            if(!accepts(r))continue;var h=holder(r);int written=Math.min(r.max,list.getLevel(h));
            if(written<=rank(r))continue;set(r,written);rest.set(h,0);applied=true;
        }
        if(applied){
            if(!p.getAbilities().instabuild){
                if(rest.keySet().isEmpty())item.shrink(1);else item.set(DataComponents.STORED_ENCHANTMENTS,rest.toImmutable());
            }
            worker.mob().playSound(net.minecraft.sounds.SoundEvents.ENCHANTMENT_TABLE_USE,.6f,1.15f);
            AtlasResearch.message(p,"The familiar has learned its new enchantments.");
        }else AtlasResearch.message(p,"This book offers no new enchantment for this familiar.");
        return InteractionResult.CONSUME;
    }
    boolean remember(Player p,ItemStack leaf){
        int limit=rank(Rune.SCHOLARSHIP);if(limit==0||!ProcessPattern.fits(leaf,false))return false;
        if(worker.mob().level().isClientSide())return true;
        if(!p.getUUID().equals(worker.familiarOwner())||!p.mayBuild())return true;
        if(manuscripts.size()>=limit){AtlasResearch.message(p,"This Keeper's memory is full.");return true;}
        var copy=leaf.copyWithCount(1);manuscripts.add(copy);leaf.consume(1,p);AtlasResearch.message(p,"Pattern learned. Sneak-use an empty hand to retrieve it.");return true;
    }
    void save(CompoundTag tag){
        var levels=new CompoundTag();for(var r:Rune.values())if(rank(r)>0)levels.putInt(r.name(),rank(r));tag.put("Runes",levels);
        var leaves=new ListTag();for(var leaf:manuscripts)leaves.add(leaf.save(worker.mob().registryAccess()));tag.put("Scholarship",leaves);
    }
    void load(CompoundTag tag){
        worker.runeBits(0);var levels=tag.getCompound("Runes");for(var r:Rune.values())set(r,levels.getInt(r.name()));
        manuscripts.clear();for(var raw:tag.getList("Scholarship",Tag.TAG_COMPOUND))
            if(manuscripts.size()<Rune.SCHOLARSHIP.max)ItemStack.parse(worker.mob().registryAccess(),raw).ifPresent(manuscripts::add);
    }
}
