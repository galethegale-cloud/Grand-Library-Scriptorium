package dev.scriptorium;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
final class OrderScreen extends AbstractContainerScreen<OrderMenu>{
    BookNavigation nav;final Button[] buttons=new Button[6],cancel=new Button[6];OrderScreen(OrderMenu m,Inventory i,Component t){super(m,i,t);imageWidth=234;imageHeight=175;}
    Button add(int x,int y,int w,String s,int id){return addRenderableWidget(Button.builder(Component.literal(s),b->{if(minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,id);}).bounds(leftPos+x,topPos+y,w,16).build());}
    protected void init(){super.init();nav=new BookNavigation(leftPos+3,topPos-5,228,74,menu.containerId,this::addRenderableWidget);for(int i=0;i<6;i++){buttons[i]=add(183,29+20*i,43,"Craft",i+2);cancel[i]=add(165,29+20*i,16,"-",i+8);cancel[i].setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Cancel one queued batch")));}add(12,151,22,"<",0);add(200,151,22,">",1);}
    protected void renderBg(GuiGraphics g,float t,int x,int y){BookStyle.paper(g,leftPos,topPos,234,175);nav.update(menu.state.get(2));for(int i=0;i<6;i++){buttons[i].visible=!menu.icons.getItem(i).isEmpty();cancel[i].visible=buttons[i].visible && menu.state.get(3+i)>0;}}
    protected void renderLabels(GuiGraphics g,int mx,int my){g.drawString(font,title,12,13,0x493528,false);
        for(int i=0;i<6;i++){var s=menu.icons.getItem(i);if(!s.isEmpty())BookStyle.fit(g,s.getHoverName(),34,32+20*i,127,10,0x493528,false,false);}
        if(menu.icons.isEmpty())g.drawWordWrap(font,Component.literal("File a recipe in a connected Combiner Catalogue and assign a Book Keeper with the Bookmarker."),13,32,204,0x493528);
        g.drawCenteredString(font,(menu.state.get(0)+1)+" / "+Math.max(1,menu.state.get(1)),117,154,0xff544637);}
    public void render(GuiGraphics g,int x,int y,float t){super.render(g,x,y,t);renderTooltip(g,x,y);}
}
