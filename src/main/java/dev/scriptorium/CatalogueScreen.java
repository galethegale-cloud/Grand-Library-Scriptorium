package dev.scriptorium;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

public class CatalogueScreen extends AbstractContainerScreen<CatalogueMenu> {
    private static final ResourceLocation PAPER = Scriptorium.id("textures/gui/catalogue.png");
    private static final int INK = 0x493524, RUSSET = 0x785239;
    private static final int ROW_Y = 31, ROW_PITCH = 23, ROW_W = 102, ROW_H = 20;
    private final NumberFormat numbers = NumberFormat.getIntegerInstance(Locale.ROOT);
    private EditBox search;
    private static final int GRID_X = 15, GRID_Y = 30, CELL_W = 22, CELL_H = 18;
    private Button previous,next,layout;private BookNavigation navigation;
    private String query = "", lastSent = "";
    private int debounce;

    CatalogueScreen(CatalogueMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 250+menu.offset;
        imageHeight = 222;
    }

    @Override protected void init() {
        super.init();
        search = new EditBox(font, bookX() + 148, topPos + 13, 86, 12, tr("search"));
        search.setBordered(false);
        search.setTextShadow(false);
        search.setTextColor(0x4F392C);
        search.setMaxLength(64);
        search.setValue(query);
        search.setHint(tr("search").copy().withStyle(s -> s.withColor(0x806344)));
        search.setResponder(value -> { query = value; debounce = 3; });
        addRenderableWidget(search);
        navigation=new BookNavigation(bookX()+4,topPos-6,242,70,menu.containerId,this::addRenderableWidget);
        previous=addRenderableWidget(new BookStyle.Tab(bookX()+101,topPos+12,15,"‹",0xff876746,b->menuButton(CatalogueMenu.PREVIOUS)));
        layout=addRenderableWidget(new BookStyle.Tab(bookX()+81,topPos+103,36,tr("grid_view"),0xff52716b,b->menuButton(CatalogueMenu.TOGGLE_GRID)));
        next=addRenderableWidget(new BookStyle.Tab(bookX()+119,topPos+12,15,"›",0xff876746,b->menuButton(CatalogueMenu.NEXT)));
    }

