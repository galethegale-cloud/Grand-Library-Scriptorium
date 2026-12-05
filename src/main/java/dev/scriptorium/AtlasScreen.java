package dev.scriptorium;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.MapItem;
final class AtlasScreen extends AbstractContainerScreen<AtlasMenu>{
    net.minecraft.world.item.ItemStack mapAt(double x,double y){if(menu.state.get(2)!=0||y<topPos+24||y>=topPos+125)return net.minecraft.world.item.ItemStack.EMPTY;
        for(int i=0;i<2;i++)if(x>=leftPos+8+i*110&&x<leftPos+108+i*110)return menu.visible.getItem(i);return net.minecraft.world.item.ItemStack.EMPTY;}
    private Button prev,next,mark,travel,leftMap,rightMap;BookNavigation nav;
    AtlasScreen(AtlasMenu m,Inventory inv,Component title){super(m,inv,title);imageWidth=230;imageHeight=252;}
    private Button button(int x,int w,String label,int action){return addRenderableWidget(Button.builder(Component.literal(label),b->{if(minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,action);}).bounds(leftPos+x,topPos+140,w,16).build());}
    protected void init(){super.init();nav=new BookNavigation(leftPos+2,topPos-5,226,73,menu.containerId,this::addRenderableWidget);prev=button(9,20,"<",0);next=button(201,20,">",1);mark=button(45,64,"Mark here",2);travel=button(119,60,"Travel",3);leftMap=button(38,67,"Take left",4);rightMap=button(126,67,"Take right",5);}
    protected void renderBg(GuiGraphics g,float t,int mx,int my){
        int x=leftPos,y=topPos;BookStyle.paper(g,x,y,230,imageHeight);
        nav.update(menu.state.get(3));if(menu.state.get(4)==0)for(var tab:nav.tabs)tab.visible=false;
        for(int j=2;j<menu.slots.size();j++){var s=menu.getSlot(j);CompendiumScreen.slot(g,x+s.x,y+s.y);}
        leftMap.visible=rightMap.visible=menu.state.get(2)==0;leftMap.active=!menu.visible.getItem(0).isEmpty();rightMap.active=!menu.visible.getItem(1).isEmpty();
        prev.active=menu.state.get(0)>0;next.active=menu.state.get(0)+1<menu.state.get(1);travel.visible=mark.visible=menu.state.get(2)==1;travel.active=!menu.visible.getItem(0).isEmpty();
    }
    protected void renderLabels(GuiGraphics g,int mx,int my){
        g.drawString(font,title,9,12,0x4b3528,false);
        if(menu.state.get(2)==1){var s=menu.visible.getItem(0);g.drawWordWrap(font,s.isEmpty()?Component.literal("Mark your present location to begin."):s.getHoverName(),12,55,204,0x4b3528);return;}
        for(int i=0;i<2;i++){var map=menu.visible.getItem(i);var id=map.get(DataComponents.MAP_ID);if(id==null)continue;
            var data=MapItem.getSavedData(map,minecraft.level);if(data==null)continue;
            g.pose().pushPose();g.pose().translate(8+i*110,24,100);g.pose().scale(.78f,.78f,1);minecraft.gameRenderer.getMapRenderer().render(g.pose(),g.bufferSource(),id,data,true,15728880);g.flush();g.pose().popPose();}
        g.drawCenteredString(font,(menu.state.get(0)+1)+" / "+Math.max(1,menu.state.get(1)),114,144,0xff514136);
    }
    public void render(GuiGraphics g,int x,int y,float t){super.render(g,x,y,t);}
}
