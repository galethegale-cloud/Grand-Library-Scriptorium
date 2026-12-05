package dev.scriptorium;
import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;

class AtlasVolume extends Volume {
    AtlasVolume(String kind,int tier){super(new Properties().stacksTo(1),kind,tier);}
    int capacity(){return (kind.equals("map")||kind.startsWith("school")?64:LibraryConfig.value(LibraryConfig.STACKS)*64)*multiple();}
    boolean allows(ItemStack s,ItemStack in){
        if(kind.equals("map"))return in.has(DataComponents.MAP_ID);
        if(kind.startsWith("school"))return OptionalVolumes.schoolMatches(s,in);
        return (kind.equals("creature")||kind.equals("seed"))&&AtlasResearch.drops(s).contains(in.getItem())&&StorageVolume.canFile(in);
    }
    @Override ItemStack combine(List<ItemStack> books,Volume next){
        ItemStack result=new ItemStack(next);var all=new LinkedHashMap<ItemKey,Integer>();
        net.minecraft.nbt.CompoundTag identity=null;long due=0;int elapsed=0;var stops=new net.minecraft.nbt.ListTag();
        for(var s:books){
            var tag=Atlases.tag(s);due=Math.max(due,tag.getLong("Next"));tag.remove("Next");elapsed=Math.max(elapsed,tag.getInt("Elapsed"));tag.remove("Elapsed");
            if(kind.equals("travel")){for(var stop:tag.getList("Stops",10))if(!stops.contains(stop))stops.add(stop.copy());tag.remove("Stops");}
            if(!tag.isEmpty()){
                if(identity!=null&&!identity.equals(tag))return ItemStack.EMPTY;
                if(identity!=null&&kind.equals("transport"))return ItemStack.EMPTY;
                identity=tag;
            }
            for(var row:Atlases.pages(s))all.merge(row.item(),row.count(),Integer::sum);
        }
        if(!stops.isEmpty()){if(identity==null)identity=new net.minecraft.nbt.CompoundTag();identity.put("Stops",stops);}
        if(identity!=null){identity.putInt("Elapsed",elapsed);identity.putLong("Next",due);result.set(DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.of(identity));}
        if(all.values().stream().mapToLong(Integer::longValue).sum()>((AtlasVolume)next).capacity())return ItemStack.EMPTY;
        Atlases.write(result,all);return result;
    }
    @Override public boolean overrideOtherStackedOnMe(ItemStack book,ItemStack cursor,net.minecraft.world.inventory.Slot slot,net.minecraft.world.inventory.ClickAction action,Player player,net.minecraft.world.entity.SlotAccess access){
        if(action!=net.minecraft.world.inventory.ClickAction.SECONDARY||!slot.allowModification(player))return false;
        if(cursor.isEmpty()){var rows=Atlases.pages(book);if(rows.isEmpty())return false;var key=rows.getFirst().item();var out=Atlases.take(book,key,Integer.MAX_VALUE,true);
            if(out.isEmpty()||!access.set(out))return false;Atlases.take(book,key,out.getCount(),false);return true;}
        int moved=Atlases.insert(book,cursor,cursor.getCount(),false);if(moved<=0)return false;cursor.shrink(moved);return true;
    }
    @Override boolean acceptsMount(){return OptionalVolumes.enabled(kind);}
    @Override public InteractionResult interactLivingEntity(ItemStack s,Player p,LivingEntity mob,InteractionHand h){
        if(!kind.equals("creature")&&!kind.equals("transport"))return InteractionResult.PASS;
        if(p.level() instanceof ServerLevel l)AtlasResearch.creature(s,p,mob,l,kind.equals("transport"));
        return InteractionResult.sidedSuccess(p.level().isClientSide());
    }
    @Override public InteractionResult onItemUseFirst(ItemStack stack,UseOnContext ctx){
        if(kind.equals("transport")&&Atlases.tag(stack).contains("Specimen")&&ctx.getPlayer()!=null&&!(ctx.getLevel().getBlockState(ctx.getClickedPos()).getBlock() instanceof LibraryBlock)){
            if(ctx.getLevel() instanceof ServerLevel l)AtlasResearch.release(stack,ctx.getPlayer(),l,ctx.getClickedPos().relative(ctx.getClickedFace()));
            return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide());
        }return super.onItemUseFirst(stack,ctx);
    }
    @Override public InteractionResult useOn(UseOnContext ctx){
        var p=ctx.getPlayer();if(p==null)return InteractionResult.PASS;
        if(kind.equals("seed")||kind.equals("transport")){
            if(ctx.getLevel() instanceof ServerLevel l){if(kind.equals("seed"))AtlasResearch.plant(ctx.getItemInHand(),p,l,ctx.getClickedPos());
                else AtlasResearch.release(ctx.getItemInHand(),p,l,ctx.getClickedPos().relative(ctx.getClickedFace()));}
            return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide());
        }return InteractionResult.PASS;
    }
    @Override public InteractionResultHolder<ItemStack> use(Level l,Player p,InteractionHand h){
        var s=p.getItemInHand(h);if(kind.equals("transport")&&Atlases.tag(s).contains("Specimen")){if(l instanceof ServerLevel server){var ray=p.pick(p.blockInteractionRange(),0,false);var pos=ray instanceof net.minecraft.world.phys.BlockHitResult hit&&hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK?hit.getBlockPos().relative(hit.getDirection()):p.blockPosition().relative(p.getDirection(),2);AtlasResearch.release(s,p,server,pos);}return InteractionResultHolder.sidedSuccess(s,l.isClientSide());}if(!kind.equals("travel")&&!kind.equals("map"))return super.use(l,p,h);
        if(!l.isClientSide())AtlasMenu.open(p,s,null,null);return InteractionResultHolder.sidedSuccess(s,l.isClientSide());
    }
    private String subject(ItemStack s){var t=Atlases.tag(s);String name=t.getString("Title");if(!name.isBlank())return name;
        String id=t.contains("Subject")?t.getString("Subject"):t.getCompound("Specimen").getString("id");
        var key=net.minecraft.resources.ResourceLocation.tryParse(id);if(key==null||id.isEmpty())return "";
        return (kind.equals("seed")?net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(key).getName():net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(key).getDescription()).getString();}
    @Override public Component getName(ItemStack s){String name=subject(s);return name.isEmpty()?super.getName(s):Component.literal(super.getName(s).getString()+" — "+name);}
    @Override public void appendHoverText(ItemStack s,TooltipContext c,List<Component> lines,TooltipFlag f){
        var tag=Atlases.tag(s);String who=subject(s);if(!who.isEmpty())lines.add(Component.literal((kind.equals("seed")?"Plant: ":"Specimen: ")+who).withStyle(net.minecraft.ChatFormatting.GOLD));
        if(!who.isEmpty()&&(kind.equals("seed")||kind.equals("creature"))){int max=LibraryConfig.value(kind.equals("seed")?LibraryConfig.SEED_RATE:LibraryConfig.CREATURE_RATE);int sec=Math.max(0,(max-tag.getInt("Elapsed")+19)/20);
            lines.add(Component.literal(String.format(java.util.Locale.ROOT,"Next drop: %d:%02d of shelf time",sec/60,sec%60)).withStyle(net.minecraft.ChatFormatting.GREEN));}
        if(kind.equals("transport")&&!who.isEmpty())lines.add(Component.literal("Use on a clear block face to release.").withStyle(net.minecraft.ChatFormatting.GRAY));
        lines.add(Component.literal(Atlases.pages(s).stream().mapToInt(Inscription::count).sum()+" / "+capacity()));
    }
}
