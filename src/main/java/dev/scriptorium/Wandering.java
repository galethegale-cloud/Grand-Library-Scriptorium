package dev.scriptorium;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

final class Wandering {
    enum Kind {
        REPLENISHMENT, COLLECTION, RETURN, CONSTRUCTION, MENDING, EQUIPMENT, APPRAISAL, ADMINISTRATION, CLASSIFICATION;
        String id(){return name().toLowerCase(Locale.ROOT);}
        int wing(){return 9+ordinal();}
        static Kind of(int wing){int i=wing-9;return i<0||i>=values().length?null:values()[i];}
        static Kind item(ItemStack s){
            if(s.isEmpty())return null;
            return s.getItem() instanceof Page p?p.kind:null;
        }
    }
    static final class Page extends Item {
        final Kind kind;
        Page(Kind kind){super(new Properties().stacksTo(1));this.kind=kind;}
        public void appendHoverText(ItemStack s,TooltipContext c,List<Component> lines,TooltipFlag flag){lines.add(tr(kind.id()+".hint"));}
    }
    static void init(){
        for(var k:Kind.values())NewContent.CHAPTERS.put(k.id(),NewContent.item("chapter_of_"+k.id(),()->new Page(k)));
        NeoForge.EVENT_BUS.addListener(Wandering::tick);
        NeoForge.EVENT_BUS.addListener(Wandering::preparePlacement);
        NeoForge.EVENT_BUS.addListener(Wandering::confirmPlacement);
    }
    static Component tr(String key,Object...args){return Component.translatable("wander.scriptorium."+key,args);}
    static void tell(Player p,String key){p.displayClientMessage(tr(key),true);}
    static ItemStack page(ItemStack bag,Kind kind){
        if(!(bag.getItem() instanceof Compendium))return ItemStack.EMPTY;
        var data=bag.getOrDefault(DataComponents.CONTAINER,ItemContainerContents.EMPTY);
        for(int i=Compendium.CHAPTER_START;i<data.getSlots();i++){
            var s=data.getStackInSlot(i);if(Kind.item(s)==kind)return s;
        }
        return ItemStack.EMPTY;
    }
    static boolean any(ItemStack bag){
        var data=bag.getOrDefault(DataComponents.CONTAINER,ItemContainerContents.EMPTY);
        for(int i=Compendium.CHAPTER_START;i<data.getSlots();i++)if(Kind.item(data.getStackInSlot(i))!=null)return true;
        return false;
    }
    static boolean enabled(ItemStack chapter){return !chapter.isEmpty()&&Atlases.tag(chapter).getBoolean("Active");}
    static ItemStack sample(ItemStack chapter,String key,HolderLookup.Provider regs){return ItemStack.parseOptional(regs,Atlases.tag(chapter).getCompound(key));}
    static int selection(ItemStack chapter,int limit){return Math.clamp(Atlases.tag(chapter).getInt("Selection"),0,limit-1);}
    static boolean remember(ItemStack chapter,String key,ItemStack s,Player p){
        if(s.getItem() instanceof Compendium||s.getItem() instanceof Page)return false;
        Atlases.edit(chapter,t->{if(s.isEmpty())t.remove(key);else t.put(key,s.save(p.registryAccess()));});return true;
    }
    static int fillSlot(LibraryIndex lib,Player p,ItemStack bag,int slot,ItemStack wanted){
        if(wanted.isEmpty()||wanted.getItem() instanceof Compendium||wanted.getItem() instanceof Page)return 0;
        var current=p.getInventory().getItem(slot);
        if(!current.isEmpty()&&!ItemStack.isSameItemSameComponents(current,wanted))return 0;
        int qty=Math.min(wanted.getCount(),wanted.getMaxStackSize())-current.getCount();if(qty<=0)return 0;
        var taken=lib.withdraw(new ItemKey(wanted),Wireless.affordable(bag,p,qty));
        if(taken.isEmpty())return 0;
        int n=taken.getCount();if(current.isEmpty())p.getInventory().setItem(slot,taken);else current.grow(n);
        Wireless.charge(bag,p,n);p.getInventory().setChanged();return n;
    }
    static int restock(LibraryIndex lib,Player p,ItemStack bag,ItemStack chapter){
        int moved=0;for(int i=0;i<9;i++)moved+=fillSlot(lib,p,bag,i,sample(chapter,"Slot"+i,p.registryAccess()));return moved;
    }
    static int collect(LibraryIndex lib,Player p,ItemStack bag){
        int moved=0;
        for(var drop:p.level().getEntitiesOfClass(ItemEntity.class,p.getBoundingBox().inflate(4),e->e.isAlive()&&!e.hasPickUpDelay()&&(e.getTarget()==null||e.getTarget().equals(p.getUUID())))){
            var stack=drop.getItem();if(stack.getItem() instanceof Compendium)continue;
            int limit=Wireless.affordable(bag,p,Math.min(64-moved,stack.getCount()));if(limit<=0)break;
            int accepted=lib.fileRetained(stack.copyWithCount(limit));
            if(accepted<=0)continue;
            var rest=stack.copyWithCount(stack.getCount()-accepted);p.take(drop,accepted);
            if(rest.isEmpty())drop.discard();else drop.setItem(rest);
            Wireless.charge(bag,p,accepted);moved+=accepted;if(moved>=64)break;
        }
        return moved;
    }
    private record PlannedUse(ItemStack bag,int slot,ItemStack before,long tick){}
    private static final Map<Player,PlannedUse> INTENTS=new WeakHashMap<>();
    private static final Map<Player,PlannedUse> PLACEMENTS=new WeakHashMap<>();
    private static void preparePlacement(PlayerInteractEvent.RightClickBlock event){
        var p=event.getEntity();var stack=event.getItemStack();if(!(p instanceof ServerPlayer)||!(stack.getItem() instanceof BlockItem)||p.isCreative())return;
        var bag=Compendium.find(p);if(!enabled(page(bag,Kind.CONSTRUCTION)))return;
        int slot=event.getHand()==InteractionHand.MAIN_HAND?p.getInventory().selected:40;
        INTENTS.put(p,new PlannedUse(bag,slot,stack.copy(),p.level().getGameTime()));
    }
    private static void confirmPlacement(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||e.isCanceled())return;
        var intent=INTENTS.remove(p);
        if(intent!=null&&intent.tick==p.level().getGameTime())PLACEMENTS.putIfAbsent(p,intent);
    }
    private static void tick(PlayerTickEvent.Post e){
        if(!(e.getEntity() instanceof ServerPlayer p)||p.isSpectator()||!p.isAlive())return;
        INTENTS.remove(p);var job=PLACEMENTS.remove(p);
        if(job!=null&&Compendium.carried(p,job.bag)&&enabled(page(job.bag,Kind.CONSTRUCTION))&&p.level().getGameTime()-job.tick<=2){
            var now=p.getInventory().getItem(job.slot);
            if(now.getCount()<job.before.getCount()&&(now.isEmpty()||ItemStack.isSameItemSameComponents(now,job.before)))
                try(var lib=Wireless.utilityIndex(p,job.bag,true)){if(lib!=null)fillSlot(lib,p,job.bag,job.slot,job.before);}
        }
        if(Math.floorMod(p.tickCount,20)!=0)return;
        var bag=Compendium.find(p);if(bag.isEmpty())return;
        var replenish=page(bag,Kind.REPLENISHMENT);boolean stock=enabled(replenish),collect=enabled(page(bag,Kind.COLLECTION));
        if(!stock&&!collect)return;
        try(var lib=Wireless.utilityIndex(p,bag,true)){if(lib==null)return;if(stock)restock(lib,p,bag,replenish);if(collect)collect(lib,p,bag);}
    }
    static boolean repair(LibraryIndex lib,Player p,ItemStack tool){
        if(!tool.isDamaged())return false;lib.refresh();var bank=new ArchiveCollection(lib,Connections.WITHDRAW);
        int xp=(int)Math.min(bank.experience,(tool.getDamageValue()+1L)/2);if(xp<1)return false;
        int debited=xp-bank.debit(xp);tool.setDamageValue(Math.max(0,tool.getDamageValue()-debited*2));p.getInventory().setChanged();return debited>0;
    }
    static boolean goHome(LibraryIndex lib,ServerPlayer p){
        var fee=p.getInventory().items.stream().filter(s->s.is(NewContent.GNOSIS.get())).findFirst().orElse(ItemStack.EMPTY);
        if(fee.isEmpty()&&!p.isCreative()){tell(p,"need_gnosis");return false;}
        var dest=lib.level;
        for(var pos:List.of(lib.origin.north(),lib.origin.east(),lib.origin.south(),lib.origin.west(),lib.origin.above())){
            if(!dest.hasChunkAt(pos)||!dest.getWorldBorder().isWithinBounds(pos)||!dest.getBlockState(pos.below()).isFaceSturdy(dest,pos.below(),Direction.UP)||!dest.getFluidState(pos).isEmpty()||!dest.getFluidState(pos.above()).isEmpty())continue;
            var type=p.getType();
            if(type.isBlockDangerous(dest.getBlockState(pos.below()))||type.isBlockDangerous(dest.getBlockState(pos))||type.isBlockDangerous(dest.getBlockState(pos.above())))continue;
            var bounds=p.getBoundingBox().move(pos.getX()+.5-p.getX(),pos.getY()-p.getY(),pos.getZ()+.5-p.getZ());if(!dest.noCollision(null,bounds))continue;
            p.closeContainer();p.teleportTo(dest,pos.getX()+.5,pos.getY(),pos.getZ()+.5,p.getYRot(),p.getXRot());fee.consume(1,p);return true;
        }
        tell(p,"no_landing");return false;
    }
    private static final List<EquipmentSlot> GEAR=List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET,EquipmentSlot.OFFHAND);
    static boolean swapGear(ItemStack chapter,Player p){
        int profile=selection(chapter,2);var all=NonNullList.withSize(10,ItemStack.EMPTY);
        chapter.getOrDefault(DataComponents.CONTAINER,ItemContainerContents.EMPTY).copyInto(all);
        for(int i=0;i<GEAR.size();i++){
            var slot=GEAR.get(i);var current=p.getItemBySlot(slot);var next=all.get(profile*5+i);
            if(current.getItem() instanceof Compendium||current.getItem() instanceof Page||!next.isEmpty()&&slot!=EquipmentSlot.OFFHAND&&!next.canEquip(slot,p))return false;
            if(slot!=EquipmentSlot.OFFHAND&&!p.isCreative()&&EnchantmentHelper.has(current,EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE))return false;
        }
        for(int i=0;i<GEAR.size();i++){var slot=GEAR.get(i);var old=p.getItemBySlot(slot);p.setItemSlot(slot,all.set(profile*5+i,old));}
        chapter.set(DataComponents.CONTAINER,ItemContainerContents.fromItems(all));p.getInventory().setChanged();return true;
    }
    static String categoryName(ItemStack chapter,int tab){var name=Atlases.tag(chapter).getString("Tab"+tab);return name.isBlank()?Integer.toString(tab+1):name;}
    static Set<ItemKey> members(ItemStack chapter,int tab,Player p){
        var keys=new LinkedHashSet<ItemKey>();for(var raw:Atlases.tag(chapter).getList("Keys"+tab,Tag.TAG_COMPOUND)){
            var s=ItemStack.parseOptional(p.registryAccess(),(CompoundTag)raw);if(!s.isEmpty())keys.add(new ItemKey(s));
        }return keys;
    }
    static boolean mark(ItemStack chapter,ItemStack stack,Player p){
        if(stack.isEmpty()||stack.getItem() instanceof Compendium||stack.getItem() instanceof Page)return false;
        int tab=selection(chapter,4);var keys=members(chapter,tab,p);var key=new ItemKey(stack);
        if(!keys.remove(key)){if(keys.size()>=32)return false;keys.add(key);}
        var rows=new ListTag();for(var k:keys)rows.add(k.sample().copyWithCount(1).save(p.registryAccess()));Atlases.edit(chapter,t->t.put("Keys"+tab,rows));return true;
    }
    static boolean inspect(UseOnContext ctx,ItemStack book){
        if(!(ctx.getLevel() instanceof ServerLevel l)||ctx.getPlayer()==null||!l.mayInteract(ctx.getPlayer(),ctx.getClickedPos()))return false;
        var pos=ctx.getClickedPos();var face=ctx.getClickedFace();
        var items=l.getCapability(Capabilities.ItemHandler.BLOCK,pos,face);var fluids=l.getCapability(Capabilities.FluidHandler.BLOCK,pos,face);var power=l.getCapability(Capabilities.EnergyStorage.BLOCK,pos,face);
        if(items==null&&fluids==null&&power==null)return false;
        long n=0,mB=0;int slots=items==null?0:items.getSlots();
        for(int i=0;i<slots;i++)n+=items.getStackInSlot(i).getCount();
        if(fluids!=null)for(int i=0;i<fluids.getTanks();i++)mB+=fluids.getFluidInTank(i).getAmount();
        ctx.getPlayer().sendSystemMessage(tr("report",l.getBlockState(pos).getBlock().getName(),slots,n,mB,power==null?0:power.getEnergyStored()));
        return true;
    }
    static InteractionResult inspectOrMark(UseOnContext ctx,ItemStack bag){
        var l=ctx.getLevel();var p=ctx.getPlayer();if(p==null||!p.isShiftKeyDown())return InteractionResult.PASS;
        var pos=ctx.getClickedPos();
        if(!page(bag,Kind.ADMINISTRATION).isEmpty()&&l.getBlockEntity(pos) instanceof BinderyEntity desk&&desk.catalogue()){
            if(l instanceof ServerLevel server&&p.mayBuild()&&l.mayInteract(p,pos)&&Connections.allowed(server,pos,p,Connections.EDIT)){
                Atlases.edit(bag,t->t.put("AdminDesk",BranchData.point(Connections.point(server,pos))));
                var tag=Atlases.tag(bag);
                if(tag.hasUUID("AdminKeeper")&&server.getEntity(tag.getUUID("AdminKeeper")) instanceof BookKeeper keeper)
                    keeper.bookmarkDesk(server,desk,p,keeper.assigned(server,pos));
                else tell(p,"marked_desk");
            }return InteractionResult.sidedSuccess(l.isClientSide());
        }
        if(page(bag,Kind.APPRAISAL).isEmpty())return InteractionResult.PASS;
        if(l.isClientSide())return InteractionResult.SUCCESS;
        return inspect(ctx,bag)?InteractionResult.CONSUME:InteractionResult.PASS;
    }
    static boolean managePattern(LibraryIndex lib,Player p,ItemStack book,ItemStack offered,boolean remove){
        var point=BranchData.point(Atlases.tag(book).getCompound("AdminDesk"));
        var level=point==null?null:lib.level.getServer().getLevel(point.dimension());
        lib.refresh();
        if(level==null||!level.hasChunkAt(point.pos())||!(level.getBlockEntity(point.pos()) instanceof BinderyEntity desk)||
            !desk.catalogue()||!lib.permits(desk,Connections.EDIT)||!p.mayBuild()||!level.mayInteract(p,point.pos())){
            tell(p,"desk_hint");return false;
        }
        if(remove){
            for(int i=desk.patterns.size()-1;i>=0;i--){
                var leaf=desk.patterns.get(i);if(leaf.isEmpty())continue;
                var one=leaf.copyWithCount(1);var inv=p.getInventory();
                if(inv.getFreeSlot()<0&&inv.getSlotWithRemainingSpace(one)<0)return false;
                if(!inv.add(one))return false;
                leaf.shrink(1);if(leaf.isEmpty())desk.patterns.set(i,ItemStack.EMPTY);desk.setChanged();return true;
            }
        }else if(!offered.isEmpty()&&desk.accepts(offered)){
            for(int i=0;i<desk.patterns.size();i++)if(desk.patterns.get(i).isEmpty()){
                desk.patterns.set(i,offered.split(1));desk.setChanged();return true;
            }
        }
        return false;
    }
    static void openLedger(ServerPlayer p,ItemStack bag,LibraryIndex lib,boolean jobs){
        p.openMenu(new net.minecraft.world.SimpleMenuProvider((id,inv,who)->{
            var menu=new WorkLedgerMenu(id,inv,new LibraryIndex(lib.level,lib.origin),jobs,true);menu.compendium=bag;return menu;
        },tr(jobs?"jobs":"patterns")));
    }
}
