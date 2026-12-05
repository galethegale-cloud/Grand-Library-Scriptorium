package dev.scriptorium;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

final class InlayEntity extends BlockEntity{
    BlockState cover=Blocks.AIR.defaultBlockState();
    InlayEntity(BlockPos pos,BlockState s){super(NewContent.INLAY_ENTITY.get(),pos,s);}
    void sample(Player player,ItemStack sample){
        if(level==null)return;
        BlockState selected=sample.getItem() instanceof BlockItem bi?bi.getBlock().defaultBlockState():Blocks.AIR.defaultBlockState();
        if(!sample.isEmpty() && (selected.isAir() || selected.hasBlockEntity() || selected.getRenderShape()!=RenderShape.MODEL || !selected.isSolidRender(level,worldPosition))){
            Bookmarker.message(player,"full_block");return;
        }
        cover=selected;setChanged();BlockState old=getBlockState(),next=old.setValue(CamouflageInlay.COVERED,!cover.isAir());
        level.setBlock(worldPosition,next,Block.UPDATE_ALL);level.sendBlockUpdated(worldPosition,old,next,Block.UPDATE_CLIENTS);
        Bookmarker.message(player,cover.isAir()?"cover_clear":"covered");
    }
    @Override protected void saveAdditional(CompoundTag t,HolderLookup.Provider r){super.saveAdditional(t,r);if(!cover.isAir())t.put("Cover",NbtUtils.writeBlockState(cover));}
    @Override protected void loadAdditional(CompoundTag t,HolderLookup.Provider r){super.loadAdditional(t,r);cover=t.contains("Cover")?NbtUtils.readBlockState(r.lookupOrThrow(Registries.BLOCK),t.getCompound("Cover")):Blocks.AIR.defaultBlockState();}
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider r){return saveWithoutMetadata(r);}
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
}
