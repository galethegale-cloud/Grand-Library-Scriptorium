package dev.scriptorium;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.items.*;
final class FurnitureMenu extends AbstractContainerMenu{
 final int role,locals;final LevelView at;final SimpleContainer display;final Inventory inv;final ContainerData data=new SimpleContainerData(58);
 record LevelView(ServerLevel level,BlockPos pos){}
 static void open(Player p,ServerLevel l,BlockPos pos,int role){p.openMenu(new SimpleMenuProvider((n,i,o)->new FurnitureMenu(n,i,role,new LevelView(l,pos)),l.getBlockState(pos).getBlock().getName()),buf->buf.writeVarInt(role));}
 FurnitureMenu(int n,Inventory inv,int role,LevelView at){super(Workshop.FURNITURE.get(),n);this.role=role;this.at=at;this.inv=inv;
  locals=switch(role){case 0,6->6;case 5->18;case 1,3,4,7->1;case 2->16;default->throw new IllegalArgumentException("Invalid furniture role");};
  display=at!=null && BinderyBlock.catalogue(role) ? new SimpleContainer(locals) {
      public ItemStack getItem(int i){var b=bench();return b==null?ItemStack.EMPTY:b.patterns.get(i);}
      public void setItem(int i,ItemStack stack){var b=bench();if(b!=null){b.patterns.set(i,stack);b.setChanged();}}
      public ItemStack removeItem(int i,int count){var b=bench();if(b==null)return ItemStack.EMPTY;var s=ContainerHelper.removeItem(b.patterns,i,count);b.setChanged();return s;}
      public ItemStack removeItemNoUpdate(int i){var b=bench();return b==null?ItemStack.EMPTY:b.patterns.set(i,ItemStack.EMPTY);}
      public void setChanged(){var b=bench();if(b!=null)b.setChanged();}
  }:new SimpleContainer(locals);
  for(int i=0;i<locals;i++){int sx=role==2?14+18*(i%8):role==5?24+19*(i%9):BinderyBlock.catalogue(role)?22+21*i:24;int sy=role==2?39+18*(i/8):role==5?38+19*(i/9):48;
   addSlot(new Slot(display,i,sx,sy){public boolean mayPlace(ItemStack s){return switch(role){case 0,5,6->ProcessPattern.fits(s,role==6);case 3->s.is(Items.GOLD_INGOT);case 4->s.getBurnTime(RecipeType.SMELTING)>0;default->false;};}public boolean mayPickup(Player p){return role!=1&&role!=2&&role!=7;}});}
  for(int i=0;i<36;i++)addSlot(new Slot(inv,i<27?i+9:i-27,35+18*(i%9),i<27?131+18*(i/9):189));addDataSlots(data);refresh();
  }
 BinderyEntity bench(){return at!=null&&at.level.getBlockEntity(at.pos) instanceof BinderyEntity d?d:null;}
 boolean canEdit(Player p){return stillValid(p)&&p.mayBuild()&&at!=null&&at.level.mayInteract(p,at.pos)&&Connections.allowed(at.level,at.pos,p,Connections.EDIT);}
 public boolean stillValid(Player p){if(at==null)return true;if(p.level()!=at.level||!at.level.hasChunkAt(at.pos)||!p.canInteractWithBlock(at.pos,4))return false;
  var s=at.level.getBlockState(at.pos);return switch(role){case 0,1,2,5,6,7->s.getBlock() instanceof BinderyBlock b&&b.role==role;case 3->s.is(NewContent.PRESS.get());case 4->s.getBlock() instanceof Armillary;default->false;};}
 void refresh(){if(at==null)return;var b=bench();
  if(b!=null){data.set(4,b.hasKeeper()?1:b.keeper!=null?2:0);for(int i=0;i<locals;i++){
    if(role==2||role==7){b.migrateTargets();display.setItem(i,b.targets.get(i).copy());int num=b.amounts[i];data.set(7+2*i,num&65535);data.set(8+2*i,num>>>16);}
    else if(!BinderyBlock.catalogue(role))display.setItem(i,b.focus.copy());}}
  if(role==6 && b!=null){
    data.set(0,b.machine.phase());data.set(1,b.machine.online(b.index())?1:0);
    for(int i=0;i<2;i++){var f=b.machine.endpoint(i==1);var pos=f.pos();int k=40+7*i;
      int[] xyz={pos.getX(),pos.getY(),pos.getZ()};for(int axis=0;axis<3;axis++){data.set(k+2*axis,xyz[axis]&65535);data.set(k+2*axis+1,xyz[axis]>>>16);}
      data.set(k+6,f.side().get3DDataValue());}
  }
  if(role==7 && b!=null){data.set(0,b.signalAbove?1:0);data.set(1,b.signal?1:0);}
  if(role==4&&at.level.getBlockEntity(at.pos) instanceof ArmillaryEntity a){data.set(0,a.owner==null?0:a.owner.equals(inv.player.getUUID())?1:2);data.set(1,Math.min(32767,a.progress/20));data.set(2,Math.min(32767,a.interval()/20));data.set(3,(int)Math.min(32767,a.fuel/20));data.set(7,a.bankExperience?1:0);data.set(5,((Armillary)a.getBlockState().getBlock()).large?1:0);}
  }
 int amount(int slot){return (data.get(7+slot*2)&65535)|(data.get(8+slot*2)<<16);}
 public void broadcastChanges(){refresh();super.broadcastChanges();}
 public void clicked(int slot,int btn,ClickType type,Player p){
  if(slot>=0&&slot<locals&&(role==1||role==2||role==7)){if(!canEdit(p)||type!=ClickType.PICKUP)return;var b=bench();if(b==null)return;data.set(6,slot);
   var s=getCarried();if(btn==1){if(role==2||role==7)b.target(slot,ItemStack.EMPTY,0);else b.focus=ItemStack.EMPTY;}
   else if(!s.isEmpty()){if(role==2||role==7)b.target(slot,s,Math.max(1,b.amounts[slot]));else b.focus=s.copyWithCount(1);}b.setChanged();refresh();return;}
  if(slot>=0 && slot<locals && at!=null && !canEdit(p))return;
  super.clicked(slot,btn,type,p);}
 boolean numeric(Player p,int slot,int quantity){if((role!=2&&role!=7)||!canEdit(p)||slot<0||slot>=locals||quantity<1||quantity>9999999)return false;
  var b=bench();if(b==null||b.targets.get(slot).isEmpty())return false;b.target(slot,b.targets.get(slot),quantity);data.set(6,slot);refresh();return true;}
 public ItemStack quickMoveStack(Player p,int n){if(n<0||n>=slots.size()||!canEdit(p))return ItemStack.EMPTY;var s=getSlot(n).getItem();if(s.isEmpty())return ItemStack.EMPTY;
  if(role==1||role==2||role==7){if(n<locals)return ItemStack.EMPTY;var b=bench();if(role==1)b.focus=s.copyWithCount(1);else{int i=0;while(role!=7&&i<locals&&!b.targets.get(i).isEmpty())i++;if(i==locals)return ItemStack.EMPTY;b.target(i,s,s.getCount());data.set(6,i);}b.setChanged();refresh();return ItemStack.EMPTY;}
  var old=s.copy();if(!(n<locals?moveItemStackTo(s,locals,locals+36,false):moveItemStackTo(s,0,locals,false)))return ItemStack.EMPTY;getSlot(n).setChanged();return old;}
 public boolean clickMenuButton(Player p,int id){if(at==null||!stillValid(p)||id!=1&&!canEdit(p))return false;
  if(id==4&&role==7){var b=bench();b.signalAbove=!b.signalAbove;b.setChanged();refresh();return true;}
  if(id==1&&BinderyBlock.catalogue(role)){OrderMenu.open(p,new LibraryIndex(at.level,at.pos));return true;}
  if(id==0&&role==3){var gold=display.getItem(0);int cost=LibraryConfig.value(LibraryConfig.GNOSIS);if(!gold.is(Items.GOLD_INGOT)||!p.getAbilities().instabuild&&p.experienceLevel<cost)return false;
   gold.consume(1,p);if(!p.getAbilities().instabuild)p.giveExperienceLevels(-cost);p.getInventory().placeItemBackInInventory(new ItemStack(NewContent.GNOSIS.get()));display.setChanged();return true;}
  if(role==4&&at.level.getBlockEntity(at.pos) instanceof ArmillaryEntity sphere){
   if(id==3 && p.getUUID().equals(sphere.owner)){sphere.bankExperience=!sphere.bankExperience;sphere.setChanged();refresh();return true;}
   if(id==0){sphere.activate(p);return true;}if(id==2&&p.getUUID().equals(sphere.owner)){sphere.owner=null;sphere.progress=0;sphere.setChanged();return true;}
   if(id==1&&!((Armillary)sphere.getBlockState().getBlock()).large){var fuel=display.getItem(0);int ticks=fuel.getBurnTime(RecipeType.SMELTING);if(ticks<=0||sphere.fuel>Long.MAX_VALUE-ticks)return false;sphere.fuel+=ticks;var rest=fuel.getCraftingRemainingItem();fuel.consume(1,p);if(!rest.isEmpty()&&!p.getAbilities().instabuild)p.getInventory().placeItemBackInInventory(rest);sphere.setChanged();display.setChanged();return true;}}
  return false;}
 public void removed(Player p){super.removed(p);if(at!=null&&(role==3||role==4))clearContainer(p,display);}
}
