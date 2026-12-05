package dev.scriptorium;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
final class LedgerScreen extends AbstractContainerScreen<LedgerMenu>{
    private BookNavigation nav;
    LedgerScreen(LedgerMenu m,Inventory i,Component title){super(m,i,title);imageWidth=194;imageHeight=213;}
    private void button(int x,int y,int w,String text,int id){addRenderableWidget(Button.builder(Component.literal(text),b->minecraft.gameMode.handleInventoryButtonClick(menu.containerId,id)).bounds(leftPos+x,topPos+y,w,14).build());}
    @Override protected void init(){super.init();nav=new BookNavigation(leftPos-20,topPos-5,234,75,menu.containerId,this::addRenderableWidget);button(11,163,20,"<",0);button(163,163,20,">",1);
        for(int i=0;i<6;i++){int y=29+23*i;button(141,y,20,"+",2+i*2);button(163,y,20,"−",3+i*2);}}
    @Override protected void renderBg(GuiGraphics g,float t,int mx,int my){
        BookStyle.paper(g,leftPos,topPos,194,211);nav.update(menu.nav.get(2));
        for(var s:menu.slots)CompendiumScreen.slot(g,leftPos+s.x,topPos+s.y);
    }
    @Override protected void renderLabels(GuiGraphics g,int mx,int my){
        g.drawString(font,title,12,9,0x503a2a,false);
        for(int i=0;i<6;i++){var s=menu.getSlot(i).getItem();if(s.isEmpty())continue;
            String name=font.plainSubstrByWidth(s.getHoverName().getString(),104);g.drawString(font,name,33,29+23*i,0x503a2a,false);
            if(s.is(Archivist.APPENDIX.get().asItem()))g.drawString(font,s.getOrDefault(Volumes.AMOUNT.get(),0)+" mB",33,39+23*i,0x775837,false);
            else if(s.getItem() instanceof ResourceVolume v)g.drawString(font,(v.infinite()?"∞":String.valueOf(v.amount(s)))+" "+v.unit,33,39+23*i,0x775837,false);}
        g.drawString(font,(menu.nav.get(0)+1)+" / "+menu.nav.get(1),80,167,0x503a2a,false);
    }
    @Override public void render(GuiGraphics g,int x,int y,float t){super.render(g,x,y,t);renderTooltip(g,x,y);}
}
