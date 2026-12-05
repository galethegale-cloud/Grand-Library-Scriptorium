package dev.scriptorium;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

final class ArchiveGuardian extends Monster {
    ArchiveGuardian(EntityType<? extends Monster> type,Level level){super(type,level);setPersistenceRequired();}
    static AttributeSupplier.Builder attributes(boolean keeper){
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,keeper?26:14)
            .add(Attributes.ATTACK_DAMAGE,keeper?4:2).add(Attributes.MOVEMENT_SPEED,keeper?.27:.31)
            .add(Attributes.FOLLOW_RANGE,18).add(Attributes.SCALE,keeper?1:1.25);
    }
    @Override public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag){
        super.addAdditionalSaveData(tag);if(hasRestriction())tag.putLong("LibraryHome",getRestrictCenter().asLong());
    }
    @Override public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag){
        super.readAdditionalSaveData(tag);if(tag.contains("LibraryHome"))restrictTo(net.minecraft.core.BlockPos.of(tag.getLong("LibraryHome")),16);
    }
    protected void registerGoals(){
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(2,new MeleeAttackGoal(this,1.1,false));
        goalSelector.addGoal(4,new MoveTowardsRestrictionGoal(this,.95));
        goalSelector.addGoal(6,new WaterAvoidingRandomStrollGoal(this,.78));
        goalSelector.addGoal(8,new LookAtPlayerGoal(this,Player.class,8));
        targetSelector.addGoal(1,new HurtByTargetGoal(this));
        targetSelector.addGoal(2,new NearestAttackableTargetGoal<>(this,Player.class,true));
    }
}
