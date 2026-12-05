package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import net.neoforged.neoforge.items.ItemStackHandler;

@GameTestHolder("scriptorium")
@PrefixGameTestTemplate(false)
public class TickCostGameTests {
    private static final BlockPos ROOT=new BlockPos(3,2,3);
    @GameTest(template="hall")
    public static void interfaceSharesOrderingAndTracksLiveComponents(GameTestHelper h){
        var level=h.getLevel();var pos=h.absolutePos(ROOT);
        level.setBlockAndUpdate(pos,Bindery.PORT.get().defaultBlockState());
        var owner=(BinderyEntity)level.getBlockEntity(pos);
        var shelf=ConnectedGameTests.shelf(level,pos.east());
        var a=new ItemStack(Items.PAPER,4);a.set(DataComponents.CUSTOM_NAME,Component.literal("A sheet"));
        var b=a.copy();b.set(DataComponents.CUSTOM_NAME,Component.literal("B sheet"));
        shelf.insert(0,b,3,false);shelf.insert(1,a,4,false);
        var index=owner.index();var sorted=index.matching("");
        h.assertTrue(index.matching("")==sorted&&owner.port.getSlots()==3,"A complete scan reuses one sorted view");
        h.assertTrue(ItemStack.isSameItemSameComponents(owner.port.getStackInSlot(0),a),"Exact components keep their order");
        owner.port.extractItem(0,2,false);
        h.assertTrue(owner.port.getStackInSlot(0).getCount()==2&&index.matching("")==sorted,"Existing title count changes immediately");
        shelf.unmount(0);
        h.assertTrue(owner.port.getSlots()==2&&index.matching("")!=sorted,"Removing the final bay for B invalidates ordering");
        owner.focus=b;
        h.assertTrue(owner.port.getSlots()==2&&owner.port.getStackInSlot(0).isEmpty(),"Filtered missing entry stays addressable");
        shelf.mount(0,new ItemStack(Scriptorium.VOLUME.get()));shelf.insert(0,b,3,false);
        h.assertTrue(owner.port.getStackInSlot(0).getCount()==3,"A returned variant appears through the same open interface");
        h.succeed();
    }
    @GameTest(template="hall")
    public static void shelfObserversFollowReplacementAndDisconnection(GameTestHelper h){
        var level=h.getLevel();var p=h.absolutePos(ROOT);var shelf=ConnectedGameTests.shelf(level,p);
        var far=ConnectedGameTests.shelf(level,p.above(5));
        try(var local=new LibraryIndex(level,p);var other=new LibraryIndex(level,far.getBlockPos())){
            local.refresh();long remoteRevision=other.refresh();
            var stack=new ItemStack(Items.IRON_INGOT,7);var key=new ItemKey(stack);
            shelf.insert(0,stack,7,false);
            h.assertTrue(local.available(key,Connections.VIEW)==7&&other.refresh()==remoteRevision,"Independent libraries receive independent shelf changes");
            level.removeBlock(p,false);local.refresh();
            h.assertTrue(local.available(key,Connections.VIEW)==0,"Removing a shelf clears its stock");
            var replacement=ConnectedGameTests.shelf(level,p);local.refresh();
            replacement.insert(0,stack,3,false);
            h.assertTrue(local.available(key,Connections.VIEW)==3,"The replacement shelf acquires the old view");
            long version=local.refresh();LibraryIndex.shelfChanged(level,shelf);
            h.assertTrue(local.refresh()==version,"An obsolete shelf cannot dirty the replacement's views");
        }h.succeed();
    }
    @GameTest(template="hall")
    public static void cachedCommissionRechecksIdentityAndCharter(GameTestHelper h){
        var l=h.getLevel();var pos=h.absolutePos(ROOT);var charter=ConnectedGameTests.node(l,pos,Connections.CHARTER.get());
        var owner=h.makeMockPlayer(GameType.SURVIVAL);charter.claim(owner);
        l.setBlockAndUpdate(pos.east(),Bindery.COMBINER.get().defaultBlockState());var desk=(BinderyEntity)l.getBlockEntity(pos.east());
        var guest=UUID.randomUUID();var route=new NetworkRoute(Connections.point(l,pos),guest,true);var patron=new NetworkRoute(Connections.point(l,pos),owner.getUUID(),true);
        try(var source=new NetworkRoute.View()){
            h.assertTrue(source.get(route,desk)==null,"Remote commission requires a grant");
            charter.grants.put(guest,Connections.REMOTE|Connections.CRAFT);charter.change(true);
            var first=source.get(route,desk);
            h.assertTrue(first!=null&&first==source.get(route,desk),"Same customer reuses the stock index");
            charter.grants.remove(guest);charter.change(true);
            h.assertTrue(source.get(route,desk)==null,"Revoking an active grant closes access immediately");
            h.assertTrue(source.get(patron,desk)!=null&&source.get(route,desk)==null,"Different buyers never inherit one another's rights");
            l.removeBlock(pos,false);
            h.assertTrue(source.get(patron,desk)==null,"A missing home cannot serve a commissioned order");
        }h.succeed();
    }
    @GameTest(template="hall")
    public static void courierReadsReservedStockOncePerPickupAttempt(GameTestHelper h){
        var worm=h.spawn(Bindery.WORM.get(),2,3,2);worm.runes.set(FamiliarRunes.Rune.CONSERVATION,1);
        var stock=new ItemStack(Items.EMERALD,1);worm.courier.reserve(WanderingGameTests.localPlayer(h,"CourierTrainer"),stock.copyWithCount(16));
        int[] reads={0};
        var input=new ItemStackHandler(16){
            @Override public ItemStack getStackInSlot(int i){reads[0]++;return super.getStackInSlot(i);}
        };
        for(int i=0;i<16;i++)input.setStackInSlot(i,stock.copy());
        var output=new ItemStackHandler(1);
        h.assertTrue(!worm.collectFrom(input,output,false)&&reads[0]==16,"Sixteen reserved stacks take a single stock count");
        input.setStackInSlot(15,stock.copyWithCount(2));
        h.assertTrue(worm.collectFrom(input,output,false)&&worm.cargo.getCount()==1,"The next attempt sees new stock and preserves the reserve");
        h.succeed();
    }
    @GameTest(template="hall")
    public static void highGlassRoofAndMigratedFramesRemainLive(GameTestHelper h){
        var l=h.getLevel();var center=h.absolutePos(ROOT).above(36);
        var roof=center.offset(2,89,-2);l.setBlockAndUpdate(roof,Blocks.GLASS.defaultBlockState());
        h.assertTrue(ArmillarySite.openSky(l,center),"Empty sections and a distant glass roof transmit starlight");
        l.setBlockAndUpdate(roof.below(32),Blocks.GLASS_PANE.defaultBlockState());
        l.setBlockAndUpdate(roof.below(67),Blocks.STONE.defaultBlockState());
        h.assertTrue(!ArmillarySite.openSky(l,center),"A single opaque block in a lower section blocks the whole aperture");
        l.removeBlock(roof.below(67),false);
        h.assertTrue(ArmillarySite.openSky(l,center),"An edited column is observed on the next check");
        l.setBlockAndUpdate(center,Armillaries.LARGE.get().defaultBlockState());
        for(var part:ArmillarySite.PARTS)l.setBlockAndUpdate(center.offset(part.offset()),part.block().defaultBlockState());
        var arm=(ArmillaryEntity)l.getBlockEntity(center);
        h.assertTrue(arm.form(l,h.makeMockPlayer(GameType.CREATIVE)),"Assembles");
        var frame=center.offset(ArmillarySite.PARTS.getFirst().offset());l.setBlockAndUpdate(frame,l.getBlockState(frame).setValue(ArmillaryFrame.ASSEMBLED,false));
        arm.pulse(l);h.assertTrue(l.getBlockState(frame).getValue(ArmillaryFrame.ASSEMBLED),"A loaded visible legacy frame is repaired");
        l.setBlockAndUpdate(center.east(),Blocks.STONE.defaultBlockState());arm.pulse(l);
        h.assertTrue(!arm.formed&&!l.getBlockState(frame).getValue(ArmillaryFrame.ASSEMBLED),"Interior obstruction exposes the full frame");
        h.succeed();
    }
}
