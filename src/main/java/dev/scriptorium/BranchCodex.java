package dev.scriptorium;

import java.util.List;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;

final class BranchCodex extends Item {
    BranchCodex(){super(new Properties().stacksTo(16));}
    public InteractionResult onItemUseFirst(ItemStack stack,UseOnContext use){
        if(!(use.getLevel().getBlockEntity(use.getClickedPos()) instanceof ConnectionNode n)||n.kind()!=Connections.Kind.BRANCH)return InteractionResult.PASS;
        var p=use.getPlayer();if(p==null)return InteractionResult.PASS;
        if(!(use.getLevel() instanceof ServerLevel l))return InteractionResult.SUCCESS;
        if(!n.canConfigure(p)){Connections.message(p,"owner_only");return InteractionResult.FAIL;}
        if(n.pair!=null){Connections.message(p,"occupied");return InteractionResult.FAIL;}
        n.claim(p);var here=Connections.point(l,n.getBlockPos());var data=BranchData.get(l);var tag=Atlases.tag(stack);
        if(tag.hasUUID("BranchPair")){
            var id=tag.getUUID("BranchPair");var pair=data.pairs.get(id);
            if(pair==null||pair.second()!=null){Connections.message(p,"invalid_codex");return InteractionResult.FAIL;}
            if(here.equals(pair.first())){Connections.message(p,"distinct");return InteractionResult.FAIL;}
            if(!data.complete(id,here))return InteractionResult.FAIL;
            n.pair=id;stack.shrink(1);n.change(true);BranchData.invalidate(l,pair.first());Connections.message(p,"paired");
        }else{
            if(stack.getCount()<2&&!p.getAbilities().instabuild){Connections.message(p,"need_two");return InteractionResult.FAIL;}
            var id=data.start(here);n.pair=id;n.change(true);
            var partner=new ItemStack(this);Atlases.edit(partner,t->{t.putUUID("BranchPair",id);t.put("BranchStart",BranchData.point(here));});
            if(!p.getAbilities().instabuild)stack.shrink(2);
            if(stack.isEmpty())p.setItemInHand(use.getHand(),partner);else p.getInventory().placeItemBackInInventory(partner);
            Connections.message(p,"first");
        }
        return InteractionResult.CONSUME;
    }
    public void appendHoverText(ItemStack s,TooltipContext ctx,List<Component> lines,TooltipFlag flags){
        var p=BranchData.point(Atlases.tag(s).getCompound("BranchStart"));
        lines.add(p==null?Component.translatable("connections.scriptorium.codex_hint"):Component.literal(Connections.location(p)));
    }
    public InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level level,net.minecraft.world.entity.player.Player p,InteractionHand hand){
        var item=p.getItemInHand(hand);var t=Atlases.tag(item);
        if(p.isShiftKeyDown()&&t.hasUUID("BranchPair")&&level instanceof ServerLevel l){
            var pair=BranchData.get(l).pairs.get(t.getUUID("BranchPair"));if(pair==null||pair.second()!=null){
                Atlases.edit(item,v->{v.remove("BranchPair");v.remove("BranchStart");});return InteractionResultHolder.success(item);
            }
        }
        return super.use(level,p,hand);
    }
}