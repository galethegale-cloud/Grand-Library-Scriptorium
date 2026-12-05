package dev.scriptorium;

import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Keep a commissioned job's supply and return library across dimensions and restarts. */
record NetworkRoute(GlobalPos home, UUID actor, boolean wireless) {
    static NetworkRoute from(LibraryIndex index,BinderyEntity desk,UUID buyer){
        return buyer!=null||index.isBranch(desk)?new NetworkRoute(Connections.point(index.level,index.origin),buyer,index.remoteAccess):null;
    }
    LibraryIndex open(ServerLevel from,BinderyEntity desk){
        var level=loadedHome(from);
        if(level==null)return null;
        var index=create(level);
        index.refresh();
        if(index.permits(desk,Connections.CRAFT))return index;
        index.close();return null;
    }
    private ServerLevel loadedHome(ServerLevel from){
        var level=from.getServer().getLevel(home.dimension());
        return level!=null&&level.hasChunkAt(home.pos())&&level.getBlockState(home.pos()).getBlock() instanceof LibraryBlock ? level : null;
    }
    private LibraryIndex create(ServerLevel level){
        var index=new LibraryIndex(level,home.pos()).identity(actor,wireless);
        index.production=true;return index;
    }
    /** One live index for the current customer of a desk or machine. Rights are checked on every use. */
    static final class View implements AutoCloseable {
        private NetworkRoute route;
        private LibraryIndex index;
        LibraryIndex get(NetworkRoute requested,BinderyEntity desk){
            var level=requested.loadedHome(desk.world());
            if(level==null){close();return null;}
            if(index==null||index.level!=level||!requested.equals(route)){
                close();
                route=requested;
                index=requested.create(level);
            }
            index.refresh();
            return index.permits(desk,Connections.CRAFT)?index:null;
        }
        @Override public void close(){
            if(index!=null)index.close();
            index=null;route=null;
        }
    }
    CompoundTag save(){var t=BranchData.point(home);if(actor!=null)t.putUUID("Buyer",actor);t.putBoolean("Wireless",wireless);return t;}
    static NetworkRoute load(CompoundTag t){var p=BranchData.point(t);return p==null?null:new NetworkRoute(p,t.hasUUID("Buyer")?t.getUUID("Buyer"):null,t.getBoolean("Wireless"));}
}