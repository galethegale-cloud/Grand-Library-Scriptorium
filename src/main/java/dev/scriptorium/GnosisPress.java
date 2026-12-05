package dev.scriptorium;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.sounds.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.loot.*;
import net.minecraft.world.level.storage.loot.parameters.*;

public final class GnosisPress extends LibraryBlock implements net.minecraft.world.level.block.EntityBlock {
    static final ResourceKey<LootTable> FIELD_GUIDE=ResourceKey.create(Registries.LOOT_TABLE,Scriptorium.id("gameplay/field_guide"));
    private static final MapCodec<GnosisPress> CODEC=simpleCodec(GnosisPress::new);
    GnosisPress(Properties p){super(p.noOcclusion());}
    @Override protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState s,net.minecraft.world.level.BlockGetter l,BlockPos p,net.minecraft.world.phys.shapes.CollisionContext c){
        return net.minecraft.world.phys.shapes.Shapes.or(box(1,0,1,15,5,15),box(2,5,4,14,15,10));
    }
    @Override protected MapCodec<GnosisPress> codec(){return CODEC;}
    @Override protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos pos,Player p,BlockHitResult hit){if(l instanceof net.minecraft.server.level.ServerLevel server){if(p.isShiftKeyDown()&&server.getBlockEntity(pos) instanceof ArcaneStation st&&Connections.allowed(server,pos,p,Connections.CRAFT)){if(st.retryRequired){st.retryRequired=false;st.setChanged();AtlasResearch.message(p,"Press rearmed.");}else if(!st.returns.isEmpty()&&Connections.allowed(server,pos,p,Connections.WITHDRAW)){p.getInventory().placeItemBackInInventory(st.returns.removeFirst());st.setChanged();}else AtlasResearch.message(p,st.status);}else FurnitureMenu.open(p,server,pos,3);}return InteractionResult.sidedSuccess(l.isClientSide());}
    @Override protected ItemInteractionResult useItemOn(ItemStack held,BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
        if(held.is(Items.BOOK)){
            if(player instanceof ServerPlayer reader){
                var params=new LootParams.Builder(reader.serverLevel()).withParameter(LootContextParams.THIS_ENTITY,reader)
                        .withParameter(LootContextParams.ORIGIN,pos.getCenter()).withLuck(reader.getLuck()).create(LootContextParamSets.ADVANCEMENT_REWARD);
                var guides=reader.serverLevel().getServer().reloadableRegistries().getLootTable(FIELD_GUIDE).getRandomItems(params);
                if(!guides.isEmpty()){
                    held.consume(1,reader);
                    for(var guide:guides)reader.getInventory().placeItemBackInInventory(guide);
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        if(!held.is(Items.GOLD_INGOT)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(!level.isClientSide()){
            int cost=LibraryConfig.value(LibraryConfig.GNOSIS);
            if(!player.hasInfiniteMaterials() && player.experienceLevel<cost) player.displayClientMessage(Component.translatable("msg.scriptorium.press",cost),true);
            else {
                if(!player.hasInfiniteMaterials()){held.shrink(1);player.giveExperienceLevels(-cost);}
                player.getInventory().placeItemBackInInventory(new ItemStack(NewContent.GNOSIS.get()));
                level.playSound(null,pos,SoundEvents.ENCHANTMENT_TABLE_USE,SoundSource.BLOCKS,.7F,1.2F);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new ArcaneStation(pos,state);}
    public <T extends net.minecraft.world.level.block.entity.BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(Level l,BlockState state,net.minecraft.world.level.block.entity.BlockEntityType<T> t){
        return !l.isClientSide()&&t==Arcana.STATIONS.get()?(w,pos,s,b)->((ArcaneStation)b).tick((net.minecraft.server.level.ServerLevel)w):null;
    }
    protected void onRemove(BlockState state,Level l,BlockPos pos,BlockState next,boolean moved){
        if(!state.is(next.getBlock())&&!l.isClientSide()&&l.getBlockEntity(pos) instanceof ArcaneStation st)st.drop();
        super.onRemove(state,l,pos,next,moved);
    }
}
