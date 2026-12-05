package dev.scriptorium;

import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;

/** Verify an entire mixed chain against one virtual stock balance before dispatching the first real batch. */
final class ManuscriptPlan {
    private final LibraryCrafting network;
    private final Map<ItemKey,Long> stock=new HashMap<>();
    private final Set<ItemKey> path=new HashSet<>();
    private final List<LibraryCrafting.PatternSource> steps=new ArrayList<>();
    private int attempts;
    record Recipe(List<ItemStack> inputs,List<ItemStack> outputs) {}
    ManuscriptPlan(LibraryCrafting network){this.network=network;}
    static Recipe recipe(LibraryCrafting network,LibraryCrafting.PatternSource source) {
        var leaf=source.leaf();
        if(ProcessPattern.is(leaf)) return new Recipe(ProcessPattern.stacks(leaf,false),ProcessPattern.requiredOutputs(leaf));
        var input=Patterns.input(leaf);
        var id=ResourceLocation.tryParse(Atlases.tag(leaf).getString("Recipe"));
        if(input.isEmpty() || id==null) return null;
        var holder=network.index.level.getRecipeManager().byKey(id).orElse(null);
        if(holder==null || !(holder.value() instanceof CraftingRecipe r) || !r.matches(input,network.index.level))return null;
        var result=r.assemble(input,network.index.level.registryAccess());
        if(result.isEmpty() || !ItemStack.matches(result,Patterns.output(leaf)))return null;
        var outputs=new ArrayList<ItemStack>(); outputs.add(result);
        for(var left:r.getRemainingItems(input)) if(!left.isEmpty()) outputs.add(left);
        return new Recipe(input.items().stream().filter(s->!s.isEmpty()).toList(),outputs);
    }
    private long balance(ItemKey k){return stock.computeIfAbsent(k,key->network.index.available(key,Connections.CRAFT));}
    List<LibraryCrafting.PatternSource> plan(ItemKey key,BinderyEntity root) {
        return craft(key,root)?List.copyOf(steps):List.of();
    }
    private boolean take(ItemStack stack) {
        var key=new ItemKey(stack);
        while(balance(key)<stack.getCount()) {
            if(network.index.automation().stream().anyMatch(d->d.machine.active() && network.index.sameDestination(d.machine.route,d) && key.equals(new ItemKey(d.machine.product())))) return false;
            if(!craft(key,null)) return false;
        }
        stock.put(key,balance(key)-stack.getCount());
        return true;
    }
    private List<ItemStack> consume(LibraryCrafting.PatternSource option,Recipe recipe,boolean root){
        var reserve=root&&network.usesReserve(option)?new HashMap<>(network.order.reserve.stock):new HashMap<ItemKey,Integer>();
        if(ProcessPattern.is(option.leaf())){
            for(var item:recipe.inputs()){
                int qty=item.getCount()-PatternReserve.debit(reserve,new ItemKey(item),item.getCount());
                if(qty>0&&!take(item.copyWithCount(qty)))return null;
            }return recipe.outputs();
        }
        var input=Patterns.input(option.leaf());
        var id=ResourceLocation.tryParse(Atlases.tag(option.leaf()).getString("Recipe"));
        var rec=(CraftingRecipe)network.index.level.getRecipeManager().byKey(id).orElseThrow().value();
        var grid=new CraftingAlternatives(network,option,input,rec);
        for(int i=0;i<input.items().size();i++){
            var s=input.items().get(i);if(s.isEmpty())continue;var k=new ItemKey(s);
            if(PatternReserve.debit(reserve,k,1)>0)continue;
            if(balance(k)>0){stock.put(k,balance(k)-1);continue;}
            if(grid.choose(i,key->{long n=balance(key);if(n==0)return false;stock.put(key,n-1);return true;}))continue;
            if(!take(s))return null;
        }
        var result=new ArrayList<ItemStack>();result.add(recipe.outputs().getFirst());
        for(var left:rec.getRemainingItems(grid.input()))if(!left.isEmpty())result.add(left);
        return result;
    }
    private boolean craft(ItemKey key,BinderyEntity root) {
        if(++attempts>128 || path.size()>=16 || !path.add(key)) return false;
        try {
            for(var option:network.patterns.getOrDefault(key,List.of())) {
                if(option.desk().filing.active() || root!=null && option.desk()!=root)continue;
                var recipe=recipe(network,option);
                if(recipe==null || recipe.inputs().isEmpty() || recipe.outputs().isEmpty())continue;
                if(ProcessPattern.is(option.leaf()) && !option.desk().machine.ready(network.index,option.leaf()))continue;
                var before=new HashMap<>(stock);
                int mark=steps.size();
                var products=consume(option,recipe,path.size()==1&&key.equals(network.orderKey));
                if(products!=null) {
                    for(var product:products) {
                        var result=new ItemKey(product);long n=balance(result);
                        stock.put(result,n>Long.MAX_VALUE-product.getCount()?Long.MAX_VALUE:n+product.getCount());
                    }
                    steps.add(option); return true;
                }
                stock.clear();stock.putAll(before);steps.subList(mark,steps.size()).clear();
            }
            return false;
        } finally {path.remove(key);}
    }
}
