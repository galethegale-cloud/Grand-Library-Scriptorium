package dev.scriptorium;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("scriptorium")
@PrefixGameTestTemplate(false)
public final class ScholarGameTests {
    @GameTest(template="room")
    public static void armamentsUseEffectiveLevelsAndVanillaEquipmentRules(GameTestHelper h) {
        var level = h.getLevel();
        var enchants = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var sharp = enchants.getHolderOrThrow(Enchantments.SHARPNESS);
        var unbreaking = enchants.getHolderOrThrow(Enchantments.UNBREAKING);
        var mending = enchants.getHolderOrThrow(Enchantments.MENDING);
        var protection = enchants.getHolderOrThrow(Enchantments.PROTECTION);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var sword = new ItemStack(Armaments.SWORD.get());
        var control = new ItemStack(Items.IRON_SWORD);
        var victim = h.spawn(EntityType.COW,2,2,2);
        h.assertTrue(sword.getEnchantmentLevel(sharp)==0 && sword.supportsEnchantment(sharp), "No free Sharpness before inscription");
        sword.enchant(sharp,10);
        control.enchant(sharp,11);
        var source = player.damageSources().playerAttack(player);
        float damage = EnchantmentHelper.modifyDamage(level,sword,victim,source,6);
        h.assertTrue(damage>6 && damage==EnchantmentHelper.modifyDamage(level,control,victim,source,6), "Sharpness X deals XI damage");
        h.assertTrue(EnchantmentHelper.getEnchantmentsForCrafting(sword).getLevel(sharp)==10 && sword.getEnchantmentLevel(sharp)==11, "Keeps the written X");
        h.assertTrue(sword.getItem().getDefaultAttributeModifiers().equals(control.getItem().getDefaultAttributeModifiers()) &&
            sword.get(DataComponents.ATTRIBUTE_MODIFIERS).equals(control.get(DataComponents.ATTRIBUTE_MODIFIERS)) &&
            sword.getMaxDamage()==control.getMaxDamage(),"Iron sword attributes and durability");

        for (var armor : List.of(Armaments.HELMET.get(),Armaments.CHESTPLATE.get(),Armaments.LEGGINGS.get(),Armaments.BOOTS.get())) {
            var piece = new ItemStack(armor);
            h.assertTrue(piece.isEnchantable() && piece.supportsEnchantment(protection) && !piece.isDamageableItem(), "Unbreakable enchantable armor");
            h.assertTrue(armor.getDefense()==ArmorMaterials.LEATHER.value().getDefense(armor.getType()), "Leather protection in the correct slot");
            piece.enchant(protection,4);
            piece.enchant(mending,1);
            h.assertTrue(piece.getAllEnchantments(enchants.asLookup()).getLevel(protection)==5 && piece.getEnchantmentLevel(mending)==1, "Protection V and Mending I");
        }
        var shield = new ItemStack(Armaments.SHIELD.get());
        h.assertTrue(shield.canPerformAction(ItemAbilities.SHIELD_BLOCK) && shield.getMaxDamage()==new ItemStack(Items.SHIELD).getMaxDamage(), "Standard shield behavior and durability");
        h.assertTrue(shield.supportsEnchantment(unbreaking), "Shield accepts durability enchantments");
        shield.enchant(unbreaking,3);
        player.setItemInHand(InteractionHand.OFF_HAND,shield);
        shield.use(level,player,InteractionHand.OFF_HAND);
        h.assertTrue(player.getUseItem()==shield && shield.getUseAnimation()==UseAnim.BLOCK && shield.getEnchantmentLevel(unbreaking)==4, "Offhand shield raises with Unbreaking IV");
        h.succeed();
    }

    @GameTest(template="hall")
    public static void gridPagesAndTransfersKeepExactItems(GameTestHelper h) {
        var root = new BlockPos(2,2,2);
        var pos = h.absolutePos(root);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(pos.getCenter());
        h.setBlock(root,Scriptorium.LECTERN.get());
        var inventory = player.getInventory();
        for (int s=0;s<7;s++) {
            var loc = root.offset(s%3,0,1+s/3);
            h.setBlock(loc,Scriptorium.SHELF.get());
            ShelfEntity shelf = h.getBlockEntity(loc);
            for (int slot=0;slot<ShelfEntity.SLOTS;slot++) {
                var book = new ItemStack(Items.PAPER,4);
                book.set(DataComponents.CUSTOM_NAME,Component.literal("Folio "+(100+6*s+slot)));
                shelf.mount(slot,new ItemStack(Scriptorium.VOLUME.get()));
                h.assertTrue(shelf.insert(slot,book,4,false)==4,"Filled the shelf");
            }
        }
        try (var index = new LibraryIndex(h.getLevel(),pos)) {
            var menu = new CatalogueMenu(1,inventory,index);
            menu.updatePage();
            h.assertTrue(!menu.page().grid() && menu.page().rows().size()==6,"List is the initial view");
            int listTicket = menu.page().ticket();
            h.assertTrue(menu.clickMenuButton(player,CatalogueMenu.TOGGLE_GRID),"Selected grid");
            menu.updatePage();
            h.assertTrue(menu.page().grid() && menu.page().rows().size()==40 && menu.page().pages()==2,"Forty distinct grid cells");
            menu.take(listTicket,0,false,true);
            h.assertTrue(menu.getCarried().isEmpty(),"An old list click cannot withdraw a grid item");
            menu.clickMenuButton(player,CatalogueMenu.NEXT);
            menu.updatePage();
            h.assertTrue(menu.page().rows().size()==2,"Remaining entries on second page");
            menu.search("Folio 114");
            menu.updatePage();
            h.assertTrue(menu.page().number()==0 && menu.page().rows().size()==1,"Search finds the named variant");
            var key = menu.page().rows().getFirst().key();
            menu.take(menu.page().ticket(),0,true,true);
            h.assertTrue(menu.getCarried().getCount()==1 && ItemStack.isSameItemSameComponents(menu.getCarried(),key.sample()),"Right click takes one exact item");
            menu.clickMenuButton(player,CatalogueMenu.FILE_CURSOR);
            menu.updatePage();
            menu.take(menu.page().ticket(),0,false,true);
            h.assertTrue(menu.getCarried().getCount()==4,"Left click takes the available stack");
            menu.clickMenuButton(player,CatalogueMenu.FILE_ONE);
            h.assertTrue(menu.getCarried().getCount()==3,"Right click deposits one");
            menu.clickMenuButton(player,CatalogueMenu.FILE_CURSOR);
            menu.updatePage();
            menu.take(menu.page().ticket(),0,true,false);
            index.refresh();
            h.assertTrue(menu.getCarried().isEmpty() && index.count(key)==3 && inventory.items.stream().anyMatch(stack->ItemStack.isSameItemSameComponents(stack,key.sample())),"Shift withdraw transfers to inventory and conserves count");
        }
        try (var index = new LibraryIndex(h.getLevel(),pos)) {
            var reopened = new CatalogueMenu(2,inventory,index);
            reopened.updatePage();
            h.assertTrue(reopened.page().grid(),"Grid remembered on reopening");
            var other = h.makeMockPlayer(GameType.SURVIVAL);
            var otherMenu = new CatalogueMenu(3,other.getInventory(),index);
            otherMenu.updatePage();
            h.assertTrue(!otherMenu.page().grid(),"Layout preference belongs to the individual player");
        }
        h.succeed();
    }
}
