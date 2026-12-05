package dev.scriptorium;

import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

final class ArmillaryEntity extends BlockEntity {
    static final int CAPACITY=30970;
    UUID owner;long fuel;int progress;
    boolean bankExperience,formed,tickingArea;
    int buffer;
    double fraction,lastRate;
    long previewUntil;
    private LibraryIndex library;
    ArmillaryEntity(BlockPos p,BlockState s){super(Armillaries.TYPE.get(),p,s);}
    boolean large(){return getBlockState().is(Armillaries.LARGE.get());}
    void activate(Player p){if(!p.getUUID().equals(owner)){owner=p.getUUID();progress=0;setChanged();}}
    boolean canEdit(Player p){
        return p.mayBuild()&&level instanceof ServerLevel l&&l.mayInteract(p,worldPosition)&&
            (owner==null||owner.equals(p.getUUID())||l.getServer().getPlayerList().isOp(p.getGameProfile()))&&Connections.allowed(l,worldPosition,p,Connections.EDIT);
    }
    int interval(){return LibraryConfig.value(LibraryConfig.SMALL_PERIOD);}
    void tick(ServerLevel l){
        if(!large()){
            if(owner!=null){var p=l.getServer().getPlayerList().getPlayer(owner);if(p!=null)advance(p);}
            return;
        }
        if(!formed)return;
        if(Math.floorMod(l.getGameTime()+worldPosition.asLong(),20)!=0)return;
        pulse(l);
    }
    void pulse(ServerLevel l){
        if(!formed)return;
        if(tickingArea&&!LibraryConfig.on(LibraryConfig.ARMILLARY_LOAD))setLoading(l,false);
        if(ArmillarySite.get(l).invalidated(worldPosition)){disassemble(l);return;}
        int missing=ArmillarySite.inspect(l,worldPosition,true);if(missing<0)return;
        if(missing>0){disassemble(l);return;}
        lastRate=ArmillarySite.powered(l,worldPosition)?0:ArmillarySite.rate(l,worldPosition);
        harvest(l,lastRate);
    }
    void advance(Player p){
        if(large()||!p.getUUID().equals(owner)||!p.isAlive()||fuel<=0)return;fuel--;
        if(++progress>=interval()){
            progress=0;
            if(!bankExperience)p.giveExperienceLevels(1);
            else if(level instanceof ServerLevel l){int xp=p.getXpNeededForNextLevel();p.giveExperiencePoints((int)(xp-deposit(l,xp,false)));}
        }
        setChanged();
    }
    private long deposit(ServerLevel l,long amount,boolean linked){
        if(amount<=0)return 0;
        if(linked&&LibraryLinks.get(l).neighbors(worldPosition).stream().noneMatch(p->l.hasChunkAt(p)&&l.getBlockState(p).getBlock() instanceof CatalogueLectern))return 0;
        if(library==null)library=new LibraryIndex(l,worldPosition);
        library.identity(owner,false);library.refresh();
        long remainder=amount;var dest=(BlockPos)null;
        for(var shelf:library.shelvesFor(Connections.DEPOSIT)){
            for(int slot=0;slot<ShelfEntity.SLOTS;slot++){
                var book=shelf.book(slot);
                if(!(book.getItem() instanceof ResourceVolume v)||!v.kind.equals("experience")||v.infinite())continue;
                int have=v.amount(book),moved=(int)Math.min(remainder,Math.max(0,v.capacity()-have));
                if(moved==0)continue;
                v.set(book,have+moved);shelf.contentsChanged();remainder-=moved;
                if(dest==null&&shelf.getLevel()==l&&worldPosition.distSqr(shelf.getBlockPos())<=4096)dest=shelf.getBlockPos();
                if(remainder==0)break;
            }
            if(remainder==0)break;
        }
        if(linked&&dest!=null){
            var a=worldPosition.getCenter();var d=dest.getCenter().subtract(a);
            for(int i=1;i<=9;i++){var v=a.add(d.scale(i/10.0));l.sendParticles(ParticleTypes.ENCHANT,v.x,v.y+.15,v.z,0,.12,.22,.12,1);}
        }
        return amount-remainder;
    }
    void harvest(ServerLevel l,double raw){
        double generated=raw+fraction;long whole=(long)Math.floor(generated);
        long available=Math.min(whole,Long.MAX_VALUE-buffer)+buffer;
        long deposited=deposit(l,available,true);
        int next=(int)Math.min(CAPACITY,available-deposited);
        double nextFraction=next==CAPACITY?0:generated%1;
        if(next!=buffer||fraction!=nextFraction){
            boolean visible=next!=buffer;buffer=next;fraction=nextFraction;setChanged();
            if(visible)updateClient();
        }
    }
    boolean form(ServerLevel l,Player p){
        if(formed||!canEdit(p))return false;
        int missing=ArmillarySite.missing(l,worldPosition);
        if(missing!=0||ArmillarySite.get(l).overlaps(worldPosition)){
            preview(l);AtlasResearch.message(p,missing<0?"Load the complete 5 x 5 x 5 footprint.":missing>0?"Missing or obstructed positions: "+missing+". Gold marks the struts, violet the corners, red an obstruction.":"Another formed Armillary occupies this footprint.");return false;
        }
        for(var part:ArmillarySite.PARTS)if(!part.corner()){
            var pos=worldPosition.offset(part.offset());var s=l.getBlockState(pos);
            if(s.getValue(RotatedPillarBlock.AXIS)!=part.axis())l.setBlock(pos,s.setValue(RotatedPillarBlock.AXIS,part.axis()),Block.UPDATE_CLIENTS);
        }
        if(owner==null)owner=p.getUUID();ArmillarySite.get(l).add(worldPosition);ArmillarySite.get(l).showAssembly(l,worldPosition,true);formed=true;previewUntil=0;sync();
        AtlasResearch.message(p,"The seven rings are aligned.");return true;
    }
    void preview(ServerLevel l){previewUntil=l.getGameTime()+400;sync();}
    void setLoading(ServerLevel l,boolean on){
        if(tickingArea==on||on&&(!formed||!LibraryConfig.on(LibraryConfig.ARMILLARY_LOAD)))return;
        tickingArea=on;sync();ArmillarySite.tickets(l,worldPosition,on);
    }
    void disassemble(ServerLevel l){
        if(tickingArea)setLoading(l,false);
        ArmillarySite.get(l).remove(worldPosition);
        if(formed)ArmillarySite.get(l).showAssembly(l,worldPosition,false);
        int recover=buffer;formed=false;buffer=0;fraction=0;lastRate=0;sync();
        if(recover>0)ExperienceOrb.award(l,worldPosition.getCenter(),recover);
    }
    int withdraw(Player p,int n){
        if(!(level instanceof ServerLevel l)||!p.mayBuild()||!l.mayInteract(p,worldPosition)||!Connections.allowed(l,worldPosition,p,Connections.WITHDRAW))return 0;
        int moved=Math.min(Math.max(0,n),buffer);if(moved>0){buffer-=moved;sync();p.giveExperiencePoints(moved);}return moved;
    }
    private void updateClient(){if(level instanceof ServerLevel l)l.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);}
    private void sync(){setChanged();updateClient();}
    @Override public void setRemoved(){if(library!=null){library.close();library=null;}super.setRemoved();}
    public CompoundTag getUpdateTag(HolderLookup.Provider r){var t=new CompoundTag();t.putBoolean("Formed",formed);t.putInt("Buffer",buffer);t.putLong("Preview",previewUntil);return t;}
    public void handleUpdateTag(CompoundTag t,HolderLookup.Provider r){formed=t.getBoolean("Formed");buffer=Math.clamp(t.getInt("Buffer"),0,CAPACITY);previewUntil=t.getLong("Preview");}
    public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
    protected void saveAdditional(CompoundTag t,HolderLookup.Provider r){
        super.saveAdditional(t,r);if(owner!=null)t.putUUID("Owner",owner);t.putLong("Fuel",fuel);t.putInt("Progress",progress);t.putBoolean("BankExperience",bankExperience);
        t.putBoolean("Formed",formed);t.putInt("Buffer",buffer);t.putDouble("Fraction",fraction);t.putBoolean("TickArea",tickingArea);
    }
    protected void loadAdditional(CompoundTag t,HolderLookup.Provider r){
        super.loadAdditional(t,r);owner=t.hasUUID("Owner")?t.getUUID("Owner"):null;fuel=Math.max(0,t.getLong("Fuel"));bankExperience=t.getBoolean("BankExperience");progress=Math.max(0,t.getInt("Progress"));
        handleUpdateTag(t,r);double rest=t.getDouble("Fraction");fraction=rest>=0&&rest<1?rest:0;tickingArea=formed&&t.getBoolean("TickArea");
    }
}
