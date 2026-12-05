package dev.scriptorium;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
final class EndlessItemVolume extends StorageVolume{
    final Item source;
    EndlessItemVolume(Item source){super(new Properties().stacksTo(1),3);this.source=source;}
    @Override ItemStack blank(){return new ItemStack(Volumes.at("item",3));}
    @Override public Component getName(ItemStack s){return Component.translatable(getDescriptionId());}
    @Override public void appendHoverText(ItemStack s,TooltipContext c,List<Component> t,TooltipFlag f){t.add(Component.literal(Volumes.endless()?"∞":"Disabled in server config"));}
}