    private Button smallButton(int x, int y, int w, Component text, int action) {
        return addRenderableWidget(Button.builder(text, button -> menuButton(action))
            .bounds(bookX() + x, topPos + y, w, 15).build());
    }
    private void menuButton(int action) {
        if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, action);
    }
    private static Component tr(String name, Object... args) { return Component.translatable("gui.scriptorium." + name, args); }

    @Override protected void containerTick() {
        super.containerTick();
        if (debounce > 0 && --debounce == 0 && !query.equals(lastSent)) {
            lastSent = query;
            PacketDistributor.sendToServer(new CataloguePackets.Search(menu.containerId, query));
        }
    }

    @Override protected void renderBg(GuiGraphics g, float tick, int mouseX, int mouseY) {
        g.blit(PAPER,bookX(),topPos,0,0,250,imageHeight,256,256);
        if(menu.offset>0){
            g.fill(leftPos+1,topPos+20,leftPos+65,topPos+140,0xff563d34);
            g.fill(leftPos+3,topPos+22,leftPos+63,topPos+138,0xffc6ac83);
            g.drawString(font,Component.translatable("container.crafting"),leftPos+6,topPos+26,INK,false);
            for(int i=36;i<46;i++){var slot=menu.getSlot(i);CompendiumScreen.slot(g,leftPos+slot.x,topPos+slot.y);}
        }
        var page = menu.page();
        previous.active = page.number() > 0;
        next.active = page.number() + 1 < page.pages();
        navigation.update(menu.tabs.get());
        layout.visible = (menu.tabs.get() & 4) == 0;
        Component layoutName = tr(page.grid() ? "list_view" : "grid_view");
        if (!layout.getMessage().equals(layoutName)) {
            layout.setMessage(layoutName);
            layout.setTooltip(net.minecraft.client.gui.components.Tooltip.create(layoutName));
        }
        if (page.grid()) drawGrid(g,mouseX,mouseY);
        else for (int i = 0; i < page.rows().size(); i++) {
            var row = page.rows().get(i);
            int x = bookX() + rowX(i), y = topPos + rowY(i);
            if (inside(mouseX, mouseY, x, y, ROW_W, ROW_H)) g.fill(x, y, x + ROW_W, y + ROW_H, 0x377F6738);
            ItemStack item = row.key().sample();
            g.renderItem(item, x + 1, y + 2);
            String name = item.getHoverName().getString();
            if (font.width(name) > ROW_W - 21) name = font.plainSubstrByWidth(name, ROW_W - 28) + "…";
            g.drawString(font, name, x + 21, y + 1, INK, false);
            g.drawString(font, (row.count()==Long.MAX_VALUE?"\u221e":numbers.format(row.count())), x + 21, y + 11, RUSSET, false);
        }
        if (page.rows().isEmpty() && !page.grid()) {
            String left = !query.isBlank() ? "no_match" : page.shelves() == 0 ? "no_shelves" : page.books() == 0 ? "no_books" : "empty";
            g.drawWordWrap(font, tr(left), bookX() + 15, topPos + 39, 96, INK);
            g.drawWordWrap(font, tr(query.isBlank() ? "how_to_file" : "try_id"), bookX() + 135, topPos + 39, 96, RUSSET);
        }
    }

    private void drawGrid(GuiGraphics g, int mx, int my) {
        var rows = menu.page().rows();
        for (int i = 0; i < CataloguePackets.GRID_SIZE; i++) {
            int x = bookX()+GRID_X + i%CataloguePackets.GRID_COLUMNS*CELL_W;
            int y = topPos+GRID_Y + i/CataloguePackets.GRID_COLUMNS*CELL_H;
            g.fill(x,y,x+CELL_W-1,y+CELL_H-1,0xffa78d68);
            g.fill(x+1,y+1,x+CELL_W-2,y+CELL_H-2,inside(mx,my,x,y,CELL_W,CELL_H)?0xfff6e8c5:0xffe9d7b3);
            if (i >= rows.size()) continue;
            var row = rows.get(i);
            g.renderItem(row.key().sample(),x+2,y);
            String count = shortCount(row.count());
            float scale = Math.min(.75f,(CELL_W-3f)/(font.width(count)+1));
            var pose = g.pose();
            pose.pushPose();
            pose.translate(x+CELL_W-2-(font.width(count)+1)*scale,y+CELL_H-2-font.lineHeight*scale,210);
            pose.scale(scale,scale,1);
            g.drawString(font,count,0,0,0xffffffff,true);
            pose.popPose();
        }
    }

    private static final String[] COUNT_SUFFIX = {"","k","M","G","T","P","E"};
    private static String shortCount(long count) {
        if (count == Long.MAX_VALUE) return "\u221e";
        int unit = 0;
        long value = count;
        while (value >= 1000 && unit < COUNT_SUFFIX.length-1) { value /= 1000; unit++; }
        return value+COUNT_SUFFIX[unit];
    }

    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.pose().pushPose();g.pose().translate(menu.offset,0,0);
        BookStyle.fit(g,tr("catalogue"),16,11,82,10,INK,false,false);
        BookStyle.fit(g,Component.literal((menu.page().number() + 1) + " / " + menu.page().pages()),15,105,62,10,INK,true,false);
        BookStyle.fit(g,tr("volumes", numbers.format(menu.page().books())),136,105,99,10,INK,false,false);
        g.drawString(font, playerInventoryTitle, 44, 127, 0xFFF0D2, false);
        g.pose().popPose();
    }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        renderTooltip(g, mx, my);
        int i = rowAt(mx, my);
        if (i >= 0 && menu.getCarried().isEmpty()) {
            var row = menu.page().rows().get(i);
            ItemStack stack = row.key().sample();
            List<Component> lines = new ArrayList<>(getTooltipFromContainerItem(stack));
            lines.add(tr("indexed", (row.count()==Long.MAX_VALUE?"\u221e":numbers.format(row.count()))).copy().withStyle(ChatFormatting.GOLD));
            lines.add(tr(menu.page().grid() ? "grid_take" : "take").copy().withStyle(ChatFormatting.GRAY));
            g.renderTooltip(font, lines, stack.getTooltipImage(), stack, mx, my);
        } else if (inside(mx, my, bookX() + 132, topPos + 103, 83, 14)) {
            var p = menu.page();
            g.renderTooltip(font, tr("statistics", p.shelves(), p.books(), p.blanks()), mx, my);
        
        }
    }

    private static int rowX(int i) { return i < 3 ? 13 : 133; }
    private static int rowY(int i) { return ROW_Y + (i % 3) * ROW_PITCH; }
    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
    int bookX(){return leftPos+menu.offset;}
    public ItemStack ingredientAt(double x,double y){int row=rowAt(x,y);return row<0?ItemStack.EMPTY:menu.page().rows().get(row).key().sample();}
    private int gridCell(double x,double y) {
        double gx=x-bookX()-GRID_X, gy=y-topPos-GRID_Y;
        if (gx<0 || gy<0 || gx>=CataloguePackets.GRID_COLUMNS*CELL_W || gy>=CataloguePackets.GRID_ROWS*CELL_H) return -1;
        return ((int)gy/CELL_H)*CataloguePackets.GRID_COLUMNS+((int)gx/CELL_W);
    }

    private int rowAt(double x, double y) {
        if (menu.page().grid()) {
            int cell=gridCell(x,y);
            return cell < menu.page().rows().size() ? cell : -1;
        }
        for (int i = 0; i < menu.page().rows().size(); i++) {
            if (inside(x, y, bookX() + rowX(i), topPos + rowY(i), ROW_W, ROW_H)) return i;
        }
        return -1;
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        int row = rowAt(mx, my);
        boolean grid = menu.page().grid();
        boolean depositCell = grid && gridCell(mx,my)>=0 && !menu.getCarried().isEmpty();
        if ((row >= 0 || depositCell) && (button == 0 || button == 1)) {
            setFocused(null);
            if (!menu.getCarried().isEmpty()) menuButton(grid && button==1 ? CatalogueMenu.FILE_ONE : CatalogueMenu.FILE_CURSOR);
            else PacketDistributor.sendToServer(new CataloguePackets.Take(menu.containerId, menu.page().ticket(), row, button == 1, grid && !hasShiftDown()));
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (dy != 0 && inside(x, y, bookX(), topPos, 250, 120)) {
            menuButton(dy > 0 ? CatalogueMenu.PREVIOUS : CatalogueMenu.NEXT);
            return true;
        }
        return super.mouseScrolled(x, y, dx, dy);
    }

    @Override public boolean keyPressed(int key, int scanCode, int mods) {
        if (search.isFocused() && key != GLFW.GLFW_KEY_TAB) {
            if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER) setFocused(null);
            else search.keyPressed(key, scanCode, mods);
            return true;
        }
        return super.keyPressed(key, scanCode, mods);
    }
}
