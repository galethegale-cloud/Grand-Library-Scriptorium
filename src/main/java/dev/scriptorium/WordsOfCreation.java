package dev.scriptorium;

import java.util.function.Supplier;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

final class WordsOfCreation {
    enum Word { MANIFESTATION, DISSOLUTION, SUMMONING, BINDING }
    static final Supplier<WordLectern> MANIFESTATION=lectern("manifestation_lectern",Word.MANIFESTATION);
    static final Supplier<WordLectern> DISSOLUTION=lectern("dissolution_lectern",Word.DISSOLUTION);
    static final Supplier<WordLectern> SUMMONING=lectern("summoning_lectern",Word.SUMMONING);
    static final Supplier<WordLectern> BINDING=lectern("binding_lectern",Word.BINDING);
    static final Supplier<BlockEntityType<WordDesk>> ENTITY=Scriptorium.ENTITIES.register("word_lectern",
        ()->BlockEntityType.Builder.of(WordDesk::new,MANIFESTATION.get(),DISSOLUTION.get(),SUMMONING.get(),BINDING.get()).build(null));
    private static Supplier<WordLectern> lectern(String id,Word word){
        return NewContent.furniture(id,()->new WordLectern(BlockBehaviour.Properties.ofFullCopy(Blocks.LECTERN).noOcclusion(),word));
    }
    static void init(){}
}
