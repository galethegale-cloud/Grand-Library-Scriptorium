package dev.scriptorium;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("scriptorium")
@PrefixGameTestTemplate(false)
public final class StabilizationGameTests {
    @GameTest(template="hall")
    public static void archiveWritesTenAtApprovedXpCost(GameTestHelper h) {
        var l=h.getLevel();
        var root=new BlockPos(1,1,1);
        var sharp=l.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.SHARPNESS);
        h.setBlock(root,ArchiveTable.TABLE.get());
        for(int i=0;i<75;i++) {
            var pos=root.offset(1+i%5,i/25,i/5%5);h.setBlock(pos,Scriptorium.SHELF.get());
            ShelfEntity shelf=h.getBlockEntity(pos);
            for(int slot=0;slot<6;slot++) {
                var item=new ItemStack(Scriptorium.VOLUME.get());
                if(i==0 && slot==0){item=new ItemStack(Items.ENCHANTED_BOOK);item.enchant(sharp,5);}
                shelf.mount(slot,item);
            }
        }
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        p.getInventory().setItem(0,new ItemStack(Armaments.SWORD.get()));
        p.giveExperiencePoints(30970);
        var session=new ArchiveSession(p);
        try {
            session.connect(new LibraryIndex(l,h.absolutePos(root)));
            for(int i=0;i<12;i++)session.control(ArchiveSession.HIGHER);
            h.assertTrue(session.data.get(ArchiveSession.LEVEL)==10 && session.data.get(ArchiveSession.COST)==30970,"X equals the raw XP for player level 100");
            h.assertTrue(session.data.get(ArchiveSession.STATUS)==ArchiveSession.NEED_GNOSIS && !session.apply(session.data.get(ArchiveSession.TICKET)),"No above-cap enchant without Gnosis");
            p.getInventory().setItem(1,new ItemStack(NewContent.GNOSIS.get(),2));
            session.update();h.assertTrue(session.apply(session.data.get(ArchiveSession.TICKET)),"Applied X");
            var loaded=ItemStack.parse(l.registryAccess(),p.getMainHandItem().save(l.registryAccess())).orElseThrow();
            h.assertTrue(loaded.getTagEnchantments().getLevel(sharp)==10 && loaded.getEnchantmentLevel(sharp)==11,"Actual X and effective XI survive serialization");
            h.assertTrue(ResourceVolume.playerPoints(p)==0 && p.getInventory().getItem(1).getCount()==1,"Precisely one Gnosis and 30970 XP consumed");
        } finally {session.close();}
        h.succeed();
    }

    @GameTest(template="room")
    public static void wandProtectsOneNamedFamiliarAndItsParcel(GameTestHelper h) {
        var level=h.getLevel();var player=h.makeMockPlayer(GameType.SURVIVAL);
        var wand=new ItemStack(FamiliarRecovery.WAND.get());
        player.setItemInHand(InteractionHand.MAIN_HAND,wand);
        var worm=h.spawn(Bindery.WORM.get(),1,2,2);worm.tame(player);
        var id=worm.getUUID();worm.setCustomName(Component.literal("Margin"));
        worm.cargo=new ItemStack(Items.AMETHYST_SHARD,7);
        worm.dest=h.absolutePos(new BlockPos(3,2,3));worm.filters.add(new ItemKey(worm.cargo));
        var target=worm.dest;
        var stranger=h.makeMockPlayer(GameType.SURVIVAL);
        // Mock players share a default name/UUID on some runtimes. Give the visitor a distinct identity.
        stranger.setUUID(java.util.UUID.randomUUID());
        wand.interactLivingEntity(stranger,worm,InteractionHand.MAIN_HAND);
        h.assertTrue(worm.isAlive(),"Owner protected");
        for(int i=1;i<36;i++)player.getInventory().setItem(i,new ItemStack(Items.STONE,64));
        wand.interactLivingEntity(player,worm,InteractionHand.MAIN_HAND);
        h.assertTrue(worm.isAlive(),"Full pockets keep familiar in world");
        player.getInventory().setItem(1,ItemStack.EMPTY);
        player.interactOn(worm,InteractionHand.MAIN_HAND);
        var portable=player.getInventory().getItem(1);
        h.assertTrue(worm.isRemoved() && portable.is(FamiliarRecovery.WORM.get()),"Normal wand interaction captures");
        var replay=portable.copy();
        var pos=new BlockPos(4,2,3);
        h.setBlock(pos,Blocks.STONE);h.setBlock(pos.above(),Blocks.STONE);
        player.getInventory().selected=1;
        var hit=WorkshopGameTests.hit(player,h.absolutePos(pos));
        portable.getItem().useOn(hit);
        h.assertTrue(portable.getCount()==1 && worm.isRemoved(),"Blocked placement preserves item");
        h.setBlock(pos.above(),Blocks.AIR);
        // Removal from the server entity lookup completes at the tick boundary.
        h.runAfterDelay(2,()->{
            portable.getItem().useOn(hit);
            var restored=level.getEntity(id);
            h.assertTrue(portable.isEmpty() && restored instanceof BookWorm,"Exactly one worm redeployed with original UUID");
            var same=(BookWorm)restored;
            h.assertTrue(same.cargo.getCount()==7 && same.dest.equals(target) && player.getUUID().equals(same.getOwnerUUID()) && same.allowed(same.cargo)
                && same.getName().getString().equals("Margin"),"Name, ownership, parcel, filter and route retained");
            player.getInventory().setItem(1,replay);
            replay.getItem().useOn(WorkshopGameTests.hit(player,h.absolutePos(pos.east())));
            h.assertTrue(replay.getCount()==1 && level.getEntity(id)==same,"Replayed item cannot spawn a second familiar");
            h.succeed();
        });
    }

    @GameTest(template="room")
    public static void blockedOrdersAndInterfacePreserveInventory(GameTestHelper h) {
        var level=h.getLevel();
        var origin=new BlockPos(2,2,2);
        h.setBlock(origin,Scriptorium.SHELF.get());h.setBlock(origin.east(),Bindery.COMBINER.get());h.setBlock(origin.west(),Bindery.PORT.get());
        ShelfEntity shelf=h.getBlockEntity(origin);BinderyEntity desk=h.getBlockEntity(origin.east()),port=h.getBlockEntity(origin.west());
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        var keeper=h.spawn(Bindery.KEEPER.get(),3,2,3);keeper.assign(level,desk,player);
        var wanted=new ItemKey(new ItemStack(Items.OAK_PLANKS));
        desk.patterns.set(0,BinderyGameTests.pattern(h,List.of(new ItemStack(Items.OAK_LOG)),1,1));
        shelf.mount(0,new ItemStack(Scriptorium.VOLUME.get()));shelf.insert(0,new ItemStack(Items.OAK_LOG,2),2,false);
        shelf.mount(1,new ItemStack(Scriptorium.VOLUME.get()));
        int capacity=StorageVolume.capacity(new ItemStack(Items.OAK_PLANKS));
        for(int left=capacity-2;left>0;left-=64)shelf.insert(1,new ItemStack(Items.OAK_PLANKS,Math.min(64,left)),64,false);
        desk.enqueue(wanted);
        var live=desk.index();
        h.assertTrue(!new LibraryCrafting(live).advance(wanted,desk) && desk.queued()==1,"Partial output space keeps batch pending");
        live.refresh();
        h.assertTrue(live.count(wanted)==capacity-2 && shelf.extract(0,64,true).getCount()==2,"No partial craft or lost inputs");
        var input=new ItemStack(Items.OAK_PLANKS,5);
        h.assertTrue(port.port.insertItem(0,input,true).getCount()==3 && port.port.insertItem(0,input,false).getCount()==3 && input.getCount()==5,"Interface returns exact remainder on partial insert");
        h.assertTrue(port.port.insertItem(0,input,false).getCount()==5,"Full interface returns all items");
        var saved=desk.saveWithoutMetadata(level.registryAccess());
        desk.loadWithComponents(saved,level.registryAccess());
        h.assertTrue(desk.queued(wanted)==1 && desk.cancel(wanted) && desk.queued()==0,"Reload and cancel one blocked order");
        desk.enqueue(wanted);
        shelf.extract(1,4,false);
        h.assertTrue(new LibraryCrafting(live).advance(wanted,desk),"The batch resumes once all four outputs fit");
        live.refresh();
        h.assertTrue(live.count(wanted)==capacity && shelf.extract(0,64,true).getCount()==1,"Exactly one log became four planks");
        h.succeed();
    }

    @GameTest(template="room")
    public static void keeperRedeploysWithAssignmentsAndTiesFavorOlderWork(GameTestHelper h) {
        var level=h.getLevel();var owner=h.makeMockPlayer(GameType.SURVIVAL);
        var at=new BlockPos(3,2,3);
        h.setBlock(at.east(),Bindery.COMBINER.get());h.setBlock(at.west(),Bindery.COMBINER.get());
        BinderyEntity east=h.getBlockEntity(at.east()),west=h.getBlockEntity(at.west());
        var keeper=h.spawn(Bindery.KEEPER.get(),3,2,3);keeper.setPos(h.absolutePos(at).getCenter());
        keeper.assign(level,east,owner);keeper.assign(level,west,owner);
        long now=level.getGameTime();east.demand(now,now-10);west.demand(now,now-2);
        h.assertTrue(keeper.serves(level,east.getBlockPos()) && !keeper.serves(level,west.getBlockPos()),"Older request wins equidistant stations");
        var uuid=keeper.getUUID();var wand=new ItemStack(FamiliarRecovery.WAND.get());
        owner.setItemInHand(InteractionHand.MAIN_HAND,wand);
        owner.interactOn(keeper,InteractionHand.MAIN_HAND);
        var item=owner.getInventory().getItem(1);
        h.assertTrue(item.is(FamiliarRecovery.KEEPER.get()) && keeper.isRemoved(),"Keeper became a portable familiar");
        owner.getInventory().selected=1;
        h.runAfterDelay(2,()->{
            var release=at.above(4);
            for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)for(int y=0;y<2;y++) h.setBlock(release.offset(x,y,z),Blocks.AIR);
            h.setBlock(release.below(),Blocks.STONE);
            owner.setPos(h.absolutePos(release.south(2)).getCenter());
            var use=WorkshopGameTests.hit(owner,h.absolutePos(release.below()));
            var result=item.getItem().useOn(use);
            var restored=level.getEntity(uuid);
            h.assertTrue(restored instanceof BookKeeper k && k.assigned(level,east.getBlockPos()) && k.assigned(level,west.getBlockPos())
                && k.owner().equals(owner.getUUID()) && item.isEmpty(),"Keeper release "+result+", stack "+item.getCount()+", restored "+restored+
                ", allowed "+owner.mayUseItemAt(h.absolutePos(release),Direction.UP,item)+", hand "+use.getItemInHand()+", item "+item.getComponents());
            h.succeed();
        });
    }

    @GameTest(template="room")
    public static void blockedDeliveriesConserveItems(GameTestHelper h) {
        var level=h.getLevel();var src=new BlockPos(1,2,1);var dst=new BlockPos(4,2,1);
        h.setBlock(src,Blocks.CHEST);h.setBlock(dst,Blocks.BARREL);
        ChestBlockEntity chest=h.getBlockEntity(src);
        net.minecraft.world.Container barrel=h.getBlockEntity(dst);
        chest.setItem(0,new ItemStack(Items.IRON_INGOT,12));
        for(int i=0;i<barrel.getContainerSize();i++)barrel.setItem(i,new ItemStack(Items.IRON_INGOT,64));
        var worm=h.spawn(Bindery.WORM.get(),1,2,2);
        worm.source=h.absolutePos(src);worm.dest=h.absolutePos(dst);worm.step(level);
        h.assertTrue(chest.getItem(0).getCount()==12 && worm.cargo.isEmpty(),"Full destination leaves source alone");
        barrel.setItem(0,new ItemStack(Items.IRON_INGOT,61));worm.step(level);
        h.assertTrue(chest.getItem(0).getCount()==9 && worm.cargo.getCount()==3,"Only three deliverable items extracted");
        h.setBlock(dst,Blocks.AIR);worm.setPos(h.absolutePos(dst).getCenter());worm.step(level);
        var tag=worm.saveWithoutId(new CompoundTag());
        var loaded=Bindery.WORM.get().create(level);loaded.load(tag);
        h.assertTrue(loaded.cargo.getCount()==3,"In-flight parcel survives a missing destination and reload");
        h.setBlock(dst,Blocks.BARREL);loaded.setPos(h.absolutePos(dst.south()).getCenter());loaded.step(level);
        net.minecraft.world.Container replacement=h.getBlockEntity(dst);
        h.assertTrue(loaded.cargo.isEmpty() && replacement.getItem(0).getCount()==3 && chest.getItem(0).getCount()==9,"Delivery resumes with exact remaining parcel");
        h.succeed();
    }
}
