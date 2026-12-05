package dev.scriptorium;

import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;

final class AppendixEntity extends BlockEntity {
    private ExternalStorage.Face remote;
    AppendixEntity(BlockPos pos,BlockState state) {super(Archivist.APPENDIX_ENTITY.get(),pos,state);}
    ExternalStorage.Face target() {
        if(remote!=null)return remote;
        var direction=getBlockState().getValue(AppendixLectern.TARGET);
        return new ExternalStorage.Face(worldPosition.relative(direction),direction.getOpposite());
    }
    static boolean compatible(ServerLevel l,BlockPos pos,Direction face) {
        return l.hasChunkAt(pos) && !(l.getBlockState(pos).getBlock() instanceof LibraryBlock) &&
            (l.getCapability(Capabilities.ItemHandler.BLOCK,pos,face)!=null || l.getCapability(Capabilities.FluidHandler.BLOCK,pos,face)!=null);
    }
    void bind(ServerLevel l,Player player,ItemStack marker) {
        var tag=Atlases.tag(marker);
        if(!tag.contains("AppendixTarget") || !l.dimension().location().toString().equals(tag.getString("AppendixDimension"))) {
            Bookmarker.message(player,"appendix_choose");return;
        }
        var pos=BlockPos.of(tag.getLong("AppendixTarget"));
        var face=Direction.from3DDataValue(tag.getInt("AppendixSide"));
        var selected=new ExternalStorage.Face(pos,face);
        if(selected.equals(remote)) remote=null;
        else {
            int range=LibraryConfig.value(LibraryConfig.RANGE);
            if(worldPosition.distSqr(pos)>(double)range*range){Bookmarker.message(player,"range",range);return;}
            if(!compatible(l,pos,face)||!l.mayInteract(player,pos)){Bookmarker.message(player,"appendix_choose");return;}
            remote=selected;
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersNear(l,null,worldPosition.getX(),worldPosition.getY(),worldPosition.getZ(),48,new NewPackets.ThreadPulse(worldPosition,pos));
        }
        setChanged();LibraryIndex.nodeChanged(l,worldPosition);
        Bookmarker.message(player,remote==null?"appendix_reset":"appendix_bound",pos.toShortString());
    }
    @Override protected void saveAdditional(CompoundTag t,HolderLookup.Provider r) {
        super.saveAdditional(t,r);
        if(remote!=null){t.putLong("External",remote.pos().asLong());t.putInt("Side",remote.side().get3DDataValue());}
    }
    @Override protected void loadAdditional(CompoundTag t,HolderLookup.Provider r) {
        super.loadAdditional(t,r);
        remote=t.contains("External")?new ExternalStorage.Face(BlockPos.of(t.getLong("External")),Direction.from3DDataValue(t.getInt("Side"))):null;
    }
}
