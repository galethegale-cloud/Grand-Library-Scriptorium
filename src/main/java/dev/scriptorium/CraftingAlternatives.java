package dev.scriptorium;

import java.util.*;
import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;

final class CraftingAlternatives {
    private final LibraryCrafting network;
    private final LibraryCrafting.PatternSource source;
    private final CraftingInput original;
    private final CraftingRecipe recipe;
    private final ArrayList<ItemStack> items;
    CraftingAlternatives(LibraryCrafting network,LibraryCrafting.PatternSource source,CraftingInput in,CraftingRecipe recipe){
        this.network=network;this.source=source;original=in;this.recipe=recipe;items=new ArrayList<>(in.items());
    }
    CraftingInput input(){return CraftingInput.of(original.width(),original.height(),items);}
    boolean choose(int slot,Predicate<ItemKey> use){
        var worker=source.desk().assignedKeeper();
        var sample=items.get(slot);
        if(worker==null||worker.runes.rank(FamiliarRunes.Rune.SUBSTITUTION)==0||!sample.getComponentsPatch().isEmpty())return false;
        for(var candidate:network.alternatives()){
            var replacement=candidate.sample();
            if(replacement.is(sample.getItem())||!replacement.getComponentsPatch().isEmpty())continue;
            items.set(slot,replacement);var trial=input();
            if(recipe.matches(trial,network.index.level) && ItemStack.matches(recipe.assemble(trial,network.index.level.registryAccess()),Patterns.output(source.leaf())) && use.test(candidate))return true;
        }
        items.set(slot,sample);return false;
    }
}