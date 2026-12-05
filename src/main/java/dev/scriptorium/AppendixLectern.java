package dev.scriptorium;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;

final class AppendixLectern extends LibraryBlock implements net.minecraft.world.level.block.EntityBlock {
    static final DirectionProperty TARGET = BlockStateProperties.FACING;
    private static final MapCodec<AppendixLectern> CODEC = simpleCodec(AppendixLectern::new);
    AppendixLectern(Properties p) { super(p); registerDefaultState(defaultBlockState().setValue(TARGET,Direction.DOWN)); }
    @Override public AppendixEntity newBlockEntity(BlockPos pos,BlockState state){return new AppendixEntity(pos,state);}
    @Override protected MapCodec<? extends AppendixLectern> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(TARGET); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(TARGET,c.getClickedFace().getOpposite()); }
    @Override protected BlockState rotate(BlockState s,Rotation r) { return s.setValue(TARGET,r.rotate(s.getValue(TARGET))); }
    @Override protected BlockState mirror(BlockState s,Mirror m) { return s.rotate(m.getRotation(s.getValue(TARGET))); }
    @Override protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack held,BlockState state,Level level,BlockPos pos,Player player,net.minecraft.world.InteractionHand hand,BlockHitResult hit) {
        if(held.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.ITEM)==null)return net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(level instanceof ServerLevel server) try(var index=new LibraryIndex(server,pos)) {
            if(!net.neoforged.neoforge.fluids.FluidUtil.interactWithFluidHandler(player,hand,new NetworkFluids(()->index)))
                Bookmarker.message(player,"transfer_failed");
        }
        return net.minecraft.world.ItemInteractionResult.sidedSuccess(level.isClientSide());
    }
    @Override protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos pos,Player p,BlockHitResult hit) {
        if (l instanceof ServerLevel server) try (var index = new LibraryIndex(server,pos)) {
            DeskPages.open(p,index,DeskPages.STORAGE);
        }
        return InteractionResult.sidedSuccess(l.isClientSide());
    }
}
