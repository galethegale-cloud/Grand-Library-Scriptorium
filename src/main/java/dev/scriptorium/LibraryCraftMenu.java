package dev.scriptorium;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
final class LibraryCraftMenu extends CraftingMenu {
 final LibraryIndex lib;final DataSlot flags=DataSlot.standalone();
 LibraryCraftMenu(int n,Inventory i){super(n,i);lib=null;addDataSlot(flags);}
 LibraryCraftMenu(int n,Inventory i,ServerLevel l,BlockPos pos){super(n,i,ContainerLevelAccess.create(l,pos));lib=new LibraryIndex(l,pos).as(i.player);addDataSlot(flags);flags.set(DeskPages.flags(lib));}
 public MenuType<?> getType(){return Workshop.CRAFT.get();}
 public boolean stillValid(Player p){if(!DeskPages.local(lib,p))return false;if(lib==null)return true;lib.refresh();return lib.hasCrafting()&&lib.allows(Connections.CRAFT);}
 public boolean clickMenuButton(Player p,int id){return stillValid(p)&&DeskPages.open(p,lib,id);}
 public void broadcastChanges(){if(lib!=null)flags.set(DeskPages.flags(lib));super.broadcastChanges();}
 public void removed(Player p){super.removed(p);if(lib!=null)lib.close();}
}
