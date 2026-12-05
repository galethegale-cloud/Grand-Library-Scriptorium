package dev.scriptorium;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
final class ScribeBlock extends LibraryFurniture{
 ScribeBlock(Properties p){super(p.noOcclusion());}
 protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState s,net.minecraft.world.level.BlockGetter l,BlockPos p,net.minecraft.world.phys.shapes.CollisionContext c){
  boolean turn=s.getValue(FACING).getAxis()==net.minecraft.core.Direction.Axis.X;
  return net.minecraft.world.phys.shapes.Shapes.or(box(0,9,0,16,11,16),turn?box(2,0,1,14,9,3):box(1,0,2,3,9,14),turn?box(2,0,13,14,9,15):box(13,0,2,15,9,14));
 }
 protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos pos,Player p,BlockHitResult hit){if(l instanceof ServerLevel server)try(var lib=new LibraryIndex(server,pos)){DeskPages.open(p,lib,DeskPages.PATTERN);}return InteractionResult.sidedSuccess(l.isClientSide());}
}
