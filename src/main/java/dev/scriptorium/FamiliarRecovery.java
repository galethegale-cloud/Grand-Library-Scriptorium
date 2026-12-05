package dev.scriptorium;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.saveddata.SavedData;

final class FamiliarRecovery extends SavedData {
    static final Supplier<Item> WAND = NewContent.item("recovery_wand", Wand::new);
    static final Supplier<Portable> WORM = Scriptorium.ITEMS.register("bound_bookworm", () -> new Portable(Bindery.WORM));
    static final Supplier<Portable> KEEPER = Scriptorium.ITEMS.register("bound_book_keeper", () -> new Portable(Bindery.KEEPER));
    static final Supplier<Portable> SCRIBE = Scriptorium.ITEMS.register("bound_arcane_scribe", () -> new Portable(Arcana.SCRIBE));
    private static final Factory<FamiliarRecovery> FACTORY = new Factory<>(FamiliarRecovery::new,FamiliarRecovery::load);
    private final Map<UUID,CompoundTag> held = new HashMap<>();

    static void init() {}
    static FamiliarRecovery get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY,"scriptorium_familiars");
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider registries) {
        var list = new ListTag();
        held.forEach((id,data)->{var entry=new CompoundTag();entry.putUUID("Ticket",id);entry.put("Mob",data);list.add(entry);});
        tag.put("Familiars",list);
        return tag;
    }
    private static FamiliarRecovery load(CompoundTag tag,HolderLookup.Provider registries) {
        var book=new FamiliarRecovery();
        for(var value:tag.getList("Familiars",Tag.TAG_COMPOUND)) {
            var entry=(CompoundTag)value;
            if(entry.hasUUID("Ticket")) book.held.put(entry.getUUID("Ticket"),entry.getCompound("Mob"));
        }
        return book;
    }

    private static final class Wand extends Item {
        Wand(){super(new Item.Properties().stacksTo(1));}
        @Override public void appendHoverText(ItemStack s,TooltipContext context,List<Component> lines,TooltipFlag flag) {
            lines.add(Component.translatable("tooltip.scriptorium.recovery_wand"));
        }
        @Override public InteractionResult interactLivingEntity(ItemStack stack,Player player,LivingEntity target,InteractionHand hand) {
            Portable portable;
            UUID owner;
            if(target instanceof BookWorm worm) {portable=WORM.get();owner=worm.getOwnerUUID();}
            else if(target instanceof BookKeeper keeper) {portable=KEEPER.get();owner=keeper.owner();}
            else if(target instanceof GrandLibrarian librarian) {portable=LibrarianChapter.BOUND.get();owner=librarian.custodian;}
            else if(target instanceof ArcaneScribe scribe) {portable=SCRIBE.get();owner=scribe.owner;}
            else return InteractionResult.PASS;
            if (!(player.level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
            if (!target.isAlive() || !player.mayBuild() || !level.mayInteract(player,target.blockPosition())) return InteractionResult.FAIL;
            if (owner!=null && !owner.equals(player.getUUID())) return refuse(player,"owner");
            if (target.isPassenger() || target.isVehicle() || ((Mob)target).isLeashed()) return refuse(player,"attached");
            int slot=player.getInventory().getFreeSlot();
            if (slot<0) return refuse(player,"full");
            var record=target.saveWithoutId(new CompoundTag());
            record.putString("id",EntityType.getKey(target.getType()).toString());
            record.putUUID("RecoveredBy",player.getUUID());
            UUID ticket=UUID.randomUUID();
            var item=new ItemStack(portable);
            Atlases.edit(item,t->t.putUUID("RecoveryTicket",ticket));
            if(target instanceof FamiliarWorker worker)worker.runes().imprint(item);
            if(target.hasCustomName())item.set(DataComponents.CUSTOM_NAME,target.getCustomName());
            var saved=get(level);
            saved.held.put(ticket,record);
            saved.setDirty();
            player.getInventory().setItem(slot,item);
            target.discard();
            return InteractionResult.CONSUME;
        }
    }

    static final class Portable extends Item {
        private final Supplier<? extends EntityType<? extends Mob>> type;
        Portable(Supplier<? extends EntityType<? extends Mob>> type){super(new Item.Properties().stacksTo(1));this.type=type;}
        @Override public InteractionResult useOn(UseOnContext use) {
            var player=use.getPlayer();
            if(player==null) return InteractionResult.PASS;
            if(!(use.getLevel() instanceof ServerLevel level))return InteractionResult.SUCCESS;
            var clicked=use.getClickedPos();
            var position=level.getBlockState(clicked).getCollisionShape(level,clicked).isEmpty()?clicked:clicked.relative(use.getClickedFace());
            var item=use.getItemInHand();
            if(!level.hasChunkAt(position) || !level.isInWorldBounds(position) || !level.getWorldBorder().isWithinBounds(position)
                || !player.mayBuild() || !level.mayInteract(player,position) || !player.mayUseItemAt(position,use.getClickedFace(),item))return InteractionResult.FAIL;
            var tag=Atlases.tag(item);
            if(!tag.hasUUID("RecoveryTicket"))return refuse(player,"spent");
            var ticket=tag.getUUID("RecoveryTicket");
            var saved=get(level);
            var record=saved.held.get(ticket);
            if(record==null || !EntityType.getKey(type.get()).toString().equals(record.getString("id")))return refuse(player,"spent");
            if(!player.getUUID().equals(record.getUUID("RecoveredBy")))return refuse(player,"owner");
            var mob=type.get().create(level);
            if(mob==null)return InteractionResult.FAIL;
            mob.load(record);
            if(mob instanceof FamiliarWorker worker)worker.runes().restore(item);
            mob.moveTo(position.getX()+.5,position.getY(),position.getZ()+.5,player.getYRot(),0);
            mob.setDeltaMovement(0,0,0);
            mob.fallDistance=0;
            if(!level.noCollision(mob,mob.getBoundingBox()) || !level.addFreshEntity(mob))return refuse(player,"blocked");
            saved.held.remove(ticket);
            saved.setDirty();
            item.shrink(1);
            return InteractionResult.CONSUME;
        }
        @Override public void appendHoverText(ItemStack s,TooltipContext context,List<Component> lines,TooltipFlag flag) {
            lines.add(Component.translatable("tooltip.scriptorium.bound_familiar"));
        }
    }
    private static InteractionResult refuse(Player player,String reason) {
        player.displayClientMessage(Component.translatable("msg.scriptorium.recovery."+reason),true);
        return InteractionResult.FAIL;
    }
}
