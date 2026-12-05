package dev.scriptorium;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup.RegistryLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IItemExtension;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

final class Armaments {
    private static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, Scriptorium.ID);
    private static final Holder<ArmorMaterial> BOOK = MATERIALS.register("book", () -> {
        var leather = ArmorMaterials.LEATHER.value();
        return new ArmorMaterial(leather.defense(), leather.enchantmentValue(), leather.equipSound(),
            () -> Ingredient.of(Items.BOOK), List.of(new ArmorMaterial.Layer(Scriptorium.id("book"))), 0, 0);
    });

    static final Supplier<ArmorItem> HELMET = armor(ArmorItem.Type.HELMET);
    static final Supplier<ArmorItem> CHESTPLATE = armor(ArmorItem.Type.CHESTPLATE);
    static final Supplier<ArmorItem> LEGGINGS = armor(ArmorItem.Type.LEGGINGS);
    static final Supplier<ArmorItem> BOOTS = armor(ArmorItem.Type.BOOTS);
    static final Supplier<ShieldItem> SHIELD = NewContent.item("book_shield", BookShield::new);
    static final Supplier<SwordItem> SWORD = NewContent.item("bookmark_sword", BookmarkSword::new);

    private static Supplier<ArmorItem> armor(ArmorItem.Type type) {
        return NewContent.item("book_" + type.getName(), () -> new BookArmor(type));
    }

    static void init(IEventBus bus) {
        MATERIALS.register(bus);
        NeoForge.EVENT_BUS.addListener(Armaments::tooltip);
    }

    // Preserve the inscription for crafting, grinding and archiving. Apply the extra level only during use.
    static int effective(Holder<Enchantment> enchantment, int written) {
        if (written == 0 || enchantment.value().getMaxLevel() == 1) return written;
        return Math.min(255, written + 1);
    }

    interface Scholarly extends IItemExtension {
        @Override default int getEnchantmentLevel(ItemStack stack, Holder<Enchantment> enchantment) {
            return effective(enchantment, stack.getTagEnchantments().getLevel(enchantment));
        }
        @Override default ItemEnchantments getAllEnchantments(ItemStack stack, RegistryLookup<Enchantment> lookup) {
            var written = stack.getTagEnchantments();
            if (written.isEmpty()) return written;
            var boosted = new ItemEnchantments.Mutable(written);
            for (var e : written.entrySet()) boosted.set(e.getKey(), effective(e.getKey(), e.getIntValue()));
            return boosted.toImmutable();
        }
    }

    private static final class BookArmor extends ArmorItem implements Scholarly {
        BookArmor(Type type) {
            super(BOOK, type, new Item.Properties().durability(type.getDurability(5))
                .component(DataComponents.UNBREAKABLE, new Unbreakable(true)));
        }
    }

    private static final class BookShield extends ShieldItem implements Scholarly {
        BookShield() { super(new Item.Properties().durability(336)); }
    }

    private static final class BookmarkSword extends SwordItem implements Scholarly {
        BookmarkSword() { super(Tiers.IRON, new Item.Properties().attributes(SwordItem.createAttributes(Tiers.IRON, 3, -2.4F))); }
    }

    private static void tooltip(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        if (!(stack.getItem() instanceof Scholarly) || stack.has(DataComponents.HIDE_TOOLTIP)) return;
        var lines = event.getToolTip();
        for (var entry : stack.getTagEnchantments().entrySet()) {
            int written = entry.getIntValue();
            int level = effective(entry.getKey(), written);
            if (level == written) continue;
            int line = lines.indexOf(Enchantment.getFullname(entry.getKey(), written));
            if (line >= 0) lines.set(line, Enchantment.getFullname(entry.getKey(), level));
        }
        if (!stack.has(DataComponents.HIDE_ADDITIONAL_TOOLTIP))
            lines.add(Component.translatable("tooltip.scriptorium.scholar_bonus").withStyle(ChatFormatting.DARK_AQUA));
    }
}
