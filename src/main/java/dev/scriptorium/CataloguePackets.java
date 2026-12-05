package dev.scriptorium;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.HandlerThread;

final class CataloguePackets {
    static final int PAGE_SIZE = 6, GRID_COLUMNS = 10, GRID_ROWS = 4, GRID_SIZE = GRID_COLUMNS * GRID_ROWS;
    record Row(ItemKey key, long count) {}
    record Page(int menuId, int ticket, int number, int pages, int shelves, int books, int blanks, boolean grid, List<Row> rows)
            implements CustomPacketPayload {
        static final Type<Page> TYPE = new Type<>(Scriptorium.id("catalogue_page"));
        static final StreamCodec<RegistryFriendlyByteBuf, Page> CODEC = StreamCodec.ofMember(Page::write, Page::read);
        public Type<Page> type() { return TYPE; }
        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(menuId); buf.writeVarInt(ticket);
            buf.writeVarInt(number); buf.writeVarInt(pages);
            buf.writeVarInt(shelves); buf.writeVarInt(books); buf.writeVarInt(blanks);
            buf.writeBoolean(grid);
            buf.writeVarInt(rows.size());
            for (Row row : rows) {
                ItemStack.STREAM_CODEC.encode(buf, row.key.sample());
                buf.writeVarLong(row.count);
            }
        }
        private static Page read(RegistryFriendlyByteBuf buf) {
            int menu = buf.readVarInt(), ticket = buf.readVarInt(), number = buf.readVarInt(), pages = buf.readVarInt();
            int shelves = buf.readVarInt(), books = buf.readVarInt(), blanks = buf.readVarInt();
            boolean grid = buf.readBoolean();
            int size = buf.readVarInt();
            if (size < 0 || size > (grid ? GRID_SIZE : PAGE_SIZE)) throw new IllegalArgumentException("Invalid catalogue page");
            List<Row> rows = new ArrayList<>(size);
            for (int i = 0; i < size; i++) rows.add(new Row(new ItemKey(ItemStack.STREAM_CODEC.decode(buf)), buf.readVarLong()));
            return new Page(menu, ticket, number, pages, shelves, books, blanks, grid, List.copyOf(rows));
        }
    }

    record Search(int menuId, String query) implements CustomPacketPayload {
        static final Type<Search> TYPE = new Type<>(Scriptorium.id("search"));
        static final StreamCodec<RegistryFriendlyByteBuf, Search> CODEC = StreamCodec.ofMember(
            (p, b) -> { b.writeVarInt(p.menuId); b.writeUtf(p.query, 64); },
            b -> new Search(b.readVarInt(), b.readUtf(64)));
        public Type<Search> type() { return TYPE; }
    }

    record Take(int menuId, int ticket, int row, boolean single, boolean toCursor) implements CustomPacketPayload {
        Take(int menuId, int ticket, int row, boolean single) { this(menuId,ticket,row,single,false); }
        static final Type<Take> TYPE = new Type<>(Scriptorium.id("take"));
        static final StreamCodec<RegistryFriendlyByteBuf, Take> CODEC = StreamCodec.ofMember(
            (p, b) -> { b.writeVarInt(p.menuId); b.writeVarInt(p.ticket); b.writeVarInt(p.row); b.writeBoolean(p.single); b.writeBoolean(p.toCursor); },
            b -> new Take(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readBoolean()));
        public Type<Take> type() { return TYPE; }
    }

    private static CatalogueMenu activeCatalogue(ServerPlayer player,int id) {
        if(player.containerMenu.containerId!=id||!player.containerMenu.stillValid(player))return null;
        if(player.containerMenu instanceof CatalogueMenu local)return local;
        if(player.containerMenu instanceof CompendiumMenu bag && bag.wing()==7 && bag.wirelessMenu!=null && bag.wirelessMenu.stillValid(player))return bag.wirelessMenu;
        return null;
    }
    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("2").executesOn(HandlerThread.MAIN);
        registrar.playToClient(Page.TYPE, Page.CODEC, (page, ctx) -> {
            if (ctx.player().containerMenu instanceof CatalogueMenu menu && menu.containerId == page.menuId) menu.receive(page);
            else if(ctx.player().containerMenu instanceof CompendiumMenu bag&&bag.containerId==page.menuId)bag.remotePage=page;
        });
        registrar.playToServer(Search.TYPE, Search.CODEC, (p, ctx) -> {
            if(ctx.player() instanceof ServerPlayer player){var menu=activeCatalogue(player,p.menuId);if(menu!=null)menu.search(p.query);}
        });
        registrar.playToServer(Take.TYPE, Take.CODEC, (p, ctx) -> {
            if(ctx.player() instanceof ServerPlayer player){var menu=activeCatalogue(player,p.menuId);if(menu!=null)menu.take(p.ticket,p.row,p.single,p.toCursor);}
        });
    }
}
