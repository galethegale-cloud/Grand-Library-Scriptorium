package dev.scriptorium;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.item.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleMenuProvider;
final class Wireless {
    static boolean enabled(ItemStack s){return s.getItem() instanceof Compendium&&Atlases.tag(s).getBoolean("Wireless");}
    static void pair(ItemStack bag,ServerLevel l,BlockPos pos){Atlases.edit(bag,t->{t.putString("LibraryDimension",l.dimension().location().toString());t.putLong("LibraryDesk",pos.asLong());});}
    static LibraryIndex pairedIndex(Player p,ItemStack bag){
        return enabled(bag)?utilityIndex(p,bag,false):null;
    }
    static LibraryIndex utilityIndex(Player p,ItemStack bag,boolean quiet){
        if(!(p instanceof ServerPlayer sp)||!Compendium.carried(p,bag))return null;var tag=Atlases.tag(bag);
        var id=ResourceLocation.tryParse(tag.getString("LibraryDimension"));ServerLevel l=id==null?null:sp.getServer().getLevel(ResourceKey.create(Registries.DIMENSION,id));var pos=BlockPos.of(tag.getLong("LibraryDesk"));
        if(l==null||!tag.contains("LibraryDesk")||!l.hasChunkAt(pos)||!(l.getBlockState(pos).getBlock() instanceof CatalogueLectern)){if(!quiet)AtlasResearch.message(p,"The paired lectern must be loaded. Sneak-use this book on a lectern to pair it.");return null;}
        var library=new LibraryIndex(l,pos).identity(p.getUUID(),true);
        if(library.allows(Connections.REMOTE))return library;
        library.close();if(!quiet)Connections.message(p,"denied");return null;
    }
    static boolean matches(ItemStack bag,LibraryIndex index){
        var t=Atlases.tag(bag);return t.contains("LibraryDesk")&&t.getLong("LibraryDesk")==index.origin.asLong()&&t.getString("LibraryDimension").equals(index.level.dimension().location().toString());
    }
    static double rate(){return LibraryConfig.SPEC.isLoaded()?LibraryConfig.WIRE_COST.get():.02;}
    static int affordable(ItemStack bag,Player p,int n){if(bag.isEmpty()||rate()==0||p.getAbilities().instabuild)return n;
        double balance=Atlases.tag(bag).getDouble("Credit")+ResourceVolume.playerPoints(p);
        return (int)Math.min(n,Math.floor((balance+1e-8)/rate()));}
    static void charge(ItemStack bag,Player p,int n){if(bag.isEmpty()||n==0||rate()==0||p.getAbilities().instabuild)return;
        double owed=n*rate()-Atlases.tag(bag).getDouble("Credit");int pay=Math.max(0,(int)Math.ceil(owed-1e-8));
        if(pay>0)p.giveExperiencePoints(-pay);Atlases.edit(bag,t->t.putDouble("Credit",Math.max(0,pay-owed)));p.getInventory().setChanged();
    }
}
