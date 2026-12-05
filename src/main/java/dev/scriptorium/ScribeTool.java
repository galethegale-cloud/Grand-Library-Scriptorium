package dev.scriptorium;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

final class ScribeTool extends Item {
    enum Kind {LEDGER,MANUSCRIPT,QUILL,SEAL}
    final Kind kind;
    ScribeTool(Kind kind){super(new Properties().stacksTo(1));this.kind=kind;}
    static boolean node(ServerLevel level,BlockPos pos) {
        var block=level.getBlockState(pos).getBlock();
        return block instanceof CatalogueLectern || block instanceof MasterIndexBlock || block instanceof ScribeBlock || block instanceof BinderyBlock || block instanceof ConnectionBlock;
    }
    static boolean canRead(Player p,ServerLevel level,BlockPos pos){
        int range=LibraryConfig.value(LibraryConfig.RANGE);
        if(p.level()!=level || pos.distToCenterSqr(p.position())>(double)range*range || !level.hasChunkAt(pos) || !node(level,pos) || !level.mayInteract(p,pos))return false;
        for(var hand:InteractionHand.values()){
            var stack=p.getItemInHand(hand);var t=Atlases.tag(stack);
            if(stack.is(Industrious.LEDGER.get())&&t.contains("Desk")&&t.getLong("Desk")==pos.asLong()&&level.dimension().location().toString().equals(t.getString("Dimension")))return true;
        }
        return false;
    }
    static ItemStack sample(ItemStack tool){
        var c=tool.getOrDefault(DataComponents.CONTAINER,ItemContainerContents.EMPTY);
        return c.getSlots()>0?c.getStackInSlot(0):ItemStack.EMPTY;
    }
    static ItemStack other(Player p,InteractionHand used){return p.getItemInHand(used==InteractionHand.MAIN_HAND?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND);}
    boolean copyPattern(Player p,ItemStack original){
        if(!ProcessPattern.fits(original,false)&&!ProcessPattern.fits(original,true)){AtlasResearch.message(p,"Hold an inscribed pattern in the opposite hand.");return false;}
        var blank=p.getInventory().items.stream().filter(ProcessPattern::blank).findFirst().orElse(ItemStack.EMPTY);
        if(blank.isEmpty()&&!p.getAbilities().instabuild){AtlasResearch.message(p,"A blank Pattern Leaf is required.");return false;}
        if(!p.getAbilities().instabuild)blank.shrink(1);
        p.getInventory().placeItemBackInInventory(original.copyWithCount(1));p.getInventory().setChanged();
        AtlasResearch.message(p,"Pattern copied.");return true;
    }
    public InteractionResultHolder<ItemStack> use(Level level,Player p,InteractionHand hand){
        var stack=p.getItemInHand(hand);
        if(level instanceof ServerLevel l){
            if(kind==Kind.LEDGER){
                var t=Atlases.tag(stack);var pos=BlockPos.of(t.getLong("Desk"));
                if(canRead(p,l,pos))WorkLedgerMenu.open(p,l,pos,true,true);
                else AtlasResearch.message(p,"Bind this ledger at a library desk and stay within Bookmarker range.");
            }else if(kind==Kind.QUILL){if(p.mayBuild())copyPattern(p,other(p,hand));}
            else{
                var choice=other(p,hand);
                if(!choice.isEmpty() && !(choice.getItem() instanceof ScribeTool)){
                    stack.set(DataComponents.CONTAINER,ItemContainerContents.fromItems(List.of(choice.copy())));
                    AtlasResearch.message(p,"Selected "+choice.getCount()+" "+choice.getHoverName().getString()+".");
                }else AtlasResearch.message(p,"Hold the desired item and quantity in the opposite hand.");
            }
        }
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide());
    }
    public InteractionResult onItemUseFirst(ItemStack stack,UseOnContext use){
        var p=use.getPlayer();var pos=use.getClickedPos();var level=use.getLevel();
        if(p==null||!(level.getBlockState(pos).getBlock() instanceof LibraryBlock))return InteractionResult.PASS;
        if(level instanceof ServerLevel l && node(l,pos) && l.mayInteract(p,pos)){
            if(kind==Kind.LEDGER){
                Atlases.edit(stack,t->{t.putLong("Desk",pos.asLong());t.putString("Dimension",l.dimension().location().toString());});
                WorkLedgerMenu.open(p,l,pos,true,false);
            }else if(p.mayBuild()&&kind==Kind.QUILL)copyPattern(p,other(p,use.getHand()));
            else if(p.mayBuild())try(var lib=new LibraryIndex(l,pos)){
                var target=sample(stack);
                if(target.isEmpty())AtlasResearch.message(p,"First use this tool in the air with a sample in your opposite hand.");
                else if(kind==Kind.SEAL)fulfil(lib,p,target);
                else manuscript(lib,p,target,p.isShiftKeyDown());
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
    static void manuscript(LibraryIndex lib,Player p,ItemStack target,boolean submit){
        if(!lib.as(p).allows(Connections.CRAFT)){Connections.message(p,"denied");return;}
        var craft=new LibraryCrafting(lib);var key=new ItemKey(target);var plan=new ManuscriptPlan(craft).plan(key,null);
        if(plan.isEmpty()){AtlasResearch.message(p,"No complete batch is ready. Check ingredients, patterns, Keepers and machine faces.");return;}
        if(submit){AtlasResearch.message(p,craft.enqueue(key,p.getUUID())?"One recursive order queued.":"The order queue is full.");return;}
        var first=plan.getFirst();AtlasResearch.message(p,plan.size()+" batch(es). First: "+Patterns.output(first.leaf()).getHoverName().getString()+" at "+first.desk().getBlockPos().toShortString()+".");
    }
    static void fulfil(LibraryIndex lib,Player p,ItemStack target){
        lib.as(p).refresh();var key=new ItemKey(target);long have=lib.count(key);
        if(have>=target.getCount()){
            if(!lib.allows(Connections.WITHDRAW)){Connections.message(p,"denied");return;}
            var received=lib.withdraw(key,target.getCount());
            if(!received.isEmpty()){int n=received.getCount();p.getInventory().placeItemBackInInventory(received);AtlasResearch.message(p,"Delivered "+n+" "+target.getHoverName().getString()+".");}
            return;
        }
        var craft=new LibraryCrafting(lib);var choices=craft.patterns.get(key);
        if(choices==null){AtlasResearch.message(p,"Missing stock and no assigned pattern for this item.");return;}
        long promised=0;
        var dependencies=new LinkedHashMap<OrderNotices.Batch,BinderyEntity>();
        for(var d:lib.automation()){
            if(!lib.permits(d,Connections.CRAFT))continue;
            if(d.filing.active()&&lib.sameDestination(d.filing.route,d)&&ItemStack.isSameItemSameComponents(d.filing.product,target)){
                if(d.filing.batch==null)d.filing.batch=new OrderNotices.Batch(lib.level.getGameTime());
                for(var stack:d.filing.held)if(ItemStack.isSameItemSameComponents(stack,target))promised+=stack.getCount();
                dependencies.put(d.filing.batch,d);
            }
            if(lib.sameDestination(d.machine.route,d) && d.machine.outstanding()>0 && d.machine.batch!=null && ItemStack.isSameItemSameComponents(d.machine.product(),target)){
                promised+=d.machine.outstanding();dependencies.put(d.machine.batch,d);
            }
            int yield=d.recipes().stream().filter(d::accepts).map(Patterns::output).filter(s->ItemStack.isSameItemSameComponents(s,target)).mapToInt(ItemStack::getCount).min().orElse(0);
            if(yield>0)for(var batch:d.batches(key))if(lib.sameDestination(batch.route,d)){promised+=yield;dependencies.put(batch,d);}
        }
        int orders=0;
        while(have+promised<target.getCount()){
            var choice=craft.preferred(choices);
            var batch=choice.desk().addBatch(key,lib,p.getUUID());if(batch==null)break;dependencies.put(batch,choice.desk());
            promised+=Patterns.output(choice.leaf()).getCount();orders++;
        }
        if(orders>0 && have+promised>=target.getCount()){
            var notice=OrderNotices.forPlayer(p.getUUID(),target);var notices=OrderNotices.get(lib.level);
            dependencies.forEach((batch,desk)->{notices.watch(notice,batch);desk.setChanged();});
        }
        AtlasResearch.message(p,orders>0?orders+" batch(es) ordered. Use the seal again to collect.":"Awaiting fulfilment. Use again when the stock is ready.");
    }
    public void appendHoverText(ItemStack stack,TooltipContext ctx,List<Component> lines,TooltipFlag flags){
        lines.add(Component.translatable("hint.scriptorium."+kind.name().toLowerCase(Locale.ROOT)));
        var s=sample(stack);if(!s.isEmpty())lines.add(Component.literal(s.getCount()+" x ").append(s.getHoverName()));
    }
}
