package dev.scriptorium;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import java.util.List;

public final class Compendium extends Item {
    static final int[] SIZES={36,54,81,108};
    static final int CHAPTER_START=108,CHAPTER_SLOTS=8;
    final int tier;
    Compendium(int tier){super(new Properties().stacksTo(1));this.tier=tier;}
    @Override public boolean canFitInsideContainerItems(){return false;}
    static ItemStack find(Player p){
        if(p.getMainHandItem().getItem() instanceof Compendium)return p.getMainHandItem();
        if(p.getOffhandItem().getItem() instanceof Compendium)return p.getOffhandItem();
        if(ModList.get().isLoaded("curios")){
            var worn=CurioBook.find(p);if(!worn.isEmpty())return worn;
        }
        for(ItemStack s:p.getInventory().items)if(s.getItem() instanceof Compendium)return s;
        return ItemStack.EMPTY;
    }
    static boolean carried(Player p,ItemStack book){
        if(p.getOffhandItem()==book)return true;
        for(ItemStack s:p.getInventory().items)if(s==book)return true;
        return ModList.get().isLoaded("curios") && CurioBook.find(p)==book;
    }
    static void openCarried(Player p){ItemStack b=find(p);if(!b.isEmpty())open(p,b);}
    static void open(Player p,ItemStack book){if(!p.level().isClientSide())p.openMenu(new SimpleMenuProvider((id,inv,who)->new CompendiumMenu(id,inv,book),book.getHoverName()));}
    @Override public InteractionResult onItemUseFirst(ItemStack s,net.minecraft.world.item.context.UseOnContext ctx){
        var p=ctx.getPlayer();if(p==null||!p.isShiftKeyDown())return InteractionResult.PASS;
        if(!(ctx.getLevel().getBlockState(ctx.getClickedPos()).getBlock() instanceof CatalogueLectern))return Wandering.inspectOrMark(ctx,s);
        if(!Wireless.enabled(s)&&!Wandering.any(s))return InteractionResult.PASS;
        if(ctx.getLevel() instanceof net.minecraft.server.level.ServerLevel l){Wireless.pair(s,l,ctx.getClickedPos());AtlasResearch.message(p,"Compendium paired with this lectern.");}
        return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide());
    }
    @Override public InteractionResult interactLivingEntity(ItemStack bag,Player p,net.minecraft.world.entity.LivingEntity entity,InteractionHand hand){
        if(!p.isShiftKeyDown()||!(entity instanceof BookKeeper k)||Wandering.page(bag,Wandering.Kind.ADMINISTRATION).isEmpty())return InteractionResult.PASS;
        if(!p.level().isClientSide()&&p.mayBuild()&&(k.owner()==null||k.owner().equals(p.getUUID()))){
            var tag=Atlases.tag(bag);boolean deselect=tag.hasUUID("AdminKeeper")&&tag.getUUID("AdminKeeper").equals(k.getUUID());
            Atlases.edit(bag,t->{if(deselect)t.remove("AdminKeeper");else t.putUUID("AdminKeeper",k.getUUID());});Wandering.tell(p,deselect?"unmarked_keeper":"marked_keeper");
        }
        return InteractionResult.sidedSuccess(p.level().isClientSide());
    }
    @Override public InteractionResultHolder<ItemStack> use(Level l,Player p,InteractionHand h){
        ItemStack s=p.getItemInHand(h);open(p,s);return InteractionResultHolder.sidedSuccess(s,l.isClientSide());
    }
    @Override public void appendHoverText(ItemStack s,TooltipContext c,List<Component> t,TooltipFlag f){
        t.add(Component.translatable("msg.scriptorium.capacity",SIZES[tier]));
    }
    static void mapTick(ItemStack bag,Level l,Entity e){
        if(l.isClientSide() || l.getGameTime()%20!=0 || !(e instanceof Player))return;
        var contents=bag.getOrDefault(DataComponents.CONTAINER,ItemContainerContents.EMPTY);
        boolean enabled=false;
        for(int i=CHAPTER_START;i<contents.getSlots();i++)if(contents.getStackInSlot(i).is(NewContent.CHAPTERS.get("map_filling").get())){enabled=true;break;}
        if(!enabled)return;
        for(int i=0;i<Math.min(CHAPTER_START,contents.getSlots());i++){
            ItemStack map=contents.getStackInSlot(i);
            if(map.getItem() instanceof MapItem mi){var data=MapItem.getSavedData(map,l);if(data!=null){data.tickCarriedBy((Player)e,map);mi.update(l,e,data);}}
        }
    }
    @Override public void inventoryTick(ItemStack s,Level l,Entity e,int slot,boolean selected){mapTick(s,l,e);}
}
