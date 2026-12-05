package dev.scriptorium;

import java.util.*;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.network.PacketDistributor;

final class ConnectionMenu extends AbstractContainerMenu {
    record View(int menu,int kind,boolean edit,int flags,int radius,int max,boolean on,long amount,ItemStack sample,String detail,String subject,String state) implements CustomPacketPayload{
        static final Type<View> TYPE=new Type<>(Scriptorium.id("connection_view"));
        static final StreamCodec<RegistryFriendlyByteBuf,View> CODEC=StreamCodec.ofMember((v,b)->{
            b.writeVarInt(v.menu);b.writeVarInt(v.kind);b.writeBoolean(v.edit);b.writeVarInt(v.flags);b.writeVarInt(v.radius);b.writeVarInt(v.max);b.writeBoolean(v.on);b.writeVarLong(v.amount);
            ItemStack.OPTIONAL_STREAM_CODEC.encode(b,v.sample);b.writeUtf(v.detail,256);b.writeUtf(v.subject,64);b.writeUtf(v.state,32);
        },b->new View(b.readVarInt(),b.readVarInt(),b.readBoolean(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readBoolean(),b.readVarLong(),ItemStack.OPTIONAL_STREAM_CODEC.decode(b),b.readUtf(256),b.readUtf(64),b.readUtf(32)));
        public Type<View> type(){return TYPE;}
    }
    static final UUID PUBLIC=new UUID(0,0),AUTOMATION=new UUID(0,1);
    final Inventory inv;
    final ConnectionNode node;
    UUID subject=PUBLIC;
    View view;
    private long last=Long.MIN_VALUE;
    ConnectionMenu(int id,Inventory i){this(id,i,null);}
    ConnectionMenu(int id,Inventory i,ConnectionNode n){super(Connections.MENU.get(),id);inv=i;node=n;}
    public boolean stillValid(Player p){return node==null||!node.isRemoved()&&node.getLevel()==p.level()&&p.canInteractWithBlock(node.getBlockPos(),4)&&p.level().mayInteract(p,node.getBlockPos());}
    private Map<UUID,String> subjects(){
        var people=new LinkedHashMap<UUID,String>();people.put(PUBLIC,"");people.put(AUTOMATION,"");
        var named=new TreeMap<String,UUID>(String.CASE_INSENSITIVE_ORDER);
        node.names.forEach((id,name)->named.put(name,id));for(var p:((ServerLevel)node.getLevel()).getServer().getPlayerList().getPlayers())named.put(p.getGameProfile().getName(),p.getUUID());
        named.forEach((name,id)->{if(!id.equals(node.owner))people.put(id,name);});return people;
    }
    void sync(){
        if(node==null||!(inv.player instanceof ServerPlayer p))return;
        int flags=0;String detail="",target="",state="";
        if(node.kind()==Connections.Kind.CHARTER){
            var people=subjects();if(!people.containsKey(subject))subject=PUBLIC;
            target=people.get(subject);state=subject.equals(PUBLIC)?"visitors":subject.equals(AUTOMATION)?"automation":"player";
            flags=subject.equals(PUBLIC)?node.visitorRights:subject.equals(AUTOMATION)?node.automationRights:node.grants.getOrDefault(subject,node.visitorRights);
        }else if(node.kind()==Connections.Kind.BRANCH){
            flags=node.exports;var peer=node.peer();detail=peer==null?"":Connections.location(peer);state=node.peerStatus();
        }else if(node.kind()==Connections.Kind.INDEX){
            detail=IndexReading.unit(node.sample);flags=node.direct?1:0;
        }
        var out=new View(containerId,node.kind().ordinal(),node.canConfigure(p),flags,node.radius,Remembrance.maxRadius(),
                node.kind()==Connections.Kind.LODESTONE?node.appliedRadius>=0:node.direct,node.shown,node.sample,detail,target,state);
        view=out;PacketDistributor.sendToPlayer(p,out);last=p.level().getGameTime();
    }
    public void broadcastChanges(){super.broadcastChanges();if(node!=null&&(last==Long.MIN_VALUE||inv.player.level().getGameTime()-last>=15))sync();}
    public boolean clickMenuButton(Player p,int id){
        if(node==null||!stillValid(p))return false;
        if(node.kind()==Connections.Kind.INDEX&&(id==6||id==7)){
            boolean moved=id==6?node.withdraw(p,64):node.order(p);if(!moved)Connections.message(p,"unavailable");node.updateReading();sync();return moved;
        }
        if(!node.canConfigure(p))return false;node.claim(p);
        switch(node.kind()){
            case BRANCH->{if(id==0||id==1){node.exports^=1<<id;node.change(true);}else if(id==4&&node.pair!=null)node.unbind(p);else return false;}
            case CHARTER->{
                var people=subjects();var list=new ArrayList<>(people.keySet());
                if(id==8||id==9){int i=Math.max(0,list.indexOf(subject));subject=list.get(Math.floorMod(i+(id==8?-1:1),list.size()));}
                else if(id>=0&&id<5&&people.containsKey(subject)){
                    int bit=1<<id;if(subject.equals(PUBLIC))node.visitorRights^=bit;
                    else if(subject.equals(AUTOMATION))node.automationRights^=bit;
                    else {node.grants.put(subject,node.grants.getOrDefault(subject,node.visitorRights)^bit);node.names.put(subject,people.get(subject));}
                    node.change(true);
                }else if(id==10&&!subject.equals(PUBLIC)&&!subject.equals(AUTOMATION)){node.grants.remove(subject);node.names.remove(subject);node.change(true);}
                else return false;
            }
            case LODESTONE->{
                int radius=node.radius;boolean on=node.appliedRadius>=0;
                if(id==0)on=!on;else if(id==1||id==2)radius=Math.clamp(radius+(id==1?-1:1),0,Remembrance.maxRadius());else return false;
                if(!Remembrance.apply(node,on,radius)){Connections.message(p,"stone_limit");return false;}
            }
            case INDEX->{
                if(id==0){node.direct=!node.direct;node.change(false);}
                else if(id==1){var chosen=p.getOffhandItem().isEmpty()?p.getMainHandItem():p.getOffhandItem();if(chosen.isEmpty())return false;node.select(chosen);}
                else if(id==2)node.select(ItemStack.EMPTY);else return false;
            }
        }
        sync();return true;
    }
    public ItemStack quickMoveStack(Player p,int i){return ItemStack.EMPTY;}
}