package dev.scriptorium;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
final class BookStyle {
 static void paper(GuiGraphics g,int x,int y,int w,int h){
  int m=x+w/2;g.fill(x,y+2,x+w,y+h,0xff513b32);g.fill(x+2,y,x+w-2,y+h-3,0xff906745);g.fill(x+4,y+3,x+w-4,y+h-6,0xffb89b70);
  g.fill(x+5,y+3,m-1,y+h-8,0xffe4cea2);g.fill(m+1,y+3,x+w-5,y+h-8,0xffeddbb2);g.fill(m-3,y+5,m-1,y+h-9,0xffc7ad80);g.fill(m-1,y+3,m+1,y+h-7,0xffac9064);g.fill(m+1,y+4,m+3,y+h-9,0xffd8bf92);
  g.fill(x+7,y+5,m-4,y+6,0xffefddb7);g.fill(m+4,y+5,x+w-7,y+6,0xfff3e6c7);
 }
 static void fit(GuiGraphics g,Component text,int x,int y,int width,int height,int color,boolean centered,boolean shadow){
  var font=Minecraft.getInstance().font;
  int natural=font.width(text);
  if(natural==0 || width<=0 || height<=0)return;
  float scale=Math.min(1f,Math.min((float)width/(natural+(shadow?1:0)),(float)height/font.lineHeight));
  float left=x+(centered?(width-(natural+(shadow?1:0))*scale)/2f:0f);
  float top=y+(height-font.lineHeight*scale)/2f;
  var pose=g.pose();pose.pushPose();
  pose.translate(left,top,0);pose.scale(scale,scale,1);
  g.drawString(font,text,0,0,color,shadow);
  pose.popPose();
 }
 static class Tab extends Button{
  final int color;Tab(int x,int y,int w,String label,int color,OnPress action){this(x,y,w,Component.literal(label),color,action);}
  Tab(int x,int y,int w,Component label,int color,OnPress action){super(x,Math.max(1,y),w,14,label,action,DEFAULT_NARRATION);this.color=color;setTooltip(Tooltip.create(label));}
  protected void renderWidget(GuiGraphics g,int mx,int my,float t){int x=getX(),y=getY(),w=getWidth();g.fill(x,y,x+w,y+10,0xff493a30);g.fill(x+1,y+1,x+w-1,y+10,color);g.fill(x+1,y+10,x+w/2-1,y+12,color);g.fill(x+w/2+1,y+10,x+w-1,y+12,color);g.fill(x+1,y+1,x+w-1,y+2,isHoveredOrFocused()?0xffffdda0:0xffceb487);fit(g,getMessage(),x+2,y+2,w-4,9,active?0xfffff1d2:0xffe4cba0,true,true);}
 }
}
