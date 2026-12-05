package dev.scriptorium;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

final class WorkLedgerScreen extends AbstractContainerScreen<WorkLedgerMenu> {
    EditBox search;
    final BookStyle.Tab[] actions=new BookStyle.Tab[WorkLedgerMenu.ROWS];
    WorkLedgerScreen(WorkLedgerMenu m,Inventory inv,Component title){super(m,inv,title);imageWidth=234;imageHeight=190;}
    void press(int id){if(minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,id);}
    protected void init(){
        super.init();String old=search==null?"":search.getValue();
        search=new EditBox(font,leftPos+14,topPos+28,202,14,Component.literal("Filter titles"));search.setMaxLength(64);search.setHint(Component.literal("Find an item or mod ID"));search.setValue(old);
        search.setResponder(t->PacketDistributor.sendToServer(new WorkLedgerMenu.Filter(menu.containerId,t)));addRenderableWidget(search);
        for(int i=0;i<actions.length;i++){int row=i;actions[i]=addRenderableWidget(new BookStyle.Tab(leftPos+181,topPos+47+24*i,40,"Order",0xff587467,b->press(2+row)));}
        addRenderableWidget(new BookStyle.Tab(leftPos+13,topPos+169,24,"<",0xff76566a,b->press(0)));
        addRenderableWidget(new BookStyle.Tab(leftPos+197,topPos+169,24,">",0xff76566a,b->press(1)));
    }
    public boolean keyPressed(int key,int scan,int mods){if(search.isFocused()&&key!=256){if(key==257||key==335)setFocused(null);else search.keyPressed(key,scan,mods);return true;}return super.keyPressed(key,scan,mods);}
    protected void renderBg(GuiGraphics g,float t,int mx,int my){
        BookStyle.paper(g,leftPos,topPos,imageWidth,imageHeight);
        for(int i=0;i<actions.length;i++){boolean jobs=menu.data.get(2)==1;var s=menu.getSlot(i);int k=3+i*WorkLedgerMenu.STRIDE;
            actions[i].visible=s.hasItem();actions[i].active=jobs?menu.data.get(k+2)>0:menu.data.get(k+1)>0;
            actions[i].setMessage(Component.literal(jobs?(menu.data.get(k+2)>0?"Cancel":"In flight"):"Order"));if(s.hasItem())CompendiumScreen.slot(g,leftPos+s.x,topPos+s.y);
        }
    }
    protected void renderLabels(GuiGraphics g,int mx,int my){
        int ink=0x513927;BookStyle.fit(g,title,14,12,207,11,ink,false,false);
        if(menu.icons.isEmpty())BookStyle.fit(g,Component.literal(menu.data.get(2)==1?"No jobs match this search.":"No filed patterns match this search."),14,55,205,10,ink,false,false);
        for(int i=0;i<actions.length;i++){
            var s=menu.icons.getItem(i);if(s.isEmpty())continue;
            int k=3+i*WorkLedgerMenu.STRIDE,y=47+24*i;BookStyle.fit(g,s.getHoverName(),35,y,143,9,ink,false,false);
            String state=switch(menu.data.get(k+3)){case 1->"Feeding";case 2->"Processing";case 3->"Filing";default->menu.data.get(k+1)==0?"Unstaffed":menu.data.get(k)==6?"Processor":"Combiner";};
            String stock=menu.getInt(k+4)==Integer.MAX_VALUE?"2B+":Integer.toString(menu.getInt(k+4));
            BookStyle.fit(g,Component.literal(state+" | "+stock+" stored | "+menu.data.get(k+2)+" queued"),35,y+10,143,8,0x62523d,false,false);
        }
        BookStyle.fit(g,Component.literal((menu.data.get(0)+1)+" / "+Math.max(1,menu.data.get(1))),78,170,78,10,ink,true,false);
    }
    public void render(GuiGraphics g,int mx,int my,float t){super.render(g,mx,my,t);renderTooltip(g,mx,my);
        for(int i=0;i<actions.length;i++)if(!menu.icons.getItem(i).isEmpty()&&isHovering(13,47+24*i,18,18,mx,my)){
            int k=3+i*WorkLedgerMenu.STRIDE;g.renderTooltip(font,Component.literal("Catalogue at "+menu.getInt(k+6)+", "+menu.getInt(k+8)+", "+menu.getInt(k+10)),mx,my);break;}
    }
}
