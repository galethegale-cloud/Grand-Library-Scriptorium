package dev.scriptorium;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
final class CraftingWing extends LibraryFurniture {
    static final MapCodec<CraftingWing> CODEC=simpleCodec(CraftingWing::new);
    CraftingWing(Properties p){super(p.noOcclusion());}
    @Override protected MapCodec<CraftingWing> codec(){return CODEC;}
    static BlockPos desk(BlockPos pos,BlockState state){return pos.relative(state.getValue(FACING).getCounterClockWise());}
    @Override protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos pos,Player p,BlockHitResult hit){
        BlockPos d=desk(pos,s);var root=l.getBlockState(d);
        if(root.getBlock() instanceof CatalogueLectern&&root.getValue(CatalogueLectern.WORKBENCH)){if(l instanceof net.minecraft.server.level.ServerLevel server)try(var lib=new LibraryIndex(server,d)){DeskPages.open(p,lib,DeskPages.CRAFT);}return InteractionResult.sidedSuccess(l.isClientSide());}
        return InteractionResult.PASS;
    }
    @Override protected void onRemove(BlockState s,Level l,BlockPos pos,BlockState next,boolean moved){
        if(!s.is(next.getBlock())&&!l.isClientSide()){
            BlockPos d=desk(pos,s);var root=l.getBlockState(d);
            if(root.getBlock() instanceof CatalogueLectern && root.getValue(CatalogueLectern.WORKBENCH))l.setBlockAndUpdate(d,root.setValue(CatalogueLectern.WORKBENCH,false));
        }LibraryIndex.nodeChanged(l,pos);super.onRemove(s,l,pos,next,moved);
    }
}
