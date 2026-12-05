package dev.scriptorium;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

final class ConnectionBlock extends LibraryFurniture implements EntityBlock {
    final Connections.Kind kind;
    ConnectionBlock(Properties p,Connections.Kind kind){super(p.noOcclusion());this.kind=kind;}
    protected MapCodec<? extends Block> codec(){return simpleCodec(p->new ConnectionBlock(p,kind));}
    public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new ConnectionNode(p,s);}
    protected VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext ctx){
        return switch(kind){
            case BRANCH->box(.5,0,.5,15.5,15,15.5);
            case LODESTONE->Shapes.or(box(1,0,1,15,4,15),box(3,4,3,13,13,13),box(5,13,5,11,15,11));
            case CHARTER->Shapes.or(box(1,0,1,15,3,15),box(5,3,5,11,9,11),box(0,9,0,16,13,16));
            case INDEX->switch(s.getValue(FACING).getAxis()){case X->box(4,0,.5,12,16,15.5);default->box(.5,0,4,15.5,16,12);};
        };
    }
    public void setPlacedBy(Level l,BlockPos p,BlockState s,LivingEntity who,ItemStack stack){
        super.setPlacedBy(l,p,s,who,stack);if(!l.isClientSide()&&who instanceof Player player&&l.getBlockEntity(p) instanceof ConnectionNode n)n.claim(player);
    }
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l,BlockState s,BlockEntityType<T> type){
        return !l.isClientSide()&&type==Connections.ENTITY.get()&&(kind==Connections.Kind.LODESTONE||kind==Connections.Kind.INDEX)?(w,p,st,n)->((ConnectionNode)n).tick((ServerLevel)w):null;
    }
    protected ItemInteractionResult useItemOn(ItemStack item,BlockState s,Level l,BlockPos p,Player player,InteractionHand hand,BlockHitResult hit){
        if(item.is(NewContent.MARK.get())||item.is(Connections.CODEX.get()))return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(kind==Connections.Kind.INDEX&&!item.isEmpty()&&l.getBlockEntity(p) instanceof ConnectionNode n){
            if(player.isShiftKeyDown()){
                if(!l.isClientSide()&&n.canConfigure(player)){n.claim(player);n.select(item);Connections.message(player,"sample");}
                return ItemInteractionResult.sidedSuccess(l.isClientSide());
            }
            if(!l.isClientSide() && n.direct){
                if(item.is(Bindery.LEAF.get())){Connections.message(player,n.order(player)?"ordered":"unavailable");return ItemInteractionResult.CONSUME;}
                if(IndexReading.resource(n.sample)&&n.withdraw(player,1))return ItemInteractionResult.CONSUME;
            }
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
    protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos p,Player player,BlockHitResult hit){
        if(l instanceof ServerLevel&&l.getBlockEntity(p) instanceof ConnectionNode n){
            if(kind==Connections.Kind.INDEX&&n.direct&&!player.isShiftKeyDown()&&player.getMainHandItem().isEmpty()){
                if(!n.withdraw(player,1))Connections.message(player,"unavailable");
            }else player.openMenu(new SimpleMenuProvider((id,inv,who)->new ConnectionMenu(id,inv,n),getName()));
        }return InteractionResult.sidedSuccess(l.isClientSide());
    }
    public void animateTick(BlockState s,Level l,BlockPos p,RandomSource rand){
        if(kind==Connections.Kind.BRANCH&&rand.nextInt(12)==0)
            l.addParticle(ParticleTypes.ENCHANT,p.getX()+.5,p.getY()+.92,p.getZ()+.5,(rand.nextDouble()-.5)*.85,.08,(rand.nextDouble()-.5)*.85);
    }
    protected void onRemove(BlockState old,Level l,BlockPos p,BlockState next,boolean moved){
        if(!old.is(next.getBlock())&&l instanceof ServerLevel server&&l.getBlockEntity(p) instanceof ConnectionNode n)n.removed(server);
        super.onRemove(old,l,p,next,moved);
    }
}