package dev.scriptorium;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

final class Bookmarker extends Item {
    Bookmarker(Properties p){super(p);}
    static final String[] MODES={"Library","Pull","Push","Filter","Keeper","Machine input","Machine output"};
    static int mode(ItemStack stack){return Math.floorMod(Atlases.tag(stack).getInt("Mode"),MODES.length);}
    public void appendHoverText(ItemStack stack,TooltipContext ctx,java.util.List<Component> text,TooltipFlag flag){text.add(Component.literal("Mode: "+MODES[mode(stack)]));text.add(Component.literal("Use in air to cycle. Sneak-use in air to clear."));
        var tag=Atlases.tag(stack);int current=mode(stack);
        if(current==1||current==2||current==4){
            boolean worker=tag.hasUUID(current==4?"SelectedKeeper":"SelectedWorm");
            text.add(Component.literal(worker?"Worker selected. Use on the destination block.":"Use on a worker and a block, in either order."));
            String key=current==4?"Combiner":"Route";
            if(tag.contains(key))text.add(Component.literal("Marked: "+BlockPos.of(tag.getLong(key)).toShortString()));
        }}
    static void message(Player p,String id,Object... args){p.displayClientMessage(Component.translatable("msg.scriptorium."+id,args),true);}
    @Override public InteractionResult onItemUseFirst(ItemStack stack,UseOnContext use){
        Level level=use.getLevel();Player p=use.getPlayer();if(p==null)return InteractionResult.PASS;
        BlockPos pos=use.getClickedPos();var state=level.getBlockState(pos);
        int toolMode=mode(stack);
        if(toolMode==4&&level.getBlockEntity(pos) instanceof ArcaneStation station){
            if(level instanceof ServerLevel l&&p.mayBuild()&&Connections.allowed(l,pos,p,Connections.EDIT)){
                var data=Atlases.tag(stack);
                if(data.hasUUID("SelectedScribe")&&l.getEntity(data.getUUID("SelectedScribe")) instanceof ArcaneScribe s)AtlasResearch.message(p,s.assign(station,p)?"Scribe assignment updated.":"This assignment is unavailable.");
                else{Atlases.edit(stack,t->{t.putLong("MagicDesk",station.getBlockPos().asLong());t.putString("MagicDimension",l.dimension().location().toString());});AtlasResearch.message(p,"Magical station marked. Select your Scribe.");}
            }return InteractionResult.sidedSuccess(level.isClientSide());
        }
        if(level instanceof ServerLevel world && state.getBlock() instanceof LibraryBlock && !Connections.allowed(world,pos,p,Connections.EDIT))return InteractionResult.FAIL;
        if(toolMode==0 && state.getBlock() instanceof AppendixLectern && p.isShiftKeyDown()) {
            if(level instanceof ServerLevel server && p.mayBuild() && level.mayInteract(p,pos) && level.getBlockEntity(pos) instanceof AppendixEntity appendix)
                appendix.bind(server,p,stack);
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        if(toolMode==0 && !(state.getBlock() instanceof LibraryBlock) &&
            (level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,pos,use.getClickedFace())!=null ||
             level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK,pos,use.getClickedFace())!=null)) {
            if(level instanceof ServerLevel server && p.mayBuild() && level.mayInteract(p,pos)) {
                var target=pos;var face=use.getClickedFace();
                Atlases.edit(stack,t->{
                    t.putLong("AppendixTarget",target.asLong());t.putInt("AppendixSide",face.get3DDataValue());t.putString("AppendixDimension",server.dimension().location().toString());
                    t.putLong("Route",target.asLong());t.putInt("Side",face.get3DDataValue());t.putString("RouteDim",server.dimension().location().toString());
                });
                Bookmarker.message(p,"appendix_marked");
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        if(toolMode==5 || toolMode==6) {
            if(level instanceof ServerLevel server && p.mayBuild() && server.mayInteract(p,pos)) {
                if(level.getBlockEntity(pos) instanceof BinderyEntity desk && desk.role()==6) desk.machine.bind(server,p,stack,toolMode==6);
                else if(MachineBatch.handler(server,new ExternalStorage.Face(pos,use.getClickedFace()))!=null) {
                    Atlases.edit(stack,t->{t.putLong("MachinePoint",use.getClickedPos().asLong());t.putString("MachineDim",server.dimension().location().toString());t.putInt("MachineSide",use.getClickedFace().get3DDataValue());});
                    AtlasResearch.message(p,"Face marked. Use the Bookmarker on the Processing Catalogue.");
                }else AtlasResearch.message(p,"Choose an external item handler.");
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        if(toolMode==4&&state.getBlock() instanceof BinderyBlock station&&BinderyBlock.catalogue(station.role)){
            if(level instanceof ServerLevel server&&p.mayBuild()&&level.mayInteract(p,pos)){
                var tag=Atlases.tag(stack);
                if(tag.hasUUID("SelectedKeeper")&&server.getEntity(tag.getUUID("SelectedKeeper")) instanceof BookKeeper keeper&&level.getBlockEntity(pos) instanceof BinderyEntity desk){
                    keeper.bookmarkDesk(server,desk,p,p.isShiftKeyDown());
                }else {Atlases.edit(stack,t->{t.putLong("Combiner",use.getClickedPos().asLong());t.putString("CombinerDim",server.dimension().location().toString());});AtlasResearch.message(p,"Catalogue marked. Use on the Book Keeper.");}
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        if(toolMode==1||toolMode==2){
            if(level instanceof ServerLevel server&&p.mayBuild()&&level.mayInteract(p,pos)){
                var face=use.getClickedFace();
                if(server.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,pos,face)==null){AtlasResearch.message(p,"This face does not expose an item inventory.");}
                else{
                    var tag=Atlases.tag(stack);
                    if(tag.hasUUID("SelectedWorm")&&server.getEntity(tag.getUUID("SelectedWorm")) instanceof BookWorm worm&&p.getUUID().equals(worm.getOwnerUUID()))
                        worm.route(server,p,pos,face,toolMode);
                    else{Atlases.edit(stack,t->{t.putLong("Route",use.getClickedPos().asLong());t.putString("RouteDim",server.dimension().location().toString());t.putInt("Side",face.get3DDataValue());t.putInt("RouteMode",toolMode);});
                        AtlasResearch.message(p,MODES[toolMode]+" face marked. Use on your tamed Bookworm.");}
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        if(state.getBlock() instanceof BinderyBlock station&&BinderyBlock.catalogue(station.role)&&!level.isClientSide()&&level.mayInteract(p,pos)){
            Atlases.edit(stack,t->{t.putLong("Combiner",use.getClickedPos().asLong());t.putString("CombinerDim",level.dimension().location().toString());});
            if(mode(stack)==4){AtlasResearch.message(p,"Combiner marked. Use on a Book Keeper.");return InteractionResult.CONSUME;}
        }
        if(level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,pos,use.getClickedFace())!=null){
            if(!level.isClientSide()&&level.mayInteract(p,pos))Atlases.edit(stack,t->{t.putLong("Route",use.getClickedPos().asLong());t.putString("RouteDim",level.dimension().location().toString());t.putInt("Side",use.getClickedFace().get3DDataValue());});
            if(!(state.getBlock() instanceof LibraryBlock)||mode(stack)==1||mode(stack)==2){if(!level.isClientSide())AtlasResearch.message(p,MODES[mode(stack)]+" inventory marked. Use on your Bookworm.");return InteractionResult.sidedSuccess(level.isClientSide());}
        }
        if(!(state.getBlock() instanceof LibraryBlock))return InteractionResult.PASS;
        if(!(level instanceof ServerLevel server))return InteractionResult.SUCCESS;
        if(!p.mayBuild() || !server.mayInteract(p,pos))return InteractionResult.FAIL;
        if(state.getBlock() instanceof CamouflageInlay && p.isShiftKeyDown()){
            if(level.getBlockEntity(pos) instanceof InlayEntity inlay)inlay.sample(p,p.getOffhandItem());return InteractionResult.CONSUME;
        }
        if(state.getBlock() instanceof CraftingWing){pos=CraftingWing.desk(pos,state);state=level.getBlockState(pos);}
        boolean secondLectern=false;
        if(state.getBlock() instanceof CatalogueLectern){var stored=Atlases.tag(stack);
            secondLectern=p.isShiftKeyDown()&&mode(stack)==0&&stored.contains("Desk")&&stored.getLong("Desk")!=pos.asLong()&&server.dimension().location().toString().equals(stored.getString("Dimension"));}
        if(state.getBlock() instanceof CatalogueLectern&&!secondLectern){
            BlockPos selected=pos;
            CustomData.update(DataComponents.CUSTOM_DATA,stack,tag->{tag.putLong("Desk",selected.asLong());tag.putString("Dimension",server.dimension().location().toString());});
            message(p,"marked",pos.getX(),pos.getY(),pos.getZ());return InteractionResult.CONSUME;
        }
        if(!secondLectern&&!isEndpoint(state.getBlock()))return InteractionResult.PASS;
        var tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        if(!tag.contains("Desk") || !tag.getString("Dimension").equals(server.dimension().location().toString())){message(p,"choose_desk");return InteractionResult.CONSUME;}
        BlockPos desk=BlockPos.of(tag.getLong("Desk"));
        int range=LibraryConfig.value(LibraryConfig.RANGE);
        if(desk.distSqr(pos)>(double)range*range){message(p,"range",range);return InteractionResult.CONSUME;}
        if(!server.hasChunkAt(desk)||!(server.getBlockState(desk).getBlock() instanceof CatalogueLectern)||!server.mayInteract(p,desk)){message(p,"choose_desk");return InteractionResult.CONSUME;}
        if(!Connections.allowed(server,desk,p,Connections.EDIT))return InteractionResult.FAIL;
        boolean linked=LibraryLinks.get(server).toggle(server,desk,pos);
        message(p,linked?"linked":"unlinked");
        if(linked)net.neoforged.neoforge.network.PacketDistributor.sendToPlayersNear(server,null,pos.getX(),pos.getY(),pos.getZ(),48,new NewPackets.ThreadPulse(desk,pos));
        return InteractionResult.CONSUME;
    }
    static boolean isEndpoint(net.minecraft.world.level.block.Block b){return b instanceof ComfortFixture||b instanceof ArchiveShelf||b instanceof BinderyBlock||b instanceof ArchiveTable||b instanceof AppendixLectern||b instanceof RebindingTable||b instanceof MasterIndexBlock||b instanceof FamiliarFont||b instanceof ConnectionBlock||b instanceof GrandPart||b instanceof WordLectern||b instanceof Arcana.Teaching||b instanceof GnosisPress||b instanceof SpatialChapter.Desk||b instanceof Armillary a&&a.large;}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player p,InteractionHand hand){
        ItemStack stack=p.getItemInHand(hand);
        if(p.isShiftKeyDown()){
            if(!level.isClientSide()){CustomData.update(DataComponents.CUSTOM_DATA,stack,t->{t.remove("Desk");t.remove("Dimension");t.remove("MachinePoint");t.remove("MachineDim");t.remove("AppendixTarget");t.remove("AppendixSide");t.remove("AppendixDimension");t.remove("Route");t.remove("RouteDim");t.remove("Combiner");t.remove("SelectedKeeper");t.remove("SelectedWorm");t.remove("SelectedScribe");t.remove("MagicDesk");});message(p,"cleared");}
            return InteractionResultHolder.sidedSuccess(stack,level.isClientSide());
        }if(!level.isClientSide()){int next=(mode(stack)+1)%MODES.length;Atlases.edit(stack,t->{t.putInt("Mode",next);t.remove("Route");t.remove("Combiner");});AtlasResearch.message(p,"Bookmarker: "+MODES[next]);}return InteractionResultHolder.sidedSuccess(stack,level.isClientSide());
    }
}
