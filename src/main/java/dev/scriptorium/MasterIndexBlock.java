package dev.scriptorium;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

final class MasterIndexBlock extends LibraryFurniture {
    MasterIndexBlock(Properties p){super(p);}
    protected MapCodec<? extends Block> codec(){return simpleCodec(MasterIndexBlock::new);}
    protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit){
        if(level instanceof ServerLevel server) WorkLedgerMenu.open(player,server,pos,false,false);
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
