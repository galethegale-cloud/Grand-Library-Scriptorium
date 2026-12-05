package dev.scriptorium;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.neoforge.fluids.FluidUtil;

final class FamiliarFont extends LibraryFurniture implements EntityBlock {
    private static final VoxelShape SHAPE=Shapes.or(box(1,0,1,15,3,15),box(5,3,5,11,8,11),box(0,8,0,16,13,16));
    static final net.minecraft.world.level.block.state.properties.IntegerProperty FULLNESS=net.minecraft.world.level.block.state.properties.IntegerProperty.create("fullness",0,3);
    FamiliarFont(Properties p){super(p);registerDefaultState(defaultBlockState().setValue(FULLNESS,0));}
    protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(FULLNESS);}
    protected MapCodec<? extends Block> codec(){return simpleCodec(FamiliarFont::new);}
    protected VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext ctx){return SHAPE;}
    public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new FontEntity(p,s);}
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l,BlockState s,BlockEntityType<T> t){
        return !l.isClientSide()&&t==FamiliarChapter.ENTITY.get()?(world,pos,state,be)->((FontEntity)be).tick((ServerLevel)world):null;
    }
    protected ItemInteractionResult useItemOn(ItemStack item,BlockState state,Level l,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit){
        if(item.is(NewContent.MARK.get()))return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(!(l.getBlockEntity(pos) instanceof FontEntity font)||!p.mayBuild()||!l.mayInteract(p,pos))return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(l instanceof ServerLevel server){
            boolean drawing=FluidUtil.getFluidHandler(item).isPresent()&&FluidUtil.getFluidContained(item).isEmpty();
            if(!Connections.allowed(server,pos,p,drawing?Connections.WITHDRAW:Connections.DEPOSIT))return ItemInteractionResult.CONSUME;
        }
        if(item.getItem() instanceof ResourceVolume v&&v.kind.equals("experience")){
            if(!l.isClientSide()){int points=font.pour(v,item);AtlasResearch.message(p,points+" XP transferred to the font.");}
            return ItemInteractionResult.sidedSuccess(l.isClientSide());
        }
        if(FluidUtil.getFluidHandler(item).isPresent()){
            if(!l.isClientSide()&&!FluidUtil.interactWithFluidHandler(p,hand,font.tank))AtlasResearch.message(p,"Use a liquid experience container or an empty bucket.");
            return ItemInteractionResult.sidedSuccess(l.isClientSide());
        }
        if(p.isShiftKeyDown()&&item.is(NewContent.GNOSIS.get())){
            if(!l.isClientSide()){
                var rest=font.food.insertItem(0,item.copy(),false);if(!p.getAbilities().instabuild)p.setItemInHand(hand,rest);
            }
            return ItemInteractionResult.sidedSuccess(l.isClientSide());
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
    protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos pos,Player p,BlockHitResult hit){
        if(l instanceof ServerLevel && l.getBlockEntity(pos) instanceof FontEntity f)p.openMenu(new SimpleMenuProvider((id,inv,who)->new FontMenu(id,inv,f),getName()));
        return InteractionResult.sidedSuccess(l.isClientSide());
    }
    protected void onRemove(BlockState old,Level l,BlockPos pos,BlockState next,boolean pushed){
        if(!old.is(next.getBlock())&&!l.isClientSide()&&l.getBlockEntity(pos) instanceof FontEntity f){
            var stack=f.food.extractItem(0,64,false);if(!stack.isEmpty())Containers.dropItemStack(l,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,stack);
        }super.onRemove(old,l,pos,next,pushed);
    }
}
