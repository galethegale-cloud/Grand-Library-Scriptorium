package dev.scriptorium;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;
final class CurioBook {
    static ItemStack find(Player p){return CuriosApi.getCuriosInventory(p).flatMap(inv->inv.findFirstCurio(s->s.getItem() instanceof Compendium)).map(SlotResult::stack).orElse(ItemStack.EMPTY);}
}
