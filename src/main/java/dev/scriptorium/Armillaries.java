package dev.scriptorium;

import java.util.function.Supplier;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.common.world.chunk.*;

final class Armillaries {
    static final Supplier<Armillary> SMALL=NewContent.furniture("rudimentary_armillary_sphere",()->new Armillary(BlockBehaviour.Properties.ofFullCopy(Blocks.COPPER_BLOCK).lightLevel(s->3),false));
    static final Supplier<Armillary> LARGE=NewContent.furniture("large_armillary_sphere",()->new Armillary(BlockBehaviour.Properties.ofFullCopy(Blocks.ENCHANTING_TABLE).lightLevel(s->8),true));
    static final Supplier<Item> ALLOY=NewContent.item("sidereal_alloy",()->new Item(new Item.Properties()));
    static final Supplier<ArmillaryFrame> STRUT=NewContent.furniture("sidereal_strut",()->new ArmillaryFrame(false));
    static final Supplier<ArmillaryFrame> KEYSTONE=NewContent.furniture("sidereal_keystone",()->new ArmillaryFrame(true));
    static final Supplier<BlockEntityType<ArmillaryEntity>> TYPE=Scriptorium.ENTITIES.register("armillary",()->BlockEntityType.Builder.of(ArmillaryEntity::new,SMALL.get(),LARGE.get()).build(null));
    static final Supplier<MenuType<ArmillaryMenu>> MENU=Scriptorium.MENUS.register("sidereal_armillary",()->new MenuType<>(ArmillaryMenu::new,FeatureFlags.DEFAULT_FLAGS));
    static final TicketController TICKETS=new TicketController(Scriptorium.id("sidereal_armillary"),ArmillarySite::validateTickets);
    static void registerTickets(RegisterTicketControllersEvent e){e.register(TICKETS);}
    static void init(){net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Armillaries::protectFrame);}
    private static void protectFrame(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent event){
        if(!(event.getState().getBlock() instanceof ArmillaryFrame)||!(event.getLevel() instanceof net.minecraft.server.level.ServerLevel l))return;
        var controller=ArmillarySite.get(l).controllerForFrame(event.getPos());
        if(controller!=null&&!Connections.allowed(l,controller,event.getPlayer(),Connections.EDIT))event.setCanceled(true);
    }
}
