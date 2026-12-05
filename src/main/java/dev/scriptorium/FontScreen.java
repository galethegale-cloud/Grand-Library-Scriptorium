package dev.scriptorium;

import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class FontScreen extends AbstractContainerScreen<FontMenu> {
    private Button draw;
    FontScreen(FontMenu m,Inventory i,Component t){super(m,i,t);imageWidth=176;imageHeight=170;}
    private Component drawLabel(){return Component.translatable(menu.data.get(1)==0?"menu.scriptorium.font_local":"menu.scriptorium.font_network");}
    protected void init(){super.init();draw=addRenderableWidget(new BookStyle.Tab(leftPos+9,topPos+62,158,drawLabel(),0xff667453,b->minecraft.gameMode.handleInventoryButtonClick(menu.containerId,0)));draw.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("menu.scriptorium.font_supply_hint")));}
    protected void containerTick(){super.containerTick();draw.setMessage(drawLabel());}
    protected void renderBg(GuiGraphics g,float f,int x,int y){
        int l=leftPos,t=topPos;BookStyle.paper(g,l,t,imageWidth,imageHeight);
        for(var s:menu.slots){
            int x0=l+s.x,y0=t+s.y;
            g.fill(x0-1,y0-1,x0+16,y0+16,0xff584839);
            g.fill(x0,y0,x0+16,y0+16,0xffa18a76);
            g.fill(x0+15,y0,x0+16,y0+16,0xffb99f85);
            g.fill(x0,y0+15,x0+15,y0+16,0xffb99f85);
        }
        g.fill(l+95,t+37,l+163,t+45,0xff584f43);
        g.fill(l+96,t+38,l+96+66*menu.data.get(0)/FontEntity.CAPACITY,t+44,0xff92bd55);
    }
    protected void renderLabels(GuiGraphics g,int x,int y){
        BookStyle.fit(g,Component.translatable("container.inventory"),9,76,155,8,0x514334,false,false);
        BookStyle.fit(g,title,9,7,158,12,0x3c2c25,true,false);
        BookStyle.fit(g,Component.translatable("item.scriptorium.gnosis"),9,24,70,10,0x504130,false,false);
        BookStyle.fit(g,Component.translatable("menu.scriptorium.font_amount",menu.data.get(0)),94,24,71,10,0x504130,false,false);
        BookStyle.fit(g,Component.translatable("menu.scriptorium.font_happy",menu.data.get(3),menu.data.get(2)),94,48,70,10,0x504130,false,false);
    }
    public void render(GuiGraphics g,int x,int y,float f){super.render(g,x,y,f);renderTooltip(g,x,y);}
}