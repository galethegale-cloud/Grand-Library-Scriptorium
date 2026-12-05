package dev.scriptorium;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;

final class FamiliarCare {
    static final int IDLE=0, ASKING=1, SCRITCHED=2, DRINKING=3, PRESENTING=4;
    private static final net.minecraft.resources.ResourceLocation SPEED=Scriptorium.id("happy_worker");
    static final Item[] GIFTS={Items.PAPER,Items.STICK,Items.FEATHER,Items.IRON_NUGGET,Items.GOLD_NUGGET,Items.AMETHYST_SHARD};
    final FamiliarWorker worker;
    long happyUntil,nextVisit;
    private long poseUntil,pursueUntil,invitationUntil;
    private BlockPos font;
    private boolean pursuingOwner,returnHome;
    private int gift=-1;
    FamiliarCare(FamiliarWorker worker){this.worker=worker;}
    static boolean pulse(long tick,long offset,int period,int bonus){
        int denominator=100*period,rate=100+bonus;
        long phase=Math.floorMod(tick,denominator)+Math.floorMod(offset,denominator);
        return phase*rate%denominator<rate;
    }
    int happinessBonus(){return worker.happy()?LibraryConfig.value(LibraryConfig.HAPPY_BONUS):0;}
    int bonus(){return happinessBonus()+15*worker.runes().rank(worker instanceof BookWorm?FamiliarRunes.Rune.HASTE:FamiliarRunes.Rune.DILIGENCE);}
    private void pose(int pose,long until){
        worker.careFlags((worker.careFlags()&1)|(pose<<1)|(pose==PRESENTING?(gift+1)<<4:0));poseUntil=until;
    }
    void clock(ServerLevel level){
        long now=level.getGameTime();
        if(nextVisit==0&&worker.familiarOwner()!=null)nextVisit=now+interval();
        boolean happy=now<happyUntil;
        if(happy!=worker.happy())worker.careFlags((worker.careFlags()&~1)|(happy?1:0));
        var speed=worker.mob().getAttribute(Attributes.MOVEMENT_SPEED);
        if(speed!=null){
            var previous=speed.getModifier(SPEED);double amount=(happinessBonus()+15*worker.runes().rank(FamiliarRunes.Rune.HASTE))/100.0;
            if(amount==0){if(previous!=null)speed.removeModifier(SPEED);}
            else if(previous==null||Double.compare(previous.amount(),amount)!=0)
                speed.addOrUpdateTransientModifier(new AttributeModifier(SPEED,amount,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        if((worker.pose()==DRINKING||worker.pose()==SCRITCHED)&&now>=poseUntil)pose(IDLE,0);
    }
    boolean hungry(ServerLevel level){return worker.familiarOwner()!=null && happyUntil<=level.getGameTime() && worker.mob().isAlive();}
    void fed(ServerLevel level,boolean pauseForSip){
        long now=level.getGameTime();happyUntil=now+LibraryConfig.value(LibraryConfig.HAPPY_TICKS);
        clock(level);
        if(pauseForSip){stopPursuit();pose(DRINKING,now+22);returnHome=true;}font=null;
        var mob=worker.mob();
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER,mob.getX(),mob.getY()+mob.getBbHeight(),mob.getZ(),5,.22,.13,.22,.015);
        mob.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP,.35f,1.35f);
    }
    boolean interested(long now){return font!=null||pursuingOwner||worker.pose()!=IDLE||nextVisit==0||now>=nextVisit;}
    void invite(ServerLevel level,BlockPos pos){
        if(!hungry(level))return;
        var mob=worker.mob();long now=level.getGameTime();
        if(font==null||now>invitationUntil||pos.distToCenterSqr(mob.position())<font.distToCenterSqr(mob.position())||font.equals(pos)){
            font=pos.immutable();invitationUntil=now+50;
        }
    }
    void bell(ServerLevel level){endVisit(level.getGameTime(),interval());font=null;returnHome=true;}
    boolean returnHome(){return returnHome;}
    void home(){returnHome=false;}
    private void stopPursuit(){
        if(pursuingOwner||font!=null)worker.mob().getNavigation().stop();
        pursuingOwner=false;font=null;
    }
    void working(ServerLevel level){
        if(pursuingOwner||font!=null||worker.pose()!=IDLE){
            stopPursuit();pose(IDLE,0);
        }
        returnHome=false;
    }
    private long interval(){
        var rand=worker.mob().getRandom();
        int base=worker instanceof BookKeeper?LibraryConfig.value(LibraryConfig.GIFT_COOLDOWN):1000;
        return base+rand.nextInt(base/2+1);
    }
    boolean idle(ServerLevel level){
        long now=level.getGameTime();var mob=worker.mob();
        if(nextVisit==0)nextVisit=now+interval();
        if(worker.pose()==DRINKING||worker.pose()==SCRITCHED)return true;
        if(font!=null){
            if(now<=invitationUntil && hungry(level) && level.hasChunkAt(font) && level.getBlockEntity(font) instanceof FontEntity basin){
                if(WorkerPath.inReach(mob,font)) {if(basin.serve(worker,true))return true;}
                else if(!(mob instanceof BookWorm worm&&worm.isOrderedToSit())){
                    var path=WorkerPath.approach(mob,font);
                    if(path!=null){if(pursuingOwner){pursuingOwner=false;pose(IDLE,0);}mob.getNavigation().moveTo(path,1);returnHome=true;return true;}
                }
            }
            font=null;
        }
        if(now<nextVisit && !pursuingOwner)return false;
        var owner=worker.familiarOwner()==null?null:level.getPlayerByUUID(worker.familiarOwner());
        return visit(level,owner);
    }
    boolean visit(ServerLevel level,Player owner){
        var mob=worker.mob();long now=level.getGameTime();
        if(!pursuingOwner&&now<nextVisit)return false;
        if(owner==null||!owner.isAlive()||owner.isSpectator()||!owner.getUUID().equals(worker.familiarOwner())||
                owner.level()!=level||mob.distanceToSqr(owner)>144 || pursuingOwner&&now>pursueUntil){
            endVisit(now,100);return false;
        }
        if(!pursuingOwner){pursuingOwner=true;pursueUntil=now+160;}
        mob.getLookControl().setLookAt(owner,30,30);returnHome=true;
        if(mob.distanceToSqr(owner)>6.25||!mob.hasLineOfSight(owner)){
            if(!mob.getNavigation().moveTo(owner,1.0)){endVisit(now,100);return false;}return true;
        }
        mob.getNavigation().stop();
        if(worker instanceof BookKeeper){
            if(worker.pose()!=PRESENTING){
                if(gift<0)gift=rollGift(mob.getRandom());
                pose(PRESENTING,now+20);return true;
            }
            if(now>=poseUntil)give(level,owner);
        }else if(worker.pose()!=ASKING)pose(ASKING,now+70);
        else if(now>=poseUntil)endVisit(now,interval());
        return true;
    }
    static int rollGift(RandomSource random){return random.nextInt(256)==0?GIFTS.length-1:random.nextInt(GIFTS.length-1);}
    boolean give(ServerLevel level,Player owner){
        var mob=worker.mob();if(worker.pose()!=PRESENTING||gift<0||owner==null||!owner.getUUID().equals(worker.familiarOwner())||
                owner.level()!=level||!owner.isAlive()||owner.isSpectator()||mob.distanceToSqr(owner)>6.25||!mob.hasLineOfSight(owner))return false;
        var drop=new ItemEntity(level,owner.getX(),owner.getY()+.35,owner.getZ(),new ItemStack(GIFTS[gift]));
        drop.setTarget(owner.getUUID());drop.setPickUpDelay(4);
        if(!level.addFreshEntity(drop))return false;
        gift=-1;endVisit(level.getGameTime(),interval());
        mob.playSound(SoundEvents.BOOK_PAGE_TURN,.5f,1.25f);return true;
    }
    boolean scritch(ServerLevel level,Player owner){
        if(worker.pose()!=ASKING||!owner.getUUID().equals(worker.familiarOwner()))return false;
        long now=level.getGameTime();endVisit(now,interval());pose(SCRITCHED,now+30);
        var m=worker.mob();level.sendParticles(ParticleTypes.HEART,m.getX(),m.getY()+m.getBbHeight(),m.getZ(),4,.16,.1,.16,.01);
        return true;
    }
    private void endVisit(long now,long interval){stopPursuit();pose(IDLE,0);nextVisit=now+interval;}
    void status(Player p){
        long seconds=Math.max(0,happyUntil-p.level().getGameTime()+19)/20;
        p.displayClientMessage(seconds>0?Component.translatable("msg.scriptorium.happy",seconds/60,String.format(java.util.Locale.ROOT,"%02d",seconds%60)):Component.translatable("msg.scriptorium.neutral"),true);
    }
    void save(CompoundTag t){t.putLong("HappyUntil",happyUntil);t.putLong("NextVisit",nextVisit);if(gift>=0)t.putInt("Gift",gift);}
    void load(CompoundTag t){
        happyUntil=t.getLong("HappyUntil");nextVisit=t.getLong("NextVisit");
        gift=t.contains("Gift")?t.getInt("Gift"):-1;if(gift<0||gift>=GIFTS.length)gift=-1;
        font=null;pursuingOwner=false;returnHome=false;pose(IDLE,0);
    }
}
