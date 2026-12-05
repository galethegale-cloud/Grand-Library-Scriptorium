package dev.scriptorium;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class CatalogueLectern extends LibraryFurniture {
    private static final MapCodec<CatalogueLectern> CODEC = simpleCodec(CatalogueLectern::new);
    static final net.minecraft.world.level.block.state.properties.BooleanProperty WORKBENCH=net.minecraft.world.level.block.state.properties.BooleanProperty.create("workbench");
    CatalogueLectern(Properties properties) { super(properties.noOcclusion());registerDefaultState(defaultBlockState().setValue(WORKBENCH,false)); }
    @Override protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<net.minecraft.world.level.block.Block,BlockState> b){super.createBlockStateDefinition(b);b.add(WORKBENCH);}
    @Override protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack held,BlockState state,Level l,BlockPos pos,Player p,net.minecraft.world.InteractionHand h,BlockHitResult hit){
        if(OptionalVolumes.spellbook(held)&&p.isShiftKeyDown()){if(l instanceof ServerLevel server)try(var index=new LibraryIndex(server,pos)){if(!index.shelve(held))Bookmarker.message(p,"no_bay");}return net.minecraft.world.ItemInteractionResult.sidedSuccess(l.isClientSide());}
        if(!held.is(NewContent.CHAPTERS.get("crafting").get())||state.getValue(WORKBENCH))return net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(!l.isClientSide()){
            var face=state.getValue(FACING);BlockPos left=pos.relative(face.getClockWise());
            if(!p.mayBuild()||!l.mayInteract(p,left)||!l.getBlockState(left).canBeReplaced()){Bookmarker.message(p,"wing_space");return net.minecraft.world.ItemInteractionResult.FAIL;}
            if(l.setBlockAndUpdate(left,NewContent.WING.get().defaultBlockState().setValue(FACING,face))){
                l.setBlockAndUpdate(pos,state.setValue(WORKBENCH,true));LibraryIndex.nodeChanged(l,pos);held.consume(1,p);
            }
        }return net.minecraft.world.ItemInteractionResult.sidedSuccess(l.isClientSide());
    }
    @Override protected void onRemove(BlockState s,Level l,BlockPos pos,BlockState next,boolean moved){
        if(!s.is(next.getBlock())&&s.getValue(WORKBENCH)&&!l.isClientSide()){
            var left=pos.relative(s.getValue(FACING).getClockWise());
            if(l.getBlockState(left).is(NewContent.WING.get()))l.destroyBlock(left,true);
        }super.onRemove(s,l,pos,next,moved);
    }
    @Override protected MapCodec<? extends CatalogueLectern> codec() { return CODEC; }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) {
            player.openMenu(new SimpleMenuProvider((id, inventory, owner) -> state.getValue(WORKBENCH)?new CraftingCatalogueMenu(id,inventory,new LibraryIndex(server,pos)):new CatalogueMenu(id, inventory, new LibraryIndex(server, pos)),
                Component.translatable("block.scriptorium.catalogue_lectern")));
            level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.5F, 1.1F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, state.getValue(FACING)).getShape(level, pos, context);
    }
    @Override protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return LecternBlock.SHAPE_COLLISION;
    }

    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(5) != 0) return;
        double angle = random.nextDouble() * Math.PI * 2;
        double distance = 0.9 + random.nextDouble() * 0.8;
        level.addParticle(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.15, pos.getZ() + 0.5,
            Math.cos(angle) * distance, 0.4 + random.nextDouble(), Math.sin(angle) * distance);
    }
}
