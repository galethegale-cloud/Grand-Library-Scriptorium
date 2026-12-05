package dev.scriptorium;

import java.util.function.Supplier;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;

final class Connections {
    enum Kind { BRANCH, CHARTER, LODESTONE, INDEX }
    static final int WITHDRAW=1,DEPOSIT=2,CRAFT=4,EDIT=8,REMOTE=16,VIEW=32,ALL=63;
    static final int STOCK=1,PATTERNS=2;
    static final Supplier<ConnectionBlock> BRANCH=block("branch_library",Kind.BRANCH),CHARTER=block("library_charter",Kind.CHARTER),
        STONE=block("lodestone_of_remembrance",Kind.LODESTONE),INDEX=block("illuminated_index",Kind.INDEX);
    static final Supplier<Item> CODEX=NewContent.item("interdimensional_codex",BranchCodex::new);
    static final Supplier<BlockEntityType<ConnectionNode>> ENTITY=Scriptorium.ENTITIES.register("library_connection",()->BlockEntityType.Builder.of(ConnectionNode::new,BRANCH.get(),CHARTER.get(),STONE.get(),INDEX.get()).build(null));
    static final Supplier<MenuType<ConnectionMenu>> MENU=Scriptorium.MENUS.register("library_connection",()->new MenuType<>(ConnectionMenu::new,FeatureFlags.DEFAULT_FLAGS));
    static Supplier<ConnectionBlock> block(String name,Kind kind){
        return NewContent.furniture(name,()->new ConnectionBlock(BlockBehaviour.Properties.ofFullCopy(kind==Kind.LODESTONE?Blocks.LODESTONE:Blocks.CHISELED_BOOKSHELF).noOcclusion(),kind));
    }
    static void init(IEventBus bus){net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Connections::protect);net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Connections::protectPlacement);bus.addListener((RegisterTicketControllersEvent e)->e.register(Remembrance.TICKETS));}
    static GlobalPos point(ServerLevel l,BlockPos pos){return GlobalPos.of(l.dimension(),pos.immutable());}
    static boolean allowed(ServerLevel l,BlockPos pos,Player p,int permission){
        return (localRights(l,pos,p.getUUID())&permission)==permission;
    }
    static int localRights(ServerLevel l,BlockPos origin,java.util.UUID actor){
        return CharterGraph.get(l).rights(l,origin,actor);
    }
    static void protect(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent e){
        if(!(e.getLevel() instanceof ServerLevel l)||!(e.getState().getBlock() instanceof LibraryBlock))return;
        if(l.getBlockEntity(e.getPos()) instanceof ConnectionNode c&&c.owner!=null&&!c.canConfigure(e.getPlayer())
            ||!allowed(l,e.getPos(),e.getPlayer(),EDIT))e.setCanceled(true);
    }
    static void protectPlacement(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent e){
        if(!(e.getEntity() instanceof Player p)||!(e.getLevel() instanceof ServerLevel l)||!(e.getPlacedBlock().getBlock() instanceof LibraryBlock))return;
        for(var face:Direction.values()){
            var pos=e.getPos().relative(face);
            if(l.hasChunkAt(pos)&&l.getBlockState(pos).getBlock() instanceof LibraryBlock&&!allowed(l,pos,p,EDIT)){e.setCanceled(true);return;}
        }
    }
    static void message(Player p,String key,Object... args){p.displayClientMessage(net.minecraft.network.chat.Component.translatable("connections.scriptorium."+key,args),true);}
    static void invalidate(ServerLevel l,BlockPos p){LibraryIndex.nodeChanged(l,p);}
    static String location(GlobalPos p){return p.dimension().location()+"  "+p.pos().toShortString();}
}