package dev.scriptorium;

import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

final class BookNavigation {
    final BookStyle.Tab[] tabs = new BookStyle.Tab[7];
    private final int start, width;

    BookNavigation(int x, int y, int width, int active, int menu, Consumer<BookStyle.Tab> add) {
        this.start = x;
        this.width = width;
        String[] keys = {"storage","craft","patterns","maps","orders","resources","enchant"};
        int[] colors = {0xff786044,0xff97613d,0xff77516b,0xff4c786c,0xff846344,0xff52718a,0xff715186};
        for (int i = 0; i < tabs.length; i++) {
            int id = DeskPages.STORAGE + i;
            tabs[i] = new BookStyle.Tab(x, y, 40, Component.translatable("gui.scriptorium.tab." + keys[i]), colors[i], b -> {
                var game = Minecraft.getInstance().gameMode;
                if (game != null) game.handleInventoryButtonClick(menu, id);
            });
            tabs[i].active = id != active;
            add.accept(tabs[i]);
        }
    }

    void update(int flags) {
        var mc = Minecraft.getInstance();
        int total = 0;
        for (int i = 0; i < tabs.length; i++) {
            var tab = tabs[i];
            tab.visible = (i != 1 || (flags & 1) != 0) && (i != 3 || (flags & 2) != 0)
                && (i != 6 || (flags & 8) != 0) && ((flags & 4) == 0 || i == 0);
            if (tab.visible) total += mc.font.width(tab.getMessage()) + 8;
        }
        int available = Math.min(total, Math.min(width, mc.getWindow().getGuiScaledWidth() - 2));
        int left = Math.clamp(start, 1, Math.max(1, mc.getWindow().getGuiScaledWidth() - available - 1));
        int summed = 0, edge = left;
        for (var tab : tabs) {
            if (!tab.visible) continue;
            summed += mc.font.width(tab.getMessage()) + 8;
            int next = left + Math.round((float)summed * available / total);
            tab.setX(edge);
            tab.setWidth(next - edge - 1);
            edge = next;
        }
    }
}
