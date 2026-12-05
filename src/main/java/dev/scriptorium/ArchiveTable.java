package dev.scriptorium;

import com.mojang.serialization.MapCodec;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

final class ArchiveTable extends LibraryBlock implements net.minecraft.world.level.block.EntityBlock {
    private static final MapCodec<ArchiveTable> CODEC = simpleCodec(ArchiveTable::new);
    static final Supplier<ArchiveTable> TABLE = NewContent.furniture("enchanters_archive",
        () -> new ArchiveTable(BlockBehaviour.Properties.ofFullCopy(Blocks.ENCHANTING_TABLE).noOcclusion()));
    static final Supplier<MenuType<ArchiveMenu>> MENU = Scriptorium.MENUS.register("enchanters_archive",
        () -> new MenuType<>(ArchiveMenu::new, FeatureFlags.DEFAULT_FLAGS));
    static void init() {}
    ArchiveTable(Properties properties) { super(properties); }
    @Override protected MapCodec<? extends ArchiveTable> codec() { return CODEC; }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return Blocks.ENCHANTING_TABLE.defaultBlockState().getShape(world, pos, context);
    }
    protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack item,BlockState state,Level w,BlockPos pos,Player p,net.minecraft.world.InteractionHand hand,BlockHitResult hit){
        if(!ArcanePattern.is(item))return net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(w instanceof ServerLevel l&&Connections.allowed(l,pos,p,Connections.EDIT)&&w.getBlockEntity(pos) instanceof ArcaneStation st)
            AtlasResearch.message(p,st.install(item)?"Magical pattern filed.":"Pattern book is full.");
        return net.minecraft.world.ItemInteractionResult.sidedSuccess(w.isClientSide());
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server){
            if(player.isShiftKeyDown()&&server.getBlockEntity(pos) instanceof ArcaneStation st){
                if(st.retryRequired&&Connections.allowed(server,pos,player,Connections.CRAFT)){st.retryRequired=false;st.setChanged();AtlasResearch.message(player,"Automatic magical orders rearmed.");return InteractionResult.CONSUME;}
                if(!st.returns.isEmpty()&&Connections.allowed(server,pos,player,Connections.WITHDRAW)){player.getInventory().placeItemBackInInventory(st.returns.removeFirst());st.setChanged();}
                else if(!st.leaves.isEmpty()&&Connections.allowed(server,pos,player,Connections.EDIT)){player.getInventory().placeItemBackInInventory(st.leaves.removeLast());st.setChanged();}
                AtlasResearch.message(player,st.status);
            }else ArchiveMenu.open(player,server,pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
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
