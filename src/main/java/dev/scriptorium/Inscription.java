package dev.scriptorium;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

record Inscription(ItemKey item, int count) {
    static final Codec<Inscription> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        ItemStack.SINGLE_ITEM_CODEC.xmap(ItemKey::new, ItemKey::sample).fieldOf("item").forGetter(Inscription::item),
        Codec.intRange(0, Integer.MAX_VALUE).fieldOf("count").forGetter(Inscription::count)
    ).apply(instance, Inscription::new));

    static final StreamCodec<RegistryFriendlyByteBuf, Inscription> STREAM_CODEC = StreamCodec.composite(
        ItemStack.STREAM_CODEC.map(ItemKey::new, ItemKey::sample), Inscription::item,
        ByteBufCodecs.VAR_INT, Inscription::count, Inscription::new
    );
}
