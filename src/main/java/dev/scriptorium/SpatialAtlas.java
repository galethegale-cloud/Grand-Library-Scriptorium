package dev.scriptorium;

import java.io.IOException;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;

final class SpatialAtlas extends Item {
    final int side;
    SpatialAtlas(int side){super(new Item.Properties().stacksTo(1));this.side=side;}
    private static final int REACH=64;
    private static boolean bound(CompoundTag t,ServerLevel l,BlockPos pos,SpatialChapter.Anchor a){
        return t.hasUUID("Anchor")&&a.identity.equals(t.getUUID("Anchor"))&&pos.asLong()==t.getLong("Station")
            &&l.dimension().location().toString().equals(t.getString("World"));
    }
    public InteractionResult onItemUseFirst(ItemStack atlas,UseOnContext ctx){
        var p=ctx.getPlayer();if(p==null)return InteractionResult.PASS;
        if(!(ctx.getLevel() instanceof ServerLevel level))return InteractionResult.SUCCESS;
        var pos=ctx.getClickedPos();var t=Atlases.tag(atlas);
        if(!p.mayBuild()||p.isSpectator()||t.hasUUID("Patron")&&!p.getUUID().equals(t.getUUID("Patron"))||!level.mayInteract(p,pos)){
            SpatialChapter.hint(p,"owner");return InteractionResult.FAIL;
        }
        if(level.getBlockEntity(pos) instanceof SpatialChapter.Anchor a){
            if(!a.permits(p)||!Connections.allowed(level,pos,p,Connections.EDIT)){SpatialChapter.hint(p,"owner");return InteractionResult.FAIL;}
            if(p.isShiftKeyDown()||!t.hasUUID("Anchor")){
                a.claim(p);Atlases.edit(atlas,tag->{tag.putUUID("Patron",p.getUUID());tag.putUUID("Anchor",a.identity);
                    tag.putLong("Station",pos.asLong());tag.putString("World",level.dimension().location().toString());
                    tag.remove("First");tag.remove("Second");tag.remove("Target");});
                SpatialChapter.hint(p,t.hasUUID("Region")?"bind_full":"bind",side);return InteractionResult.CONSUME;
            }
            if(!bound(t,level,pos,a)){SpatialChapter.hint(p,"wrong_station");return InteractionResult.FAIL;}
            try{
                if(t.hasUUID("Region")){
                    var id=t.getUUID("Region");
                    if(!SpatialLedger.exists(level,id)){Atlases.edit(atlas,v->{v.remove("Region");v.remove("Target");});SpatialChapter.hint(p,"spent");return InteractionResult.CONSUME;}
                    if(!t.contains("Target")){SpatialChapter.hint(p,"mark_target");return InteractionResult.CONSUME;}
                    var target=BlockPos.of(t.getLong("Target"));
                    if(target.distSqr(pos)>REACH*REACH)throw new SpatialRegion.Problem("range");
                    SpatialLedger.restore(level,p,id,target,pos,side);
                    Atlases.edit(atlas,v->{v.remove("Region");v.remove("Target");});SpatialChapter.hint(p,"restored");
                }else{
                    if(!t.contains("First")||!t.contains("Second")){SpatialChapter.hint(p,"two_corners");return InteractionResult.CONSUME;}
                    var one=BlockPos.of(t.getLong("First"));var two=BlockPos.of(t.getLong("Second"));
                    if(Math.max(pos.distSqr(one),pos.distSqr(two))>REACH*REACH)throw new SpatialRegion.Problem("range");
                    var region=SpatialRegion.collect(level,p,one,two,pos,side);
                    var id=UUID.randomUUID();Atlases.edit(atlas,v->v.putUUID("Region",id));
                    p.getInventory().setChanged();
                    // An integrated server also reads its host player's inventory from level.dat on startup.
                    if(level.getServer().isSingleplayerOwner(p.getGameProfile()))level.getServer().saveEverything(true,false,false);
                    else level.getServer().getPlayerList().saveAll();
                    try{SpatialLedger.capture(level,id,region);}
                    catch(IOException|SpatialRegion.Problem|RuntimeException ex){
                        if(!SpatialLedger.exists(level,id))Atlases.edit(atlas,v->v.remove("Region"));
                        throw ex;
                    }
                    Atlases.edit(atlas,v->{v.remove("First");v.remove("Second");});
                    SpatialChapter.hint(p,"captured",region.count);
                }
            }catch(SpatialRegion.Problem ex){SpatialChapter.hint(p,ex.key,ex.detail);return InteractionResult.FAIL;}
            catch(IOException|RuntimeException ex){SpatialLedger.LOG.error("Could not finish Spatial Atlas transfer at {}",pos,ex);SpatialChapter.hint(p,"io");return InteractionResult.FAIL;}
            p.getInventory().setChanged();return InteractionResult.CONSUME;
        }
        if(!t.hasUUID("Anchor")||!t.getString("World").equals(level.dimension().location().toString())){SpatialChapter.hint(p,"bind_first");return InteractionResult.FAIL;}
        var station=BlockPos.of(t.getLong("Station"));
        if(!level.hasChunkAt(station)||!(level.getBlockEntity(station) instanceof SpatialChapter.Anchor a)||!bound(t,level,station,a)||!a.permits(p)){SpatialChapter.hint(p,"wrong_station");return InteractionResult.FAIL;}
        var mark=t.hasUUID("Region")?pos.relative(ctx.getClickedFace()):pos;
        if(station.distSqr(mark)>REACH*REACH){SpatialChapter.hint(p,"range");return InteractionResult.FAIL;}
        if(t.hasUUID("Region")){Atlases.edit(atlas,v->v.putLong("Target",mark.asLong()));SpatialChapter.hint(p,"target",mark.toShortString());}
        else if(!t.contains("First")||t.contains("Second")||p.isShiftKeyDown()){
            Atlases.edit(atlas,v->{v.putLong("First",mark.asLong());v.remove("Second");});SpatialChapter.hint(p,"first",mark.toShortString());
        }else{
            var aPos=BlockPos.of(t.getLong("First"));
            if(!SpatialRegion.fits(aPos,mark,side)){SpatialChapter.hint(p,"size",side);return InteractionResult.FAIL;}
            Atlases.edit(atlas,v->v.putLong("Second",mark.asLong()));SpatialChapter.hint(p,"second",mark.toShortString());
        }
        return InteractionResult.CONSUME;
    }
    public void appendHoverText(ItemStack s,TooltipContext c,List<Component> lines,TooltipFlag f){
        var t=Atlases.tag(s);lines.add(Component.translatable("spatial.scriptorium.tier",side,side,side));
        lines.add(Component.translatable("spatial.scriptorium."+(t.hasUUID("Region")?"full_tip":t.hasUUID("Anchor")?"select_tip":"blank_tip")));
        for(var key:List.of("First","Second","Target"))if(t.contains(key))lines.add(Component.translatable("spatial.scriptorium.coord_"+key.toLowerCase(java.util.Locale.ROOT),BlockPos.of(t.getLong(key)).toShortString()));
    }
}
