package dev.scriptorium;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
final class DeskPages{
 static final int STORAGE=70,CRAFT=71,PATTERN=72,MAPS=73,ORDERS=74,RESOURCES=75,ENCHANT=76;
 static boolean open(Player p,LibraryIndex from,int tab){
  if(from==null||tab<70||tab>ENCHANT||!from.level.hasChunkAt(from.origin))return false;from.refresh();
  if(tab==CRAFT&&!from.hasCrafting()||tab==MAPS&&!from.hasMaps())return false;var l=from.level;BlockPos root=from.origin;
  if(tab==ENCHANT && from.archiveDesk()==null)return false;
  switch(tab){case STORAGE->p.openMenu(new SimpleMenuProvider((n,i,o)->new CatalogueMenu(n,i,new LibraryIndex(l,root)),Component.literal("Catalogue")));
   case CRAFT->p.openMenu(new SimpleMenuProvider((n,i,o)->new LibraryCraftMenu(n,i,l,root),Component.literal("Crafting Lectern")));
   case PATTERN->p.openMenu(new SimpleMenuProvider((n,i,o)->new ScribeMenu(n,i,new LibraryIndex(l,root)),Component.literal("Scribe’s Table")));
   case MAPS->AtlasMenu.open(p,ItemStack.EMPTY,new LibraryIndex(l,root),null);
   case ORDERS->OrderMenu.open(p,new LibraryIndex(l,root));
   case ENCHANT->ArchiveMenu.open(p,l,root);
   case RESOURCES->p.openMenu(new SimpleMenuProvider((n,i,o)->new LedgerMenu(n,i,new LibraryIndex(l,root)),Component.literal("Resource Ledger")));}
  return true;
 }
 static boolean local(LibraryIndex l,Player p){return l==null||p.level()==l.level&&l.level.hasChunkAt(l.origin)&&p.canInteractWithBlock(l.origin,4)&&l.level.getBlockState(l.origin).getBlock() instanceof LibraryBlock;}
 static int flags(LibraryIndex l){if(l==null)return 0;l.refresh();return (l.hasCrafting()?1:0)|(l.hasMaps()?2:0)|(l.archiveDesk()!=null?8:0);}
}
