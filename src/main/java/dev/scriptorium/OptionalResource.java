package dev.scriptorium;
import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.InteractionResult;
class OptionalResource extends ResourceVolume {
    OptionalResource(String kind,String unit,int tier){super(kind,unit,tier);}
    @Override boolean ledger(){return OptionalVolumes.enabled(kind);}
    @Override boolean acceptsMount(){return ledger();}
    @Override int capacity(){return 8000*multiple();}
    @Override public InteractionResult useOn(UseOnContext ctx){
        if(!kind.equals("source")||!ledger()||ctx.getPlayer()==null)return InteractionResult.PASS;
        return ArsBridge.onBlock(ctx);
    }
    @Override boolean transfer(ItemStack b,Player p,boolean out){return ledger()&&kind.equals("chemical")&&MekBridge.transfer(b,p.getMainHandItem(),out);}
    @Override ItemStack combine(List<ItemStack> input,Volume next){
        var result=super.combine(input,next);if(result.isEmpty())return result;String key="";
        for(var b:input){String k=Atlases.tag(b).getString("Chemical");if(k.isEmpty())continue;if(!key.isEmpty()&&!key.equals(k))return ItemStack.EMPTY;key=k;}
        String binding=key;if(!key.isEmpty())Atlases.edit(result,t->t.putString("Chemical",binding));return result;
    }
    @Override public void appendHoverText(ItemStack s,TooltipContext c,List<Component> lines,TooltipFlag f){
        super.appendHoverText(s,c,lines,f);String key=Atlases.tag(s).getString("Chemical");if(!key.isEmpty())lines.add(Component.literal(key));
    }
}
