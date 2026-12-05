package dev.scriptorium;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;

public final class CraftingCatalogueMenu extends CatalogueMenu {
    static final int GRID=36,RESULT=45;
    final CraftingContainer grid=new TransientCraftingContainer(this,3,3);
    private final ResultContainer output=new ResultContainer();
    public CraftingCatalogueMenu(int id,Inventory inv){this(id,inv,null);}
    CraftingCatalogueMenu(int id,Inventory inv,LibraryIndex index){
        super(NewContent.CRAFT_MENU.get(),id,inv,index,66);
        for(int i=0;i<9;i++)addSlot(new Slot(grid,i,7+18*(i%3),39+18*(i/3)));
        addSlot(new ResultSlot(inv.player,grid,output,0,25,112));
    }
    @Override public boolean clickMenuButton(Player p,int id){if(id==5)return index!=null&&stillValid(p)&&Patterns.inscribe(this,p);return super.clickMenuButton(p,id);}
    @Override public boolean stillValid(Player p){return super.stillValid(p) && (index==null || index.level.getBlockState(index.origin).getValue(CatalogueLectern.WORKBENCH));}
    @Override public void slotsChanged(Container c){
        super.slotsChanged(c);if(index==null || grid==null)return;
        var in=grid.asCraftInput();var level=index.level;
        var recipe=level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,in,level);
        ItemStack result=ItemStack.EMPTY;
        if(recipe.isPresent() && (!(inventory.player instanceof net.minecraft.server.level.ServerPlayer sp) || output.setRecipeUsed(level,sp,recipe.get()))){
            var made=recipe.get().value().assemble(in,level.registryAccess());if(made.isItemEnabled(level.enabledFeatures())) result=made;
        }
        output.setItem(0,result);
        if(inventory.player instanceof net.minecraft.server.level.ServerPlayer server&&server.connection!=null){
            setRemoteSlot(RESULT,result);server.connection.send(new net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket(containerId,incrementStateId(),RESULT,result));}
    }
    @Override public boolean canTakeItemForPickAll(ItemStack stack,Slot slot){return slot.container!=output && super.canTakeItemForPickAll(stack,slot);}
    @Override public ItemStack quickMoveStack(Player p,int n){
        if(n<GRID)return super.quickMoveStack(p,n);
        if(index==null || !stillValid(p) || n>RESULT)return ItemStack.EMPTY;
        Slot slot=getSlot(n);ItemStack live=slot.getItem(),before=live.copy();
        if(live.isEmpty() || (n==RESULT && inventoryRoom(live)<live.getCount()) || !moveItemStackTo(live,0,36,false))return ItemStack.EMPTY;
        if(n==RESULT)slot.onQuickCraft(live,before);
        if(live.isEmpty())slot.setByPlayer(ItemStack.EMPTY);else slot.setChanged();
        slot.onTake(p,live);return before;
    }
    @Override public void removed(Player p){super.removed(p);if(index!=null)clearContainer(p,grid);}
}
