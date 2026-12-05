package dev.scriptorium;

import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;

final class ScholarComfort {
    static final Supplier<ComfortFixture> DEPOSIT=fixture("deposit_lectern"),REGISTER=fixture("library_register"),BELL=fixture("library_bell");
    static final Supplier<BlockEntityType<ComfortRegister>> DESK=Scriptorium.ENTITIES.register("comfort_register",()->
        BlockEntityType.Builder.of(ComfortRegister::new,REGISTER.get()).build(null));
    static final Supplier<MenuType<ComfortMenu>> MENU=Scriptorium.MENUS.register("scholars_comfort",()->
        new MenuType<>(ComfortMenu::new,FeatureFlags.DEFAULT_FLAGS));
    static final Supplier<ComfortTool> SATCHEL=tool("courier_satchel"),FAVOURITE=tool("favourite_bookmark"),LOCATOR=tool("volume_locator"),
        TRANSCRIPTION=tool("transcription_seal"),ARCHITECT=tool("architects_index"),CHRONICLE=tool("chronicle_of_transactions"),CONSERVATION=tool("conservation_seal");
    static final Supplier<RecoveryVolume> RECOVERY=NewContent.item("recovery_volume",RecoveryVolume::new);
    private static Supplier<ComfortTool> tool(String id){return NewContent.item(id,()->new ComfortTool(id));}
    private static Supplier<ComfortFixture> fixture(String id){return NewContent.furniture(id,()->{var props=BlockBehaviour.Properties.ofFullCopy(Blocks.LECTERN).noOcclusion();return id.equals("library_register")?new ComfortFixture.Register(props):new ComfortFixture(id,props);});}
    static void init(IEventBus bus){NeoForge.EVENT_BUS.addListener(ScholarComfort::pickup);}
    static void say(Player p,String msg){p.displayClientMessage(Component.literal(msg),true);}
    static CompoundTag settings(Player p){return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);}
    static long locks(Player p){var t=settings(p);return t.contains("ComfortLocks")?t.getLong("ComfortLocks"):511L;}
    static void toggleLock(Player p,int slot){
        if(slot<0||slot>=36)return;var t=settings(p);t.putLong("ComfortLocks",locks(p)^(1L<<slot));p.getPersistentData().put(Player.PERSISTED_NBT_TAG,t);
    }
    static int deposit(Player p,LibraryIndex index,ItemStack sample,int limit){
        if(!index.allows(Connections.DEPOSIT))return 0;
        int total=0;long locks=locks(p);
        for(int i=0;i<36&&total<limit;i++){
            ItemStack carried=p.getInventory().getItem(i);
            if((locks&(1L<<i))!=0||carried.isEmpty()||(!sample.isEmpty()&&!ItemStack.isSameItemSameComponents(sample,carried)))continue;
            int amount=Math.min(limit-total,carried.getCount());int filed=index.fileRetained(carried.copyWithCount(amount));
            if(filed>0){carried.shrink(filed);total+=filed;}
        }
        if(total>0)p.getInventory().setChanged();return total;
    }
    static void pickup(ItemEntityPickupEvent.Post e){
        if(!(e.getPlayer() instanceof ServerPlayer p))return;
        var original=e.getOriginalStack();int acquired=original.getCount()-e.getCurrentStack().getCount();
        if(acquired<=0||original.is(SATCHEL.get()))return;
        for(int slot=0;slot<p.getInventory().getContainerSize();slot++){
            var bag=p.getInventory().getItem(slot);
            if(!bag.is(SATCHEL.get())||Atlases.tag(bag).getBoolean("Paused"))continue;
            var lib=ComfortTool.nearby(p,bag);
            if(lib!=null)try(lib){int moved=deposit(p,lib,original,acquired);acquired-=moved;if(acquired<=0)return;}
        }
    }
    static int storeRecovery(LibraryIndex lib,ItemStack item){
        int remaining=item.getCount();if(remaining==0)return 0;lib.refresh();
        for(var shelf:lib.shelvesFor(Connections.CRAFT))for(int i=0;i<ShelfEntity.SLOTS;i++){
            var book=shelf.book(i);if(!book.is(RECOVERY.get()))continue;
            int stored=RecoveryVolume.accept(book,item,remaining);remaining-=stored;if(stored>0)shelf.contentsChanged();if(remaining==0)return item.getCount();
        }return item.getCount()-remaining;
    }
    static void salvage(BinderyEntity desk,ItemStack item){
        if(item.isEmpty())return;
        var level=desk.world();var origin=desk.getBlockPos();var lib=desk.craftIndex();
        item.shrink(storeRecovery(lib,item));
        if(!item.isEmpty()&&!(level.getBlockState(origin).getBlock() instanceof LibraryBlock)){
            var neighbours=new LinkedHashSet<>(LibraryLinks.get(level).neighbors(origin));
            for(var side:Direction.values())neighbours.add(origin.relative(side));
            for(var pos:neighbours){
                if(!level.hasChunkAt(pos)||!(level.getBlockState(pos).getBlock() instanceof LibraryBlock))continue;
                try(var branch=new LibraryIndex(level,pos)){
                    branch.production=true;
                    if(branch.allows(Connections.CRAFT))item.shrink(storeRecovery(branch,item));
                }
                if(item.isEmpty())break;
            }
        }
        if(!item.isEmpty()){var p=desk.getBlockPos();net.minecraft.world.Containers.dropItemStack(desk.world(),p.getX()+.5,p.getY()+.5,p.getZ()+.5,item);}
    }
}
