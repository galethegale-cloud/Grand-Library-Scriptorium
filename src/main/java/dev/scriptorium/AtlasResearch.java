package dev.scriptorium;

import java.util.*;
import com.google.gson.*;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.storage.loot.LootTable;

final class AtlasResearch {
    static List<Item> drops(ItemStack book){
        var list=Atlases.tag(book).getList("Drops",Tag.TAG_STRING);var result=new ArrayList<Item>();
        for(var row:list)BuiltInRegistries.ITEM.getOptional(ResourceLocation.tryParse(row.getAsString())).ifPresent(result::add);
        return result;
    }
    static void message(Player p,String text){p.displayClientMessage(net.minecraft.network.chat.Component.literal(text),true);}
    static boolean mayRecord(Mob mob,Player player){
        if(!mob.isAlive()||mob.isPassenger()||mob.isVehicle())return false;
        if(mob instanceof TamableAnimal pet&&pet.isTame()&&!pet.isOwnedBy(player))return false;
        UUID patron=null;
        if(mob instanceof FamiliarWorker worker)patron=worker.familiarOwner();
        else if(mob instanceof GrandLibrarian librarian)patron=librarian.custodian;
        return patron==null||patron.equals(player.getUUID());
    }
    static void creature(ItemStack book,Player p,LivingEntity entity,ServerLevel l,boolean transport){
        if(!(entity instanceof Mob mob)||!mayRecord(mob,p))return;
        if(!Atlases.tag(book).getString("Subject").isEmpty()){message(p,"This atlas already has a subject.");return;}
        String id=BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString();
        var required=new LinkedHashSet<Item>();
        if(!transport){
            collectTable(l,mob.getLootTable(),required,new HashSet<>());
            if(mob.getType()==EntityType.WITHER)required.add(Items.NETHER_STAR);
            if(mob.getType()==EntityType.WARDEN)required.add(Items.SCULK_CATALYST);
            if(mob instanceof Sheep sheep){
                var wool=BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(sheep.getColor().getName()+"_wool"));
                required.removeIf(i->i.builtInRegistryHolder().is(ItemTags.WOOL));required.add(wool);
            }
            required.remove(Items.AIR);
            if(required.isEmpty()){message(p,"No item drops are registered for this creature.");return;}
            if(!pay(p,required))return;
        }
        var saved=new CompoundTag();if(transport&&!mob.save(saved)){message(p,"This creature cannot be transported.");return;}
        if(transport){saved.remove("Leash");saved.remove("Passengers");}
        String title=(mob instanceof Sheep sheep?sheep.getColor().getName()+" ":"")+mob.getName().getString();
        record(book,id,title,required);if(transport)Atlases.edit(book,t->t.put("Specimen",saved));
        if(mob instanceof Sheep sheep)Atlases.edit(book,t->t.putString("Wool",sheep.getColor().getName()));
        mob.discard();message(p,"Recorded "+title+".");
    }
    static void release(ItemStack book,Player p,ServerLevel level,BlockPos pos){
        var tag=Atlases.tag(book);if(!tag.contains("Specimen")){message(p,"This atlas is empty.");return;}if(!level.mayInteract(p,pos)||!level.getWorldBorder().isWithinBounds(pos)){message(p,"This location does not allow release.");return;}
        var saved=tag.getCompound("Specimen").copy();
        // A transported creature keeps its identity. Never materialize a duplicate.
        if(saved.hasUUID("UUID"))for(var dim:level.getServer().getAllLevels())if(dim.getEntity(saved.getUUID("UUID"))!=null&&!dim.getEntity(saved.getUUID("UUID")).isRemoved()){message(p,"This creature is already present.");return;}
        var ent=EntityType.create(saved,level).orElse(null);if(!(ent instanceof Mob)){message(p,"The recorded creature type is unavailable.");return;}
        ent.moveTo(pos.getX()+0.5,pos.getY(),pos.getZ()+0.5,p.getYRot(),0);
        if(!level.noCollision(ent)){ent.moveTo(pos.getX()+.5,pos.getY()+1,pos.getZ()+.5,p.getYRot(),0);}if(!level.noCollision(ent)||!level.addFreshEntity(ent)){message(p,"There is no room to release this creature. Try a clear space.");return;}
        book.remove(net.minecraft.core.component.DataComponents.CUSTOM_DATA);message(p,"Creature released.");
    }
    static boolean pay(Player p,Collection<Item> items){
        if(p.getAbilities().instabuild)return true;
        var inventory=p.getInventory();Map<Item,ItemStack> payment=new LinkedHashMap<>();List<String> missing=new ArrayList<>();
        for(Item item:items){
            ItemStack found=ItemStack.EMPTY;
            for(int i=0;i<inventory.getContainerSize();i++){var s=inventory.getItem(i);if(s.is(item)){found=s;break;}}
            if(found.isEmpty())missing.add(item.getDescription().getString());else payment.put(item,found);
        }
        if(!missing.isEmpty()){p.sendSystemMessage(net.minecraft.network.chat.Component.literal("Atlas needs one each of: "+String.join(", ",missing)));return false;}
        payment.values().forEach(s->s.shrink(1));inventory.setChanged();return true;
    }
    static void record(ItemStack book,String id,String title,Collection<Item> required){
        var n=new ListTag();for(Item it:required)n.add(StringTag.valueOf(BuiltInRegistries.ITEM.getKey(it).toString()));
        Atlases.edit(book,t->{t.putString("Subject",id);t.putString("Title",title);t.put("Drops",n);});
    }
    static void collectTable(ServerLevel level,ResourceKey<LootTable> key,Set<Item> result,Set<ResourceKey<LootTable>> seen){
        if(!seen.add(key)||seen.size()>512)return;
        var table=level.getServer().reloadableRegistries().getLootTable(key);
        var ops=level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        LootTable.DIRECT_CODEC.encodeStart(ops,table).result().ifPresent(j->walk(level,j,result,seen));
    }
    static void walk(ServerLevel level,JsonElement j,Set<Item> result,Set<ResourceKey<LootTable>> seen){
        if(j.isJsonArray()){for(var entry:j.getAsJsonArray())walk(level,entry,result,seen);return;}if(!j.isJsonObject())return;
        var obj=j.getAsJsonObject();String type=obj.has("type")?obj.get("type").getAsString():"";
        if(obj.has("name")&&obj.get("name").isJsonPrimitive()){
            var location=ResourceLocation.tryParse(obj.get("name").getAsString());
            if(location!=null){if(type.equals("minecraft:item"))BuiltInRegistries.ITEM.getOptional(location).ifPresent(result::add);
                else if(type.equals("minecraft:tag"))BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM,location)).ifPresent(tag->tag.forEach(h->result.add(h.value())));}
        }
        if(type.equals("minecraft:loot_table")&&obj.has("value")){var ref=obj.get("value");if(ref.isJsonPrimitive()){
            var loc=ResourceLocation.tryParse(ref.getAsString());if(loc!=null)collectTable(level,ResourceKey.create(Registries.LOOT_TABLE,loc),result,seen);
        }else walk(level,ref,result,seen);}
        for(String part:List.of("pools","entries","children"))if(obj.has(part))walk(level,obj.get(part),result,seen);
    }
    static void plant(ItemStack book,Player p,ServerLevel l,BlockPos pos){
        var tag=Atlases.tag(book);if(tag.contains("Subject")&&!tag.contains("Sapling")){message(p,"This atlas already has a subject.");return;}
        BlockState state=l.getBlockState(pos);Block block=state.getBlock();var found=new LinkedHashSet<Item>();
        if(tag.contains("Sapling")){
            if(!state.is(BlockTags.LOGS)){message(p,"Use the atlas on the trunk of the grown tree.");return;}
            found.add(block.asItem());found.add(BuiltInRegistries.ITEM.get(ResourceLocation.parse(tag.getString("Sapling"))));
            var open=new ArrayDeque<BlockPos>();var seen=new HashSet<BlockPos>();open.add(pos);seen.add(pos);
            while(!open.isEmpty()&&seen.size()<1400){var at=open.remove();if(!l.hasChunkAt(at))continue;var tree=l.getBlockState(at);
                if(!tree.is(block)&&!tree.is(BlockTags.LEAVES))continue;
                if(tree.is(BlockTags.LEAVES))collectTable(l,tree.getBlock().getLootTable(),found,new HashSet<>());
                for(Direction dir:Direction.values()){var other=at.relative(dir);if(other.distSqr(pos)<=225&&seen.add(other))open.add(other);}
            }
            found.removeIf(i->i==Items.AIR||i instanceof BlockItem bi&&bi.getBlock().defaultBlockState().is(BlockTags.LEAVES));
            String id=tag.getString("Sapling");Atlases.edit(book,t->t.remove("Sapling"));record(book,id,block.getName().getString(),found);message(p,"Tree recorded.");return;
        }
        if(state.is(BlockTags.SAPLINGS)){
            String id=BuiltInRegistries.ITEM.getKey(block.asItem()).toString();Atlases.edit(book,t->t.putString("Sapling",id));message(p,"Now use the atlas on a grown trunk of this tree.");return;
        }
        if(!(block instanceof CropBlock)&&!(block instanceof BonemealableBlock)&&!(block instanceof BushBlock)&&!(block instanceof GrowingPlantBlock)){message(p,"Choose a crop, sapling or growing plant.");return;}
        collectTable(l,block.getLootTable(),found,new HashSet<>());if(block.asItem()!=Items.AIR)found.add(block.asItem());
        if(block instanceof CropBlock crop)for(var s:Block.getDrops(crop.getStateForAge(crop.getMaxAge()),l,pos,null))found.add(s.getItem());
        found.remove(Items.AIR);if(found.isEmpty())return;
        record(book,BuiltInRegistries.BLOCK.getKey(block).toString(),block.getName().getString(),found);message(p,"Plant recorded.");
    }
    static boolean tick(ItemStack book,ServerLevel level){
        var tag=Atlases.tag(book);if(!tag.contains("Subject"))return false;
        int interval=LibraryConfig.value(((Volume)book.getItem()).kind.equals("seed")?LibraryConfig.SEED_RATE:LibraryConfig.CREATURE_RATE);
        int elapsed=tag.getInt("Elapsed")+20;if(elapsed<interval){Atlases.edit(book,t->t.putInt("Elapsed",elapsed));return true;}
        var list=drops(book);if(list.isEmpty())return false;
        Atlases.edit(book,t->t.putInt("Elapsed",0));Atlases.add(book,new ItemStack(list.get(level.random.nextInt(list.size()))),1,((AtlasVolume)book.getItem()).capacity(),false);return true;
    }
}
