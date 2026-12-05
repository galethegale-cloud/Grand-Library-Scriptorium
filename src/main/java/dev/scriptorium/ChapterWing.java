package dev.scriptorium;

import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;

/** The book owns the menu ID and synchronizes these slots alongside its backpack. */
final class ChapterWing {
    static final List<String> NAMES=List.of("", "crafting", "stonecutting", "smithing", "cartography", "map_filling");
    static final int FIRST=CompendiumMenu.PLAYER+36;
    final CompendiumMenu parent;
    final Inventory inventory;
    final CraftingContainer grid;
    final ResultContainer result=new ResultContainer();
    final StonecutterMenu cutter;
    final int[] start=new int[6], output=new int[6];
    ChapterWing(CompendiumMenu menu, Inventory inventory){
        parent=menu;this.inventory=inventory;
        var player=inventory.player;var level=player.level();
        var access=level.isClientSide()?ContainerLevelAccess.NULL:ContainerLevelAccess.create(level,player.blockPosition());
        grid=new TransientCraftingContainer(menu,3,3);
        start[1]=menu.slots.size();
        for(int i=0;i<9;i++)add(new Slot(grid,i,0,0),1,237+i%3*18,58+i/3*18,false);
        result(new ResultSlot(player,grid,result,0,0,0),1,255,133);
        cutter=new StonecutterMenu(menu.containerId,inventory,access);
        start[2]=menu.slots.size();add(cutter.getSlot(0),2,236,58,false);result(cutter.getSlot(1),2,281,58);
        var smith=new SmithingMenu(menu.containerId,inventory,access);
        start[3]=menu.slots.size();
        for(int i=0;i<3;i++)add(smith.getSlot(i),3,235+i*23,66,false);
        result(smith.getSlot(3),3,258,113);
        var maps=new CartographyTableMenu(menu.containerId,inventory,access);
        start[4]=menu.slots.size();add(maps.getSlot(0),4,240,58,false);add(maps.getSlot(1),4,240,86,false);result(maps.getSlot(2),4,280,72);
        start[5]=menu.slots.size();
    }
    private void result(Slot slot,int kind,int x,int y){output[kind]=parent.slots.size();add(slot,kind,x,y,true);}
    private void add(Slot delegate,int kind,int x,int y,boolean resultSlot){
        parent.addWingSlot(new Slot(delegate.container,delegate.getContainerSlot(),x,y){
            public boolean isActive(){return parent.wing()==kind;}
            public boolean mayPlace(ItemStack s){return isActive()&&!resultSlot&&!(s.getItem() instanceof Compendium)&&delegate.mayPlace(s);}
            public boolean mayPickup(Player p){return isActive()&&delegate.mayPickup(p);}
            public void setByPlayer(ItemStack s,ItemStack old){delegate.setByPlayer(s,old);}
            public void onTake(Player p,ItemStack stack){delegate.onTake(p,stack);}
            public ItemStack remove(int n){return delegate.remove(n);}
            public void onQuickCraft(ItemStack old,ItemStack stack){delegate.onQuickCraft(old,stack);}
            public int getMaxStackSize(ItemStack s){return delegate.getMaxStackSize(s);}
        });
    }
    void updateCraft(){
        var level=inventory.player.level();if(level.isClientSide())return;
        var in=grid.asCraftInput();var recipe=level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,in,level);
        var made=ItemStack.EMPTY;
        if(recipe.isPresent()&&(!(inventory.player instanceof ServerPlayer sp)||result.setRecipeUsed(level,sp,recipe.get()))){
            var candidate=recipe.get().value().assemble(in,level.registryAccess());if(candidate.isItemEnabled(level.enabledFeatures()))made=candidate;
        }
        result.setItem(0,made);
        if(inventory.player instanceof ServerPlayer sp&&sp.connection!=null&&sp.containerMenu==parent){
            parent.setRemoteSlot(output[1],made);
            sp.connection.send(new net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket(parent.containerId,parent.incrementStateId(),output[1],made));
        }
    }
    void clear(Player player,int kind){
        if(kind<=0||kind>=5||player.level().isClientSide())return;
        for(int i=start[kind];i<output[kind];i++){
            var slot=parent.getSlot(i);var held=slot.remove(slot.getItem().getCount());
            if(!held.isEmpty()){slot.setChanged();if(player.isAlive()&&!(player instanceof ServerPlayer sp&&sp.hasDisconnected()))inventory.placeItemBackInInventory(held);else player.drop(held,false);}
        }
        parent.getSlot(output[kind]).set(ItemStack.EMPTY);
    }
}
