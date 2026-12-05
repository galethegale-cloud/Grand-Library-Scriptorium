package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.*;
import static dev.scriptorium.IndustriousGameTests.*;

@GameTestHolder("scriptorium") @PrefixGameTestTemplate(false)
public final class ConnectedGameTests{
    static ConnectionNode node(ServerLevel l,BlockPos p,ConnectionBlock b){
        l.setBlockAndUpdate(p,b.defaultBlockState());return (ConnectionNode)l.getBlockEntity(p);
    }
    static ShelfEntity shelf(ServerLevel l,BlockPos p){
        l.setBlockAndUpdate(p,Scriptorium.SHELF.get().defaultBlockState());
        var be=(ShelfEntity)l.getBlockEntity(p);for(int i=0;i<4;i++)be.mount(i,s(Scriptorium.VOLUME.get()));return be;
    }
    static void pair(ConnectionNode a,ConnectionNode b){
        var l=(ServerLevel)a.getLevel();var data=BranchData.get(l);var id=data.start(Connections.point(l,a.getBlockPos()));
        if(!data.complete(id,Connections.point((ServerLevel)b.getLevel(),b.getBlockPos())))throw new AssertionError("duplicate branch");
        a.pair=id;b.pair=id;a.change(true);b.change(true);
    }
    static long count(LibraryIndex lib,Item item){lib.refresh();return lib.count(key(item));}
    static void clear(ServerLevel l,BlockPos...positions){for(var p:positions)l.removeBlock(p,false);}
    @GameTest(template="room") public static void tableShowsGrassThroughTheLegs(GameTestHelper h){
        var l=h.getLevel();var p=h.absolutePos(ORIGIN);l.setBlockAndUpdate(p.below(),Blocks.GRASS_BLOCK.defaultBlockState());
        l.setBlockAndUpdate(p,Archivist.TABLE.get().defaultBlockState());var state=l.getBlockState(p);
        h.assertTrue(Block.shouldRenderFace(l.getBlockState(p.below()),l,p.below(),Direction.UP,p),"Minecraft keeps the ground's upward face");
        h.assertTrue(!state.canOcclude()&&state.getLightBlock(l,p)<l.getMaxLightLevel(),"Daylight reaches the grass");
        h.assertTrue(!Shapes.joinIsNotEmpty(state.getShape(l,p),Block.box(5,0,3,11,4,8),BooleanOp.AND),"Open gap between legs");
        h.assertTrue(Shapes.joinIsNotEmpty(state.getShape(l,p),Block.box(2,0,2,3,1,3),BooleanOp.AND),"Feet retain collision");h.succeed();
    }
    @GameTest(template="room") public static void codicesPairRecoverAndInvalidate(GameTestHelper h){
        var l=h.getLevel();var p=h.absolutePos(ORIGIN);var a=node(l,p,Connections.BRANCH.get());var b=node(l,p.east(3),Connections.BRANCH.get());
        var player=h.makeMockPlayer(GameType.SURVIVAL);player.setPos(p.getCenter());
        var codex=(BranchCodex)Connections.CODEX.get();var books=new ItemStack(codex,2);player.setItemInHand(InteractionHand.MAIN_HAND,books);
        codex.onItemUseFirst(books,hit(player,p,Direction.NORTH));var partner=player.getMainHandItem();var id=a.pair;
        h.assertTrue(id!=null&&partner.getCount()==1&&Atlases.tag(partner).getUUID("BranchPair").equals(id),"Two blanks produce one marked partner");
        codex.onItemUseFirst(partner,hit(player,b.getBlockPos(),Direction.NORTH));h.assertTrue(partner.isEmpty()&&b.peer().pos().equals(p),"Second codex installed");
        var saved=BranchData.get(l);var restored=BranchData.load(saved.save(new CompoundTag(),l.registryAccess()),l.registryAccess());h.assertTrue(restored.pairs.get(id).equals(saved.pairs.get(id)),"Both world keys persist");
        a.unbind(player);h.assertTrue(b.peer()==null&&!saved.pairs.containsKey(id),"Eject severs both ends");b.unbind(player);
        h.assertTrue(player.getInventory().countItem(codex)==2&&b.pair==null,"One blank returned at each end");h.succeed();
    }
    @GameTest(template="room") public static void charterRestrictsLivePlayerAndPipeSeparately(GameTestHelper h){
        var l=h.getLevel();var p=h.absolutePos(ORIGIN);var c=node(l,p,Connections.CHARTER.get());var s=shelf(l,p.east());
        var owner=h.makeMockPlayer(GameType.SURVIVAL);c.claim(owner);var guest=UUID.randomUUID();
        try(var own=new LibraryIndex(l,p).as(owner);var local=new LibraryIndex(l,p).identity(guest,false);var wireless=new LibraryIndex(l,p).identity(guest,true)){
            own.file(new ItemStack(Items.PAPER,12));
            h.assertTrue(!local.allows(Connections.WITHDRAW)&&local.withdraw(key(Items.PAPER),1).isEmpty()&&local.file(s(Items.STICK))==0,"Visitor cannot move stock");
            c.grants.put(guest,Connections.DEPOSIT|Connections.CRAFT);c.change(true);
            h.assertTrue(local.file(s(Items.STICK))==1&&local.allows(Connections.CRAFT)&&!local.allows(Connections.EDIT)&&!wireless.allows(Connections.REMOTE),"Independent public, personal and remote rights");
            c.grants.put(guest,Connections.REMOTE|Connections.WITHDRAW);c.change(true);
            h.assertTrue(wireless.withdraw(key(Items.PAPER),2).getCount()==2&&local.file(s(Items.STICK))==0,"Open views recheck grants after a change");
            var pipe=new ShelfItemHandler(s);c.automationRights=Connections.DEPOSIT;c.change(true);
            h.assertTrue(pipe.extractItem(0,2,false).isEmpty()&&pipe.insertItem(0,s(Items.PAPER),false).isEmpty(),"A real shelf pipe may deposit only");
            c.automationRights=Connections.WITHDRAW;c.change(true);
            h.assertTrue(pipe.extractItem(0,2,false).getCount()==2&&!pipe.insertItem(0,s(Items.PAPER),false).isEmpty(),"Automation mask updates in the same tick");
        }h.succeed();
    }
    @GameTest(template="room") public static void duplicateBranchPathsCountStockOnce(GameTestHelper h){
        var l=h.getLevel();var p=h.absolutePos(ORIGIN);var a=node(l,p,Connections.BRANCH.get());var a2=node(l,p.east(),Connections.BRANCH.get());
        var b=node(l,p.south(4),Connections.BRANCH.get());var b2=node(l,p.south(4).east(),Connections.BRANCH.get());shelf(l,b.getBlockPos().west());pair(a,b);pair(a2,b2);
        try(var lib=new LibraryIndex(l,p);var other=new LibraryIndex(l,b.getBlockPos())){
            other.file(new ItemStack(Items.PAPER,21));h.assertTrue(count(lib,Items.PAPER)==21,"Two paths produce one result");
            b.exports=Connections.PATTERNS;b.change(true);h.assertTrue(count(lib,Items.PAPER)==21,"Second path still exports stock");
            b2.exports=0;b2.change(true);h.assertTrue(count(lib,Items.PAPER)==0&&count(other,Items.PAPER)==21,"Exports change without touching stored items");
        }h.succeed();
    }
    @GameTest(template="room") public static void rememberedCharterDoesNotLoadItsChunk(GameTestHelper h){
        var l=h.getLevel();var p=h.absolutePos(ORIGIN);shelf(l,p);var remote=new BlockPos(2048000,95,2024000);
        var owner=UUID.randomUUID();var rules=new CompoundTag();var policy=new CompoundTag();policy.putLong("At",remote.asLong());policy.putUUID("Owner",owner);
        policy.putInt("Visitors",Connections.DEPOSIT);policy.putInt("Machines",Connections.WITHDRAW);var list=new net.minecraft.nbt.ListTag();list.add(policy);
        rules.put("Rules",list);rules.putLongArray("Members",new long[]{p.asLong(),remote.asLong()});
        var known=CharterGraph.load(rules,l.registryAccess());LibraryLinks.get(l).toggle(l,p,remote);
        try{
            var visitor=UUID.randomUUID();h.assertTrue(!l.hasChunkAt(remote),"Charter fixture is unloaded");
            h.assertTrue((known.rights(l,p,visitor)&31)==Connections.DEPOSIT&&(known.rights(l,p,null)&31)==Connections.WITHDRAW,"Saved rules still apply via the original physical link");
            h.assertTrue(known.rights(l,p,owner)==Connections.ALL&&!l.hasChunkAt(remote),"Owner retains rights without loading the Charter");
            var again=CharterGraph.load(known.save(new CompoundTag(),l.registryAccess()),l.registryAccess());
            h.assertTrue(again.rights(l,p,visitor)==known.rights(l,p,visitor),"Permission survives save and reopen");
        }finally{LibraryLinks.get(l).toggle(l,p,remote);}
        h.assertTrue(known.rights(l,p,UUID.randomUUID())==Connections.ALL,"Removing the link detaches the Charter");h.succeed();
    }
    @GameTest(template="room",timeoutTicks=340) public static void machineCanCraftWhenPipesCannotWithdraw(GameTestHelper h){
        var r=rig(h,Blocks.FURNACE);var l=h.getLevel();var d=r.bench();var c=node(l,d.getBlockPos().north(),Connections.CHARTER.get());
        c.claim(r.player());c.automationRights=Connections.CRAFT;c.change(true);
        d.patterns.set(0,leaf(s(Items.RAW_IRON),s(Items.IRON_INGOT),ItemStack.EMPTY));d.setChanged();
        ((FurnaceBlockEntity)l.getBlockEntity(r.machine())).setItem(1,s(Items.COAL));
        try(var owner=new LibraryIndex(l,d.getBlockPos()).as(r.player())){owner.file(s(Items.RAW_IRON));}
        h.assertTrue(new LibraryPort(d).extractItem(0,1,true).isEmpty()&&d.index().withdraw(key(Items.RAW_IRON),1).isEmpty(),"Pipe simulations and real withdrawals respect the Charter");
        h.assertTrue(new LibraryCrafting(d.index()).enqueue(key(Items.IRON_INGOT)),"Automation has permission to craft");
        h.succeedWhen(()->h.assertTrue(count(d.index(),Items.IRON_INGOT)==1&&count(d.index(),Items.RAW_IRON)==0,"The work order can consume and file its product"));
    }
    @GameTest(template="room") public static void anOfflinePartnerNeverRequestsAChunk(GameTestHelper h){
        var l=h.getLevel();var p=h.absolutePos(ORIGIN);var a=node(l,p,Connections.BRANCH.get());
        var target=h.getLevel().getServer().getLevel(Level.NETHER);var far=new BlockPos(1300001,91,-1599895);
        h.assertTrue(!target.hasChunkAt(far),"Remote fixture starts unloaded");var links=BranchData.get(l);var id=links.start(Connections.point(l,p));links.complete(id,Connections.point(target,far));a.pair=id;a.change(true);
        try(var lib=new LibraryIndex(l,p)){lib.refresh();h.assertTrue(!target.hasChunkAt(far)&&a.peerStatus().equals("offline")&&lib.shelfCount()==0,"Browsing does not load partner");}
        links.detach(l,Connections.point(l,p),id);h.succeed();
    }
    @GameTest(template="room") public static void dimensionsAndPermissionedExports(GameTestHelper h){
        var l=h.getLevel();var remote=l.getServer().getLevel(Level.NETHER);var p=h.absolutePos(ORIGIN).atY(92);remote.getChunkAt(p);
        var a=node(l,p,Connections.BRANCH.get());var b=node(remote,p,Connections.BRANCH.get());shelf(l,p.east());shelf(remote,p.east());pair(a,b);
        var visitor=UUID.randomUUID();try(var from=new LibraryIndex(l,p).identity(visitor,false);var to=new LibraryIndex(remote,p)){
            from.file(new ItemStack(Items.STICK,3));b.exports=0;b.change(true);a.exports=0;a.change(true);to.file(new ItemStack(Items.PAPER,11));
            h.assertTrue(count(from,Items.PAPER)==0&&count(to,Items.STICK)==0,"Independent branch endpoints at identical XYZ");
            b.exports=Connections.STOCK;b.change(true);h.assertTrue(count(from,Items.PAPER)==11&&count(to,Items.STICK)==0,"One-way export across dimensions");
            var c=node(remote,p.west(),Connections.CHARTER.get());c.owner=UUID.randomUUID();c.change(true);
            h.assertTrue(count(from,Items.PAPER)==0,"Partner requires remote access");
            c.grants.put(visitor,Connections.REMOTE|Connections.WITHDRAW);c.change(true);
            h.assertTrue(from.withdraw(key(Items.PAPER),4).getCount()==4&&count(to,Items.PAPER)==7,"Granted withdrawals debit the physical remote shelf");
        }finally{clear(l,p.east(),p);clear(remote,p.west(),p.east(),p);}h.succeed();
    }
    @GameTest(template="room",timeoutTicks=370) public static void remoteProcessorReturnsToCommissioningLibrary(GameTestHelper h){
        var r=rig(h,Blocks.FURNACE);var l=h.getLevel();var remote=l.getServer().getLevel(Level.NETHER);
        var machinePort=node(l,r.bench().getBlockPos().north(),Connections.BRANCH.get());machinePort.exports=Connections.PATTERNS;
        var p=h.absolutePos(ORIGIN).atY(100);remote.getChunkAt(p);var home=node(remote,p,Connections.BRANCH.get());home.exports=0;shelf(remote,p.east());var stone=node(remote,p.west(),Connections.STONE.get());stone.owner=r.player().getUUID();h.assertTrue(Remembrance.apply(stone,true,0),"Keep the distant branch loaded while the furnace runs");pair(machinePort,home);
        r.bench().patterns.set(0,leaf(s(Items.RAW_IRON),s(Items.IRON_INGOT),ItemStack.EMPTY));r.bench().setChanged();
        ((FurnaceBlockEntity)l.getBlockEntity(r.machine())).setItem(1,s(Items.COAL));
        var lib=new LibraryIndex(remote,p).as(r.player());lib.file(s(Items.RAW_IRON));h.assertTrue(new LibraryCrafting(lib).enqueue(key(Items.IRON_INGOT),r.player().getUUID()),"Remote patterns accept a commission");
        h.runAtTickTime(65,()->{
            h.assertTrue(r.bench().machine.active()&&r.bench().machine.route.home().dimension()==remote.dimension(),"Real furnace and origin: loaded="+remote.hasChunkAt(p)+", phase="+r.bench().machine.phase()+", order="+r.bench().queued()+", raw="+count(lib,Items.RAW_IRON)+", worker="+r.bench().hasKeeper()+", ready="+r.bench().machine.ready(lib,r.bench().patterns.get(0)));
            var tag=r.bench().saveWithFullMetadata(l.registryAccess());r.bench().loadWithComponents(tag,l.registryAccess());
        });
        h.succeedWhen(()->{h.assertTrue(count(lib,Items.IRON_INGOT)==1,"Exactly one ingot returned to the Nether's library");
            h.assertTrue(r.count(Items.IRON_INGOT)==0&&count(lib,Items.RAW_IRON)==0&&OrderNotices.get(l).ready(r.player().getUUID()).size()==1,"No duplicated stock, private order receipt");lib.close();clear(remote,p.west(),p.east(),p);});
    }
    @GameTest(template="room",timeoutTicks=135) public static void branchCombinerUsesOnlyPatronStock(GameTestHelper h){
        var r=rig(h,Blocks.BARREL);var d=FamiliarGameTests.standard(h,r);var l=h.getLevel();var peer=node(l,d.getBlockPos().north(),Connections.BRANCH.get());peer.exports=Connections.PATTERNS;
        var p=d.getBlockPos().south(4);var home=node(l,p,Connections.BRANCH.get());home.exports=0;shelf(l,p.west());pair(home,peer);
        d.patterns.set(0,BinderyGameTests.pattern(h,List.of(s(Items.OAK_LOG)),1,1));d.setChanged();
        var lib=new LibraryIndex(l,p).as(r.player());lib.file(s(Items.OAK_LOG));
        h.assertTrue(new LibraryCrafting(lib).enqueue(key(Items.OAK_PLANKS),r.player().getUUID()),"Customer can order a shared pattern");
        h.succeedWhen(()->{h.assertTrue(count(lib,Items.OAK_PLANKS)==4&&r.count(Items.OAK_PLANKS)==0&&count(lib,Items.OAK_LOG)==0,"Four planks filed at the customer's branch");lib.close();});
    }
    @GameTest(template="room") public static void indexTracksExactComponentsAndFluids(GameTestHelper h){
        var l=h.getLevel();var p=h.absolutePos(ORIGIN);var n=node(l,p,Connections.INDEX.get());var s=shelf(l,p.east());var player=h.makeMockPlayer(GameType.SURVIVAL);
        var signed=new ItemStack(Items.PAPER,12);signed.set(DataComponents.CUSTOM_NAME,Component.literal("Sealed report"));
        try(var lib=new LibraryIndex(l,p)){lib.file(signed);lib.file(new ItemStack(Items.PAPER,7));}
        n.select(signed);h.assertTrue(n.shown==12&&!n.withdraw(player,1),"Precise identity and direct access off at placement");
        n.direct=true;h.assertTrue(n.withdraw(player,1),"Take a single selected item");n.updateReading();h.assertTrue(n.shown==11,"Live count updates after withdrawal");
        var vessel=new ItemStack(Volumes.TYPES.get("fluid").getFirst().get());s.mount(4,vessel);new VolumeTank(s.book(4),s::contentsChanged).fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER,1600),FluidAction.EXECUTE);
        n.select(s(Items.WATER_BUCKET));h.assertTrue(n.shown==1600&&IndexReading.unit(n.sample).equals("mB"),"Bucket samples measure fluid in millibuckets");
        player.setItemInHand(InteractionHand.MAIN_HAND,s(Items.BUCKET));h.assertTrue(n.withdraw(player,1)&&player.getMainHandItem().is(Items.WATER_BUCKET),"Direct display fills the actual player's bucket");
        n.updateReading();h.assertTrue(n.shown==600,"Exactly one bucket was withdrawn");h.succeed();
    }
    @GameTest(template="room") public static void lodestoneTicketsFollowRadiusAndBreak(GameTestHelper h){
        var l=h.getLevel();var p=h.absolutePos(ORIGIN);var n=node(l,p,Connections.STONE.get());n.owner=UUID.randomUUID();var global=Connections.point(l,p);
        h.assertTrue(n.appliedRadius<0&&!BranchData.get(l).lodestones.containsKey(global),"Placement inactive");
        h.assertTrue(Remembrance.apply(n,true,1)&&n.appliedRadius==1&&BranchData.get(l).lodestones.get(global).equals(n.owner),"Opt in and track owner");
        h.assertTrue(Remembrance.apply(n,true,0)&&n.appliedRadius==0,"Shrink ticking radius");
        var snapshot=BranchData.load(BranchData.get(l).save(new CompoundTag(),l.registryAccess()),l.registryAccess());
        h.assertTrue(snapshot.lodestones.get(global).equals(n.owner),"Ownership survives save");
        l.removeBlock(p,false);h.assertTrue(!BranchData.get(l).lodestones.containsKey(global),"Breaking removes the active registration");h.succeed();
    }
}
