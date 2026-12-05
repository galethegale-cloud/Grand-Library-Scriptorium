package dev.scriptorium;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

final class NewPackets {
    record ThreadPulse(BlockPos from,BlockPos to) implements CustomPacketPayload{
        static final Type<ThreadPulse> TYPE=new Type<>(Scriptorium.id("thread_pulse"));
        static final StreamCodec<RegistryFriendlyByteBuf,ThreadPulse> CODEC=StreamCodec.composite(BlockPos.STREAM_CODEC,ThreadPulse::from,BlockPos.STREAM_CODEC,ThreadPulse::to,ThreadPulse::new);
        public Type<ThreadPulse> type(){return TYPE;}
    }
    record OpenBook() implements CustomPacketPayload{
        static final Type<OpenBook> TYPE=new Type<>(Scriptorium.id("open_compendium"));
        static final StreamCodec<RegistryFriendlyByteBuf,OpenBook> CODEC=StreamCodec.unit(new OpenBook());
        public Type<OpenBook> type(){return TYPE;}
    }
    static void register(RegisterPayloadHandlersEvent e){
        var r=e.registrar("1");
        r.playToClient(ConnectionMenu.View.TYPE,ConnectionMenu.View.CODEC,(v,c)->{if(c.player().containerMenu instanceof ConnectionMenu m&&m.containerId==v.menu())m.view=v;});
        r.playToClient(OrderNotices.Complete.TYPE,OrderNotices.Complete.CODEC,(notice,ctx)->OrderToast.receive(notice));
        r.playToServer(OrderNotices.Seen.TYPE,OrderNotices.Seen.CODEC,(ack,ctx)->{if(ctx.player() instanceof net.minecraft.server.level.ServerPlayer player)OrderNotices.get(player.serverLevel()).seen(player.getUUID(),ack.id());});
        r.playToServer(ArchiveApply.TYPE, ArchiveApply.CODEC, (packet, ctx) -> packet.handle(ctx.player()));
        r.playToServer(PageTransfer.TYPE,PageTransfer.CODEC,(v,c)->v.apply(c.player(),c.player().containerMenu));
        r.playToServer(WorkLedgerMenu.Filter.TYPE,WorkLedgerMenu.Filter.CODEC,(v,c)->{if(c.player().containerMenu instanceof WorkLedgerMenu m&&m.containerId==v.menu())m.filter(c.player(),v.text());});
        r.playToServer(RequestAmount.TYPE,RequestAmount.CODEC,(v,c)->{if(c.player().containerMenu instanceof FurnitureMenu m&&m.containerId==v.menu())m.numeric(c.player(),v.row(),v.quantity());});
        r.playToClient(ThreadPulse.TYPE,ThreadPulse.CODEC,(v,c)->LibraryLinks.draw(c.player().level(),v.from,v.to));
        r.playToServer(OpenBook.TYPE,OpenBook.CODEC,(v,c)->Compendium.openCarried(c.player()));
    }
}
