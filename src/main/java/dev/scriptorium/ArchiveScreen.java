package dev.scriptorium;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class ArchiveScreen extends AbstractContainerScreen<ArchiveMenu> {
    private BookNavigation nav;
    private ArchiveControls controls;
    ArchiveScreen(ArchiveMenu menu, Inventory inv, Component title) {
        super(menu,inv,title);
        imageWidth=194;
        imageHeight=236;
    }
    @Override protected void init() {
        super.init();
        nav = new BookNavigation(leftPos-20,topPos-5,234,DeskPages.ENCHANT,menu.containerId,this::addRenderableWidget);
        controls = new ArchiveControls(menu.archive.data,menu.containerId,leftPos,topPos,16,24,162,this::addRenderableWidget);
    }
    @Override protected void renderBg(GuiGraphics g,float tick,int mx,int my) {
        BookStyle.paper(g,leftPos,topPos,imageWidth,imageHeight);
        nav.update(menu.archive.data.get(ArchiveSession.FLAGS));
        for (var slot : menu.slots) CompendiumScreen.slot(g,leftPos+slot.x,topPos+slot.y);
    }
    @Override protected void renderLabels(GuiGraphics g,int mx,int my) {
        g.drawString(font,title,15,10,0x503a2a,false);
        controls.draw(g);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float tick) {
        super.render(g,mx,my,tick);
        renderTooltip(g,mx,my);
    }
}
