package dev.scriptorium;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.server.level.ServerLevel;
final class CartographicDesk extends CatalogueLectern {
    CartographicDesk(Properties p){super(p);}
    @Override protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState s,net.minecraft.world.level.BlockGetter l,BlockPos p,net.minecraft.world.phys.shapes.CollisionContext c){
        boolean eastWest=s.getValue(FACING).getAxis()==net.minecraft.core.Direction.Axis.X;
        var left=eastWest?box(2,0,1,14,9,3):box(1,0,2,3,9,14);var right=eastWest?box(2,0,13,14,9,15):box(13,0,2,15,9,14);
        return net.minecraft.world.phys.shapes.Shapes.or(left,right,box(0,7,0,16,12,16));}
    @Override protected net.minecraft.world.phys.shapes.VoxelShape getCollisionShape(BlockState s,net.minecraft.world.level.BlockGetter l,BlockPos p,net.minecraft.world.phys.shapes.CollisionContext c){return getShape(s,l,p,c);}
    @Override protected MapCodec<? extends CartographicDesk> codec(){return simpleCodec(CartographicDesk::new);}
    @Override protected InteractionResult useWithoutItem(BlockState state,Level l,BlockPos pos,Player p,BlockHitResult hit){
        if(p.isShiftKeyDown())return super.useWithoutItem(state,l,pos,p,hit);
        if(l instanceof ServerLevel server)AtlasMenu.open(p,net.minecraft.world.item.ItemStack.EMPTY,new LibraryIndex(server,pos),null);
        return InteractionResult.sidedSuccess(l.isClientSide());
    }
}
