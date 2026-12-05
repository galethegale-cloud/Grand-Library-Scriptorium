package dev.scriptorium;

import java.util.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.*;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

final class WordDesk extends BlockEntity {
    UUID owner;
    ItemStack sample=ItemStack.EMPTY, tool=ItemStack.EMPTY;
    final List<ItemStack> pending=new ArrayList<>();
    final FluidTank ink=new FluidTank(1000){protected void onContentsChanged(){setChanged();}};
    String species="";
    boolean dropMode;
    private boolean operating;
    WordDesk(BlockPos pos,BlockState state){super(WordsOfCreation.ENTITY.get(),pos,state);}
    WordsOfCreation.Word word(){return ((WordLectern)getBlockState().getBlock()).word;}
    void say(Player p,String name,Object...args){p.displayClientMessage(Component.translatable("word.scriptorium."+name,args),true);}
    void describe(Player p){
        var subject=sample.isEmpty()?Component.translatable("word.scriptorium.any"):sample.getHoverName();
        switch(word()){
            case MANIFESTATION -> say(p,dropMode?"drop_mode":"place_mode",subject);
            case DISSOLUTION -> say(p,"tool",tool.isEmpty()?Component.translatable("word.scriptorium.hand"):tool.getHoverName(),subject);
            default -> say(p,"atlas_filter",species.isEmpty()?Component.translatable("word.scriptorium.any"):Component.literal(species));
        }
    }
    private boolean canEdit(Player p){
        return !p.isSpectator()&&p.mayBuild()&&p.level() instanceof ServerLevel l&&l.mayInteract(p,worldPosition)
            &&(owner==null||owner.equals(p.getUUID())||l.getServer().getPlayerList().isOp(p.getGameProfile()))
            &&Connections.allowed(l,worldPosition,p,Connections.EDIT);
    }
    void configure(Player p,InteractionHand hand){
        if(!canEdit(p)){say(p,"denied");return;}
        ItemStack held=p.getItemInHand(hand);
        if(owner==null)owner=p.getUUID();
        if(held.isEmpty()&&!pending.isEmpty()){
            pending.forEach(s->p.getInventory().placeItemBackInInventory(s));pending.clear();setChanged();say(p,"recovered");return;
        }
        switch(word()){
            case MANIFESTATION -> {
                if(!ink.isEmpty()){
                    if(held.isEmpty()){
                        try(var lib=new LibraryIndex((ServerLevel)level,worldPosition).as(p)){
                            int moved=new NetworkFluids(()->lib).fill(ink.getFluid().copy(),FluidAction.EXECUTE);
                            ink.drain(moved,FluidAction.EXECUTE);
                            if(moved>0){say(p,"returned_fluid",moved);return;}
                        }
                    }else{
                        var fill=FluidUtil.tryFillContainer(held.copyWithCount(1),ink,Integer.MAX_VALUE,p,true);
                        if(fill.isSuccess()){
                            held.shrink(1);
                            if(held.isEmpty())p.setItemInHand(hand,fill.getResult());else p.getInventory().placeItemBackInInventory(fill.getResult());
                            say(p,"recovered");return;
                        }
                    }
                    say(p,"finish_fluid");return;
                }
                if(held.isEmpty())dropMode=!dropMode;else sample=held.copyWithCount(1);
            }
            case DISSOLUTION -> {
                if(held.isEmpty()){
                    if(!tool.isEmpty()){p.setItemInHand(hand,tool);tool=ItemStack.EMPTY;}else sample=ItemStack.EMPTY;
                }else if(held.getItem() instanceof BlockItem)sample=held.copyWithCount(1);
                else if(held.isDamageableItem()){
                    var previous=tool;tool=held.split(1);if(!previous.isEmpty())p.getInventory().placeItemBackInInventory(previous);
                }else {say(p,"tool_hint");return;}
            }
            case BINDING,SUMMONING -> {
                if(held.isEmpty())species="";
                else if(transport(held))species=Atlases.tag(held).getString("Subject");
                else {say(p,"atlas_hint");return;}
            }
        }
        setChanged();describe(p);
    }
    private static boolean transport(ItemStack s){return s.getItem() instanceof AtlasVolume atlas&&atlas.kind.equals("transport");}
    boolean perform(Player user){
        if(operating||!(level instanceof ServerLevel l)||user!=null&&(user.isSpectator()||!user.mayBuild()))return false;
        var facing=getBlockState().getValue(LibraryFurniture.FACING);var target=worldPosition.relative(facing);
        if(owner==null||!l.hasChunkAt(target)||!l.isInWorldBounds(target)||!l.getWorldBorder().isWithinBounds(target))return false;
        UUID actor=user==null?null:user.getUUID();
        var worker=FakePlayerFactory.get(l,new GameProfile(actor==null?owner:actor,"[Scriptorium]"));
        if(!l.mayInteract(worker,target)||user!=null&&!l.mayInteract(user,target))return false;
        operating=true;
        try(var lib=new LibraryIndex(l,worldPosition).identity(actor,false)){
            if(!pending.isEmpty()){flush(lib);return pending.isEmpty();}
            var kind=word();
            int needed=switch(kind){case MANIFESTATION->Connections.WITHDRAW;case DISSOLUTION->Connections.DEPOSIT;default->Connections.WITHDRAW|Connections.DEPOSIT;};
            if(!lib.allows(needed))return false;
            // The surrogate uses a separate inventory. Placing and mining run the usual player hooks.
            worker.moveTo(worldPosition.getX()+.5,worldPosition.getY(),worldPosition.getZ()+.5,facing.toYRot(),0);
            return switch(kind){
                case MANIFESTATION->manifest(l,lib,worker,target,facing);
                case DISSOLUTION->dissolve(l,lib,worker,target);
                case SUMMONING,BINDING->useAtlas(l,lib,worker,target,kind==WordsOfCreation.Word.BINDING);
            };
        }finally{operating=false;}
    }
    private void flush(LibraryIndex lib){
        for(var it=pending.iterator();it.hasNext();){
            var stack=it.next();stack.shrink(lib.fileRetained(stack));if(stack.isEmpty())it.remove();
        }
        setChanged();
    }
    private boolean manifest(ServerLevel l,LibraryIndex lib,FakePlayer worker,BlockPos target,Direction facing){
        if(sample.isEmpty()||!l.getBlockState(target).isAir())return false;
        var liquid=IndexReading.fluid(sample);
        if(!liquid.isEmpty()&&!dropMode)return writeFluid(l,lib,worker,target,facing,liquid);
        var stack=lib.withdraw(new ItemKey(sample),1);if(stack.isEmpty())return false;
        if(dropMode||!(stack.getItem() instanceof BlockItem)){
            var drop=new ItemEntity(l,target.getX()+.5,target.getY()+.4,target.getZ()+.5,stack.copy());
            drop.setDeltaMovement(0,0,0);drop.setDefaultPickUpDelay();
            if(l.addFreshEntity(drop))return true;
            pending.add(stack);flush(lib);return false;
        }
        var previous=worker.getMainHandItem();worker.setItemInHand(InteractionHand.MAIN_HAND,stack);
        try{
            var hit=new BlockHitResult(Vec3.atCenterOf(worldPosition).relative(facing,.5),facing,worldPosition,false);
            return stack.useOn(new UseOnContext(worker,InteractionHand.MAIN_HAND,hit)).consumesAction();
        }finally{
            var left=worker.getMainHandItem();worker.setItemInHand(InteractionHand.MAIN_HAND,previous);
            if(!left.isEmpty()){pending.add(left);flush(lib);}
        }
    }
    private boolean writeFluid(ServerLevel l,LibraryIndex lib,FakePlayer worker,BlockPos target,Direction facing,FluidStack liquid){
        if(!liquid.getFluidType().canBePlacedInLevel(l,target,liquid))return false;
        if(!ink.isEmpty()&&!FluidStack.isSameFluidSameComponents(ink.getFluid(),liquid))return false;
        var network=new NetworkFluids(()->lib);int missing=1000-ink.getFluidAmount();
        if(missing>0){
            var want=liquid.copyWithAmount(missing);
            if(network.drain(want,FluidAction.SIMULATE).getAmount()!=missing)return false;
            ink.fill(network.drain(want,FluidAction.EXECUTE),FluidAction.EXECUTE);
        }
        if(ink.getFluidAmount()!=1000)return false;
        var held=ink.getFluid().copy();var snapshot=BlockSnapshot.create(l.dimension(),l,target);
        if(!FluidUtil.tryPlaceFluid(worker,l,InteractionHand.MAIN_HAND,target,ink,held))return false;
        if(EventHooks.onBlockPlace(worker,snapshot,facing)){
            snapshot.restore();ink.setFluid(held);setChanged();return false;
        }
        setChanged();return true;
    }
    private boolean dissolve(ServerLevel l,LibraryIndex lib,FakePlayer worker,BlockPos target){
        var state=l.getBlockState(target);
        if(state.isAir()||state.getBlock() instanceof LibraryBlock||state.getDestroySpeed(l,target)<0)return false;
        if(!sample.isEmpty()&&sample.getItem()!=state.getBlock().asItem())return false;
        var bounds=new AABB(target).inflate(.2);
        var existing=new HashSet<UUID>();
        for(var drop:l.getEntitiesOfClass(ItemEntity.class,bounds))existing.add(drop.getUUID());
        var previous=worker.getMainHandItem();worker.setItemInHand(InteractionHand.MAIN_HAND,tool);
        try{
            if(!state.canHarvestBlock(l,target,worker)||!worker.gameMode.destroyBlock(target)||l.getBlockState(target).equals(state))return false;
        }finally{tool=worker.getMainHandItem();worker.setItemInHand(InteractionHand.MAIN_HAND,previous);setChanged();}
        for(var drop:l.getEntitiesOfClass(ItemEntity.class,bounds)){
            if(existing.contains(drop.getUUID())||drop.isRemoved()||drop.getItem().isEmpty())continue;
            pending.add(drop.getItem().copy());drop.discard();
        }
        flush(lib);return true;
    }
    private boolean eligible(Mob mob,Player player){
        if(!AtlasResearch.mayRecord(mob,player))return false;
        return species.isEmpty()||BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString().equals(species);
    }
    private boolean useAtlas(ServerLevel l,LibraryIndex lib,FakePlayer worker,BlockPos target,boolean capture){
        Mob specimen=null;
        if(capture){
            specimen=l.getEntitiesOfClass(Mob.class,new AABB(target),m->eligible(m,worker)).stream()
                .min(Comparator.comparingDouble(m->m.distanceToSqr(Vec3.atCenterOf(target)))).orElse(null);
            if(specimen==null||NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(worker,InteractionHand.MAIN_HAND,specimen)).isCanceled())return false;
        }
        for(var shelf:lib.shelvesFor(Connections.DEPOSIT|Connections.WITHDRAW))for(int i=0;i<ShelfEntity.SLOTS;i++){
            var book=shelf.book(i);if(!transport(book))continue;
            var data=Atlases.tag(book);if(data.contains("Specimen")==capture)continue;
            if(capture)AtlasResearch.creature(book,worker,specimen,l,true);
            else {
                if(!species.isEmpty()&&!species.equals(data.getString("Subject")))continue;
                AtlasResearch.release(book,worker,l,target);
            }
            if(Atlases.tag(book).contains("Specimen")==capture){shelf.contentsChanged();return true;}
        }
        return false;
    }
    void dropHeld(ServerLevel l){
        if(!tool.isEmpty()){Containers.dropItemStack(l,worldPosition.getX()+.5,worldPosition.getY()+.5,worldPosition.getZ()+.5,tool);tool=ItemStack.EMPTY;}
        for(var s:pending)Containers.dropItemStack(l,worldPosition.getX()+.5,worldPosition.getY()+.5,worldPosition.getZ()+.5,s);
        pending.clear();
    }
    protected void collectImplicitComponents(DataComponentMap.Builder b){super.collectImplicitComponents(b);if(!ink.isEmpty())b.set(Volumes.FLUID_KEY.get(),SimpleFluidContent.copyOf(ink.getFluid()));}
    protected void applyImplicitComponents(DataComponentInput in){
        super.applyImplicitComponents(in);var f=in.get(Volumes.FLUID_KEY.get());if(f!=null)ink.setFluid(f.copy().copyWithAmount(Math.min(1000,f.copy().getAmount())));
        if(!ink.isEmpty()&&sample.isEmpty()){sample=new ItemStack(Volumes.TYPES.get("fluid").getFirst().get());sample.set(Volumes.FLUID_KEY.get(),SimpleFluidContent.copyOf(ink.getFluid()));}
    }
    protected void saveAdditional(CompoundTag t,HolderLookup.Provider r){
        super.saveAdditional(t,r);if(owner!=null)t.putUUID("Owner",owner);
        if(!sample.isEmpty())t.put("Sample",sample.save(r));if(!tool.isEmpty())t.put("Tool",tool.save(r));
        var queue=new ListTag();for(var s:pending)queue.add(s.save(r));t.put("Pending",queue);
        t.put("Ink",ink.writeToNBT(r,new CompoundTag()));t.putString("Species",species);t.putBoolean("DropMode",dropMode);
    }
    protected void loadAdditional(CompoundTag t,HolderLookup.Provider r){
        super.loadAdditional(t,r);owner=t.hasUUID("Owner")?t.getUUID("Owner"):null;
        sample=ItemStack.parseOptional(r,t.getCompound("Sample"));tool=ItemStack.parseOptional(r,t.getCompound("Tool"));
        pending.clear();for(var s:t.getList("Pending",Tag.TAG_COMPOUND))ItemStack.parse(r,s).ifPresent(pending::add);
        ink.readFromNBT(r,t.getCompound("Ink"));species=t.getString("Species");dropMode=t.getBoolean("DropMode");
    }
}
