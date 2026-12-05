package dev.scriptorium;

import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.*;
import net.minecraft.core.component.*;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.capabilities.*;

final class Arcana {
    static final Supplier<Block> PLINTH=part("arcane_plinth"),HARMONY=part("concordance_plinth"),CURSES=part("ominous_plinth"),BATCH=part("chorus_plinth");
    static final Supplier<Block> CATALOGUE=NewContent.furniture("enchantment_catalogue",Teaching::new);
    static final Supplier<Item> SEAL=NewContent.item("ominous_binding",()->new Item(new Item.Properties()));
    static final Supplier<DataComponentType<CustomData>> MEMORY=Scriptorium.COMPONENTS.register("enchanter_memory",()->DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).build());
    static final Supplier<EntityType<ArcaneScribe>> SCRIBE=Bindery.MOBS.register("arcane_scribe",()->EntityType.Builder.of(ArcaneScribe::new,MobCategory.CREATURE).sized(.35f,.6f).clientTrackingRange(8).build("scriptorium:arcane_scribe"));
    static final Supplier<BlockEntityType<ArcaneStation>> STATIONS=Scriptorium.ENTITIES.register("arcane_station",()->BlockEntityType.Builder.of(ArcaneStation::new,ArchiveTable.TABLE.get(),NewContent.PRESS.get()).build(null));
    static Supplier<Block> part(String name){return NewContent.furniture(name,()->new LibraryBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.CHISELED_BOOKSHELF)));}
    static void init(IEventBus bus){
        bus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent e)->e.put(SCRIBE.get(),Allay.createAttributes().build()));
        bus.addListener((RegisterCapabilitiesEvent e)->e.registerBlockEntity(Capabilities.ItemHandler.BLOCK,STATIONS.get(),(s,side)->s.port));
        NeoForge.EVENT_BUS.addListener(Arcana::convert);
    }
    static void convert(PlayerInteractEvent.EntityInteract e){
        var p=e.getEntity();var held=p.getItemInHand(e.getHand());
        if(!(e.getTarget() instanceof Allay a)||a instanceof ArcaneScribe||!held.is(Items.WRITABLE_BOOK))return;
        if(!a.getMainHandItem().isEmpty()||!p.mayBuild()||!p.level().mayInteract(p,a.blockPosition()))return;
        e.setCanceled(true);e.setCancellationResult(InteractionResult.sidedSuccess(p.level().isClientSide()));
        if(p.level() instanceof ServerLevel l){
            var liked=a.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.LIKED_PLAYER);
            if(liked.isPresent()&&!liked.get().equals(p.getUUID()))return;
            var contents=a.getInventory();var pocket=new ArrayList<ItemStack>();for(int i=0;i<contents.getContainerSize();i++)pocket.add(contents.removeItemNoUpdate(i));
            var s=a.convertTo(SCRIBE.get(),true);
            if(s==null){for(int i=0;i<pocket.size();i++)contents.setItem(i,pocket.get(i));return;}
            for(int i=0;i<pocket.size();i++)s.getInventory().setItem(i,pocket.get(i));
            s.owner=p.getUUID();s.getBrain().setMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.LIKED_PLAYER,s.owner);
            s.setPersistenceRequired();s.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.WRITABLE_BOOK));held.consume(1,p);
            l.sendParticles(net.minecraft.core.particles.ParticleTypes.ENCHANT,s.getX(),s.getY(),s.getZ(),20,.4,.4,.4,.8);
        }
    }
    static ArcaneStation station(LibraryIndex idx){
        return idx!=null&&idx.archiveDesk()!=null&&idx.level.getBlockEntity(idx.archiveDesk()) instanceof ArcaneStation a?a:null;
    }
    static int cost(int level){return (int)ResourceVolume.pointsAtLevel(level*10);}
    static boolean book(ItemStack i){return i.is(Items.BOOK)||i.is(Items.ENCHANTED_BOOK);}
    static boolean cursed(Holder<Enchantment> e){return e.is(EnchantmentTags.CURSE);}
    static int cap(Holder<Enchantment> e){
        int n=e.value().getMaxLevel()==1?1:LibraryConfig.value(LibraryConfig.ENCHANT_CAP);
        for(var line:LibraryConfig.SPELL_CAPS.get()){int sep=line.lastIndexOf('=');if(sep>0&&line.substring(0,sep).equals(e.getRegisteredName()))try{return Math.clamp(Integer.parseInt(line.substring(sep+1)),1,n);}catch(NumberFormatException ex){continue;}}
        return n;
    }
    static boolean supports(ArcaneStation s,ItemStack item,Holder<Enchantment> e){
        if(cursed(e)&&(s==null||!s.has(CURSES.get())))return false;
        var wide=s!=null&&s.has(HARMONY.get());if(!book(item)&&!item.supportsEnchantment(e)&&(!wide||item.getMaxStackSize()!=1||LibraryConfig.SPELL_EXCLUSIONS.get().contains(e.getRegisteredName())))return false;
        for(var other:EnchantmentHelper.getEnchantmentsForCrafting(item).keySet())if(!other.equals(e)&&!Enchantment.areCompatible(other,e)&&!LibraryConfig.ALLOW_CONFLICTS.get()
            &&(!wide||LibraryConfig.SPELL_EXCLUSIONS.get().contains(e.getRegisteredName())||LibraryConfig.SPELL_EXCLUSIONS.get().contains(other.getRegisteredName())))return false;
        return true;
    }
    static ItemStack inscribed(ItemStack input,Holder<Enchantment> e,int rank){
        var result=input.is(Items.BOOK)?input.transmuteCopy(Items.ENCHANTED_BOOK,1):input.copyWithCount(1);
        EnchantmentHelper.updateEnchantments(result,ench->ench.set(e,rank));return result;
    }
    static class Teaching extends LibraryFurniture {
        Teaching(){super(BlockBehaviour.Properties.ofFullCopy(Blocks.LECTERN).noOcclusion());}
        protected ItemInteractionResult useItemOn(ItemStack book,BlockState state,Level w,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit){
            if(!book.is(Items.ENCHANTED_BOOK))return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if(w instanceof ServerLevel l)try(var lib=new LibraryIndex(l,pos).as(p)){
                if(lib.allows(Connections.EDIT)){var s=station(lib);if(s==null)AtlasResearch.message(p,"Connect the Catalogue to an Enchanter's Archive.");else s.teach(p,book);}
            }return ItemInteractionResult.sidedSuccess(w.isClientSide());
        }
        protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos p,Player who,BlockHitResult hit){
            if(l instanceof ServerLevel server)ArchiveMenu.open(who,server,p);return InteractionResult.sidedSuccess(l.isClientSide());
        }
    }
}
