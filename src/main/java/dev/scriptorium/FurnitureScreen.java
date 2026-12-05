package dev.scriptorium;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
final class FurnitureScreen extends AbstractContainerScreen<FurnitureMenu>{
 EditBox number;int selected=-1,displayed=-1;Button save;
 FurnitureScreen(FurnitureMenu m,Inventory i,Component t){super(m,i,t);imageWidth=234;imageHeight=214;}
 void press(int action){if(minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,action);}
 BookStyle.Tab tab(int x,int w,String label,int type){return addRenderableWidget(new BookStyle.Tab(leftPos+x,topPos-3,w,label,0xff70526a,b->press(type)));}
 protected void init(){super.init();switch(menu.role){case 0,5,6->tab(145,68,"Orders",1);case 2,7->{if(menu.role==7)tab(127,90,"Invert threshold",4);number=new EditBox(font,leftPos+150,topPos+83,65,15,Component.literal("Stock target"));number.setMaxLength(7);number.setFilter(s->s.matches("[0-9]{0,7}"));addRenderableWidget(number);
   save=addRenderableWidget(new BookStyle.Tab(leftPos+156,topPos+104,56,"Set target",0xff587460,b->apply()));}case 3->tab(143,76,"Make Gnosis",0);case 4->{tab(8,45,"Attune",0);tab(54,49,"Add fuel",1);tab(104,59,"XP output",3);tab(164,62,"Deactivate",2);}}}
 void apply(){try{int n=Integer.parseInt(number.getValue());if(n>0)PacketDistributor.sendToServer(new RequestAmount(menu.containerId,selected,n));}catch(NumberFormatException ignored){}}
 public boolean keyPressed(int key,int scan,int mods){if((menu.role==2||menu.role==7)&&number.isFocused()&&key!=256){if(key==257||key==335){apply();setFocused(null);}else number.keyPressed(key,scan,mods);return true;}return super.keyPressed(key,scan,mods);}
 protected void renderBg(GuiGraphics g,float t,int x,int y){BookStyle.paper(g,leftPos,topPos,imageWidth,imageHeight);for(var s:menu.slots)CompendiumScreen.slot(g,leftPos+s.x,topPos+s.y);
  if(menu.role==2||menu.role==7){int i=menu.data.get(6),amount=menu.amount(i);if(i!=selected||amount!=displayed){selected=i;displayed=amount;number.setValue(""+Math.max(1,amount));}save.active=!menu.display.getItem(i).isEmpty();var s=menu.getSlot(i);g.renderOutline(leftPos+s.x-2,topPos+s.y-2,20,20,0xffc69a4a);}}
 protected void renderLabels(GuiGraphics g,int mx,int my){int ink=0x503828;g.drawString(font,title,12,15,ink,false);g.drawString(font,"Inventory",35,119,ink,false);
  String line=switch(menu.role){case 0,5->switch(menu.data.get(4)){case 1->"Book Keeper working at this catalogue.";case 2->"Assigned Keeper is away or working elsewhere.";default->"Assign a Book Keeper with the Bookmarker.";};case 6->switch(menu.data.get(0)){case 1->"Sending ingredients";case 2->"Observing the machine";case 3->"Holding output for storage";default->menu.data.get(1)==0?"Machine faces unavailable":"Ready for a machine order";};
  case 7->(menu.data.get(1)==1?"Signal on. ":"Signal off. ")+(menu.data.get(0)==1?"At or above target.":"Below target.");case 1->menu.display.getItem(0).isEmpty()?"All item types are exposed.":"Only this item is exposed for extraction.";case 2->"Select a target. Right-click to clear it.";case 3->"Place gold in the slot. Each sheet costs "+LibraryConfig.value(LibraryConfig.GNOSIS)+" level(s).";default->(menu.data.get(0)==1?"Attuned to you. ":menu.data.get(0)==0?"Unattuned. ":"Attuned to another player. ")+menu.data.get(1)+" / "+menu.data.get(2)+" s";};
  if(menu.role==6) {
    BookStyle.fit(g,Component.literal(line),14,70,206,10,ink,false,false);
    for(int i=0;i<2;i++){int k=40+7*i;String where=(i==0?"In: ":"Out: ")+coord(k)+", "+coord(k+2)+", "+coord(k+4)+" / "+net.minecraft.core.Direction.from3DDataValue(menu.data.get(k+6)).getName();BookStyle.fit(g,Component.literal(where),14,83+12*i,206,10,ink,false,false);}
  } else g.drawWordWrap(font,Component.literal(line),14,menu.role==2||menu.role==7?81:80,menu.role==2||menu.role==7?124:207,ink);
  if(menu.role==2||menu.role==7){g.drawString(font,"Quantity",150,70,ink,false);g.drawString(font,menu.role==2?"16 stock targets":"Watched item",14,27,ink,false);}
  if(menu.role==4)g.drawString(font,menu.data.get(7)==1?"XP output: library first":"XP output: attuned player",14,109,ink,false);
  if(menu.role==4)g.drawString(font,menu.data.get(5)==1?"Free generation":"Fuel: "+menu.data.get(3)+" s",14,99,ink,false);}
 int coord(int i){return (menu.data.get(i)&65535)|(menu.data.get(i+1)<<16);}
 public void render(GuiGraphics g,int mx,int my,float t){super.render(g,mx,my,t);renderTooltip(g,mx,my);}
}
