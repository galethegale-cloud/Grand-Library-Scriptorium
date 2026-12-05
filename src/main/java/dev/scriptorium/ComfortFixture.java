package dev.scriptorium;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.*;

class ComfortFixture extends LibraryFurniture {
    final String kind;
    ComfortFixture(String kind,Properties props){super(props);this.kind=kind;}
    static final class Register extends ComfortFixture implements EntityBlock{
        Register(Properties props){super("library_register",props);}
        public BlockEntity newBlockEntity(BlockPos p,BlockState state){return new ComfortRegister(p,state);}
    }
    protected InteractionResult useWithoutItem(BlockState s,Level level,BlockPos pos,Player p,BlockHitResult hit){
        if(level instanceof ServerLevel server)try(var lib=new LibraryIndex(server,pos).as(p)){
            if(!lib.allows(Connections.VIEW))return InteractionResult.FAIL;
            if(this==ScholarComfort.DEPOSIT.get()){
                if(p.isShiftKeyDown())ComfortMenu.open(p,pos,ComfortMenu.LOCKS);
                else ScholarComfort.say(p,"Filed "+ScholarComfort.deposit(p,lib,net.minecraft.world.item.ItemStack.EMPTY,Integer.MAX_VALUE)+" items from unlocked slots.");
            }else if(this==ScholarComfort.BELL.get()){
                if(!lib.allows(Connections.EDIT))return InteractionResult.FAIL;
                int called=0;var area=new AABB(pos).inflate(48);
                for(var entity:server.getEntitiesOfClass(BookKeeper.class,area)){
                    var home=entity.bellStation(server);
                    if(p.getUUID().equals(entity.owner())&&home!=null&&lib.localNodes.contains(Connections.point(server,home))){entity.bellRecall(server,home);called++;}
                }
                for(var worm:server.getEntitiesOfClass(BookWorm.class,area)){
                    var home=worm.cargo.isEmpty()?worm.source:worm.dest;
                    if(p.getUUID().equals(worm.getOwnerUUID())&&home!=null&&server.dimension().location().toString().equals(worm.routeDimension)
                        &&(lib.localNodes.contains(Connections.point(server,home))||lib.localNodes.stream().anyMatch(n->n.pos().distManhattan(home)==1))){
                        worm.bellRecall(server,home);called++;}
                }
                level.playSound(null,pos,SoundEvents.BELL_BLOCK,SoundSource.BLOCKS,1,.85f);ScholarComfort.say(p,"Called "+called+" assigned familiars.");
            }else ComfortMenu.open(p,pos,ComfortMenu.REGISTER);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
