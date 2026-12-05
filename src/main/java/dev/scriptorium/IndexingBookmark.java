package dev.scriptorium;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;

final class IndexingBookmark extends Item {
    IndexingBookmark() { super(new Properties().stacksTo(1)); }
    static int policy(ItemStack s) { return s.getOrDefault(Archivist.POLICY.get(),0); }
    static int priority(ItemStack s) { return switch(policy(s)&3) { case 1 -> 1; case 2 -> -1; default -> 0; }; }
    static int routingRank(ItemStack s) { return 2*priority(s)+(reserved(s)?1:0); }
    static boolean reserved(ItemStack s) { return (policy(s)&4)!=0; }
    static ItemStack filter(ItemStack s) { var key=s.get(Archivist.FILTER.get());return key==null?ItemStack.EMPTY:key.sample(); }
    static boolean accepts(ItemStack book,ItemStack stack) {
        var filter=filter(book);
        if(!filter.isEmpty()) return ItemStack.isSameItemSameComponents(filter,stack);
        return !reserved(book);
    }
    static boolean acceptsFluid(ItemStack book,FluidStack fluid) {
        var sample=filter(book);
        if(sample.isEmpty()) return !reserved(book);
        return FluidUtil.getFluidContained(sample).filter(f->FluidStack.isSameFluidSameComponents(f,fluid)).isPresent();
    }
    static void apply(ItemStack bookmark,ItemStack volume) {
        var sample=filter(bookmark);
        if(sample.isEmpty()) volume.remove(Archivist.FILTER.get());
        else volume.set(Archivist.FILTER.get(),new ItemKey(sample));
        if(policy(bookmark)==0) volume.remove(Archivist.POLICY.get());
        else volume.set(Archivist.POLICY.get(),policy(bookmark));
    }
    static Component settings(ItemStack s) {
        String priority=switch(priority(s)){case 1->"high";case -1->"low";default->"normal";};
        var filter=filter(s);
        return Component.translatable("index.scriptorium.settings",Component.translatable("index.scriptorium."+priority),
            Component.translatable(reserved(s)?"index.scriptorium.reserved":"index.scriptorium.open"),
            filter.isEmpty()?Component.translatable("index.scriptorium.none"):filter.getHoverName());
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player p,InteractionHand hand) {
        var mark=p.getItemInHand(hand);var sample=p.getItemInHand(hand==InteractionHand.MAIN_HAND?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND);
        if(!level.isClientSide()) {
            if(p.isShiftKeyDown() && !sample.isEmpty()) mark.remove(Archivist.FILTER.get());
            else if(p.isShiftKeyDown()) mark.set(Archivist.POLICY.get(),policy(mark)^4);
            else if(!sample.isEmpty()) {
                if(StorageVolume.canFile(sample)) mark.set(Archivist.FILTER.get(),new ItemKey(sample));
            } else mark.set(Archivist.POLICY.get(),(policy(mark)&4)|(((policy(mark)&3)+1)%3));
            p.displayClientMessage(settings(mark),true);
        }
        return InteractionResultHolder.sidedSuccess(mark,level.isClientSide());
    }
    @Override public InteractionResult onItemUseFirst(ItemStack mark,UseOnContext c) {
        var p=c.getPlayer();var level=c.getLevel();var pos=c.getClickedPos();var state=level.getBlockState(pos);
        if(p==null || !(state.getBlock() instanceof ArchiveShelf)) return InteractionResult.PASS;
        int bay=ArchiveShelf.hitSlot(state,new BlockHitResult(c.getClickLocation(),c.getClickedFace(),pos,c.isInside()));
        if(bay<0 || !(level.getBlockEntity(pos) instanceof ShelfEntity shelf) || !(shelf.book(bay).getItem() instanceof Volume)) return InteractionResult.PASS;
        if(!p.mayBuild() || !level.mayInteract(p,pos)) return InteractionResult.FAIL;
        if(!level.isClientSide()) {
            apply(mark,shelf.book(bay));shelf.contentsChanged();
            p.displayClientMessage(settings(shelf.book(bay)),true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
    @Override public void appendHoverText(ItemStack s,TooltipContext c,List<Component> lines,TooltipFlag flag) {
        lines.add(settings(s));
        lines.add(Component.translatable("index.scriptorium.controls"));
        lines.add(Component.translatable("index.scriptorium.controls_sneak"));
    }
}
