package dev.scriptorium;

import java.nio.file.*;
import java.lang.management.ManagementFactory;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("scriptorium")
@PrefixGameTestTemplate(false)
public class LibraryTickStudy {
    @GameTest(template="hall",timeoutTicks=260)
    public static void industrialLibrary(GameTestHelper h){
        var level=h.getLevel();
        var version=net.neoforged.fml.ModList.get().getModContainerById("scriptorium").orElseThrow().getModInfo().getVersion();
        try(var source=LibraryPort.class.getResourceAsStream("LibraryPort.class")){
            var digest=java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(source.readAllBytes()));
            Files.writeString(Path.of("runtime.txt"),version+" "+digest);
        }catch(Exception error){throw new IllegalStateException(error);}
        var origin=h.absolutePos(new BlockPos(3,3,3)).above(25);
        level.setBlockAndUpdate(origin,Bindery.PORT.get().defaultBlockState());
        var port=(BinderyEntity)level.getBlockEntity(origin);
        var bayList=new ArrayList<ShelfEntity>();
        for(int n=0;n<32;n++){
            var pos=origin.offset(1+n%4,n/16,n/4%4);
            level.setBlockAndUpdate(pos,Scriptorium.SHELF.get().defaultBlockState());
            var shelf=(ShelfEntity)level.getBlockEntity(pos);bayList.add(shelf);
            for(int slot=0;slot<6;slot++){
                var sample=new ItemStack(Items.PAPER,32);
                sample.set(DataComponents.CUSTOM_NAME,Component.literal("Catalogue "+(1000+(31-n)*6+slot)));
                var volume=new ItemStack(Scriptorium.VOLUME.get());
                StorageVolume.insert(volume,sample,32,false);
                shelf.mount(slot,volume);
            }
        }
        var elsewhere=origin.above(8);
        level.setBlockAndUpdate(elsewhere,Scriptorium.SHELF.get().defaultBlockState());
        var readers=new ArrayList<LibraryIndex>();
        for(int i=0;i<128;i++){var view=new LibraryIndex(level,elsewhere);view.refresh();readers.add(view);}
        // Simulate four outstanding requests by the same player, including waits for recipes/materials.
        var deskPos=origin.west();
        level.setBlockAndUpdate(deskPos,Bindery.COMBINER.get().defaultBlockState());
        var desk=(BinderyEntity)level.getBlockEntity(deskPos);
        var actor=new UUID(73,118);
        try(var source=new LibraryIndex(level,origin).identity(actor,false)){
            source.refresh();
            for(Item product:List.of(Items.GOLD_INGOT,Items.DIAMOND,Items.EMERALD,Items.IRON_INGOT))
                desk.addBatch(new ItemKey(new ItemStack(product)),source,actor);
        }
        h.assertTrue(port.port.getSlots()==193,"192 distinct filed items and insertion slot");
        var metrics=new ArrayList<String>();metrics.add("tick,interface_ns,dirty_ns,measured_bytes,checksum");
        var memory=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
        long thread=Thread.currentThread().threadId();
        h.onEachTick(()->{
            long tick=h.getTick();if(tick<3)return;
            if(tick==175){
                try{
                    Files.write(Path.of("tick-study.csv"),metrics);
                    long[] times=level.getServer().getTickTimesNanos();
                    Files.write(Path.of("whole-ticks.csv"),Arrays.stream(times).boxed().map(String::valueOf).toList());
                }catch(Exception e){throw new IllegalStateException(e);}
                readers.forEach(LibraryIndex::close);h.succeed();return;
            }
            long startBytes=memory.getThreadAllocatedBytes(thread), start=System.nanoTime();int checksum=0;
            for(int scanner=0;scanner<3;scanner++){
                int slots=port.port.getSlots();
                for(int i=0;i<slots;i++)checksum+=port.port.getStackInSlot(i).getCount();
            }
            long scanned=System.nanoTime();
            for(int n=0;n<32;n++)LibraryIndex.shelfChanged(level,bayList.get(n));
            long notified=System.nanoTime(), bytes=memory.getThreadAllocatedBytes(thread)-startBytes;
            h.assertTrue(checksum==3*192*32,"Every scan preserves live stack counts");
            if(tick>=55)metrics.add(tick+","+ (scanned-start)+","+(notified-scanned)+","+bytes+","+checksum);
        });
    }
}
