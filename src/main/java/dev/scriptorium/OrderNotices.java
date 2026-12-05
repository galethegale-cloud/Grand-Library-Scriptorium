package dev.scriptorium;

import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.network.PacketDistributor;

/** A logical player order may depend on several physical batches at different catalogues. */
final class OrderNotices extends SavedData {
    static final class Batch {
        final long since;
        NetworkRoute route;
        final Set<UUID> listeners=new LinkedHashSet<>();
        Batch(long since){this.since=since;}
        final PatternReserve reserve=new PatternReserve();
        CompoundTag save(HolderLookup.Provider r){
            var tag=new CompoundTag();tag.putLong("Time",since);if(route!=null)tag.put("Home",route.save());reserve.write(tag,r);
            if(!listeners.isEmpty()){
                var ids=new ListTag();listeners.forEach(id->ids.add(NbtUtils.createUUID(id)));tag.put("Listeners",ids);
            }
            return tag;
        }
        static Batch load(CompoundTag tag,HolderLookup.Provider r){
            var batch=new Batch(tag.getLong("Time"));batch.reserve.read(tag,r);batch.route=NetworkRoute.load(tag.getCompound("Home"));
            for(var id:tag.getList("Listeners",Tag.TAG_INT_ARRAY))batch.listeners.add(NbtUtils.loadUUID(id));
            return batch;
        }
    }
    static final class Order {
        final UUID id,owner;
        final ItemStack icon;
        int remaining,units;
        long lastSent=Long.MIN_VALUE;
        Order(UUID id,UUID owner,ItemStack icon){this.id=id;this.owner=owner;this.icon=icon.copyWithCount(1);}
    }
    record Complete(UUID id,ItemStack icon,int units) implements CustomPacketPayload {
        static final Type<Complete> TYPE=new Type<>(Scriptorium.id("order_complete"));
        static final StreamCodec<RegistryFriendlyByteBuf,Complete> CODEC=StreamCodec.ofMember((p,b)->{
            b.writeUUID(p.id);ItemStack.STREAM_CODEC.encode(b,p.icon);b.writeVarInt(p.units);
        },b->new Complete(b.readUUID(),ItemStack.STREAM_CODEC.decode(b),b.readVarInt()));
        public Type<Complete> type(){return TYPE;}
    }
    record Seen(UUID id) implements CustomPacketPayload {
        static final Type<Seen> TYPE=new Type<>(Scriptorium.id("order_seen"));
        static final StreamCodec<RegistryFriendlyByteBuf,Seen> CODEC=StreamCodec.ofMember((p,b)->b.writeUUID(p.id),b->new Seen(b.readUUID()));
        public Type<Seen> type(){return TYPE;}
    }
    private final Map<UUID,Order> orders=new LinkedHashMap<>();
    private final Map<UUID,Set<UUID>> inboxes=new HashMap<>();
    private static final Factory<OrderNotices> FACTORY=new Factory<>(OrderNotices::new,OrderNotices::load);
    static OrderNotices get(ServerLevel level){return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY,"scriptorium_order_notices");}
    static Order forPlayer(UUID owner,ItemStack product){return new Order(UUID.randomUUID(),owner,product);}
    void watch(Order order,Batch batch){
        if(order!=null && batch.listeners.add(order.id)){
            orders.putIfAbsent(order.id,order);order.remaining++;setDirty();
        }
    }
    void finish(Batch batch,int units){
        if(batch==null||batch.listeners.isEmpty())return;
        for(var id:batch.listeners){
            var order=orders.get(id);
            if(order==null||order.remaining<=0)continue;
            order.units=(int)Math.min(Integer.MAX_VALUE,(long)order.units+units);
            if(--order.remaining==0)inboxes.computeIfAbsent(order.owner,k->new LinkedHashSet<>()).add(id);
        }
        batch.listeners.clear();setDirty();
    }
    void cancel(Batch batch){
        if(batch==null||batch.listeners.isEmpty())return;
        batch.listeners.forEach(orders::remove);batch.listeners.clear();setDirty();
    }
    List<Complete> ready(UUID player){
        var list=new ArrayList<Complete>();
        for(var id:inboxes.getOrDefault(player,Set.of())){
            var o=orders.get(id);list.add(new Complete(id,o.icon,o.units));
        }
        return list;
    }
    void deliver(ServerPlayer player){
        var ids=inboxes.get(player.getUUID());if(ids==null)return;
        long now=player.serverLevel().getGameTime();int sent=0;
        for(var id:ids){
            var o=orders.get(id);
            if(o.lastSent!=Long.MIN_VALUE && now>=o.lastSent && now-o.lastSent<600)continue;
            o.lastSent=now;PacketDistributor.sendToPlayer(player,new Complete(id,o.icon,o.units));
            if(++sent==4)break;
        }
    }
    void reconnect(UUID player){
        for(var id:inboxes.getOrDefault(player,Set.of()))orders.get(id).lastSent=Long.MIN_VALUE;
    }
    void seen(UUID owner,UUID id){
        var ids=inboxes.get(owner);
        if(ids==null||!ids.remove(id))return;
        orders.remove(id);if(ids.isEmpty())inboxes.remove(owner);setDirty();
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider regs){
        var list=new ListTag();
        for(var o:orders.values()){
            var child=new CompoundTag();child.putUUID("Id",o.id);child.putUUID("Owner",o.owner);
            child.put("Icon",o.icon.save(regs));child.putInt("Remaining",o.remaining);child.putInt("Units",o.units);list.add(child);
        }
        tag.put("Orders",list);return tag;
    }
    static OrderNotices load(CompoundTag tag,HolderLookup.Provider regs){
        var store=new OrderNotices();
        for(var raw:tag.getList("Orders",Tag.TAG_COMPOUND)){
            var t=(CompoundTag)raw;
            if(!t.hasUUID("Owner")||!t.hasUUID("Id"))continue;
            var icon=ItemStack.parseOptional(regs,t.getCompound("Icon"));if(icon.isEmpty())continue;
            var o=new Order(t.getUUID("Id"),t.getUUID("Owner"),icon);
            o.remaining=t.getInt("Remaining");o.units=t.getInt("Units");if(o.remaining<0||o.units<0)continue;
            store.orders.put(o.id,o);
            if(o.remaining==0)store.inboxes.computeIfAbsent(o.owner,k->new LinkedHashSet<>()).add(o.id);
        }
        return store;
    }
}
