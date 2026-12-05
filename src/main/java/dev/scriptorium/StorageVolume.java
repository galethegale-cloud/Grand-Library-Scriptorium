package dev.scriptorium;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public class StorageVolume extends Volume {
    public static final int STACKS = 8;

    StorageVolume(Properties properties) { this(properties,0); }
    StorageVolume(Properties properties,int tier){super(properties,"item",tier);}
    @Override ItemStack combine(List<ItemStack> books,Volume next){
        ItemKey key=null;long n=0;for(var b:books){var data=inscription(b);if(data==null)continue;
            if(key!=null && !key.equals(data.item()))return ItemStack.EMPTY;key=data.item();n+=data.count();}
        var result=new ItemStack(next);if(key!=null){if(n>capacity(result,key.sample()))return ItemStack.EMPTY;result.set(Scriptorium.INSCRIPTION.get(),new Inscription(key,(int)n));}return result;
    }

    static Inscription inscription(ItemStack book) {
        if(book.getItem() instanceof EndlessItemVolume e)return Volumes.endless()?new Inscription(new ItemKey(new ItemStack(e.source)),Integer.MAX_VALUE):null;
        return book.get(Scriptorium.INSCRIPTION.get());
    }

    static boolean canFile(ItemStack stack) {
        return !stack.isEmpty() && !(stack.getItem() instanceof StorageVolume) && stack.canFitInsideContainerItems();
    }

    static int capacity(ItemStack sample) { return sample.getMaxStackSize() * LibraryConfig.value(LibraryConfig.STACKS); }

    static int capacity(ItemStack book,ItemStack sample){return capacity(sample)*((Volume)book.getItem()).multiple();}

    /** Returns the accepted count. The caller owns and adjusts its input stack. */
    static int insert(ItemStack book, ItemStack input, int limit, boolean simulate) {
        if (book.getItem() instanceof EndlessItemVolume || !(book.getItem() instanceof StorageVolume) || !canFile(input) || !IndexingBookmark.accepts(book,input) || limit <= 0) return 0;
        Inscription old = inscription(book);
        if (old != null && !ItemStack.isSameItemSameComponents(old.item().sample(), input)) return 0;
        int stored = old == null ? 0 : old.count();
        int accepted = Math.min(Math.min(limit, input.getCount()), Math.max(0, capacity(book,input) - stored));
        if (accepted > 0 && !simulate) {
            ItemKey item = old == null ? new ItemKey(input) : old.item();
            book.set(Scriptorium.INSCRIPTION.get(), new Inscription(item, stored + accepted));
        }
        return accepted;
    }

    static ItemStack extract(ItemStack book, int requested, boolean simulate) {
        Inscription old = inscription(book);
        if (old == null || requested <= 0 || old.count() == 0) return ItemStack.EMPTY;
        ItemStack sample = old.item().sample();
        int taken = Math.min(Math.min(requested, sample.getMaxStackSize()), old.count());
        if (!simulate && !(book.getItem() instanceof EndlessItemVolume)) book.set(Scriptorium.INSCRIPTION.get(), new Inscription(old.item(), old.count() - taken));
        return sample.copyWithCount(taken);
    }

    @Override public net.minecraft.world.InteractionResult onItemUseFirst(ItemStack s,net.minecraft.world.item.context.UseOnContext ctx){
        if(ctx.getPlayer()==null||!ctx.getPlayer().isShiftKeyDown()||!(ctx.getLevel().getBlockState(ctx.getClickedPos()).getBlock() instanceof CatalogueLectern))return net.minecraft.world.InteractionResult.PASS;
        if(ctx.getLevel() instanceof net.minecraft.server.level.ServerLevel l)try(var index=new LibraryIndex(l,ctx.getClickedPos())){if(!index.shelve(s))Bookmarker.message(ctx.getPlayer(),"no_bay");}
        return net.minecraft.world.InteractionResult.sidedSuccess(ctx.getLevel().isClientSide());
    }

    @Override
    public boolean canFitInsideContainerItems() { return false; }

    @Override
    public boolean isFoil(ItemStack stack) { return inscription(stack) != null || super.isFoil(stack); }

    @Override
    public Component getName(ItemStack book) {
        Inscription data = inscription(book);
        return data == null ? super.getName(book) : Component.translatable("item.scriptorium.volume_of", data.item().sample().getHoverName());
    }

    @Override
    public void appendHoverText(ItemStack book, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        Inscription data = inscription(book);
        lines.add(data == null ? Component.translatable("hint.scriptorium.blank",multiple()*LibraryConfig.value(LibraryConfig.STACKS)).withStyle(ChatFormatting.GRAY)
            : Component.translatable("hint.scriptorium.amount", data.count(), capacity(book,data.item().sample())).withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("hint.scriptorium.volume_use").withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Component.translatable("hint.scriptorium.volume_take").withStyle(ChatFormatting.DARK_GRAY));
        if (data != null && data.count() == 0) lines.add(Component.translatable("hint.scriptorium.erase").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack book, ItemStack carried, Slot slot, ClickAction action, Player player, SlotAccess cursor) {
        if (action != ClickAction.SECONDARY || !slot.allowModification(player)) return false;
        if (carried.isEmpty()) {
            ItemStack result = extract(book, Integer.MAX_VALUE, true);
            if (result.isEmpty() || !cursor.set(result)) return false;
            extract(book, result.getCount(), false);
        } else {
            int accepted = insert(book, carried, carried.getCount(), false);
            if (accepted == 0) {
                if (!player.level().isClientSide()) player.displayClientMessage(Component.translatable("hint.scriptorium.volume_refused"), true);
                return true;
            }
            carried.shrink(accepted);
        }
        slot.setChanged();
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack book = player.getItemInHand(hand);
        Inscription data = inscription(book);
        if (player.isShiftKeyDown() && data != null && data.count() == 0) {
            if (!level.isClientSide()) {
                book.remove(Scriptorium.INSCRIPTION.get());
                player.displayClientMessage(Component.translatable("hint.scriptorium.erased"), true);
            }
            return InteractionResultHolder.sidedSuccess(book, level.isClientSide());
        }
        return super.use(level, player, hand);
    }
}
