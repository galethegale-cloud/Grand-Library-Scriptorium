package dev.scriptorium;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
record PageTransfer(int menu,ResourceLocation recipe,boolean maximum) implements CustomPacketPayload{
 static final Type<PageTransfer> TYPE=new Type<>(Scriptorium.id("page_transfer"));
 static final StreamCodec<RegistryFriendlyByteBuf,PageTransfer> CODEC=StreamCodec.ofMember((p,b)->{b.writeVarInt(p.menu);b.writeResourceLocation(p.recipe);b.writeBoolean(p.maximum);},b->new PageTransfer(b.readVarInt(),b.readResourceLocation(),b.readBoolean()));
 public Type<PageTransfer> type(){return TYPE;}
 boolean apply(Player p,AbstractContainerMenu m){
  if(m.containerId!=menu||!m.stillValid(p))return false;
  LibraryIndex lib=m instanceof ScribeMenu s?s.lib:m instanceof LibraryCraftMenu c?c.lib:m instanceof CraftingCatalogueMenu c?c.index:null;
  if(lib==null)return false;var h=lib.level.getRecipeManager().byKey(recipe).orElse(null);if(h!=null && h.value() instanceof AbstractCookingRecipe cooking && m instanceof ScribeMenu scribe) {
      var variants=cooking.getIngredients().getFirst().getItems();var result=cooking.getResultItem(lib.level.registryAccess());
      if(variants.length==0||result.isEmpty())return false;
      scribe.mode.set(1);scribe.template.clearContent();scribe.template.setItem(0,variants[0].copyWithCount(1));scribe.template.setItem(6,result.copy());scribe.update();return true;
  }
  if(h==null||!(h.value() instanceof CraftingRecipe rec))return false;
  var ingredients=rec.getIngredients();int w=rec instanceof ShapedRecipe shaped?shaped.getWidth():3;if(w<1||w>3||ingredients.isEmpty()||ingredients.size()>9)return false;
  var ghost=m instanceof ScribeMenu;int start=m instanceof CraftingCatalogueMenu?36:1;var pool=new LinkedHashMap<ItemKey,Long>();
  if(!ghost){for(int j=0;j<9;j++)count(pool,m.getSlot(start+j).getItem());for(var s:p.getInventory().items)count(pool,s);}
  lib.refresh();for(var k:lib.matching(""))pool.merge(k,Math.min(10000000,lib.count(k)),Long::sum);
  NonNullList<ItemStack> preview=NonNullList.withSize(9,ItemStack.EMPTY);var need=new LinkedHashMap<ItemKey,Integer>();
  for(int j=0;j<ingredients.size();j++){var in=ingredients.get(j);if(in.isEmpty())continue;ItemKey match=null;
   for(var k:pool.keySet())if(pool.get(k)>need.getOrDefault(k,0)&&in.test(k.sample())){match=k;break;}
   if(match==null&&ghost&&in.getItems().length!=0)match=new ItemKey(in.getItems()[0]);if(match==null){AtlasResearch.message(p,"A recipe ingredient is missing from your inventory and library.");return false;}
   int slot=j/w*3+j%w;if(slot>=9)return false;preview.set(slot,match.sample().copyWithCount(1));need.merge(match,1,Integer::sum);}
  if(!rec.matches(CraftingInput.of(3,3,preview),lib.level))return false;
  if(m instanceof ScribeMenu s){s.mode.set(0);for(int j=0;j<9;j++)s.template.setItem(j,preview.get(j));s.update();return true;}
  int batches=maximum?64:1;for(var e:need.entrySet())batches=(int)Math.min(batches,Math.min(e.getKey().sample().getMaxStackSize(),pool.get(e.getKey())/e.getValue()));
  if(batches<1)return false;
  // The server thread owns all three inventories during this operation. Collect first, retaining every stack for rollback.
  var reserved=new ArrayList<ItemStack>();var leftovers=new ArrayList<ItemStack>();for(int j=0;j<9;j++){var slot=m.getSlot(start+j);leftovers.add(slot.getItem());slot.set(ItemStack.EMPTY);}
  for(var e:need.entrySet()){int remaining=e.getValue()*batches;for(var s:leftovers)remaining=reserve(s,e.getKey(),remaining,reserved);
   for(var s:p.getInventory().items)remaining=reserve(s,e.getKey(),remaining,reserved);
   while(remaining>0){var out=lib.withdraw(e.getKey(),remaining);if(out.isEmpty())break;remaining-=out.getCount();reserved.add(out);}
   if(remaining>0){for(var stack:reserved)p.getInventory().placeItemBackInInventory(stack);for(var left:leftovers)if(!left.isEmpty())p.getInventory().placeItemBackInInventory(left);return false;}}
  for(int j=0;j<9;j++){var s=preview.get(j);m.getSlot(start+j).set(s.isEmpty()?ItemStack.EMPTY:s.copyWithCount(batches));}
  for(var left:leftovers)if(!left.isEmpty())p.getInventory().placeItemBackInInventory(left);p.getInventory().setChanged();m.broadcastChanges();return true;
 }
 static int reserve(ItemStack s,ItemKey k,int limit,List<ItemStack> held){if(limit<=0||s.isEmpty()||!ItemStack.isSameItemSameComponents(s,k.sample()))return limit;var take=s.split(Math.min(s.getCount(),limit));held.add(take);return limit-take.getCount();}
 static void count(Map<ItemKey,Long> pool,ItemStack s){if(!s.isEmpty())pool.merge(new ItemKey(s),(long)s.getCount(),Long::sum);}
}
