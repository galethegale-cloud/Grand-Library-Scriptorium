package dev.scriptorium;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.shapes.*;

final class RebindingTable extends LibraryBlock {
    private static final MapCodec<RebindingTable> CODEC=simpleCodec(RebindingTable::new);
    private static final VoxelShape SHAPE=Shapes.or(
        box(0,10,0,16,12,16),box(2,4,9,14,6,12),
        box(1,0,1,4,10,4),box(1,0,12,4,10,15),box(12,0,1,15,10,4),box(12,0,12,15,10,15),
        box(1,12,2,15,12.3,14),box(2,12.3,4,10,13.6,12),
        box(11,12,5,13,16,7),box(6,15,5,14,16,7),box(6,13.5,4,8,15,8)).optimize();
    RebindingTable(Properties p) { super(p.noOcclusion()); }
    @Override protected VoxelShape getShape(BlockState s,BlockGetter level,BlockPos pos,CollisionContext context){return SHAPE;}
    @Override protected boolean useShapeForLightOcclusion(BlockState s){return true;}
    @Override protected MapCodec<? extends RebindingTable> codec() { return CODEC; }
    @Override protected InteractionResult useWithoutItem(BlockState s,Level level,BlockPos pos,Player player,BlockHitResult hit) {
        if(!level.isClientSide()) player.openMenu(new SimpleMenuProvider((id,inv,p)->
            new RebindingMenu(id,inv,ContainerLevelAccess.create(level,pos)),Component.translatable("block.scriptorium.rebinding_table")));
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
