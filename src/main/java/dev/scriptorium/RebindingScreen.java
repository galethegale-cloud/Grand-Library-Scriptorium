package dev.scriptorium;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class RebindingScreen extends AbstractContainerScreen<RebindingMenu> {
    RebindingScreen(RebindingMenu m,Inventory i,Component title) { super(m,i,title);imageWidth=178;imageHeight=180; }
    @Override protected void init() {
        super.init();
        for(int i=0;i<2;i++) {
            final int id=i;
            addRenderableWidget(Button.builder(Component.translatable(i==0?"rebinding.scriptorium.move":"rebinding.scriptorium.upgrade"),
                b->minecraft.gameMode.handleInventoryButtonClick(menu.containerId,id)).bounds(leftPos+9+i*81,topPos+58,79,16).build());
        }
    }
    @Override protected void renderBg(GuiGraphics g,float t,int mx,int my) {
        BookStyle.paper(g,leftPos,topPos,imageWidth,imageHeight);
        for(var s:menu.slots) CompendiumScreen.slot(g,leftPos+s.x,topPos+s.y);
    }
    @Override protected void renderLabels(GuiGraphics g,int x,int y) {
        BookStyle.fit(g,title,8,8,162,11,0x503a2a,true,false);
        for(int i=0;i<2;i++) BookStyle.fit(g,Component.translatable(i==0?"rebinding.scriptorium.source":"rebinding.scriptorium.target"),8+i*82,23,78,9,0x503a2a,true,false);
        var book=menu.books.getItem(0);
        if(book.getItem() instanceof Volume v && v.tier<3) {
            var cost=Component.translatable("rebinding.scriptorium.cost",RebindingMenu.catalyst(v.tier).getDescription());
            BookStyle.fit(g,cost,8,79,162,10,0x684d35,true,false);
        }
    }
    @Override public void render(GuiGraphics g,int x,int y,float t) { super.render(g,x,y,t);renderTooltip(g,x,y); }
}
