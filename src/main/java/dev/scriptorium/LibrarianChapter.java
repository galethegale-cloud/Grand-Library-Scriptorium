package dev.scriptorium;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;

final class LibrarianChapter {
    static final Supplier<EntityType<GrandLibrarian>> LIBRARIAN=Bindery.MOBS.register("grand_librarian",()->EntityType.Builder.of(GrandLibrarian::new,MobCategory.CREATURE).sized(1.85f,3.75f).clientTrackingRange(10).fireImmune().build("scriptorium:grand_librarian"));
    static final Supplier<Item> COMMISSION=NewContent.item("librarians_commission",Commission::new);
    static final Supplier<FamiliarRecovery.Portable> BOUND=Scriptorium.ITEMS.register("bound_grand_librarian",()->new FamiliarRecovery.Portable(LIBRARIAN));
    static final Supplier<MenuType<LibrarianMenu>> REGISTER=Scriptorium.MENUS.register("librarians_register",()->new MenuType<>(LibrarianMenu::new,FeatureFlags.DEFAULT_FLAGS));
    static void init(IEventBus bus){bus.addListener((EntityAttributeCreationEvent e)->e.put(LIBRARIAN.get(),GrandLibrarian.attributes().build()));}
    static Component tr(String key,Object... args){return Component.translatable("librarian.scriptorium."+key,args);}
    static final class Commission extends Item {
        Commission(){super(new Properties().stacksTo(1).rarity(Rarity.EPIC));}
        @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag){lines.add(tr("commission_hint"));}
        @Override public InteractionResult onItemUseFirst(ItemStack stack,UseOnContext use){
            var player=use.getPlayer();if(player==null)return InteractionResult.PASS;
            if(!(use.getLevel() instanceof ServerLevel l))return InteractionResult.SUCCESS;
            var clicked=use.getClickedPos();
            if(!player.mayBuild()||!l.mayInteract(player,clicked))return InteractionResult.FAIL;
            if(l.getBlockState(clicked).getBlock() instanceof CatalogueLectern){
                if(!Connections.allowed(l,clicked,player,Connections.EDIT))return InteractionResult.FAIL;
                Atlases.edit(stack,t->t.put("LibrarianHome",BranchData.point(Connections.point(l,clicked))));
                player.displayClientMessage(tr("signed"),true);return InteractionResult.CONSUME;
            }
            var home=BranchData.point(Atlases.tag(stack).getCompound("LibrarianHome"));
            var pos=clicked.relative(use.getClickedFace());
            if(home==null||home.dimension()!=l.dimension()||pos.distSqr(home.pos())>32*32||!l.hasChunkAt(home.pos())||
                    !(l.getBlockState(home.pos()).getBlock() instanceof CatalogueLectern)||!Connections.allowed(l,home.pos(),player,Connections.EDIT)){
                player.displayClientMessage(tr("need_lectern"),true);return InteractionResult.FAIL;
            }
            var entity=LIBRARIAN.get().create(l);if(entity==null)return InteractionResult.FAIL;
            entity.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,player.getYRot()+180,0);
            if(!player.mayUseItemAt(pos,use.getClickedFace(),stack)||!l.mayInteract(player,pos)||!l.getWorldBorder().isWithinBounds(entity.getBoundingBox())||!l.noCollision(entity,entity.getBoundingBox())){
                player.displayClientMessage(tr("space"),true);return InteractionResult.FAIL;
            }
            entity.bind(player,home.pos());
            if(!l.addFreshEntity(entity))return InteractionResult.FAIL;
            if(!player.getAbilities().instabuild)stack.shrink(1);
            return InteractionResult.CONSUME;
        }
    }
}
