package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.common.world.chunk.*;

final class Remembrance {
    static final TicketController TICKETS=new TicketController(Scriptorium.id("remembrance"),Remembrance::validate);
    static int maxRadius(){return LibraryConfig.value(LibraryConfig.STONE_RADIUS);}
    static boolean enabled(){return LibraryConfig.on(LibraryConfig.BRANCH_LOADING)&&LibraryConfig.value(LibraryConfig.STONE_LIMIT)>0;}
    static boolean eligible(ServerLevel l,GlobalPos p,UUID owner){
        if(!enabled()||owner==null)return false;
        var stones=BranchData.get(l).lodestones;var registered=stones.get(p);
        if(registered!=null&&!registered.equals(owner))return false;
        return stones.entrySet().stream().filter(e->owner.equals(e.getValue())&&(registered==null ||
             Connections.location(e.getKey()).compareTo(Connections.location(p))<0)).count()<LibraryConfig.value(LibraryConfig.STONE_LIMIT);
    }
    private static void tickets(ServerLevel l,BlockPos p,int oldRadius,int radius){
        int max=Math.max(oldRadius,radius);var centre=new ChunkPos(p);
        for(int x=-max;x<=max;x++)for(int z=-max;z<=max;z++){
            int ring=Math.max(Math.abs(x),Math.abs(z));if((ring<=oldRadius)!=(ring<=radius))
                TICKETS.forceChunk(l,p,centre.x+x,centre.z+z,ring<=radius,true);
        }
    }
    static boolean apply(ConnectionNode n,boolean active,int radius){
        var l=(ServerLevel)n.getLevel();var p=Connections.point(l,n.getBlockPos());var data=BranchData.get(l);
        if(active&&!eligible(l,p,n.owner))return false;
        radius=Math.clamp(radius,0,maxRadius());int target=active?radius:-1,old=n.appliedRadius;
        if(active)data.lodestones.put(p,n.owner);else data.lodestones.remove(p);
        data.setDirty();n.radius=radius;n.appliedRadius=target;n.change(false);
        if(old!=target)tickets(l,p.pos(),old,target);return true;
    }
    static void validate(ServerLevel l,TicketHelper helper){
        var data=BranchData.get(l);
        for(var e:new ArrayList<>(helper.getBlockTickets().entrySet())){
            var p=e.getKey();var key=Connections.point(l,p);var owner=data.lodestones.get(key);
            if(!eligible(l,key,owner)){helper.removeAllTickets(p);data.lodestones.remove(key);data.setDirty();continue;}
            if(!(l.getBlockEntity(p) instanceof ConnectionNode n)||n.kind()!=Connections.Kind.LODESTONE||!owner.equals(n.owner)||n.appliedRadius<0){
                helper.removeAllTickets(p);data.lodestones.remove(key);data.setDirty();continue;
            }
            int max=Math.min(n.appliedRadius,maxRadius());var centre=new ChunkPos(p);
            for(long ticket:e.getValue().ticking().toLongArray()){var chunk=new ChunkPos(ticket);if(centre.getChessboardDistance(chunk)>max)helper.removeTicket(p,ticket,true);}
            for(long ticket:e.getValue().nonTicking().toLongArray())helper.removeTicket(p,ticket,false);
            n.appliedRadius=max;n.radius=max;n.setChanged();
        }
    }
}