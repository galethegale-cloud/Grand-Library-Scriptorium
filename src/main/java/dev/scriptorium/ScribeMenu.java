package dev.scriptorium;
import java.util.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
final class ScribeMenu extends AbstractContainerMenu{
 final SimpleContainer template=new SimpleContainer(9),paper=new SimpleContainer(2),preview=new SimpleContainer(1);
 final LibraryIndex lib;final DataSlot flags=DataSlot.standalone(),mode=DataSlot.standalone(),optional=DataSlot.standalone();
 ScribeMenu(int n,Inventory inv){this(n,inv,null);}
 ScribeMenu(int n,Inventory inv,LibraryIndex l){super(Workshop.PATTERN.get(),n);lib=l==null?null:l.as(inv.player);
  for(int i=0;i<9;i++)addSlot(new Slot(template,i,18+18*(i%3),42+18*(i/3)){public boolean mayPlace(ItemStack s){return false;}public boolean mayPickup(Player p){return false;}});
  addSlot(new Slot(paper,0,110,54){public boolean mayPlace(ItemStack s){return ProcessPattern.blank(s);}});
  addSlot(new Slot(paper,1,186,54){public boolean mayPlace(ItemStack s){return false;}});
  addSlot(new Slot(preview,0,78,60){public boolean mayPlace(ItemStack s){return false;}public boolean mayPickup(Player p){return false;}});
  for(int i=0;i<36;i++)addSlot(new Slot(inv,i<27?i+9:i-27,34+18*(i%9),i<27?122+18*(i/9):180));addDataSlot(flags);addDataSlot(mode);addDataSlot(optional);if(l!=null)flags.set(DeskPages.flags(l));}
 CraftingInput input(){var items=new ArrayList<ItemStack>();for(int i=0;i<9;i++)items.add(template.getItem(i));return CraftingInput.of(3,3,items);}
 void update(){if(lib==null)return;if(mode.get()!=0){preview.setItem(0,template.getItem(6).copy());return;}var in=input();var rec=lib.level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,in,lib.level);preview.setItem(0,rec.map(r->r.value().assemble(in,lib.level.registryAccess())).orElse(ItemStack.EMPTY));}
 public void clicked(int n,int button,ClickType type,Player p){if(n>=0&&n<9){if(type==ClickType.PICKUP&&stillValid(p)){template.setItem(n,button==1?ItemStack.EMPTY:getCarried().copyWithCount(mode.get()==1?getCarried().getCount():1));update();}return;}if(n==11)return;super.clicked(n,button,type,p);}
 public boolean stillValid(Player p){return DeskPages.local(lib,p);}
 public ItemStack quickMoveStack(Player p,int n){if(n<9||n==11||n>=slots.size()||!stillValid(p))return ItemStack.EMPTY;var s=getSlot(n).getItem();if(s.isEmpty())return ItemStack.EMPTY;var old=s.copy();
  if(n<11){if(!moveItemStackTo(s,12,48,true))return ItemStack.EMPTY;}else if(ProcessPattern.blank(s)){if(!moveItemStackTo(s,9,10,false))return ItemStack.EMPTY;}
  else{for(int i=0;i<9;i++)if(template.getItem(i).isEmpty()){template.setItem(i,s.copyWithCount(mode.get()==1?s.getCount():1));update();break;}return ItemStack.EMPTY;}getSlot(n).setChanged();return old;}
 public boolean clickMenuButton(Player p,int id){if(lib==null||!stillValid(p))return false;if(id>=70)return DeskPages.open(p,lib,id);if(id==3&&mode.get()==1){optional.set(1-optional.get());return true;}if(id==2){mode.set((mode.get()+1)%3);template.clearContent();update();return true;}if(id==1){template.clearContent();update();return true;}if(id!=0||!lib.allows(Connections.EDIT)||paper.getItem(0).isEmpty()||!paper.getItem(1).isEmpty())return false;
  if(mode.get()==2){var made=paper.getItem(0).copyWithCount(1);if(!ArcanePattern.write(made,template.getItem(0),template.getItem(6)))return false;paper.removeItem(0,1);paper.setItem(1,made);broadcastChanges();return true;}
  if(mode.get()==1){var made=paper.getItem(0).copyWithCount(1);var samples=new ArrayList<ItemStack>();for(int i=0;i<9;i++)samples.add(template.getItem(i));if(!ProcessPattern.write(made,samples))return false;if(optional.get()==1)Atlases.edit(made,t->t.putBoolean("OptionalByproducts",true));paper.removeItem(0,1);paper.setItem(1,made);broadcastChanges();return true;}
  var in=input();var rec=lib.level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,in,lib.level);if(rec.isEmpty()){AtlasResearch.message(p,"Arrange samples to form a crafting recipe.");return false;}
  var made=paper.getItem(0).copyWithCount(1);Patterns.write(made,rec.get(),in,lib.level);if(!Atlases.tag(made).contains("Recipe"))return false;
  paper.removeItem(0,1);paper.setItem(1,made);broadcastChanges();return true;}
 public void removed(Player p){super.removed(p);if(lib!=null){clearContainer(p,paper);lib.close();}}
}
