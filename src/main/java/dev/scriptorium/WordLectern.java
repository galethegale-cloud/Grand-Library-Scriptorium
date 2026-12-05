package dev.scriptorium;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.neoforge.event.level.BlockEvent;

final class WordLectern extends LibraryFurniture implements EntityBlock {
    static final BooleanProperty POWERED=BlockStateProperties.POWERED;
    private static final VoxelShape SHAPE=Shapes.or(box(1,0,1,15,3,15),box(5,3,5,11,10,11),box(.5,10,1,15.5,14,15));
    final WordsOfCreation.Word word;
    WordLectern(Properties p,WordsOfCreation.Word word){super(p);this.word=word;registerDefaultState(defaultBlockState().setValue(POWERED,false));}
    protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(POWERED);}
    protected MapCodec<? extends Block> codec(){return simpleCodec(p->new WordLectern(p,word));}
    public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new WordDesk(pos,state);}
    protected VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){return SHAPE;}
    public void setPlacedBy(Level l,BlockPos pos,BlockState state,LivingEntity who,ItemStack item){
        super.setPlacedBy(l,pos,state,who,item);
        if(l instanceof ServerLevel server&&who instanceof Player player&&server.getBlockEntity(pos) instanceof WordDesk desk){
            desk.owner=player.getUUID();desk.setChanged();
            if(server.hasNeighborSignal(pos))server.setBlock(pos,state.setValue(POWERED,true),Block.UPDATE_CLIENTS);
        }
    }
    protected void neighborChanged(BlockState s,Level l,BlockPos p,Block b,BlockPos other,boolean moved){
        if(!(l instanceof ServerLevel server))return;
        boolean powered=l.hasNeighborSignal(p);
        if(powered==s.getValue(POWERED))return;
        l.setBlock(p,s.setValue(POWERED,powered),Block.UPDATE_CLIENTS);
        if(powered)server.scheduleTick(p,this,1);
    }
    protected void tick(BlockState s,ServerLevel l,BlockPos p,RandomSource random){
        if(l.getBlockEntity(p) instanceof WordDesk desk)desk.perform(null);
    }
    protected ItemInteractionResult useItemOn(ItemStack hand,BlockState s,Level l,BlockPos pos,Player p,InteractionHand which,BlockHitResult hit){
        if(hand.is(NewContent.MARK.get()))return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if(hand.isEmpty())return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(l instanceof ServerLevel&&l.getBlockEntity(pos) instanceof WordDesk desk){
            if(p.isShiftKeyDown())desk.configure(p,which);
            else desk.describe(p);
        }
        return ItemInteractionResult.sidedSuccess(l.isClientSide());
    }
    protected InteractionResult useWithoutItem(BlockState state,Level l,BlockPos pos,Player p,BlockHitResult hit){
        if(l instanceof ServerLevel&&l.getBlockEntity(pos) instanceof WordDesk desk){
            if(p.isShiftKeyDown())desk.configure(p,InteractionHand.MAIN_HAND);
            else desk.say(p,desk.perform(p)?"done":"waiting");
        }
        return InteractionResult.sidedSuccess(l.isClientSide());
    }
    protected void onRemove(BlockState state,Level l,BlockPos pos,BlockState next,boolean moving){
        if(!state.is(next.getBlock())&&l instanceof ServerLevel server&&l.getBlockEntity(pos) instanceof WordDesk desk)desk.dropHeld(server);
        super.onRemove(state,l,pos,next,moving);
    }
    public void appendHoverText(ItemStack s,Item.TooltipContext ctx,java.util.List<Component> lines,TooltipFlag flag){
        super.appendHoverText(s,ctx,lines,flag);lines.add(Component.translatable("word.scriptorium.hint."+word.name().toLowerCase(java.util.Locale.ROOT)));
    }
}
