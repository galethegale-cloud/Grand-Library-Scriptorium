package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.*;

final class ComfortTool extends Item {
    final String kind;
    ComfortTool(String kind){super(new Properties().stacksTo(1));this.kind=kind;}
    static LibraryIndex nearby(ServerPlayer p,ItemStack tool){
        var data=Atlases.tag(tool);var level=p.serverLevel();var pos=BlockPos.of(data.getLong("LibraryDesk"));
        if(!data.contains("LibraryDesk")||!level.dimension().location().toString().equals(data.getString("LibraryDimension"))
            ||pos.distToCenterSqr(p.position())>32*32||!level.hasChunkAt(pos)||!(level.getBlockState(pos).getBlock() instanceof LibraryBlock))return null;
        var lib=new LibraryIndex(level,pos).identity(p.getUUID(),true);
        if(lib.allows(Connections.VIEW|Connections.REMOTE))return lib;lib.close();return null;
    }
    static List<ItemKey> favourites(Player p){
        var result=new ArrayList<ItemKey>();for(var raw:ScholarComfort.settings(p).getList("Favourites",10))ItemStack.parse(p.registryAccess(),raw).ifPresent(s->result.add(new ItemKey(s)));
        return result;
    }
    static void pin(Player p,ItemStack sample){
        if(sample.isEmpty()){ScholarComfort.say(p,"Put the resource to pin in your other hand.");return;}
        var keys=favourites(p);var key=new ItemKey(sample);boolean remove=keys.remove(key);
        if(!remove){if(keys.size()>=32){ScholarComfort.say(p,"All 32 bookmark places are filled.");return;}keys.add(key);}
        var list=new ListTag();for(var k:keys)list.add(k.sample().save(p.registryAccess()));var data=ScholarComfort.settings(p);data.put("Favourites",list);p.getPersistentData().put(Player.PERSISTED_NBT_TAG,data);
        ScholarComfort.say(p,(remove?"Unpinned ":"Pinned ")+sample.getHoverName().getString()+".");
    }
    public InteractionResult onItemUseFirst(ItemStack tool,UseOnContext ctx){
        Player p=ctx.getPlayer();if(p==null)return InteractionResult.PASS;
        var pos=ctx.getClickedPos();var block=ctx.getLevel().getBlockState(pos).getBlock();
        if(kind.equals("architects_index")&&!(block instanceof ComfortFixture && !p.isShiftKeyDown())){
            if(ctx.getLevel() instanceof ServerLevel level)survey(p,tool,level,pos);
            return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide());
        }
        if(!(block instanceof LibraryBlock))return InteractionResult.PASS;
        if(!(ctx.getLevel() instanceof ServerLevel level))return InteractionResult.SUCCESS;
        try(var lib=new LibraryIndex(level,pos).as(p)){
            if(!lib.allows(Connections.VIEW))return InteractionResult.FAIL;
            ItemStack sample=p.getItemInHand(ctx.getHand()==InteractionHand.MAIN_HAND?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND);
            switch(kind){
                case "courier_satchel" -> {
                    if(!(block instanceof CatalogueLectern||block==ScholarComfort.DEPOSIT.get())){ScholarComfort.say(p,"Bind the satchel to a Catalogue or Deposit Lectern.");break;}
                    if(!lib.allows(Connections.DEPOSIT|Connections.REMOTE))return InteractionResult.FAIL;
                    Wireless.pair(tool,level,pos);ScholarComfort.say(p,"Courier Satchel paired. Collection range: 32 blocks.");
                }
                case "favourite_bookmark" -> {if(sample.isEmpty())ComfortMenu.open(p,pos,ComfortMenu.PINS);else pin(p,sample);}
                case "volume_locator" -> locate(p,lib,sample);
                case "transcription_seal" -> transcribe(p,tool,level,pos,lib);
                case "conservation_seal" -> {
                    if(!(level.getBlockEntity(pos) instanceof ComfortRegister register)||sample.isEmpty()){ScholarComfort.say(p,"Use the seal on a Library Register with the stock target in your other hand.");break;}
                    if(!lib.allows(Connections.EDIT)||!level.mayInteract(p,pos)||!p.mayBuild())return InteractionResult.FAIL;
                    int floor=p.isShiftKeyDown()?0:sample.getCount();
                    ScholarComfort.say(p,register.reserve(sample,floor)?"Reserved for manual use: "+floor+" "+sample.getHoverName().getString()+".":"The register has 64 stock rules.");
                }
                case "chronicle_of_transactions" -> ComfortMenu.open(p,pos,ComfortMenu.HISTORY);
                case "architects_index" -> ComfortMenu.open(p,pos,ComfortMenu.BILL);
            }
        }return InteractionResult.CONSUME;
    }
    public InteractionResultHolder<ItemStack> use(Level l,Player p,InteractionHand hand){
        var tool=p.getItemInHand(hand);if(!l.isClientSide()){
            if(kind.equals("courier_satchel")){boolean paused=!Atlases.tag(tool).getBoolean("Paused");Atlases.edit(tool,t->t.putBoolean("Paused",paused));ScholarComfort.say(p,paused?"Satchel paused.":"Satchel collecting.");}
            if(kind.equals("favourite_bookmark"))pin(p,p.getItemInHand(hand==InteractionHand.MAIN_HAND?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND));
            if(kind.equals("architects_index")&&p instanceof ServerPlayer){ComfortMenu.open(p,p.blockPosition(),ComfortMenu.PORTABLE_BILL);}
        }return InteractionResultHolder.sidedSuccess(tool,l.isClientSide());
    }
    static void locate(Player p,LibraryIndex lib,ItemStack sample){
        if(sample.isEmpty()){ScholarComfort.say(p,"Hold the resource you are looking for in your other hand.");return;}
        var key=new ItemKey(sample);int found=0;String first="";
        for(var shelf:lib.shelvesFor(Connections.VIEW)){
            boolean match=false;for(int i=0;i<ShelfEntity.SLOTS&&!match;i++){
                var book=shelf.book(i);var row=StorageVolume.inscription(book);
                match=ItemStack.isSameItemSameComponents(book,sample)||row!=null&&row.count()>0&&row.item().equals(key)
                    ||Atlases.multi(book)&&Atlases.pages(book).stream().anyMatch(e->e.count()>0&&e.item().equals(key));
            }
            if(!match)continue;var level=(ServerLevel)shelf.getLevel();var pos=shelf.getBlockPos();found++;
            if(found==1)first=level.dimension().location()+" at "+pos.toShortString();
            if(found<=16&&p instanceof ServerPlayer sp&&sp.level()==level){
                for(int i=0;i<8;i++)level.sendParticles(sp,net.minecraft.core.particles.ParticleTypes.END_ROD,true,
                    pos.getX()+((i&1)==0?-.04:1.04),pos.getY()+((i&2)==0?.04:1.04),pos.getZ()+((i&4)==0?-.04:1.04),4,.03,.07,.03,.012);
            }
        }
        ScholarComfort.say(p,found==0?"No matching volume on a loaded shelf.":found+" matching shelves. First: "+first+".");
    }
    static void transcribe(Player p,ItemStack seal,ServerLevel level,BlockPos pos,LibraryIndex lib){
        if(!lib.allows(Connections.EDIT)||!p.mayBuild()||!level.mayInteract(p,pos))return;
        BlockEntity be=level.getBlockEntity(pos);var tag=Atlases.tag(seal);boolean copy=p.isShiftKeyDown()||!tag.contains("Configuration");
        String id=BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString();
        if(!copy&&!id.equals(tag.getString("CopiedType"))){ScholarComfort.say(p,"The target must be the same component type.");return;}
        var cfg=copy?new CompoundTag():tag.getCompound("Configuration");
        if(be instanceof WordDesk w&&(w.owner==null||w.owner.equals(p.getUUID())||level.getServer().getPlayerList().isOp(p.getGameProfile()))){
            if(copy){cfg.put("Sample",w.sample.saveOptional(level.registryAccess()));cfg.putString("Species",w.species);cfg.putBoolean("Drop",w.dropMode);}
            else{w.sample=ItemStack.parseOptional(level.registryAccess(),cfg.getCompound("Sample"));w.species=cfg.getString("Species");w.dropMode=cfg.getBoolean("Drop");}
        }else if(be instanceof BinderyEntity b&&(b.role()==1||b.role()==2||b.role()==7)){
            if(copy){cfg.put("Focus",b.focus.saveOptional(level.registryAccess()));cfg.putBoolean("Above",b.signalAbove);var targets=new ListTag();for(int i=0;i<b.targets.size();i++){
                var row=new CompoundTag();row.put("Item",b.targets.get(i).saveOptional(level.registryAccess()));row.putInt("Count",b.amounts[i]);targets.add(row);}cfg.put("Targets",targets);}
            else{b.focus=ItemStack.parseOptional(level.registryAccess(),cfg.getCompound("Focus"));b.signalAbove=cfg.getBoolean("Above");
                var targets=cfg.getList("Targets",10);for(int i=0;i<b.targets.size();i++){var row=targets.getCompound(i);b.target(i,ItemStack.parseOptional(level.registryAccess(),row.getCompound("Item")),row.getInt("Count"));}}
        }else if(be instanceof ConnectionNode n&&n.kind()==Connections.Kind.INDEX){
            if(copy)cfg.put("Sample",n.sample.saveOptional(level.registryAccess()));else n.select(ItemStack.parseOptional(level.registryAccess(),cfg.getCompound("Sample")));
        }else{ScholarComfort.say(p,"This device has no transferable settings.");return;}
        if(copy)Atlases.edit(seal,t->{t.putString("CopiedType",id);t.put("Configuration",cfg);});else be.setChanged();
        ScholarComfort.say(p,copy?"Configuration copied. Use on a matching device to apply.":"Configuration applied.");
    }
    static void survey(Player p,ItemStack index,ServerLevel level,BlockPos pos){
        String dim=level.dimension().location().toString();var data=Atlases.tag(index);
        if(!data.contains("Corner")||!dim.equals(data.getString("SurveyDim"))||p.isShiftKeyDown()){
            Atlases.edit(index,t->{t.putLong("Corner",pos.asLong());t.putString("SurveyDim",dim);});ScholarComfort.say(p,"First corner marked. Select the opposite corner.");return;
        }
        var a=BlockPos.of(data.getLong("Corner"));
        if(Math.abs(a.getX()-pos.getX())>=32||Math.abs(a.getY()-pos.getY())>=32||Math.abs(a.getZ()-pos.getZ())>=32){ScholarComfort.say(p,"Each measured side can be up to 32 blocks.");return;}
        var lo=new BlockPos(Math.min(a.getX(),pos.getX()),Math.min(a.getY(),pos.getY()),Math.min(a.getZ(),pos.getZ()));
        var hi=new BlockPos(Math.max(a.getX(),pos.getX()),Math.max(a.getY(),pos.getY()),Math.max(a.getZ(),pos.getZ()));
        if(!level.hasChunksAt(lo,hi)){ScholarComfort.say(p,"Load both corners and the chunks between them.");return;}
        var bill=new TreeMap<String,Integer>();
        for(var at:BlockPos.betweenClosed(lo,hi)){
            var state=level.getBlockState(at);var item=state.getBlock().asItem();if(item==Items.AIR)continue;
            if(state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)&&state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF)==DoubleBlockHalf.UPPER)continue;
            if(state.hasProperty(BedBlock.PART)&&state.getValue(BedBlock.PART)==BedPart.HEAD)continue;
            int n=state.hasProperty(SlabBlock.TYPE)&&state.getValue(SlabBlock.TYPE)==SlabType.DOUBLE?2:state.hasProperty(CandleBlock.CANDLES)?state.getValue(CandleBlock.CANDLES):state.hasProperty(SnowLayerBlock.LAYERS)?state.getValue(SnowLayerBlock.LAYERS):1;
            bill.merge(BuiltInRegistries.ITEM.getKey(item).toString(),n,Integer::sum);
        }
        var result=new CompoundTag();bill.forEach(result::putInt);Atlases.edit(index,t->{t.remove("Corner");t.put("Bill",result);});
        ScholarComfort.say(p,"Measured "+bill.size()+" materials. Open the index to read the bill.");
    }
}
