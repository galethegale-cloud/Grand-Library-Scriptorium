package dev.scriptorium;

import java.util.Set;
import java.util.UUID;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("scriptorium") @PrefixGameTestTemplate(false)
public class ArcaneIntegrationGameTests {
    @GameTest(template="hall") public static void advertisedBookMatchesSuccessfulStock(GameTestHelper h){
        var st=ArcanaGameTests.archive(h);ArcanaGameTests.staff(h,st);
        var spell=ArcanaGameTests.spell(h,Enchantments.SHARPNESS);st.learned.add(spell.getRegisteredName());
        var input=new ItemStack(Items.BOOK);var raw=Arcana.inscribed(input,spell,6);
        var successful=raw.copy();ArcaneStation.reinforce(successful);
        var leaf=new ItemStack(Bindery.LEAF.get());
        h.assertTrue(ArcanePattern.write(leaf,input,raw)&&ItemStack.isSameItemSameComponents(Patterns.output(leaf),successful),"A new leaf records the actual output key");
        var legacy=NonNullList.withSize(10,ItemStack.EMPTY);legacy.set(0,input);legacy.set(9,raw);
        leaf.set(DataComponents.CONTAINER,ItemContainerContents.fromItems(legacy));st.install(leaf);
        var key=new ItemKey(st.products().getFirst());
        h.assertTrue(key.equals(new ItemKey(successful))&&st.ingredient(key.sample()).is(Items.BOOK),"Original patterns advertise the reinforced result too");
        var price=ArcanePattern.price(st,input,key.sample());
        h.assertTrue(price!=null&&price.fragile()&&price.gnosis()==1&&ArcanePattern.price(st,input,raw).equals(price),"Both new and saved jobs retain identical costs and risk");
        var emitted=key.sample().copy();ArcaneStation.reinforce(emitted);
        h.assertTrue(key.equals(new ItemKey(emitted)),"Repeated reinforcement preserves the advertised item key");
        var l=h.getLevel();ArcanaGameTests.bank(h,0);
        try(var lib=new LibraryIndex(l,st.getBlockPos())){
            h.assertTrue(lib.file(emitted)==1,"Filed the successful output");lib.refresh();
            h.assertTrue(lib.count(key)==1,"The requested stock goal sees a successfully filed book");
        }h.succeed();
    }
    @GameTest(template="hall") public static void onlyDeathReleasesScribeDesks(GameTestHelper h){
        var st=ArcanaGameTests.archive(h);var l=h.getLevel();var p=h.makeMockPlayer(GameType.SURVIVAL);
        var original=ArcanaGameTests.staff(h,st);original.owner=p.getUUID();
        var next=h.spawn(Arcana.SCRIBE.get(),ArcanaGameTests.CENTER.above(2));next.owner=p.getUUID();
        h.assertTrue(!next.assign(st,p),"A live Scribe retains its desk");
        original.remove(RemovalReason.KILLED);
        h.assertTrue(st.scribe==null&&next.assign(st,p),"A replacement can take over when the original dies");
        var wand=new ItemStack(FamiliarRecovery.WAND.get());
        h.assertTrue(wand.getItem().interactLivingEntity(wand,p,next,InteractionHand.MAIN_HAND).consumesAction()&&next.isRemoved()&&next.getUUID().equals(st.scribe),"Recovery keeps the binding while the Scribe is carried");
        var third=h.spawn(Arcana.SCRIBE.get(),ArcanaGameTests.CENTER.above(2));third.owner=p.getUUID();
        h.assertTrue(!third.assign(st,p),"A Scribe in a Wand cannot be replaced");
        var pos=Connections.point(l,st.getBlockPos().offset(2_000_000,0,0));
        h.assertTrue(!l.hasChunkAt(pos.pos()),"Remote test desk starts unloaded");
        var data=new ScribeAssignments();var dead=UUID.randomUUID();data.died(l,dead,Set.of(pos));
        var saved=data.save(new CompoundTag(),l.registryAccess());
        var unloaded=new ArcaneStation(pos.pos(),st.getBlockState());unloaded.scribe=dead;
        ScribeAssignments.load(saved,l.registryAccess()).release(unloaded,l);
        h.assertTrue(unloaded.scribe==null&&!l.hasChunkAt(pos.pos()),"An offline desk clears the exact dead assignment after reload, without chunk forcing");
        unloaded.scribe=third.getUUID();ScribeAssignments.load(saved,l.registryAccess()).release(unloaded,l);
        h.assertTrue(third.getUUID().equals(unloaded.scribe),"A deferred release never clears a different binding");h.succeed();
    }
}
