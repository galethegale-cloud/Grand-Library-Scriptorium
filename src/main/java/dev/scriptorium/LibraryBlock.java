package dev.scriptorium;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** The plain form is Index Inlay. Every library block carries the index across its six faces. */
public class LibraryBlock extends Block {
    private static final MapCodec<LibraryBlock> CODEC = simpleCodec(LibraryBlock::new);
    LibraryBlock(Properties properties) { super(properties); }
    @Override protected MapCodec<? extends Block> codec() { return CODEC; }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (!state.is(old.getBlock())) {
            if(level instanceof net.minecraft.server.level.ServerLevel server)CharterGraph.get(server).observe(pos);
            LibraryIndex.nodeChanged(level,pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!state.is(next.getBlock())) {
            if(level instanceof net.minecraft.server.level.ServerLevel s){CharterGraph.get(s).forget(pos);LibraryLinks.get(s).remove(s,pos);}
            LibraryIndex.nodeChanged(level,pos);
        }
        super.onRemove(state, level, pos, next, moved);
    }
}
