package dev.scriptorium;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
class BinderyBlock extends LibraryFurniture implements EntityBlock{
    static boolean catalogue(int role) {return role==0 || role==5 || role==6;}
    final int role;BinderyBlock(Properties p,int role){super(catalogue(role)?p:p.noOcclusion());this.role=role;}
    public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new BinderyEntity(p,s);}
    @Override protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,net.minecraft.world.phys.shapes.CollisionContext c){
        return switch(role){case 1,2,7->box(.5,0,.5,15.5,14,15.5);default->super.getShape(s,l,p,c);};
    }
    protected MapCodec<? extends Block> codec(){return simpleCodec(p->new BinderyBlock(p,role));}
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l,BlockState s,BlockEntityType<T> t){return !l.isClientSide()&&role!=1&&t==Bindery.ENTITY.get()?(world,pos,state,be)->{var desk=(BinderyEntity)be;if(catalogue(role))desk.workTick((ServerLevel)world);else if(role==7)desk.sentinelTick((ServerLevel)world);else desk.requestTick((ServerLevel)world);}:null;}
    @Override protected ItemInteractionResult useItemOn(ItemStack s,BlockState st,Level l,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit){
        if(s.isEmpty()||s.is(NewContent.MARK.get())||s.getItem() instanceof ScribeTool||!p.isShiftKeyDown()&&!(catalogue(role)&&s.is(Bindery.LEAF.get())))return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(l.getBlockEntity(pos) instanceof BinderyEntity b){if(l instanceof ServerLevel server&&p.mayBuild()&&Connections.allowed(server,pos,p,Connections.EDIT)){
            if(catalogue(role)){if(!b.accepts(s)){AtlasResearch.message(p,role==6?"Inscribe a machine pattern at the Scribe\u0027s Table first.":"This catalogue accepts crafting patterns.");return ItemInteractionResult.CONSUME;}
                for(int i=0;i<b.patterns.size();i++)if(b.patterns.get(i).isEmpty()){b.patterns.set(i,s.split(1));b.setChanged();AtlasResearch.message(p,"Recipe filed.");return ItemInteractionResult.CONSUME;}AtlasResearch.message(p,"All pattern bays are filled.");}
            else if(role==7){b.target(0,s,s.getCount());AtlasResearch.message(p,"Stock threshold set to "+s.getCount()+".");}
            else {if(role==2){int i=0;while(i<16&&!b.targets.get(i).isEmpty())i++;if(i<16)b.target(i,s,s.getCount());}else b.focus=s.copyWithCount(1);b.setChanged();AtlasResearch.message(p,(role==2?"Keep in stock: ":"Expose to pipes: ")+s.getCount()+" "+s.getHoverName().getString());}
        }}return ItemInteractionResult.sidedSuccess(l.isClientSide());
    }
    @Override protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos pos,Player p,BlockHitResult hit){
        if(l instanceof ServerLevel server&&l.getBlockEntity(pos) instanceof BinderyEntity b){
            if(!p.isShiftKeyDown()){FurnitureMenu.open(p,server,pos,role);return InteractionResult.CONSUME;}
            if(p.isShiftKeyDown()&&p.mayBuild()&&Connections.allowed(server,pos,p,Connections.EDIT)){if(catalogue(role)){for(int i=b.patterns.size()-1;i>=0;i--)if(!b.patterns.get(i).isEmpty()){p.getInventory().placeItemBackInInventory(b.patterns.set(i,ItemStack.EMPTY));b.setChanged();break;}}
                else{if(role==7)b.target(0,ItemStack.EMPTY,0);b.focus=ItemStack.EMPTY;b.setChanged();AtlasResearch.message(p,"Selection cleared.");}}
            else if(catalogue(role))OrderMenu.open(p,new LibraryIndex(server,pos));
            else AtlasResearch.message(p,b.focus.isEmpty()?(role==1?"All library titles exposed.":"Use an item stack to set the stock target."):b.focus.getHoverName().getString()+" x "+b.focus.getCount());
        }return InteractionResult.sidedSuccess(l.isClientSide());
    }
    @Override protected boolean isSignalSource(BlockState state){return role==7;}
    @Override protected int getSignal(BlockState state,BlockGetter level,BlockPos pos,Direction side){return role==7&&level.getBlockEntity(pos) instanceof BinderyEntity b&&b.signal?15:0;}
    @Override protected boolean hasAnalogOutputSignal(BlockState state){return role==7;}
    @Override protected int getAnalogOutputSignal(BlockState state,Level level,BlockPos pos){return getSignal(state,level,pos,Direction.UP);}
    @Override protected void onRemove(BlockState s,Level l,BlockPos pos,BlockState next,boolean moved){
        if(!s.is(next.getBlock()) && l instanceof ServerLevel server && l.getBlockEntity(pos) instanceof BinderyEntity b) {
            if(catalogue(role))b.abandon(server);
            if(role==6)b.machine.breakAt(server);
            Containers.dropContents(l,pos,b.patterns);
            if(role==7&&b.signal)l.updateNeighborsAt(pos,this);
        }
        super.onRemove(s,l,pos,next,moved);
    }
}
