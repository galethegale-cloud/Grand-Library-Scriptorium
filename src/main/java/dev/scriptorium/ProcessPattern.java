package dev.scriptorium;

import java.util.*;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/** Six counted inputs and three counted outputs. Slot nine is also the ordinary order-book icon. */
final class ProcessPattern {
    static final int INPUTS = 6, OUTPUTS = 3;
    static boolean is(ItemStack leaf) {
        return leaf.is(Bindery.LEAF.get()) && Atlases.tag(leaf).getBoolean("Processing");
    }
    static boolean blank(ItemStack leaf) {
        return leaf.is(Bindery.LEAF.get()) && !is(leaf) && !ArcanePattern.is(leaf) && !Atlases.tag(leaf).contains("Recipe");
    }
    static boolean fits(ItemStack leaf, boolean processor) {
        return !Patterns.output(leaf).isEmpty() && (processor ? is(leaf) : leaf.is(Bindery.LEAF.get()) && Atlases.tag(leaf).contains("Recipe") && !is(leaf));
    }
    static List<ItemStack> stacks(ItemStack leaf, boolean outputs) {
        var contents=leaf.getOrDefault(DataComponents.CONTAINER,ItemContainerContents.EMPTY);
        int from=outputs?9:0, end=Math.min(contents.getSlots(),from+(outputs?OUTPUTS:INPUTS));
        var result=new ArrayList<ItemStack>();
        for(int i=from;i<end;i++) {
            var stack=contents.getStackInSlot(i);
            if(!stack.isEmpty()) result.add(stack.copy());
        }
        return result;
    }
    static List<ItemStack> requiredOutputs(ItemStack leaf) {
        var outputs=stacks(leaf,true);
        return Atlases.tag(leaf).getBoolean("OptionalByproducts") && !outputs.isEmpty()?List.of(outputs.getFirst()):outputs;
    }
    static boolean write(ItemStack leaf, List<ItemStack> samples) {
        if(!blank(leaf) || samples.size()!=INPUTS+OUTPUTS || samples.get(INPUTS).isEmpty() ||
                samples.subList(0,INPUTS).stream().allMatch(ItemStack::isEmpty)) return false;
        var contents=NonNullList.withSize(9+OUTPUTS,ItemStack.EMPTY);
        for(int i=0;i<samples.size();i++) {
            var s=samples.get(i);
            if(s.getCount()>s.getMaxStackSize() || s.is(Bindery.LEAF.get())) return false;
            contents.set(i<INPUTS?i:9+i-INPUTS,s.copy());
        }
        leaf.set(DataComponents.CONTAINER,ItemContainerContents.fromItems(contents));
        Atlases.edit(leaf,t->t.putBoolean("Processing",true));
        leaf.set(DataComponents.CUSTOM_NAME,Component.literal("Processing: ").append(samples.get(INPUTS).getHoverName()));
        return true;
    }
}
