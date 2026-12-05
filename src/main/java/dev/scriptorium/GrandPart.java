package dev.scriptorium;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

final class GrandPart extends LibraryFurniture implements EntityBlock {
    final GrandScriptorium.Part kind;
    GrandPart(Properties p,GrandScriptorium.Part kind){super(p);this.kind=kind;}
    protected MapCodec<? extends Block> codec(){return simpleCodec(p->new GrandPart(p,kind));}
    public BlockEntity newBlockEntity(BlockPos p,BlockState s){
        return kind==GrandScriptorium.Part.SHELF||kind==GrandScriptorium.Part.ARCHIVE?new GrandRack(p,s):null;
    }
    protected VoxelShape getShape(BlockState s,BlockGetter level,BlockPos p,CollisionContext ctx){
        return switch(kind){
            case LECTERN->Shapes.or(box(1,0,1,15,3,15),box(5,3,5,11,11,11),box(0,11,0,16,15,16));
            case CONDUIT->box(0,0,0,16,4,16);
            case NEST->Shapes.or(box(.5,0,.5,15.5,4.25,15.5),box(1,0,1,4,16,4),box(12,0,1,15,16,4),box(1,0,12,4,16,15),box(12,0,12,15,16,15));
            default->box(.5,0,.5,15.5,16,15.5);
        };
    }
    protected ItemInteractionResult useItemOn(ItemStack hand,BlockState s,Level level,BlockPos p,Player who,InteractionHand which,BlockHitResult hit){
        if(GrandRack.accepts(hand)&&level.getBlockEntity(p) instanceof GrandRack rack){
            if(level instanceof ServerLevel l&&who.mayBuild()&&l.mayInteract(who,p)&&Connections.allowed(l,p,who,Connections.EDIT))
                if(!rack.insert(hand))who.displayClientMessage(Component.translatable("grand.scriptorium.full"),true);
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
    protected InteractionResult useWithoutItem(BlockState s,Level level,BlockPos p,Player who,BlockHitResult hit){
        if(level instanceof ServerLevel l)GrandMenu.open(who,l,p);
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
    protected void onRemove(BlockState prev,Level l,BlockPos p,BlockState next,boolean moved){
        if(!prev.is(next.getBlock())&&!l.isClientSide()&&l.getBlockEntity(p) instanceof GrandRack rack)Containers.dropContents(l,p,rack.books);
        super.onRemove(prev,l,p,next,moved);
    }
}
