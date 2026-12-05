package dev.scriptorium;

import java.util.UUID;
import net.minecraft.world.entity.PathfinderMob;

interface FamiliarWorker {
    FamiliarCare care();
    FamiliarRunes runes();
    UUID familiarOwner();
    int runeBits();
    void runeBits(int bits);
    int careFlags();
    void careFlags(int value);
    default PathfinderMob mob(){return (PathfinderMob)this;}
    default boolean happy(){return (careFlags()&1)!=0;}
    default int pose(){return (careFlags()>>>1)&7;}
    default int giftIcon(){return careFlags()>>>4;}
}
