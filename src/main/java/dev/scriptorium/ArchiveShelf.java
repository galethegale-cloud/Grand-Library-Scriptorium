package dev.scriptorium;

import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class ArchiveShelf extends LibraryFurniture implements EntityBlock {
    private static final MapCodec<ArchiveShelf> CODEC = simpleCodec(ArchiveShelf::new);
    static final List<BooleanProperty> OCCUPIED = ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES;

    ArchiveShelf(Properties properties) {
        super(properties);
        BlockState state = defaultBlockState();
        for (BooleanProperty property : OCCUPIED) state = state.setValue(property, false);
        registerDefaultState(state);
    }
    @Override protected MapCodec<ArchiveShelf> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        OCCUPIED.forEach(builder::add);
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new ShelfEntity(pos, state); }

    static int hitSlot(BlockState state, BlockHitResult hit) {
        Direction face = state.getValue(FACING);
        if (face != hit.getDirection()) return -1;
        Vec3 v = hit.getLocation().subtract(Vec3.atLowerCornerOf(hit.getBlockPos()));
        double x = switch (face) {
            case NORTH -> 1 - v.x;
            case EAST -> 1 - v.z;
            case WEST -> v.z;
            default -> v.x;
        };
        int column = x < 6.0 / 16 ? 0 : x < 11.0 / 16 ? 1 : 2;
        return column + (v.y < 0.5 ? 3 : 0);
    }

    @Override public <T extends net.minecraft.world.level.block.entity.BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(Level l,BlockState state,net.minecraft.world.level.block.entity.BlockEntityType<T> t){
        return !l.isClientSide()&&t==Scriptorium.SHELF_ENTITY.get()?(level,pos,s,be)->((ShelfEntity)be).tickAtlases((net.minecraft.server.level.ServerLevel)level):null;
    }
    @Override
    protected ItemInteractionResult useItemOn(ItemStack hand, BlockState state, Level level, BlockPos pos,
                                             Player player, InteractionHand whichHand, BlockHitResult hit) {
        if (hand.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        int slot = hitSlot(state, hit);
        if (slot < 0) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        boolean isBook = Atlases.shelfable(hand);
        boolean occupied = state.getValue(OCCUPIED.get(slot));
        if (!occupied && !isBook) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ShelfEntity shelf) {
            int rights=Connections.localRights((net.minecraft.server.level.ServerLevel)level,pos,player.getUUID());
            if (isBook && !occupied && (rights&Connections.DEPOSIT)!=0 && shelf.book(slot).isEmpty()) {
                shelf.mount(slot, hand.split(1));
                level.playSound(null, pos, SoundEvents.CHISELED_BOOKSHELF_INSERT_ENCHANTED, SoundSource.BLOCKS, 0.7F, 1);
            } else if (!isBook && occupied) {
                if(shelf.book(slot).getItem() instanceof ResourceVolume v && v.kind.equals("fluid") && net.neoforged.neoforge.fluids.FluidUtil.interactWithFluidHandler(player,whichHand,new VolumeTank(shelf.book(slot),shelf::contentsChanged,rights)))return ItemInteractionResult.CONSUME;
                if((rights&Connections.DEPOSIT)==0)return ItemInteractionResult.CONSUME;
                int accepted = shelf.insert(slot, hand, hand.getCount(), false);
                hand.shrink(accepted);
                if (accepted == 0) player.displayClientMessage(Component.translatable("hint.scriptorium.no_room"), true);
                else level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.5F, 0.9F);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        int slot = hitSlot(state, hit);
        if (slot < 0 || !player.getMainHandItem().isEmpty() || !state.getValue(OCCUPIED.get(slot))) return InteractionResult.PASS;
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ShelfEntity shelf) {
            if(!Connections.allowed((net.minecraft.server.level.ServerLevel)level,pos,player,Connections.WITHDRAW))return InteractionResult.CONSUME;
            player.setItemInHand(InteractionHand.MAIN_HAND, shelf.unmount(slot));
            level.playSound(null, pos, SoundEvents.CHISELED_BOOKSHELF_PICKUP_ENCHANTED, SoundSource.BLOCKS, 0.7F, 1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!level.isClientSide() && !state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof ShelfEntity shelf) {
            shelf.dropBooks(level);
        }
        super.onRemove(state, level, pos, next, moved);
    }
}
