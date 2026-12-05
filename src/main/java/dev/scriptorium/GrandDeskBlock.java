package dev.scriptorium;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

final class GrandDeskBlock extends BinderyBlock {
    static final BooleanProperty PROCESSING=BooleanProperty.create("processing");
    private static final VoxelShape SHAPE=Shapes.or(box(0,10,0,16,13,16),box(1,0,1,4,10,4),box(12,0,1,15,10,4),box(1,0,12,4,10,15),box(12,0,12,15,10,15));
    GrandDeskBlock(Properties p){super(p.noOcclusion(),0);registerDefaultState(defaultBlockState().setValue(PROCESSING,false));}
    protected MapCodec<? extends Block> codec(){return simpleCodec(GrandDeskBlock::new);}
    protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(PROCESSING);}
    protected VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){return SHAPE;}
    protected ItemInteractionResult useItemOn(ItemStack item,BlockState s,Level l,BlockPos p,Player who,InteractionHand hand,BlockHitResult hit){return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;}
    protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos pos,Player who,BlockHitResult hit){
        if(l instanceof ServerLevel server&&l.getBlockEntity(pos) instanceof BinderyEntity desk){
            if(who.isShiftKeyDown()&&who.getMainHandItem().isEmpty())toggle(server,desk,who);
            else GrandMenu.open(who,server,pos);
        }
        return InteractionResult.sidedSuccess(l.isClientSide());
    }
    static boolean toggle(ServerLevel l,BinderyEntity desk,Player who){
        var pos=desk.getBlockPos();var s=desk.getBlockState();
        if(!(s.getBlock() instanceof GrandDeskBlock)||!who.mayBuild()||!l.mayInteract(who,pos)||!Connections.allowed(l,pos,who,Connections.EDIT))return false;
        if(desk.queued()>0||desk.machine.active()||desk.filing.active()){
            who.displayClientMessage(Component.translatable("grand.scriptorium.busy"),true);return false;
        }
        boolean machine=!s.getValue(PROCESSING);
        l.setBlockAndUpdate(pos,s.setValue(PROCESSING,machine));LibraryIndex.nodeChanged(l,pos);
        who.displayClientMessage(Component.translatable(machine?"grand.scriptorium.machine_mode":"grand.scriptorium.craft_mode"),true);return true;
    }
    protected void onRemove(BlockState old,Level l,BlockPos p,BlockState next,boolean moved){
        if(!old.is(next.getBlock())&&old.getValue(PROCESSING)&&l instanceof ServerLevel server&&l.getBlockEntity(p) instanceof BinderyEntity desk)desk.machine.breakAt(server);
        super.onRemove(old,l,p,next,moved);
    }
}
