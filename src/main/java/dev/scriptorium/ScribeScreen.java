package dev.scriptorium;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
final class ScribeScreen extends AbstractContainerScreen<ScribeMenu>{
 BookNavigation nav;BookStyle.Tab inscribe,mode,byproducts;
 ScribeScreen(ScribeMenu m,Inventory i,Component t){super(m,i,t);imageWidth=232;imageHeight=205;}
 protected void init(){super.init();nav=new BookNavigation(leftPos+4,topPos-5,224,72,menu.containerId,this::addRenderableWidget);
  mode=addRenderableWidget(new BookStyle.Tab(leftPos+134,topPos+14,84,"Machine pattern",0xff54746c,b->press(2)));
  byproducts=addRenderableWidget(new BookStyle.Tab(leftPos+134,topPos+97,84,"Wait for all",0xff54746c,b->press(3)));
  mode.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Switch pattern type and clear the sample grid.")));
  byproducts.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Wait for all listed outputs, or collect secondary outputs only when they appear.")));
  inscribe=addRenderableWidget(new BookStyle.Tab(leftPos+125,topPos+77,62,"Inscribe",0xff74526c,b->press(0)));addRenderableWidget(new BookStyle.Tab(leftPos+18,topPos+98,41,"Clear",0xff846548,b->press(1)));}
 void press(int id){if(minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,id);}
 protected void renderBg(GuiGraphics g,float t,int x,int y){BookStyle.paper(g,leftPos,topPos,232,205);nav.update(menu.flags.get());
  for(var s:menu.slots)CompendiumScreen.slot(g,leftPos+s.x,topPos+s.y);boolean machine=menu.mode.get()==1;byproducts.visible=machine;byproducts.setMessage(Component.literal(menu.optional.get()==1?"Chance byproducts":"Wait for all"));mode.setMessage(Component.literal(machine?"Magic pattern":menu.mode.get()==2?"Crafting pattern":"Machine pattern"));if(machine)for(int i=6;i<9;i++){var s=menu.getSlot(i);g.renderOutline(leftPos+s.x-2,topPos+s.y-2,20,20,0xff54746c);}inscribe.active=menu.paper.getItem(0).is(Bindery.LEAF.get())&&menu.paper.getItem(1).isEmpty()&&!menu.preview.getItem(0).isEmpty();}
 protected void renderLabels(GuiGraphics g,int x,int y){g.drawString(font,"Scribe’s Table",14,15,0x513927,false);BookStyle.fit(g,Component.literal(menu.mode.get()==1?"Inputs (top two rows)":menu.mode.get()==2?"Gear (1) / enchanted sample (7)":"Recipe samples"),15,29,96,10,0x705338,false,false);if(menu.mode.get()==1)BookStyle.fit(g,Component.literal("3 outputs"),63,97,69,10,0x406454,false,false);g.drawString(font,"Blank",106,40,0x705338,false);g.drawString(font,"Pattern",178,40,0x705338,false);g.drawString(font,"Inventory",34,111,0x513927,false);}
 public void render(GuiGraphics g,int mx,int my,float t){super.render(g,mx,my,t);renderTooltip(g,mx,my);}
}
