package dev.scriptorium;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
record RequestAmount(int menu,int row,int quantity) implements CustomPacketPayload{
 static final Type<RequestAmount> TYPE=new Type<>(Scriptorium.id("request_amount"));
 static final StreamCodec<RegistryFriendlyByteBuf,RequestAmount> CODEC=StreamCodec.ofMember((p,b)->{b.writeVarInt(p.menu);b.writeVarInt(p.row);b.writeVarInt(p.quantity);},b->new RequestAmount(b.readVarInt(),b.readVarInt(),b.readVarInt()));
 public Type<RequestAmount> type(){return TYPE;}
}
