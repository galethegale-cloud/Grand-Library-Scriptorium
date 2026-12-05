package dev.scriptorium;

import java.util.*;
import java.util.function.Supplier;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** The Library Interface's fluid capability. Each external handler is visited only once per transfer. */
final class NetworkFluids implements IFluidHandler {
    private final Supplier<LibraryIndex> library;
    private static final ThreadLocal<Boolean> ACTIVE=ThreadLocal.withInitial(()->false);
    NetworkFluids(Supplier<LibraryIndex> library){this.library=library;}
    private <T> T guarded(Supplier<T> action,T empty) {
        if(ACTIVE.get())return empty;
        ACTIVE.set(true);try{return action.get();}finally{ACTIVE.remove();}
    }
    private static List<IFluidHandler> handlers(LibraryIndex index){return handlers(index,Connections.VIEW);}
    private static List<IFluidHandler> handlers(LibraryIndex index,int rights) {
        if(index==null)return List.of();
        index.refresh();
        var volumes=new ArrayList<VolumeTank>();
        for(var shelf:index.shelvesFor(rights))for(int bay=0;bay<ShelfEntity.SLOTS;bay++) {
            var book=shelf.book(bay);
            if(book.getItem() instanceof ResourceVolume v && v.kind.equals("fluid"))volumes.add(new VolumeTank(book,shelf::contentsChanged));
        }
        volumes.sort(Comparator.<VolumeTank>comparingInt(t->-IndexingBookmark.routingRank(t.stack))
            .thenComparing(t->t.book.fluid(t.stack).isEmpty()));
        var all=new ArrayList<IFluidHandler>(volumes);
        for(var handler:index.external.tanks(rights).values())if(!(handler instanceof NetworkFluids))all.add(handler);
        return all;
    }
    static long quantity(LibraryIndex lib,FluidStack liquid){
        long n=0;
        for(var h:handlers(lib))for(int i=0;i<h.getTanks();i++){
            var f=h.getFluidInTank(i);if(!FluidStack.isSameFluidSameComponents(f,liquid))continue;
            if(h instanceof VolumeTank tank&&tank.book.infinite())return Long.MAX_VALUE;
            n+=f.getAmount();
        }
        return n;
    }
    private record Tank(IFluidHandler handler,int slot) {}
    private Tank at(int n) {
        if(n<0)return null;
        for(var h:handlers(library.get())){if(n<h.getTanks())return new Tank(h,n);n-=h.getTanks();}
        return null;
    }
    public int getTanks(){return guarded(()->handlers(library.get()).stream().mapToInt(IFluidHandler::getTanks).sum(),0);}
    public FluidStack getFluidInTank(int n){return guarded(()->{var t=at(n);return t==null?FluidStack.EMPTY:t.handler.getFluidInTank(t.slot);},FluidStack.EMPTY);}
    public int getTankCapacity(int n){return guarded(()->{var t=at(n);return t==null?0:t.handler.getTankCapacity(t.slot);},0);}
    public boolean isFluidValid(int n,FluidStack f){return guarded(()->{var t=at(n);return t!=null&&t.handler.isFluidValid(t.slot,f);},false);}
    public int fill(FluidStack f,FluidAction action){
        if(f.isEmpty())return 0;
        return guarded(()->{
            var index=library.get();if(index==null)return 0;
            int done=0;for(var h:handlers(index,index.creditRight())){
                done+=h.fill(f.copyWithAmount(f.getAmount()-done),action);
                if(done==f.getAmount())return done;
            }
            return index.voidsFluid(f)?f.getAmount():done;
        },0);
    }
    private static FluidStack drain(List<IFluidHandler> handlers,FluidStack f,FluidAction action) {
        if(f.isEmpty())return FluidStack.EMPTY;
        int done=0;for(var h:handlers){
            done+=h.drain(f.copyWithAmount(f.getAmount()-done),action).getAmount();
            if(done==f.getAmount())break;
        }
        return done==0?FluidStack.EMPTY:f.copyWithAmount(done);
    }
    public FluidStack drain(FluidStack f,FluidAction a){return guarded(()->drain(handlers(library.get(),Connections.WITHDRAW),f,a),FluidStack.EMPTY);}
    public FluidStack drain(int max,FluidAction a){
        if(max<=0)return FluidStack.EMPTY;
        return guarded(()->{var all=handlers(library.get(),Connections.WITHDRAW);for(var h:all)for(int i=0;i<h.getTanks();i++){
            var f=h.getFluidInTank(i);if(!f.isEmpty()){var result=drain(all,f.copyWithAmount(max),a);if(!result.isEmpty())return result;}
        }return FluidStack.EMPTY;},FluidStack.EMPTY);
    }
}
