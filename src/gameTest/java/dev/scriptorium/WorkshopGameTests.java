package dev.scriptorium;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.gametest.*;
@GameTestHolder("scriptorium") @PrefixGameTestTemplate(false)
public final class WorkshopGameTests{
 static UseOnContext hit(net.minecraft.world.entity.player.Player p,BlockPos pos){return new UseOnContext(p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false));}
 @GameTest(template="room")public static void scribeThroughSlots(GameTestHelper h){
  var pos=new BlockPos(2,2,2);h.setBlock(pos,Workshop.SCRIBE.get());var root=h.absolutePos(pos);var p=h.makeMockPlayer(GameType.SURVIVAL);p.setPos(root.getX()+.5,root.getY(),root.getZ()+.5);
  try(var lib=new LibraryIndex(h.getLevel(),root)){var m=new ScribeMenu(2,p.getInventory(),lib);
   m.setCarried(new ItemStack(Items.OAK_LOG,5));m.clicked(4,0,ClickType.PICKUP,p);h.assertTrue(m.getCarried().getCount()==5&&m.getSlot(11).getItem().is(Items.OAK_PLANKS),"Ghost grid previews result without taking sample");
   m.setCarried(new ItemStack(Bindery.LEAF.get()));m.clicked(9,0,ClickType.PICKUP,p);
   h.assertTrue(m.clickMenuButton(p,0)&&m.getSlot(9).getItem().isEmpty()&&Patterns.output(m.getSlot(10).getItem()).is(Items.OAK_PLANKS),"Scribe button consumes its own blank and fills output");
   m.clicked(10,0,ClickType.PICKUP,p);h.assertTrue(m.getCarried().is(Bindery.LEAF.get())&&Patterns.input(m.getCarried()).getItem(0).is(Items.OAK_LOG),"Finished pattern can be picked up");}
  h.succeed();}
 @GameTest(template="room")public static void transferFromLibraryAndGhostPattern(GameTestHelper h){
  var level=h.getLevel();var at=h.absolutePos(new BlockPos(2,2,2));level.setBlockAndUpdate(at,Scriptorium.LECTERN.get().defaultBlockState().setValue(CatalogueLectern.WORKBENCH,true));level.setBlockAndUpdate(at.east(),Scriptorium.SHELF.get().defaultBlockState());
  ShelfEntity shelf=(ShelfEntity)level.getBlockEntity(at.east());shelf.mount(0,new ItemStack(Scriptorium.VOLUME.get()));shelf.insert(0,new ItemStack(Items.OAK_LOG,3),3,false);
  var p=net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);p.getInventory().clearContent();p.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);
  var rec=level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,net.minecraft.world.item.crafting.CraftingInput.of(1,1,List.of(new ItemStack(Items.OAK_LOG))),level).orElseThrow();
  var ghost=new ScribeMenu(7,p.getInventory(),new LibraryIndex(level,at));h.assertTrue(new PageTransfer(7,rec.id(),false).apply(p,ghost)&&ghost.preview.getItem(0).is(Items.OAK_PLANKS),"JEI pattern transfer produces a ghost recipe without consuming stock");ghost.removed(p);
  var craft=new LibraryCraftMenu(8,p.getInventory(),level,at);h.assertTrue(new PageTransfer(8,rec.id(),true).apply(p,craft)&&craft.getSlot(1).getItem().getCount()==3&&shelf.extract(0,1,true).isEmpty(),"JEI bulk transfer takes the real logs from library");craft.removed(p);h.succeed();}
 @GameTest(template="room")public static void actualCraftResultAndConsumption(GameTestHelper h){
  var root=h.absolutePos(new BlockPos(2,2,2));var level=h.getLevel();level.setBlockAndUpdate(root,Scriptorium.LECTERN.get().defaultBlockState().setValue(CatalogueLectern.WORKBENCH,true));
  var p=net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);p.setPos(root.getX()+.5,root.getY()+1,root.getZ()+.5);
  var m=new LibraryCraftMenu(4,p.getInventory(),level,root);m.setCarried(new ItemStack(Items.OAK_LOG));m.clicked(1,0,ClickType.PICKUP,p);
  h.assertTrue(m.getSlot(0).getItem().is(Items.OAK_PLANKS),"Vanilla current-result slot updated");
  m.clicked(0,0,ClickType.PICKUP,p);h.assertTrue(m.getCarried().is(Items.OAK_PLANKS)&&m.getCarried().getCount()==4&&m.getSlot(1).getItem().isEmpty(),"Taking craft consumes ingredient once");m.removed(p);h.succeed();}
 @GameTest(template="room")public static void sixteenTargetsAndSpecificKeepers(GameTestHelper h){
  var a=new BlockPos(2,2,2);h.setBlock(a,Bindery.REQUESTER.get());h.setBlock(a.east(),Bindery.COMBINER.get());h.setBlock(a.south(),Bindery.COMBINER.get());
  var l=h.getLevel();var p=h.makeMockPlayer(GameType.SURVIVAL);var at=h.absolutePos(a);p.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);
  var m=new FurnitureMenu(8,p.getInventory(),2,new FurnitureMenu.LevelView(l,at));for(int i=0;i<16;i++){m.setCarried(new ItemStack(Items.IRON_INGOT));m.clicked(i,0,ClickType.PICKUP,p);m.numeric(p,i,70000+i);}
  BinderyEntity req=h.getBlockEntity(a);var saved=req.saveWithoutMetadata(l.registryAccess());var copy=new BinderyEntity(at,req.getBlockState());copy.loadWithComponents(saved,l.registryAccess());h.assertTrue(copy.amounts[15]==70015&&copy.targets.get(15).is(Items.IRON_INGOT),"All sixteen independently numbered rows persist beyond a stack");
  var k=h.spawn(Bindery.KEEPER.get(),3,2,3);BinderyEntity one=h.getBlockEntity(a.east()),two=h.getBlockEntity(a.south());
  var mark=new ItemStack(NewContent.MARK.get());p.setItemInHand(InteractionHand.MAIN_HAND,mark);Atlases.edit(mark,t->t.putInt("Mode",4));NewContent.MARK.get().onItemUseFirst(mark,hit(p,one.getBlockPos()));k.mobInteract(p,InteractionHand.MAIN_HAND);
  h.assertTrue(one.hasKeeper()&&!two.hasKeeper(),"Only marked combiner is served");k.assign(l,two,p);
  k.setPos(one.getBlockPos().above().getCenter());h.assertTrue(one.hasKeeper()&&!two.hasKeeper(),"Only closer assignment can execute");
  var state=new net.minecraft.nbt.CompoundTag();k.addAdditionalSaveData(state);k.readAdditionalSaveData(state);
  k.setPos(two.getBlockPos().above().getCenter());h.assertTrue(!one.hasKeeper()&&two.hasKeeper(),"Nearest station switches after moving and persists on load");
  p.setShiftKeyDown(true);NewContent.MARK.get().onItemUseFirst(mark,hit(p,two.getBlockPos()));k.mobInteract(p,InteractionHand.MAIN_HAND);
  h.assertTrue(one.hasKeeper()&&two.keeper==null,"Removing one assignment immediately restores service at the other");h.succeed();}
 @GameTest(template="hall")public static void sharedTabsStayAtTheReadersDesk(GameTestHelper h){
  var l=h.getLevel();var a=h.absolutePos(new BlockPos(2,2,2));var far=a.offset(12,0,0);l.setBlockAndUpdate(a,Scriptorium.LECTERN.get().defaultBlockState());l.setBlockAndUpdate(far,Atlases.DESK.get().defaultBlockState().setValue(CatalogueLectern.WORKBENCH,true));
  var p=h.makeMockPlayer(GameType.SURVIVAL);p.setPos(a.getX()+.5,a.getY(),a.getZ()+.5);var mark=new ItemStack(NewContent.MARK.get());p.setItemInHand(InteractionHand.MAIN_HAND,mark);
  NewContent.MARK.get().onItemUseFirst(mark,hit(p,a));p.setShiftKeyDown(true);NewContent.MARK.get().onItemUseFirst(mark,hit(p,far));p.setShiftKeyDown(false);
  try(var lib=new LibraryIndex(l,a)){lib.refresh();h.assertTrue(lib.hasCrafting()&&lib.hasMaps(),"Independent lecterns link by bookmark");}
  var m=new LibraryCraftMenu(12,p.getInventory(),l,a);h.assertTrue(m.stillValid(p),"A distant upgrade keeps the tab open at the reader's local lectern");m.removed(p);h.succeed();}
 @GameTest(template="room")public static void mapTabFiltersTitles(GameTestHelper h){
  var a=new BlockPos(2,2,2);h.setBlock(a,Scriptorium.LECTERN.get());h.setBlock(a.east(),Scriptorium.SHELF.get());ShelfEntity shelf=h.getBlockEntity(a.east());shelf.mount(0,new ItemStack(Volumes.at("map",0)));
  var map=new ItemStack(Items.FILLED_MAP);map.set(DataComponents.MAP_ID,new MapId(394));var p=h.makeMockPlayer(GameType.SURVIVAL);
  try(var lib=new LibraryIndex(h.getLevel(),h.absolutePos(a))){lib.file(map);var m=new CatalogueMenu(4,p.getInventory(),lib);m.updatePage();h.assertTrue(m.page().rows().size()==1,"Map remains visible without reader");
   h.setBlock(a.west(),Atlases.DESK.get());m.updatePage();h.assertTrue(lib.hasMaps()&&m.page().rows().isEmpty()&&lib.count(new ItemKey(map))==1,"Connected map reader moves maps out of storage tab without moving the items");}h.succeed();}
 @GameTest(template="room")public static void bookmarkPullPushAndAtlasTimer(GameTestHelper h){
  var l=h.getLevel();var a=new BlockPos(1,2,1);var b=new BlockPos(4,2,1);h.setBlock(a,Blocks.CHEST);h.setBlock(b,Blocks.CHEST);
  var p=h.makeMockPlayer(GameType.SURVIVAL);var worm=h.spawn(Bindery.WORM.get(),2,2,2);worm.tame(p);var mark=new ItemStack(NewContent.MARK.get());p.setItemInHand(InteractionHand.MAIN_HAND,mark);
  Atlases.edit(mark,t->t.putInt("Mode",1));NewContent.MARK.get().onItemUseFirst(mark,hit(p,h.absolutePos(a)));worm.mobInteract(p,InteractionHand.MAIN_HAND);
  Atlases.edit(mark,t->t.putInt("Mode",2));NewContent.MARK.get().onItemUseFirst(mark,hit(p,h.absolutePos(b)));worm.mobInteract(p,InteractionHand.MAIN_HAND);
  h.assertTrue(h.absolutePos(a).equals(worm.source)&&h.absolutePos(b).equals(worm.dest),"Pull and Push remember separate inventories");
  p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.COBBLESTONE));Atlases.edit(mark,t->t.putInt("Mode",3));worm.mobInteract(p,InteractionHand.MAIN_HAND);
  h.assertTrue(worm.allowed(new ItemStack(Items.COBBLESTONE))&&!worm.allowed(new ItemStack(Items.DIAMOND)),"Offhand whitelist works through mode selector");
  var book=new ItemStack(Volumes.at("seed",0));AtlasResearch.record(book,"minecraft:wheat","Wheat",List.of(Items.WHEAT));Atlases.edit(book,t->t.putInt("Elapsed",11880));
  var lines=new ArrayList<net.minecraft.network.chat.Component>();book.getItem().appendHoverText(book,Item.TooltipContext.EMPTY,lines,TooltipFlag.NORMAL);
  h.assertTrue(lines.stream().anyMatch(t->t.getString().contains("Wheat"))&&lines.stream().anyMatch(t->t.getString().contains("0:06")),"Tooltip shows subject and six seconds remaining");h.succeed();}
 @GameTest(template="room")public static void transportingAtlasUseAndTooltip(GameTestHelper h){
  var p=h.makeMockPlayer(GameType.SURVIVAL);var mob=h.spawn(EntityType.COW,3,2,3);var id=mob.getUUID();var atlas=new ItemStack(Volumes.at("transport",0));p.setItemInHand(InteractionHand.MAIN_HAND,atlas);
  atlas.getItem().interactLivingEntity(atlas,p,mob,InteractionHand.MAIN_HAND);h.assertTrue(atlas.getHoverName().getString().contains("Cow"),"Subject visible in item name");
  var base=new BlockPos(2,1,2);h.setBlock(base,Blocks.CHEST);h.runAfterDelay(2,()->{var at=h.absolutePos(base);atlas.getItem().onItemUseFirst(atlas,hit(p,at));
   h.assertTrue(h.getLevel().getEntity(id)!=null&&!Atlases.tag(atlas).contains("Specimen"),"Item-first interaction releases above an interactive chest");h.succeed();});}
}
