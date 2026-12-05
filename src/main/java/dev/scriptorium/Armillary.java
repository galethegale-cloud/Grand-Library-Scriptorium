package dev.scriptorium;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
final class Armillary extends LibraryBlock implements EntityBlock{
    final boolean large;Armillary(Properties p,boolean large){super(p.noOcclusion());this.large=large;}
    protected MapCodec<? extends Block> codec(){return simpleCodec(p->new Armillary(p,large));}
    protected VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){return Block.box(1,0,1,15,16,15);}
    public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new ArmillaryEntity(p,s);}
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l,BlockState s,BlockEntityType<T> t){return !l.isClientSide()&&t==Armillaries.TYPE.get()?(world,pos,state,be)->((ArmillaryEntity)be).tick((ServerLevel)world):null;}
    protected ItemInteractionResult useItemOn(ItemStack held,BlockState s,Level l,BlockPos pos,Player p,InteractionHand hand,BlockHitResult h){
        if(large||held.isEmpty())return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;int ticks=held.getBurnTime(RecipeType.SMELTING);if(ticks<=0)return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(l.getBlockEntity(pos) instanceof ArmillaryEntity sphere&&!l.isClientSide()&&p.mayBuild()){
            if(sphere.fuel>Long.MAX_VALUE-ticks)return ItemInteractionResult.FAIL;ItemStack remain=held.getCraftingRemainingItem();sphere.fuel+=ticks;
            if(sphere.owner==null)sphere.activate(p);held.consume(1,p);if(!p.getAbilities().instabuild&&!remain.isEmpty())p.getInventory().placeItemBackInInventory(remain);
            sphere.setChanged();AtlasResearch.message(p,"Fuel reserve: "+sphere.fuel/20+" seconds.");}
        return ItemInteractionResult.sidedSuccess(l.isClientSide());
    }
    protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos pos,Player p,BlockHitResult h){
        if(large){
            if(l instanceof ServerLevel server&&l.getBlockEntity(pos) instanceof ArmillaryEntity sphere){
                if(!sphere.formed&&!p.isShiftKeyDown())sphere.form(server,p);
                else p.openMenu(new SimpleMenuProvider((id,inv,who)->new ArmillaryMenu(id,inv,sphere),getName()));
            }
            return InteractionResult.sidedSuccess(l.isClientSide());
        }
        if(!p.isShiftKeyDown()){if(l instanceof ServerLevel server)FurnitureMenu.open(p,server,pos,4);return InteractionResult.sidedSuccess(l.isClientSide());}
        if(!l.isClientSide()&&p.mayBuild()&&l.getBlockEntity(pos) instanceof ArmillaryEntity sphere){
            if(p.isShiftKeyDown()&&p.getUUID().equals(sphere.owner)){sphere.owner=null;sphere.progress=0;sphere.setChanged();AtlasResearch.message(p,"Sphere deactivated.");}
            else{sphere.activate(p);AtlasResearch.message(p,"Sphere attuned to "+p.getName().getString()+".");}}
        return InteractionResult.sidedSuccess(l.isClientSide());
    }
    public void setPlacedBy(Level l,BlockPos pos,BlockState s,net.minecraft.world.entity.LivingEntity who,ItemStack item){
        super.setPlacedBy(l,pos,s,who,item);if(large&&!l.isClientSide()&&who instanceof Player p&&l.getBlockEntity(pos) instanceof ArmillaryEntity a)a.activate(p);
    }
    protected void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moved){
        if(large&&!s.is(next.getBlock())&&l instanceof ServerLevel server&&l.getBlockEntity(p) instanceof ArmillaryEntity a)a.disassemble(server);
        super.onRemove(s,l,p,next,moved);
    }
    public void animateTick(BlockState s,Level l,BlockPos p,RandomSource r){
        if(large&&l.getBlockEntity(p) instanceof ArmillaryEntity a&&a.formed){
            double angle=l.getGameTime()*.035+r.nextDouble()*2.5;
            for(int i=0;i<3;i++){
                double x=Math.cos(angle+i*2.09)*1.6,z=Math.sin(angle+i*2.09)*1.6;
                l.addParticle(ParticleTypes.ENCHANT,p.getX()+.5+x,p.getY()+.6+Math.sin(angle*1.7+i),p.getZ()+.5+z,-z*.45,.35,x*.45);
            }
        }
        if(r.nextInt(large?3:7)==0)l.addParticle(ParticleTypes.ENCHANT,p.getX()+.5,p.getY()+.7,p.getZ()+.5,(r.nextDouble()-.5)*1.5,r.nextDouble()*.4,(r.nextDouble()-.5)*1.5);}
}
