package dev.scriptorium;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.blaze3d.vertex.PoseStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid=Scriptorium.ID,value=Dist.CLIENT)
public final class BookClient{
    @SubscribeEvent public static void frameOutline(RenderHighlightEvent.Block event){
        var world=Minecraft.getInstance().level;
        if(world==null)return;
        var state=world.getBlockState(event.getTarget().getBlockPos());
        if(state.getBlock() instanceof ArmillaryFrame && state.getValue(ArmillaryFrame.ASSEMBLED))event.setCanceled(true);
    }
    @SubscribeEvent public static void clientSetup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event){
        event.enqueueWork(()->net.minecraft.client.renderer.item.ItemProperties.register(Armaments.SHIELD.get(),
            net.minecraft.resources.ResourceLocation.withDefaultNamespace("blocking"),
            (stack,level,entity,seed)->entity!=null && entity.isUsingItem() && entity.getUseItem()==stack ? 1f : 0f));
        event.enqueueWork(()->{
            net.minecraft.client.renderer.ItemBlockRenderTypes.setRenderLayer(FamiliarChapter.SOURCE.get(),net.minecraft.client.renderer.RenderType.translucent());
            net.minecraft.client.renderer.ItemBlockRenderTypes.setRenderLayer(FamiliarChapter.FLOWING.get(),net.minecraft.client.renderer.RenderType.translucent());
        });
        if(net.neoforged.fml.ModList.get().isLoaded("curios"))event.enqueueWork(()->WornCompendium.register());
    }
    @SubscribeEvent public static void familiarItems(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
        FamiliarItemRenderer.register(event);
        event.registerFluidType(new net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions(){
            public net.minecraft.resources.ResourceLocation getStillTexture(){return net.minecraft.resources.ResourceLocation.withDefaultNamespace("block/water_still");}
            public net.minecraft.resources.ResourceLocation getFlowingTexture(){return net.minecraft.resources.ResourceLocation.withDefaultNamespace("block/water_flow");}
            public int getTintColor(){return 0xdb96e34e;}
        },FamiliarChapter.XP_TYPE.get());
    }
    @SubscribeEvent public static void itemColors(RegisterColorHandlersEvent.Item event){
        event.register(new net.neoforged.neoforge.client.model.DynamicFluidContainerModel.Colors(),FamiliarChapter.BUCKET.get());
    }
    static final KeyMapping OPEN=new KeyMapping("key.scriptorium.compendium",org.lwjgl.glfw.GLFW.GLFW_KEY_B,"key.categories.inventory");
    @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){e.register(OPEN);}
    @SubscribeEvent public static void menus(RegisterMenuScreensEvent e){e.register(Armillaries.MENU.get(),ArmillaryScreen::new);e.register(GrandScriptorium.MENU.get(),GrandScreen::new);e.register(Connections.MENU.get(),ConnectionScreen::new);e.register(FamiliarChapter.MENU.get(),FontScreen::new);e.register(Industrious.MENU.get(),WorkLedgerScreen::new);e.register(Workshop.PATTERN.get(),ScribeScreen::new);e.register(Workshop.CRAFT.get(),LibraryCraftScreen::new);e.register(Workshop.FURNITURE.get(),FurnitureScreen::new);e.register(Bindery.ORDERS.get(),OrderScreen::new);e.register(Atlases.MENU.get(),AtlasScreen::new);e.register(Volumes.MENU.get(),LedgerScreen::new);e.register(NewContent.BAG_MENU.get(),CompendiumScreen::new);e.register(NewContent.CRAFT_MENU.get(),CraftingDeskScreen::new);}
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers e){e.registerEntityRenderer(LostArchive.KEEPER.get(),c->new GuardianRenderer(c,true));e.registerEntityRenderer(LostArchive.WORM.get(),c->new GuardianRenderer(c,false));e.registerBlockEntityRenderer(Arcana.STATIONS.get(),ArcaneWorkRenderer::new);e.registerBlockEntityRenderer(Armillaries.TYPE.get(),ArmillaryRenderer::new);e.registerBlockEntityRenderer(Connections.ENTITY.get(),IndexRenderer::new);e.registerEntityRenderer(Arcana.SCRIBE.get(),ArcaneScribeRenderer::new);e.registerEntityRenderer(Bindery.WORM.get(),WorkerRenderers.Worm::new);e.registerEntityRenderer(Bindery.KEEPER.get(),WorkerRenderers.Keeper::new);e.registerBlockEntityRenderer(NewContent.INLAY_ENTITY.get(),CoverRenderer::new);}
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){while(OPEN.consumeClick())if(Minecraft.getInstance().player!=null)PacketDistributor.sendToServer(new NewPackets.OpenBook());}
    static final class CoverRenderer implements BlockEntityRenderer<InlayEntity>{
        CoverRenderer(BlockEntityRendererProvider.Context c){}
        public void render(InlayEntity b,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
            if(!b.cover.isAir())Minecraft.getInstance().getBlockRenderer().renderSingleBlock(b.cover,pose,buffers,light,overlay);
        }
    }
}
