package dev.scriptorium;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class ComfortScreen extends AbstractContainerScreen<ComfortMenu>{
    private final Button[] tabs=new Button[3];
    ComfortScreen(ComfortMenu menu,Inventory inv,Component title){super(menu,inv,title);imageWidth=224;imageHeight=164;}
    private void action(int id){minecraft.gameMode.handleInventoryButtonClick(menu.containerId,id);}
    protected void init(){
        super.init();String[] names={"Register","Chronicle","Pins"};
        for(int i=0;i<3;i++){int n=i;tabs[i]=addRenderableWidget(Button.builder(Component.literal(names[i]),b->action(20+n)).bounds(leftPos+49+i*54,topPos+141,52,16).build());}
        addRenderableWidget(Button.builder(Component.literal("<"),b->action(0)).bounds(leftPos+6,topPos+141,18,16).build());
        addRenderableWidget(Button.builder(Component.literal(">"),b->action(1)).bounds(leftPos+26,topPos+141,18,16).build());
    }
    protected void containerTick(){for(var b:tabs)b.visible=menu.data.get(4)!=0;}
    protected void renderBg(GuiGraphics g,float p,int mouseX,int mouseY){
        int x=leftPos,y=topPos;g.fill(x,y,x+imageWidth,y+imageHeight,0xff583e38);g.fill(x+3,y+3,x+imageWidth-3,y+imageHeight-3,0xffdfcc9e);
        g.fill(x+5,y+26,x+imageWidth-5,y+138,0xfff0dfb8);
    }
    protected void renderLabels(GuiGraphics g,int x,int y){
        g.drawString(font,title,8,8,0xff3e2c28,false);String p=(menu.data.get(1)+1)+"/"+Math.max(1,menu.data.get(2));g.drawString(font,p,imageWidth-font.width(p)-7,8,0xff5c4738,false);
        for(int i=0;i<6;i++){var icon=menu.rows.getItem(i);if(!icon.isEmpty())g.drawString(font,font.plainSubstrByWidth(icon.getHoverName().getString(),imageWidth-36),31,33+i*18,0xff49382f,false);}
        if(menu.data.get(3)==0)g.drawString(font,"No entries recorded",12,39,0xff695844,false);
    }
    public boolean mouseClicked(double x,double y,int button){
        int row=(int)Math.floor((y-topPos-28)/18);
        if(button==0&&menu.data.get(0)==ComfortMenu.LOCKS&&row>=0&&row<6&&x>=leftPos+6&&x<leftPos+imageWidth-6){action(10+row);return true;}
        return super.mouseClicked(x,y,button);
    }
    public void render(GuiGraphics g,int x,int y,float partial){super.render(g,x,y,partial);renderTooltip(g,x,y);}
}
