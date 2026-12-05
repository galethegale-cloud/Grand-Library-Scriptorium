package dev.scriptorium;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;

final class OrderToast implements Toast {
    private static final ResourceLocation PAPER=ResourceLocation.withDefaultNamespace("toast/recipe");
    private static final LinkedHashSet<UUID> displayed=new LinkedHashSet<>();
    final OrderNotices.Complete receipt;
    final Component detail;
    private boolean shown;
    OrderToast(OrderNotices.Complete receipt){
        this.receipt=receipt;
        detail=Component.translatable("toast.scriptorium.order_quantity",receipt.units(),receipt.icon().getHoverName());
    }
    static void receive(OrderNotices.Complete receipt){
        if(displayed.contains(receipt.id())){ack(receipt.id());return;}
        var toasts=Minecraft.getInstance().getToasts();
        if(toasts.getToast(OrderToast.class,receipt.id())==null)toasts.addToast(new OrderToast(receipt));
    }
    private static void ack(UUID id){PacketDistributor.sendToServer(new OrderNotices.Seen(id));}
    public Object getToken(){return receipt.id();}
    public int width(){return Math.min(240,Math.max(160,Minecraft.getInstance().font.width(detail)+34));}
    public Toast.Visibility render(GuiGraphics g,ToastComponent toasts,long elapsed){
        g.blitSprite(PAPER,0,0,width(),height());g.renderFakeItem(receipt.icon(),8,8);
        BookStyle.fit(g,Component.translatable("toast.scriptorium.order_complete"),30,5,width()-38,10,0x51412a,false,false);
        BookStyle.fit(g,detail,30,17,width()-38,10,0x231c15,false,false);
        if(!shown){
            shown=true;displayed.add(receipt.id());if(displayed.size()>1024)displayed.removeFirst();ack(receipt.id());
        }
        return elapsed<5000*toasts.getNotificationDisplayTimeMultiplier()?Toast.Visibility.SHOW:Toast.Visibility.HIDE;
    }
}
