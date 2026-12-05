package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("scriptorium")
@PrefixGameTestTemplate(false)
public class GuideGameTests {
    private static final Item[] PRESS_RECIPE={Items.SMOOTH_STONE_SLAB,Items.GOLD_INGOT,Items.BOOK,Items.OAK_PLANKS,Items.BIRCH_PLANKS};
    private static void fillRecipe(AbstractContainerMenu menu,int firstSlot){
        for(int i=0;i<PRESS_RECIPE.length;i++)menu.getSlot(firstSlot+i).set(new ItemStack(PRESS_RECIPE[i]));
    }
    private static CraftingMenu prepare(GameTestHelper h,ServerPlayer player,BlockPos pos) {
        var menu=new CraftingMenu(2,player.getInventory(),ContainerLevelAccess.create(h.getLevel(),pos));
        player.containerMenu=menu;
        fillRecipe(menu,1);
        h.assertTrue(menu.getSlot(0).getItem().getItem() instanceof BlockItem b&&b.getBlock() instanceof GnosisPress,"Press recipe is ready");
        return menu;
    }
    private static int guides(ServerPlayer player){
        return player.getInventory().countItem(Items.WRITTEN_BOOK);
    }
    @GameTest(template="hall")
    public static void firstManualPressCraftGivesOneLinkedGuidePerPlayer(GameTestHelper h){
        var pos=h.absolutePos(new BlockPos(2,2,2));
        h.getLevel().setBlockAndUpdate(pos,Blocks.CRAFTING_TABLE.defaultBlockState());
        var player=WanderingGameTests.localPlayer(h,"PressReader");
        player.setPos(pos.getCenter());
        var first=prepare(h,player,pos);
        h.assertTrue(guides(player)==0,"A recipe preview does not award the guide");
        first.clicked(0,0,ClickType.PICKUP,player);
        h.assertTrue(guides(player)==1,"Taking the actual result awards one written guide");
        var book=player.getInventory().items.stream().filter(s->s.is(Items.WRITTEN_BOOK)).findFirst().orElseThrow();
        var content=book.get(DataComponents.WRITTEN_BOOK_CONTENT);
        h.assertTrue(content!=null&&content.pages().size()==70&&content.title().raw().equals("Scriptorium Field Guide"),"Full signed handbook loaded");
        int links=0;
        for(var page:content.pages())for(var node:page.raw().toFlatList()){
            var click=node.getStyle().getClickEvent();
            if(click!=null){
                int target=Integer.parseInt(click.getValue());
                h.assertTrue(click.getAction()==ClickEvent.Action.CHANGE_PAGE&&target>0&&target<=content.pages().size(),"Every chapter link leads to a page");
                links++;
            }
        }
        h.assertTrue(links>=130,"Contents and return links survived item serialization");
        prepare(h,player,pos).clicked(0,0,ClickType.QUICK_MOVE,player);
        h.assertTrue(guides(player)==1,"Repeated and shift-click craft cannot duplicate the reward");
        var other=WanderingGameTests.localPlayer(h,"SecondReader");
        other.setPos(pos.getCenter());
        prepare(h,other,pos).clicked(0,0,ClickType.QUICK_MOVE,other);
        h.assertTrue(guides(other)==1,"Another player receives a copy on their own first shift-craft");
        h.succeed();
    }
    @GameTest(template="hall")
    public static void firstCraftAtTheUpgradedLecternAlsoAwardsGuide(GameTestHelper h){
        var level=h.getLevel();var pos=h.absolutePos(new BlockPos(2,2,2));
        level.setBlockAndUpdate(pos,Scriptorium.LECTERN.get().defaultBlockState().setValue(CatalogueLectern.WORKBENCH,true));
        var player=WanderingGameTests.localPlayer(h,"LecternReader");player.setPos(pos.getCenter());
        try(var library=new LibraryIndex(level,pos).as(player)){
            library.refresh();
            var menu=new CraftingCatalogueMenu(3,player.getInventory(),library);
            player.containerMenu=menu;
            fillRecipe(menu,CraftingCatalogueMenu.GRID);
            h.assertTrue(guides(player)==0,"Loading the lectern grid does not grant a guide");
            menu.clicked(CraftingCatalogueMenu.RESULT,0,ClickType.QUICK_MOVE,player);
            h.assertTrue(guides(player)==1&&player.getInventory().countItem(NewContent.PRESS.get().asItem())==1,"Crafting at the lectern grants both the Press and the crafter's guide");
        }
        h.succeed();
    }
    @GameTest(template="hall")
    public static void fullInventoryAndExistingPressCanDeliverGuide(GameTestHelper h){
        var l=h.getLevel();var pos=h.absolutePos(new BlockPos(2,2,2));var player=WanderingGameTests.localPlayer(h,"FullReader");
        player.setPos(pos.getCenter());l.setBlockAndUpdate(pos,Blocks.CRAFTING_TABLE.defaultBlockState());
        for(int i=0;i<36;i++)player.getInventory().setItem(i,new ItemStack(Items.COBBLESTONE,64));
        prepare(h,player,pos).clicked(0,0,ClickType.PICKUP,player);
        var nearby=l.getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(4),e->e.getItem().is(Items.WRITTEN_BOOK)&&player.getUUID().equals(e.getTarget()));
        h.assertTrue(nearby.size()==1,"A full inventory leaves one owner-protected book at the crafter");
        var press=(GnosisPress)((BlockItem)player.containerMenu.getCarried().getItem()).getBlock();
        var state=press.defaultBlockState();l.setBlockAndUpdate(pos,state);
        player.getInventory().setItem(9,ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BOOK,2));
        press.useItemOn(player.getMainHandItem(),state,l,pos,player,InteractionHand.MAIN_HAND,new BlockHitResult(pos.getCenter(),Direction.UP,pos,false));
        h.assertTrue(guides(player)==1&&player.getMainHandItem().getCount()==1,"A previously placed Press binds one plain book into a replacement");
        h.succeed();
    }
}
