package dev.scriptorium;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class ConnectionScreen extends AbstractContainerScreen<ConnectionMenu>{
    private final Map<Integer,Button> buttons=new LinkedHashMap<>();
    private int built=-1;
    ConnectionScreen(ConnectionMenu m,Inventory i,Component title){super(m,i,title);imageWidth=226;imageHeight=166;}
    static Component tr(String key,Object... v){return Component.translatable("connections.scriptorium."+key,v);}
    protected void init(){super.init();built=-1;buttons.clear();update();}
    protected void containerTick(){super.containerTick();update();}
    private void button(int id,int x,int y,int w){
        var b=new Button(leftPos+x,topPos+y,w,17,Component.empty(),a->minecraft.gameMode.handleInventoryButtonClick(menu.containerId,id),message -> message.get()){
            protected void renderWidget(GuiGraphics g,int mx,int my,float partial){
                int l=getX(),t=getY(),w=getWidth();g.fill(l,t,l+w,t+17,0xff655044);g.fill(l+1,t+1,l+w-1,t+16,active?(isHoveredOrFocused()?0xff798562:0xff596b57):0xff938574);
                BookStyle.fit(g,getMessage(),l+3,t+3,w-6,11,0xfffaf0d7,true,false);
            }
        };buttons.put(id,addRenderableWidget(b));
    }
    void label(int id,Component text,boolean enabled){var b=buttons.get(id);b.setMessage(text);b.active=enabled;b.setTooltip(Tooltip.create(text));}
    Component toggle(String name,boolean on){return tr(on?"enabled_label":"disabled_label",tr(name));}
    private void update(){
        var v=menu.view;if(v==null)return;var k=Connections.Kind.values()[v.kind()];boolean edit=v.edit();
        if(built!=v.kind()){
            clearWidgets();buttons.clear();built=v.kind();
            switch(k){
                case BRANCH->{button(0,12,60,93);button(1,12,83,93);button(4,121,118,93);}
                case CHARTER->{button(8,12,48,20);button(9,85,48,20);button(10,12,110,93);for(int i=0;i<5;i++)button(i,121,37+21*i,93);}
                case LODESTONE->{button(0,12,83,93);button(1,121,81,41);button(2,172,81,42);}
                case INDEX->{button(0,12,88,93);button(1,121,37,93);button(2,121,59,93);button(6,121,94,93);button(7,121,116,93);}
            }
        }
        switch(k){
            case BRANCH->{label(0,toggle("storage",(v.flags()&1)!=0),edit);label(1,toggle("patterns",(v.flags()&2)!=0),edit);label(4,tr("eject"),edit&&!v.state().equals("unpaired"));}
            case CHARTER->{String[] keys={"withdraw","deposit","craft","edit","remote"};for(int i=0;i<5;i++)label(i,toggle(keys[i],(v.flags()&(1<<i))!=0),edit);
                label(8,Component.literal("<"),edit);label(9,Component.literal(">"),edit);label(10,tr("inherit"),edit&&v.state().equals("player"));}
            case LODESTONE->{label(0,toggle("loading",v.on()),edit);label(1,Component.literal("−"),edit&&v.radius()>0);label(2,Component.literal("+"),edit&&v.radius()<v.max());}
            case INDEX->{label(0,toggle("quick",v.on()),edit);label(1,tr("set_sample"),edit);label(2,tr("clear"),edit&&!v.sample().isEmpty());label(6,tr("draw"),v.on()&&!v.sample().isEmpty());label(7,tr("order"),v.on()&&!v.sample().isEmpty()&&!IndexReading.resource(v.sample()));}
        }
    }
    protected void renderBg(GuiGraphics g,float dt,int mx,int my){BookStyle.paper(g,leftPos,topPos,imageWidth,imageHeight);}
    private static void line(GuiGraphics g,Component s,int x,int y,int w){BookStyle.fit(g,s,x,y,w,12,0x503b30,true,false);}
    protected void renderLabels(GuiGraphics g,int x,int y){
        BookStyle.fit(g,title,12,8,202,14,0x382c25,true,false);var v=menu.view;if(v==null)return;
        switch(Connections.Kind.values()[v.kind()]){
            case BRANCH->{line(g,tr("exports"),12,35,93);line(g,tr("partner"),121,35,93);line(g,tr(v.state()),121,55,93);
                var split=v.detail().split("  ",2);line(g,Component.literal(split[0]),120,75,95);if(split.length==2)line(g,Component.literal(split[1]),121,92,93);}
            case CHARTER->{line(g,tr("subject"),12,32,93);line(g,v.state().equals("player")?Component.literal(v.subject()):tr(v.state()),31,50,54);
                line(g,tr("rights"),121,22,93);}
            case LODESTONE->{line(g,tr("ticking_area"),12,39,93);int side=v.radius()*2+1;line(g,tr("chunks",side,side),12,58,93);line(g,tr("radius",v.radius()),121,57,93);}
            case INDEX->{if(!v.sample().isEmpty()){g.renderFakeItem(v.sample(),50,34);line(g,v.sample().getHoverName(),12,53,93);line(g,Component.literal(IndexReading.format(v.amount())+" "+v.detail()),12,68,93);}else line(g,tr("choose"),12,53,93);}
        }
    }
    public void render(GuiGraphics g,int x,int y,float dt){super.render(g,x,y,dt);renderTooltip(g,x,y);}
}