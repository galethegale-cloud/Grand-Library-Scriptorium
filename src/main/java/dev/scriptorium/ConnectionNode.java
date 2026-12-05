package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

final class ConnectionNode extends BlockEntity {
    UUID owner,pair;
    int exports=Connections.STOCK|Connections.PATTERNS,visitorRights,automationRights=Connections.ALL&~Connections.REMOTE;
    final Map<UUID,Integer> grants=new LinkedHashMap<>();
    final Map<UUID,String> names=new HashMap<>();
    int radius,appliedRadius=-1;
    boolean direct;
    ItemStack sample=ItemStack.EMPTY;
    long shown;
    private LibraryIndex displayIndex;
    ConnectionNode(BlockPos p,BlockState s){super(Connections.ENTITY.get(),p,s);}
    Connections.Kind kind(){return ((ConnectionBlock)getBlockState().getBlock()).kind;}
    boolean canConfigure(Player p){
        return p.mayBuild()&&p.level().mayInteract(p,worldPosition)&&(kind()==Connections.Kind.CHARTER||!(level instanceof ServerLevel server)||Connections.allowed(server,worldPosition,p,Connections.EDIT))&&(owner==null||p.getUUID().equals(owner)||level instanceof ServerLevel l&&l.getServer().getPlayerList().isOp(p.getGameProfile()));
    }
    @Override public void onLoad(){
        super.onLoad();if(level instanceof ServerLevel l&&kind()==Connections.Kind.CHARTER)CharterGraph.get(l).policy(this);
    }
    void claim(Player p){if(owner==null){owner=p.getUUID();change(true);}}
    GlobalPos peer(){
        if(pair==null||!(level instanceof ServerLevel l))return null;
        var link=BranchData.get(l).pairs.get(pair);return link==null?null:link.other(Connections.point(l,worldPosition));
    }
    String peerStatus(){
        var p=peer();if(p==null)return pair==null?"unpaired":BranchData.get((ServerLevel)level).pairs.containsKey(pair)?"waiting":"unbound";
        var l=((ServerLevel)level).getServer().getLevel(p.dimension());
        return l!=null&&l.hasChunkAt(p.pos())&&l.getBlockEntity(p.pos()) instanceof ConnectionNode n&&pair.equals(n.pair)?"online":"offline";
    }
    void change(boolean network){
        setChanged();if(level instanceof ServerLevel l){
            if(network&&kind()==Connections.Kind.CHARTER)CharterGraph.get(l).policy(this);
            if(network)Connections.invalidate(l,worldPosition);
            if(kind()==Connections.Kind.INDEX)l.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);
        }
    }
    void unbind(Player p){
        if(pair==null||!(level instanceof ServerLevel l))return;BranchData.get(l).detach(l,Connections.point(l,worldPosition),pair);
        pair=null;change(true);p.getInventory().placeItemBackInInventory(new ItemStack(Connections.CODEX.get()));
    }
    void removed(ServerLevel l){
        if(kind()==Connections.Kind.CHARTER)LibraryIndex.charterChanged(l);
        if(pair!=null){BranchData.get(l).detach(l,Connections.point(l,worldPosition),pair);pair=null;
            Containers.dropItemStack(l,worldPosition.getX()+.5,worldPosition.getY()+.5,worldPosition.getZ()+.5,new ItemStack(Connections.CODEX.get()));}
        if(kind()==Connections.Kind.LODESTONE&&appliedRadius>=0)Remembrance.apply(this,false,radius);
        Connections.invalidate(l,worldPosition);
    }
    public void setRemoved(){if(displayIndex!=null){displayIndex.close();displayIndex=null;}super.setRemoved();}
    void select(ItemStack stack){sample=stack.copyWithCount(1);shown=0;updateReading();change(false);}
    void updateReading(){
        if(!(level instanceof ServerLevel l))return;
        if(displayIndex==null)displayIndex=new LibraryIndex(l,worldPosition);
        displayIndex.identity(owner,false);displayIndex.refresh();
        long count=IndexReading.count(displayIndex,sample);if(count!=shown){shown=count;change(false);}
    }
    void tick(ServerLevel l){
        if(Math.floorMod(l.getGameTime()+worldPosition.asLong(),20)!=0)return;
        if(kind()==Connections.Kind.INDEX&&!sample.isEmpty())updateReading();
        if(kind()==Connections.Kind.LODESTONE&&appliedRadius>=0){
            var point=Connections.point(l,worldPosition);
            if(!Remembrance.eligible(l,point,owner)||!owner.equals(BranchData.get(l).lodestones.get(point)))Remembrance.apply(this,false,radius);
            else if(radius>Remembrance.maxRadius())Remembrance.apply(this,true,Remembrance.maxRadius());
        }
    }
    boolean withdraw(Player p,int max){
        if(!direct||sample.isEmpty()||!(level instanceof ServerLevel l))return false;
        try(var index=new LibraryIndex(l,worldPosition).as(p)){
            if(!index.allows(Connections.WITHDRAW))return false;
            return IndexReading.withdraw(index,sample,p,max);
        }
    }
    boolean order(Player p){
        if(!direct||sample.isEmpty()||IndexReading.resource(sample)||!(level instanceof ServerLevel l))return false;
        try(var index=new LibraryIndex(l,worldPosition).as(p)){
            if(!index.allows(Connections.CRAFT))return false;
            return new LibraryCrafting(index).enqueue(new ItemKey(sample),p.getUUID());
        }
    }
    public CompoundTag getUpdateTag(HolderLookup.Provider r){var t=new CompoundTag();if(!sample.isEmpty())t.put("Display",sample.save(r));t.putLong("Shown",shown);return t;}
    public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
    public void handleUpdateTag(CompoundTag t,HolderLookup.Provider r){sample=ItemStack.parseOptional(r,t.getCompound("Display"));shown=t.getLong("Shown");}
    protected void saveAdditional(CompoundTag t,HolderLookup.Provider r){
        super.saveAdditional(t,r);if(owner!=null)t.putUUID("Owner",owner);if(pair!=null)t.putUUID("Pair",pair);
        t.putInt("Exports",exports);t.putInt("Visitors",visitorRights);t.putInt("Automation",automationRights);
        var rows=new ListTag();grants.forEach((id,v)->{var row=new CompoundTag();row.putUUID("Player",id);row.putString("Name",names.getOrDefault(id,id.toString()));row.putInt("Rights",v);rows.add(row);});t.put("Grants",rows);
        t.putInt("Radius",radius);t.putInt("Applied",appliedRadius);t.putBoolean("Direct",direct);t.merge(getUpdateTag(r));
    }
    protected void loadAdditional(CompoundTag t,HolderLookup.Provider r){
        super.loadAdditional(t,r);owner=t.hasUUID("Owner")?t.getUUID("Owner"):null;pair=t.hasUUID("Pair")?t.getUUID("Pair"):null;
        exports=t.contains("Exports")?t.getInt("Exports")&3:3;visitorRights=t.getInt("Visitors")&31;automationRights=t.contains("Automation")?t.getInt("Automation")&31:15;
        grants.clear();names.clear();for(var raw:t.getList("Grants",10)){var row=(CompoundTag)raw;if(row.hasUUID("Player")){var id=row.getUUID("Player");grants.put(id,row.getInt("Rights")&31);names.put(id,row.getString("Name"));}}
        radius=Math.clamp(t.getInt("Radius"),0,2);appliedRadius=t.contains("Applied")?Math.clamp(t.getInt("Applied"),-1,2):-1;direct=t.getBoolean("Direct");handleUpdateTag(t,r);
    }
}