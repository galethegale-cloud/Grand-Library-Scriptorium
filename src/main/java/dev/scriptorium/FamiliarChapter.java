package dev.scriptorium;

import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.registries.*;

final class FamiliarChapter {
    static final TagKey<Fluid> FOOD=TagKey.create(Registries.FLUID,Scriptorium.id("familiar_food"));
    static final DeferredRegister<FluidType> TYPES=DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES,Scriptorium.ID);
    static final DeferredRegister<Fluid> FLUIDS=DeferredRegister.create(Registries.FLUID,Scriptorium.ID);
    static final Supplier<FluidType> XP_TYPE=TYPES.register("liquid_experience",()->new FluidType(FluidType.Properties.create().lightLevel(6).canConvertToSource(false)));
    static final Supplier<BaseFlowingFluid.Source> SOURCE=FLUIDS.register("liquid_experience",()->new BaseFlowingFluid.Source(properties()));
    static final Supplier<BaseFlowingFluid.Flowing> FLOWING=FLUIDS.register("flowing_liquid_experience",()->new BaseFlowingFluid.Flowing(properties()));
    static final Supplier<LiquidBlock> POOL=Scriptorium.BLOCKS.register("liquid_experience",()->new LiquidBlock(SOURCE.get(),BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).lightLevel(s->6)));
    static final Supplier<Item> BUCKET=NewContent.item("liquid_experience_bucket",()->new BucketItem(SOURCE.get(),new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));
    static BaseFlowingFluid.Properties properties(){return new BaseFlowingFluid.Properties(XP_TYPE,SOURCE,FLOWING).block(POOL).bucket(BUCKET);}
    static final Supplier<FamiliarFont> FONT=NewContent.furniture("familiars_font",()->new FamiliarFont(BlockBehaviour.Properties.ofFullCopy(Blocks.CHISELED_STONE_BRICKS).noOcclusion()));
    static final Supplier<BlockEntityType<FontEntity>> ENTITY=Scriptorium.ENTITIES.register("familiars_font",()->BlockEntityType.Builder.of(FontEntity::new,FONT.get()).build(null));
    static final Supplier<MenuType<FontMenu>> MENU=Scriptorium.MENUS.register("familiars_font",()->new MenuType<>(FontMenu::new,FeatureFlags.DEFAULT_FLAGS));
    static void init(IEventBus bus){
        TYPES.register(bus);FLUIDS.register(bus);
        bus.addListener((RegisterCapabilitiesEvent e)->{
            e.registerBlockEntity(Capabilities.ItemHandler.BLOCK,ENTITY.get(),(font,side)->font.food);
            e.registerBlockEntity(Capabilities.FluidHandler.BLOCK,ENTITY.get(),(font,side)->font.tank);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.PlayerTickEvent.Post e)->{
            if(e.getEntity() instanceof ServerPlayer p && p.tickCount%20==0)OrderNotices.get(p.serverLevel()).deliver(p);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p)OrderNotices.get(p.serverLevel()).reconnect(p.getUUID());
        });
    }
}
