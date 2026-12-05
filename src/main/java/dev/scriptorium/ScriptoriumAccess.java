package dev.scriptorium;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;

/** Server-thread integration entry points for loaded libraries. A null actor uses automation permissions. */
public final class ScriptoriumAccess {
    private ScriptoriumAccess(){}
    /** Supply the timber of an opaque third-party configured tree feature during common setup. */
    public static void registerTreeTimber(net.minecraft.resources.ResourceLocation configuredFeature,
            net.minecraft.world.level.block.Block log,net.minecraft.world.level.block.Block planks,net.minecraft.world.level.block.Block leaves){
        TreePalette.extensions.put(Objects.requireNonNull(configuredFeature),new TreePalette(Objects.requireNonNull(log),Objects.requireNonNull(planks),Objects.requireNonNull(leaves)));
    }
    public record Stock(ItemStack sample,long amount){}
    private static LibraryIndex open(ServerLevel level,BlockPos pos,ServerPlayer actor,int permission){
        if(!level.getServer().isSameThread()||!level.hasChunkAt(pos)||!(level.getBlockState(pos).getBlock() instanceof LibraryBlock))return null;
        boolean remote=actor!=null&&(actor.level()!=level||pos.distToCenterSqr(actor.position())>64);
        var lib=new LibraryIndex(level,pos).identity(actor==null?null:actor.getUUID(),remote);
        if(lib.allows(permission|(remote?Connections.REMOTE:0)))return lib;lib.close();return null;
    }
    public static List<Stock> list(ServerLevel level,BlockPos pos,ServerPlayer actor,String query){
        try(var lib=open(level,pos,actor,Connections.VIEW)){
            if(lib==null)return List.of();
            return lib.matching(query).stream().map(key->new Stock(key.sample().copy(),lib.available(key,Connections.VIEW))).toList();
        }
    }
    /** Returns the accepted count; the caller retains ownership of the input stack. Never routes to Oblivion. */
    public static int deposit(ServerLevel level,BlockPos pos,ServerPlayer actor,ItemStack stack,boolean simulate){
        try(var lib=open(level,pos,actor,Connections.DEPOSIT)){return lib==null?0:lib.fileRetained(stack,simulate);}
    }
    public static ItemStack withdraw(ServerLevel level,BlockPos pos,ServerPlayer actor,ItemStack sample,int count,boolean simulate){
        if(sample.isEmpty()||count<=0)return ItemStack.EMPTY;
        try(var lib=open(level,pos,actor,Connections.WITHDRAW)){return lib==null?ItemStack.EMPTY:lib.withdraw(new ItemKey(sample),count,simulate);}
    }
    public static boolean order(ServerLevel level,BlockPos pos,ServerPlayer actor,ItemStack product){
        if(product.isEmpty())return false;
        try(var lib=open(level,pos,actor,Connections.CRAFT)){return lib!=null&&new LibraryCrafting(lib).enqueue(new ItemKey(product),actor==null?null:actor.getUUID());}
    }
}
