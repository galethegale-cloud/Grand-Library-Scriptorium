package dev.scriptorium;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;

@EventBusSubscriber(modid=Scriptorium.ID,value=Dist.CLIENT)
public final class LibrarianClient {
    @SubscribeEvent public static void menus(RegisterMenuScreensEvent e){e.register(LibrarianChapter.REGISTER.get(),Screen::new);}
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers e){e.registerEntityRenderer(LibrarianChapter.LIBRARIAN.get(),Renderer::new);}
    static final class Renderer extends MobRenderer<GrandLibrarian,LibrarianModel>{
        private static final ResourceLocation SKIN=Scriptorium.id("textures/entity/grand_librarian.png");
        Renderer(EntityRendererProvider.Context ctx){
            super(ctx,new LibrarianModel(),.93f);
            addLayer(new RenderLayer<GrandLibrarian,LibrarianModel>(this){
                public void render(PoseStack pose,MultiBufferSource buffers,int light,GrandLibrarian mob,float limb,float stride,float partial,float age,float yaw,float pitch){
                    if(mob.isInvisible()||mob.showing().isEmpty())return;
                    pose.pushPose();getParentModel().bookArm.translateAndRotate(pose);pose.translate(0,1.48,-.2);pose.scale(.77f,-.77f,-.77f);
                    ctx.getItemRenderer().renderStatic(mob.showing(),ItemDisplayContext.FIXED,light,OverlayTexture.NO_OVERLAY,pose,buffers,mob.level(),mob.getId());pose.popPose();
                }
            });
        }
        public ResourceLocation getTextureLocation(GrandLibrarian m){return SKIN;}
    }
    static final class Screen extends AbstractContainerScreen<LibrarianMenu>{
        private final BookStyle.Tab[] buttons=new BookStyle.Tab[8];
        Screen(LibrarianMenu m,Inventory i,Component title){super(m,i,title);imageWidth=226;imageHeight=178;}
        BookStyle.Tab button(int id,int x,int y,int w,String key){
            var b=new BookStyle.Tab(leftPos+x,topPos+y,w,LibrarianChapter.tr(key),0xff69506e,a->minecraft.gameMode.handleInventoryButtonClick(menu.containerId,id));
            return addRenderableWidget(b);
        }
        protected void init(){
            super.init();buttons[0]=button(0,11,141,94,"auto_off");buttons[1]=button(1,11,120,94,"supply");buttons[2]=button(2,119,141,96,"dispatch");
            buttons[3]=button(3,119,123,96,"commission");buttons[4]=button(4,121,84,28,"half");buttons[5]=button(5,188,84,26,"twice");
            buttons[6]=button(6,152,84,33,"clear");buttons[7]=button(7,119,105,96,"reserve");controls();
        }
        private void controls(){
            boolean edit=menu.data.get(0)==1&&menu.data.get(15)==1,selected=!menu.preview.getItem(0).isEmpty();
            for(int i=0;i<buttons.length;i++)buttons[i].active=edit&&(i<3||selected);
            buttons[0].setMessage(LibrarianChapter.tr(menu.data.get(1)==1?"auto_on":"auto_off"));
        }
        protected void containerTick(){super.containerTick();controls();}
        protected void renderBg(GuiGraphics g,float dt,int mx,int my){BookStyle.paper(g,leftPos,topPos,imageWidth,imageHeight);}
        void line(GuiGraphics g,Component c,int x,int y,int w){BookStyle.fit(g,c,x,y,w,10,0x46352a,false,false);}
        protected void renderLabels(GuiGraphics g,int mx,int my){
            BookStyle.fit(g,title,8,8,210,12,0x50334b,true,false);
            String[] fields={"shelves","blanks","vacancies","catalogues","queued","unstaffed","idle"};
            for(int i=0;i<fields.length;i++)line(g,LibrarianChapter.tr(fields[i],menu.data.get(2+i)),11,25+13*i,94);
            line(g,LibrarianChapter.tr("watch"),120,24,95);
            var target=menu.preview.getItem(0);line(g,target.isEmpty()?LibrarianChapter.tr("set_hint"):target.getHoverName(),120,55,96);
            line(g,LibrarianChapter.tr("balance",menu.stock(),menu.desired()),120,69,96);
            if(menu.data.get(0)==0)line(g,LibrarianChapter.tr("offline"),12,163,199);
            else if(menu.data.get(15)==0)line(g,LibrarianChapter.tr("restricted"),12,163,199);
        }
        public void render(GuiGraphics g,int x,int y,float dt){super.render(g,x,y,dt);renderTooltip(g,x,y);}
    }
}
