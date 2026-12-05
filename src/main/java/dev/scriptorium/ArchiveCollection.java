package dev.scriptorium;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

final class ArchiveCollection {
    final Map<Holder<Enchantment>, Integer> levels = new HashMap<>();
    final List<Holder<Enchantment>> entries;
    final List<ShelfEntity> fullShelves = new ArrayList<>();
    final List<Bank> banks = new ArrayList<>();
    final long experience;

    record Bank(ShelfEntity shelf, ItemStack book, ResourceVolume volume) {}

    ArchiveCollection(LibraryIndex index){this(index,Connections.CRAFT);}
    ArchiveCollection(LibraryIndex index,int right) {
        long balance = 0;
        for (var shelf : index.shelvesFor(right)) {
            int occupied = 0;
            for (int bay = 0; bay < ShelfEntity.SLOTS; bay++) {
                var book = shelf.book(bay);
                if (book.isEmpty()) continue;
                occupied++;
                read(book);
                var contents = StorageVolume.inscription(book);
                if (contents != null && contents.count() > 0) read(contents.item().sample());
                if (book.getItem() instanceof ResourceVolume volume && volume.kind.equals("experience")) {
                    banks.add(new Bank(shelf, book, volume));
                    balance += volume.amount(book);
                }
            }
            if (occupied == ShelfEntity.SLOTS) fullShelves.add(shelf);
        }
        experience = balance;
        entries = levels.keySet().stream().sorted(Comparator.comparing(Holder::getRegisteredName)).toList();
    }

    private void read(ItemStack sample) {
        for (var entry : EnchantmentHelper.getEnchantmentsForCrafting(sample).entrySet())
            levels.merge(entry.getKey(), entry.getIntValue(), Math::max);
    }

    static int limit(Enchantment enchant, int known, int existing, int shelves) {
        if (known <= 0) return 0;
        int nativeMax = enchant.getMaxLevel();
        int extra = nativeMax > 1 ? shelves / LibraryConfig.value(LibraryConfig.SHELVES_PER_LEVEL) : 0;
        int potential = known;
        if (known == existing) potential++;
        if (known >= nativeMax) potential = Math.max(potential, nativeMax + extra);
        return Math.min(Math.min(nativeMax + extra, LibraryConfig.value(LibraryConfig.ENCHANT_CAP)), potential);
    }

    int debit(int amount) {
        for (var bank : banks) {
            if (amount == 0) break;
            int stored = bank.volume.amount(bank.book);
            int take = Math.min(stored, amount);
            if (take > 0) {
                bank.volume.set(bank.book, stored - take);
                bank.shelf.contentsChanged();
                amount -= take;
            }
        }
        return amount;
    }

    void flourish(LibraryIndex index) {
        var pos = index.archiveDesk();
        var level = index.level;
        var centre = pos.getCenter();
        level.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1, 1);
        glyphs(index);
    }
    void glyphs(LibraryIndex index){
        glyphs(index,index.archiveDesk());
    }
    void glyphs(LibraryIndex index,net.minecraft.core.BlockPos pos){
        var level=index.level;var centre=pos.getCenter();
        level.sendParticles(ParticleTypes.ENCHANT, centre.x, centre.y + .55, centre.z, 8, .45, .4, .45, .5);
        // The enchant particle follows its velocity vector backwards, ending at its spawn point.
        var nearby=index.shelvesFor(Connections.CRAFT).stream().filter(s->s.getLevel()==level&&s.getBlockPos().distSqr(pos)<=4096).toList();
        int rays = Math.min(96, nearby.size() * 3);
        for (int i = 0; i < rays; i++) {
            var source = nearby.get(level.random.nextInt(nearby.size())).getBlockPos().getCenter();
            var delta = source.subtract(centre);
            level.sendParticles(ParticleTypes.ENCHANT, centre.x, centre.y + .55, centre.z, 0,
                delta.x + level.random.nextDouble() - .5, delta.y + level.random.nextDouble(), delta.z + level.random.nextDouble() - .5, 1);
        }
    }
}
