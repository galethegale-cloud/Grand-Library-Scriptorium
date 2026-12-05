package dev.scriptorium;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class GrandScreen extends AbstractContainerScreen<GrandMenu> {
    private Button orders,mode;
    GrandScreen(GrandMenu menu,Inventory inv,Component title){super(menu,inv,title);imageWidth=216;imageHeight=menu.bays==0?148:182;}
    static Component tr(String key,Object...args){return Component.translatable("grand.scriptorium."+key,args);}
    protected void init(){
        super.init();
        if(menu.bays==0){
            orders=addRenderableWidget(Button.builder(tr("orders"),b->minecraft.gameMode.handleInventoryButtonClick(menu.containerId,0)).bounds(leftPos+59,topPos+112,98,18).build());
            mode=addRenderableWidget(Button.builder(tr("crafting"),b->minecraft.gameMode.handleInventoryButtonClick(menu.containerId,1)).bounds(leftPos+10,topPos+112,94,18).build());
            updateButtons();
        }
    }
    private void updateButtons(){
        var s=menu.summary;orders.active=s.get(11)!=0;mode.visible=s.get(12)>0;mode.active=s.get(13)>0;
        mode.setMessage(tr(s.get(12)==2?"processing":"crafting"));orders.setX(leftPos+(mode.visible?111:59));
    }
    protected void containerTick(){super.containerTick();if(orders!=null)updateButtons();}
    private void line(GuiGraphics g,Component t,int x,int y,int width){BookStyle.fit(g,t,x,y,width,12,0x47372e,false,false);}
    protected void renderLabels(GuiGraphics g,int mx,int my){
        BookStyle.fit(g,title,12,7,192,13,0x3c2b23,true,false);
        var s=menu.summary;
        if(menu.bays>0){line(g,tr("filed"),27,22,160);line(g,playerInventoryTitle,27,82,160);return;}
        line(g,tr(s.get(11)>0?"formed":"incomplete"),12,24,89);
        line(g,tr("controllers",s.get(0)),12,40,88);
        line(g,tr("shelves",s.get(1)),12,54,88);
        line(g,tr("archives",s.get(2)),12,68,88);
        line(g,tr("conduits",s.get(3)),12,82,88);
        line(g,tr("seats",s.get(5),s.get(4)),115,24,90);
        line(g,tr("keepers",s.get(8)),115,40,90);
        line(g,tr("patterns",s.get(7),s.get(6)),115,54,90);
        line(g,tr("processors",s.get(10)),115,68,90);
        line(g,tr("busy_count",s.get(9)),115,82,90);
        if(s.get(11)==0)BookStyle.fit(g,tr("assembly"),12,96,192,12,0x5b4131,true,false);
    }
    protected void renderBg(GuiGraphics g,float partial,int mx,int my){
        BookStyle.paper(g,leftPos,topPos,imageWidth,imageHeight);
        for(var slot:menu.slots){int x=leftPos+slot.x,y=topPos+slot.y;g.fill(x-1,y-1,x+17,y+17,0xff594237);g.fill(x,y,x+16,y+16,0xffad9678);}
    }
    public void render(GuiGraphics g,int x,int y,float part){super.render(g,x,y,part);renderTooltip(g,x,y);}
}
