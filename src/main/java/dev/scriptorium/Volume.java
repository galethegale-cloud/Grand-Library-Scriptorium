package dev.scriptorium;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;

public abstract class Volume extends Item {
    final String kind;
    final int tier;
    Volume(Properties p,String kind,int tier){super(p);this.kind=kind;this.tier=tier;}
    int multiple(){return 1<<(2*tier);}
    ItemStack blank(){return new ItemStack(this);}
    ItemStack combine(List<ItemStack> input,Volume next){return ItemStack.EMPTY;}
    boolean acceptsMount(){return true;}
    boolean ledger(){return false;}
    boolean transfer(ItemStack book,Player p,boolean out){return false;}
    @Override public boolean canFitInsideContainerItems(){return false;}
    @Override public InteractionResult onItemUseFirst(ItemStack stack,UseOnContext ctx){
        if(ctx.getPlayer()==null || !ctx.getPlayer().isShiftKeyDown() || !(ctx.getLevel().getBlockState(ctx.getClickedPos()).getBlock() instanceof CatalogueLectern))return InteractionResult.PASS;
        if(ctx.getLevel() instanceof ServerLevel l)try(var index=new LibraryIndex(l,ctx.getClickedPos())){
            if(!index.shelve(stack))Bookmarker.message(ctx.getPlayer(),"no_bay");
        }
        return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide());
    }
}
