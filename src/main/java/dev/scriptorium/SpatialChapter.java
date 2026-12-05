package dev.scriptorium;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import com.mojang.serialization.MapCodec;

final class SpatialChapter {
    static final Supplier<Desk> DESK=NewContent.furniture("spatial_lectern",()->new Desk(BlockBehaviour.Properties.ofFullCopy(Blocks.LECTERN).noOcclusion()));
    static final Supplier<BlockEntityType<Anchor>> ANCHOR=Scriptorium.ENTITIES.register("spatial_anchor",()->BlockEntityType.Builder.of(Anchor::new,DESK.get()).build(null));
    static final Supplier<SpatialAtlas> LESSER=atlas("lesser_spatial_atlas",3), STANDARD=atlas("spatial_atlas",7),
        GREATER=atlas("greater_spatial_atlas",15), GRAND=atlas("grand_spatial_atlas",31);
    private static Supplier<SpatialAtlas> atlas(String name,int side){return NewContent.item(name,()->new SpatialAtlas(side));}
    static void init(){net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(SpatialLedger::resume);}
    static void hint(Player p,String key,Object...args){p.displayClientMessage(Component.translatable("spatial.scriptorium."+key,args),true);}
    static class Anchor extends BlockEntity{
        java.util.UUID owner,identity=java.util.UUID.randomUUID();
        Anchor(BlockPos pos,BlockState state){super(ANCHOR.get(),pos,state);}
        boolean permits(Player p){return owner==null||owner.equals(p.getUUID());}
        void claim(Player p){if(owner==null){owner=p.getUUID();setChanged();}}
        protected void saveAdditional(net.minecraft.nbt.CompoundTag t,net.minecraft.core.HolderLookup.Provider reg){
            super.saveAdditional(t,reg);t.putUUID("Anchor",identity);if(owner!=null)t.putUUID("Owner",owner);
        }
        protected void loadAdditional(net.minecraft.nbt.CompoundTag t,net.minecraft.core.HolderLookup.Provider reg){
            super.loadAdditional(t,reg);if(t.hasUUID("Anchor"))identity=t.getUUID("Anchor");owner=t.hasUUID("Owner")?t.getUUID("Owner"):null;
        }
    }
    static class Desk extends LibraryFurniture implements EntityBlock{
        Desk(BlockBehaviour.Properties p){super(p);}
        protected MapCodec<? extends Block> codec(){return simpleCodec(Desk::new);}
        public BlockEntity newBlockEntity(BlockPos pos,BlockState s){return new Anchor(pos,s);}
        protected VoxelShape getShape(BlockState s,net.minecraft.world.level.BlockGetter level,BlockPos pos,CollisionContext ctx){
            return Shapes.or(box(1,0,1,15,3,15),box(5,3,5,11,11,11),box(0,11,0,16,15,16));
        }
        public void setPlacedBy(Level level,BlockPos pos,BlockState s,LivingEntity who,ItemStack stack){
            super.setPlacedBy(level,pos,s,who,stack);if(!level.isClientSide()&&who instanceof Player p&&level.getBlockEntity(pos) instanceof Anchor a)a.claim(p);
        }
        protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit){
            if(!level.isClientSide())hint(player,"desk_help");return InteractionResult.sidedSuccess(level.isClientSide());
        }
    }
}
