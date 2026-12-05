package dev.scriptorium;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;

/** All displayed forms draw from one balance in units of the smallest form. */
final class CompactionVolume extends Volume {
    CompactionVolume(int tier) { super(new Properties().stacksTo(1),"compaction",tier); }
    static List<Inscription> forms(ItemStack book) { return book.getOrDefault(Atlases.PAGES.get(),List.of()); }
    static int balance(ItemStack book) { return book.getOrDefault(Volumes.AMOUNT.get(),0); }
    static List<Inscription> available(ItemStack book) {
        var rows=new ArrayList<Inscription>();
        for(var form:forms(book)) if(form.count()>0 && balance(book)>=form.count())
            rows.add(new Inscription(form.item(),balance(book)/form.count()));
        return rows;
    }
    private static ItemStack craft(ServerLevel level,ItemStack sample,int side) {
        var input=CraftingInput.of(side,side,Collections.nCopies(side*side,sample.copyWithCount(1)));
        var recipe=level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,input,level);
        if(recipe.isEmpty()) return ItemStack.EMPTY;
        var r=recipe.get().value();
        if(r.isSpecial() || r.getRemainingItems(input).stream().anyMatch(s->!s.isEmpty())) return ItemStack.EMPTY;
        return r.assemble(input,level.registryAccess());
    }
    static List<Inscription> resolve(ServerLevel level,ItemStack item) {
        if(!StorageVolume.canFile(item) || !item.getComponentsPatch().isEmpty()) return List.of();
        var smallest=item.copyWithCount(1);var seen=new HashSet<ItemKey>();
        while(seen.add(new ItemKey(smallest))) {
            var lower=craft(level,smallest,1);
            int side=lower.getCount()==9?3:lower.getCount()==4?2:0;
            if(side==0 || !lower.getComponentsPatch().isEmpty()) break;
            var roundtrip=craft(level,lower,side);
            if(roundtrip.getCount()!=1 || !ItemStack.isSameItemSameComponents(roundtrip,smallest)) break;
            smallest=lower.copyWithCount(1);
        }
        var chain=new ArrayList<Inscription>();seen.clear();
        int units=1;
        while(seen.add(new ItemKey(smallest))) {
            chain.add(new Inscription(new ItemKey(smallest),units));
            ItemStack next=ItemStack.EMPTY;
            for(int side:new int[]{3,2}) {
                var higher=craft(level,smallest,side);
                if(higher.isEmpty() || higher.getCount()!=1 || !higher.getComponentsPatch().isEmpty() || seen.contains(new ItemKey(higher))) continue;
                var back=craft(level,higher,1);
                if(back.getCount()==side*side && ItemStack.isSameItemSameComponents(back,smallest) && units<=Integer.MAX_VALUE/(side*side)) {
                    next=higher; units*=side*side; break;
                }
            }
            if(next.isEmpty()) break;
            smallest=next;
        }
        return chain.size()>1 && chain.stream().anyMatch(f->ItemStack.isSameItemSameComponents(f.item().sample(),item)) ? List.copyOf(chain) : List.of();
    }
    // Books can move between saves or survive a recipe-pack change. Keep the original base balance.
    static boolean validate(ItemStack book,ServerLevel level) {
        var stored=forms(book);
        if(stored.isEmpty())return false;
        int valid=1;
        while(valid<stored.size()) {
            var lower=stored.get(valid-1);var upper=stored.get(valid);
            int side=(long)lower.count()*9==upper.count()?3:(long)lower.count()*4==upper.count()?2:0;
            if(side==0)break;
            var up=craft(level,lower.item().sample(),side);
            var down=craft(level,upper.item().sample(),1);
            if(up.getCount()!=1 || down.getCount()!=side*side ||
                !ItemStack.isSameItemSameComponents(up,upper.item().sample()) || !ItemStack.isSameItemSameComponents(down,lower.item().sample()))break;
            valid++;
        }
        if(valid==1 && balance(book)==0) {book.remove(Atlases.PAGES.get());return true;}
        if(valid==stored.size())return false;
        book.set(Atlases.PAGES.get(),List.copyOf(stored.subList(0,valid)));
        return true;
    }
    private int capacity(List<Inscription> forms) {
        if(forms.isEmpty()) return 0;
        var dense=forms.getLast();
        return (int)Math.min(Integer.MAX_VALUE,(long)dense.count()*dense.item().sample().getMaxStackSize()*LibraryConfig.value(LibraryConfig.STACKS)*multiple());
    }
    static int insert(ItemStack book,ItemStack input,int max,boolean simulate,ServerLevel level) {
        if(max<=0 || !IndexingBookmark.accepts(book,input)) return 0;
        var forms=forms(book);
        if(forms.isEmpty() && level!=null) forms=resolve(level,input);
        if(forms.size()<2) return 0;
        for(var f:forms) if(ItemStack.isSameItemSameComponents(f.item().sample(),input)) {
            int available=((CompactionVolume)book.getItem()).capacity(forms)-balance(book);
            int n=Math.min(Math.min(input.getCount(),max),Math.max(0,available)/f.count());
            if(n>0 && !simulate) {
                book.set(Atlases.PAGES.get(),forms);
                book.set(Volumes.AMOUNT.get(),balance(book)+n*f.count());
            }
            return n;
        }
        return 0;
    }
    static ItemStack take(ItemStack book,ItemKey key,int max,boolean simulate) {
        for(var f:forms(book)) if(f.item().equals(key)) {
            int n=Math.min(Math.min(max,key.sample().getMaxStackSize()),balance(book)/f.count());
            if(n<=0) break;
            if(!simulate) {
                book.set(Volumes.AMOUNT.get(),balance(book)-n*f.count());
                if(balance(book)==0 && forms(book).size()==1)book.remove(Atlases.PAGES.get());
            }
            return key.sample().copyWithCount(n);
        }
        return ItemStack.EMPTY;
    }
    @Override ItemStack combine(List<ItemStack> inputs,Volume next) {
        List<Inscription> forms=List.of();long sum=0;
        for(var b:inputs) {
            var group=forms(b);
            if(!group.isEmpty() && !forms.isEmpty() && !group.equals(forms)) return ItemStack.EMPTY;
            if(!group.isEmpty()) forms=group;
            sum+=balance(b);
        }
        if(sum>((CompactionVolume)next).capacity(forms)) return ItemStack.EMPTY;
        var result=new ItemStack(next);
        if(!forms.isEmpty()) result.set(Atlases.PAGES.get(),forms);
        if(sum>0) result.set(Volumes.AMOUNT.get(),(int)sum);
        return result;
    }
    @Override public InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level level,Player p,InteractionHand hand) {
        var book=p.getItemInHand(hand);
        if(p.isShiftKeyDown() && balance(book)==0 && !forms(book).isEmpty()) {
            if(!level.isClientSide()) book.remove(Atlases.PAGES.get());
            return InteractionResultHolder.sidedSuccess(book,level.isClientSide());
        }
        return super.use(level,p,hand);
    }
    @Override public void appendHoverText(ItemStack b,TooltipContext c,List<Component> lines,TooltipFlag flag) {
        if(forms(b).isEmpty()) lines.add(Component.translatable("compaction.scriptorium.blank"));
        else {
            lines.add(Component.translatable("compaction.scriptorium.balance",balance(b),capacity(forms(b))));
            for(var f:forms(b)) lines.add(Component.translatable("compaction.scriptorium.form",f.item().sample().getHoverName(),f.count()));
        }
    }
}
