package dev.scriptorium;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.*;
import com.mojang.logging.LogUtils;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** The item carries a one-use claim. Its snapshot stays in the server save, never in a packet. */
final class SpatialLedger {
    static final org.slf4j.Logger LOG=LogUtils.getLogger();
    private static final Set<MinecraftServer> busy=Collections.newSetFromMap(new WeakHashMap<>());
    private static Path dir(MinecraftServer s){return s.getWorldPath(LevelResource.ROOT).resolve("data/scriptorium_spatial");}
    static Path path(ServerLevel l,UUID id,String phase){return dir(l.getServer()).resolve(id+"."+phase);}
    static boolean exists(ServerLevel l,UUID id){return Files.exists(path(l,id,"stored"))||Files.exists(path(l,id,"capture"))||Files.exists(path(l,id,"restore"));}
    static void write(Path out,CompoundTag data)throws IOException{
        Files.createDirectories(out.getParent());
        Path tmp=Files.createTempFile(out.getParent(),"writing-", ".tmp");
        try{
            NbtIo.writeCompressed(data,tmp);
            try(var file=FileChannel.open(tmp,StandardOpenOption.WRITE)){file.force(true);}
            Files.move(tmp,out,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }finally{Files.deleteIfExists(tmp);}
    }
    static CompoundTag read(Path p)throws IOException{return NbtIo.readCompressed(p,NbtAccounter.create(192L*1024*1024));}
    static void capture(ServerLevel l,UUID id,SpatialRegion region)throws IOException,SpatialRegion.Problem{
        if(!busy.add(l.getServer()))throw new SpatialRegion.Problem("busy");
        try{
            if(exists(l,id))throw new SpatialRegion.Problem("busy");
            region.checkOriginal(l);
            write(path(l,id,"capture"),region.save());
            commit(l,id,region,region.source.pos(),false);
        }finally{busy.remove(l.getServer());}
    }
    static void restore(ServerLevel l,Player p,UUID id,BlockPos dest,BlockPos desk,int side)throws IOException,SpatialRegion.Problem{
        if(!busy.add(l.getServer()))throw new SpatialRegion.Problem("busy");
        try{
            if(Files.exists(path(l,id,"capture")))recover(l.getServer(),id,false);
            if(Files.exists(path(l,id,"restore"))){recover(l.getServer(),id,true);throw new SpatialRegion.Problem("spent");}
            Path stored=path(l,id,"stored");if(!Files.exists(stored))throw new SpatialRegion.Problem("spent");
            var region=SpatialRegion.load(l,read(stored));region.destination(l,p,dest,desk,side);
            // Only the rename starts a restore. A left-over destination file alone has no authority.
            write(path(l,id,"destination"),BranchData.point(Connections.point(l,dest)));
            Files.move(stored,path(l,id,"restore"),StandardCopyOption.ATOMIC_MOVE);
            commit(l,id,region,dest,true);
        }finally{busy.remove(l.getServer());}
    }
    private static void commit(ServerLevel l,UUID id,SpatialRegion region,BlockPos min,boolean placing)throws IOException,SpatialRegion.Problem{
        region.apply(l,min,placing);
        // Commit the edited dimension (including block entities and links) before authorizing redemption or retiring the claim.
        l.save(null,true,false);
        if(placing){
            Files.delete(path(l,id,"restore"));Files.deleteIfExists(path(l,id,"destination"));
        }else Files.move(path(l,id,"capture"),path(l,id,"stored"),StandardCopyOption.ATOMIC_MOVE);
        region.notifyNeighbours(l,min,placing);
    }
    static void recover(MinecraftServer server,UUID id,boolean placing)throws IOException,SpatialRegion.Problem{
        var overworld=server.overworld();var region=SpatialRegion.load(overworld,read(path(overworld,id,placing?"restore":"capture")));
        var point=placing?BranchData.point(read(path(overworld,id,"destination"))):region.source;
        var level=point==null?null:server.getLevel(point.dimension());if(level==null)throw new SpatialRegion.Problem("invalid");
        var min=point.pos();for(int x=min.getX()>>4;x<=(min.getX()+region.width-1)>>4;x++)
            for(int z=min.getZ()>>4;z<=(min.getZ()+region.depth-1)>>4;z++)level.getChunk(x,z);
        region.recoverable(level,min,placing);commit(level,id,region,min,placing);
    }
    static void resume(ServerStartedEvent event){
        var server=event.getServer();var directory=dir(server);if(!Files.isDirectory(directory))return;
        try(var entries=Files.list(directory)){
            for(var p:entries.filter(file->{var n=file.getFileName().toString();return n.endsWith(".capture")||n.endsWith(".restore");}).toList()){
                var name=p.getFileName().toString();
                try{recover(server,UUID.fromString(name.substring(0,name.indexOf('.'))),name.endsWith(".restore"));}
                catch(Exception ex){LOG.error("Preserving interrupted Spatial Atlas transfer {} for recovery",name,ex);}
            }
        }catch(IOException ex){LOG.error("Could not inspect pending Spatial Atlas transfers",ex);}
    }
}
