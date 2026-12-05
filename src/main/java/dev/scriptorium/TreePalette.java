package dev.scriptorium;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.feature.configurations.*;
import net.minecraft.world.level.levelgen.placement.*;

/** Estimate the number of trees of each wood from the biome's actual placed-feature graph. */
record TreePalette(Block trunk,Block boards,Block leaves) {
    static final TreePalette DARK=new TreePalette(Blocks.DARK_OAK_LOG,Blocks.DARK_OAK_PLANKS,Blocks.DARK_OAK_LEAVES);
    static final Map<ResourceLocation,TreePalette> extensions=new java.util.concurrent.ConcurrentHashMap<>();
    static TreePalette choose(Holder<Biome> biome,BlockPos pos,RandomSource random){
        return choose(biome.value().getGenerationSettings(),pos,random);
    }
    static TreePalette choose(net.minecraft.world.level.biome.BiomeGenerationSettings settings,BlockPos pos,RandomSource random){
        Map<TreePalette,Double> weights=new LinkedHashMap<>();
        for(var step:settings.features())
            for(var feature:step)count(feature.value(),1,pos,0,weights);
        if(weights.isEmpty())return DARK;
        // Variants can use different bark and foliage while belonging to the same timber family.
        var families=new LinkedHashMap<Block,Double>();
        weights.forEach((p,w)->families.merge(p.boards,w,Double::sum));
        Block family=winner(families,random);
        weights.keySet().removeIf(p->p.boards!=family);
        return winner(weights,random);
    }
    private static <T> T winner(Map<T,Double> scores,RandomSource random){
        double max=Collections.max(scores.values());var winners=new ArrayList<T>();
        scores.forEach((k,w)->{if(Math.abs(w-max)<1e-7*Math.max(1,max))winners.add(k);});
        return winners.get(random.nextInt(winners.size()));
    }
    private static void count(PlacedFeature placed,double multiplier,BlockPos pos,int depth,Map<TreePalette,Double> weights){
        if(depth>20||multiplier<=0)return;
        var feature=placed.feature().value();var config=feature.config();
        var extension=placed.feature().unwrapKey().map(k->extensions.get(k.location())).orElse(null);
        List<net.minecraft.world.level.levelgen.feature.ConfiguredFeature<?,?>> nested=List.of();
        boolean tree=config instanceof TreeConfiguration;
        if(!tree&&extension==null&&!(config instanceof RandomFeatureConfiguration||config instanceof SimpleRandomFeatureConfiguration||config instanceof RandomBooleanFeatureConfiguration)){
            nested=config.getFeatures().filter(child->child.config() instanceof TreeConfiguration).distinct().limit(64).toList();
            if(nested.isEmpty())return;
        }
        for(var modifier:placed.placement()){
            if(modifier instanceof CountPlacement || modifier instanceof RarityFilter || modifier instanceof NoiseBasedCountPlacement || modifier instanceof NoiseThresholdCountPlacement){
                var json=PlacementModifier.CODEC.encodeStart(JsonOps.INSTANCE,modifier).result().orElse(null);
                if(json==null||!json.isJsonObject())continue;
                var data=json.getAsJsonObject();
                if(data.has("chance"))multiplier/=Math.max(1,data.get("chance").getAsDouble());
                else if(data.has("count"))multiplier*=mean(data.get("count"));
                else if(data.has("below_noise")&&data.has("above_noise")){
                    double noise=Biome.BIOME_INFO_NOISE.getValue(pos.getX()/200.0,pos.getZ()/200.0,false);
                    multiplier*=Math.max(0,data.get(noise<data.get("noise_level").getAsDouble()?"below_noise":"above_noise").getAsDouble());
                }
                else if(data.has("noise_to_count_ratio")){
                    double scale=data.get("noise_factor").getAsDouble(),offset=data.has("noise_offset")?data.get("noise_offset").getAsDouble():0;
                    double noise=Biome.BIOME_INFO_NOISE.getValue(pos.getX()/scale,pos.getZ()/scale,false);
                    multiplier*=Math.max(0,Math.ceil((noise+offset)*data.get("noise_to_count_ratio").getAsDouble()));
                }
            }
        }
        if(multiplier<=0)return;
        if(extension!=null){weights.merge(extension,multiplier,Double::sum);return;}
        if(!nested.isEmpty()){
            for(var child:nested)count(new PlacedFeature(Holder.direct(child),List.of()),multiplier/nested.size(),pos,depth+1,weights);
            return;
        }
        if(config instanceof TreeConfiguration treeConfig){
            var sampler=RandomSource.create(pos.asLong());
            for(int i=0;i<32;i++){
                var log=treeConfig.trunkProvider.getState(sampler,pos).getBlock();
                var foliage=treeConfig.foliageProvider.getState(sampler,pos).getBlock();
                var palette=new TreePalette(log,boards(log),foliage);
                weights.merge(palette,multiplier/32,Double::sum);
            }
        }else if(config instanceof RandomFeatureConfiguration selector){
            double left=multiplier;
            for(var choice:selector.features){
                count(choice.feature.value(),left*choice.chance,pos,depth+1,weights);left*=1-choice.chance;
            }
            count(selector.defaultFeature.value(),left,pos,depth+1,weights);
        }else if(config instanceof SimpleRandomFeatureConfiguration selector){
            for(var choice:selector.features)count(choice.value(),multiplier/selector.features.size(),pos,depth+1,weights);
        }else if(config instanceof RandomBooleanFeatureConfiguration selector){
            count(selector.featureTrue.value(),multiplier/2,pos,depth+1,weights);
            count(selector.featureFalse.value(),multiplier/2,pos,depth+1,weights);
        }
    }
    private static double mean(JsonElement provider){
        if(provider.isJsonPrimitive())return Math.max(0,provider.getAsDouble());
        if(!provider.isJsonObject())return 1;
        var root=provider.getAsJsonObject();var v=root.has("value")?root.get("value"):provider;
        if(v.isJsonPrimitive())return mean(v);
        var o=v.getAsJsonObject();
        if(o.has("distribution")){
            double weighted=0,sum=0;for(var entry:o.getAsJsonArray("distribution")){
                var row=entry.getAsJsonObject();double w=row.get("weight").getAsDouble();sum+=w;weighted+=w*mean(row.get("data"));
            }return sum>0?weighted/sum:0;
        }
        if(o.has("min_inclusive")&&o.has("max_inclusive"))return (o.get("min_inclusive").getAsDouble()+o.get("max_inclusive").getAsDouble())/2;
        return 1;
    }
    static Block boards(Block log){
        var id=BuiltInRegistries.BLOCK.getKey(log);String species=id.getPath().replaceFirst("^stripped_","").replaceFirst("_(log|wood|stem|hyphae|trunk)$","");
        for(String candidate:List.of(species+"_planks",species.replaceFirst("^(red|blue|green|purple)_","")+"_planks","planks/"+species)){
            var name=ResourceLocation.fromNamespaceAndPath(id.getNamespace(),candidate);
            var found=BuiltInRegistries.BLOCK.getOptional(name);if(found.isPresent())return found.get();
        }return log;
    }
    void save(CompoundTag tag){
        tag.putString("Timber",BuiltInRegistries.BLOCK.getKey(trunk).toString());
        tag.putString("Boards",BuiltInRegistries.BLOCK.getKey(boards).toString());
        tag.putString("Leaves",BuiltInRegistries.BLOCK.getKey(leaves).toString());
    }
    static TreePalette load(CompoundTag tag){
        return new TreePalette(block(tag,"Timber",DARK.trunk),block(tag,"Boards",DARK.boards),block(tag,"Leaves",DARK.leaves));
    }
    private static Block block(CompoundTag tag,String key,Block fallback){
        var id=ResourceLocation.tryParse(tag.getString(key));return id==null?fallback:BuiltInRegistries.BLOCK.getOptional(id).orElse(fallback);
    }
}
