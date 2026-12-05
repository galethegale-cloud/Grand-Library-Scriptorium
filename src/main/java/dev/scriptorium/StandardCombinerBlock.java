package dev.scriptorium;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.*;

final class StandardCombinerBlock extends BinderyBlock {
    StandardCombinerBlock(Properties p){
        super(p.noOcclusion(),0);var state=defaultBlockState();
        for(var prop:ArchiveShelf.OCCUPIED)state=state.setValue(prop,false);
        registerDefaultState(state);
    }
    protected MapCodec<? extends Block> codec(){return simpleCodec(StandardCombinerBlock::new);}
    protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
        super.createBlockStateDefinition(b);ArchiveShelf.OCCUPIED.forEach(b::add);
    }
}