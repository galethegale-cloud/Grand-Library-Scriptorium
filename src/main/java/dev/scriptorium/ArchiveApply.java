package dev.scriptorium;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;

record ArchiveApply(int menu, int ticket) implements CustomPacketPayload {
    static final Type<ArchiveApply> TYPE = new Type<>(Scriptorium.id("archive_apply"));
    static final StreamCodec<RegistryFriendlyByteBuf, ArchiveApply> CODEC = StreamCodec.ofMember(
        (p, b) -> { b.writeVarInt(p.menu); b.writeVarInt(p.ticket); },
        b -> new ArchiveApply(b.readVarInt(), b.readVarInt()));
    @Override public Type<ArchiveApply> type() { return TYPE; }

    void handle(Player player) {
        var open = player.containerMenu;
        if (open.containerId != menu || !open.stillValid(player)) return;
        if (open instanceof ArchiveMenu desk) desk.archive.apply(ticket);
        if (open instanceof CompendiumMenu bag && bag.archiveAvailable()) bag.archive.apply(ticket);
    }
}
