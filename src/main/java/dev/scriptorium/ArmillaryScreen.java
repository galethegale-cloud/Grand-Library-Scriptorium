package dev.scriptorium;

import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class ArmillaryScreen extends AbstractContainerScreen<ArmillaryMenu>{
    final Button[] actions=new Button[8];
    ArmillaryScreen(ArmillaryMenu m,Inventory i,Component name){super(m,i,name);imageWidth=238;imageHeight=150;}
    static Component tr(String s,Object... args){return Component.translatable("sidereal.scriptorium."+s,args);}
    private void add(int i,int x,int y,int w,String label){
        actions[i]=addRenderableWidget(Button.builder(tr(label),b->minecraft.gameMode.handleInventoryButtonClick(menu.containerId,i)).bounds(leftPos+x,topPos+y,w,17).build());
    }
    protected void init(){
        super.init();add(0,12,55,101,"form");add(1,12,77,101,"preview");add(2,12,99,101,"loading_off");
        for(int i=0;i<5;i++)add(3+i,126+(i%2)*49,63+(i/2)*21,i==4?97:47,i==4?"all":"withdraw");
        update();
    }
    private void update(){
        boolean formed=menu.data.get(0)!=0,canEdit=menu.data.get(5)!=0;
        actions[0].active=canEdit;actions[0].setMessage(tr(formed?"disassemble":"form"));
        actions[1].active=canEdit;actions[2].active=formed&&canEdit&&menu.data.get(6)!=0;
        actions[2].setMessage(tr(menu.data.get(2)!=0?"loading_on":"loading_off"));
        for(int i=0;i<5;i++){
            if(i<4)actions[3+i].setMessage(Component.literal(""+ArmillaryMenu.AMOUNTS[i]));
            actions[3+i].active=menu.data.get(1)>0&&menu.data.get(7)!=0;
        }
    }
    protected void containerTick(){super.containerTick();update();}
    protected void renderBg(GuiGraphics g,float t,int x,int y){BookStyle.paper(g,leftPos,topPos,imageWidth,imageHeight);}
    protected void renderLabels(GuiGraphics g,int x,int y){
        BookStyle.fit(g,title,10,8,218,13,0x483125,true,false);
        BookStyle.fit(g,tr(menu.data.get(0)==0?"incomplete":menu.data.get(8)!=0?"redstone":"aligned"),12,30,101,11,0x584137,true,false);
        String rate=String.format(Locale.ROOT,"%,.2f",menu.rate());
        BookStyle.fit(g,tr("rate",rate),12,42,101,10,0x584137,true,false);
        BookStyle.fit(g,tr("buffer"),124,30,103,11,0x584137,true,false);
        BookStyle.fit(g,Component.literal(String.format(Locale.ROOT,"%,d / 30,970 XP",menu.data.get(1))),124,44,104,12,0x315d51,true,false);
        BookStyle.fit(g,tr("dimensions"),10,130,218,10,0x655340,true,false);
    }
    public void render(GuiGraphics g,int x,int y,float t){super.render(g,x,y,t);renderTooltip(g,x,y);}
}
