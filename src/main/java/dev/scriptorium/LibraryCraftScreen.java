package dev.scriptorium;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
final class LibraryCraftScreen extends AbstractContainerScreen<LibraryCraftMenu>{
 BookNavigation nav;
 LibraryCraftScreen(LibraryCraftMenu m,Inventory i,Component t){super(m,i,t);imageWidth=190;imageHeight=168;}
 protected void init(){super.init();nav=new BookNavigation(leftPos-25,topPos-5,242,71,menu.containerId,this::addRenderableWidget);}
 protected void renderBg(GuiGraphics g,float t,int x,int y){BookStyle.paper(g,leftPos,topPos,imageWidth,imageHeight);nav.update(menu.flags.get());for(var s:menu.slots)CompendiumScreen.slot(g,leftPos+s.x,topPos+s.y);}
 protected void renderLabels(GuiGraphics g,int x,int y){g.drawString(font,title,23,8,0x4e3829,false);g.drawString(font,playerInventoryTitle,8,74,0x4e3829,false);g.drawString(font,"→",98,37,0x7b5737,false);}
 public void render(GuiGraphics g,int mx,int my,float t){super.render(g,mx,my,t);renderTooltip(g,mx,my);}
}
