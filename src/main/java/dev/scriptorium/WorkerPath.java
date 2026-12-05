package dev.scriptorium;

import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.pathfinder.Path;

final class WorkerPath {
    static boolean inReach(Mob worker,BlockPos target){
        return worker.distanceToSqr(target.getCenter())<=9&&visibleFrom(worker,worker.getEyePosition(),target);
    }
    private static boolean visibleFrom(Mob worker,net.minecraft.world.phys.Vec3 eye,BlockPos target){
        var hit=worker.level().clip(new net.minecraft.world.level.ClipContext(eye,target.getCenter(),net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,worker));
        return hit.getType()==net.minecraft.world.phys.HitResult.Type.MISS||hit.getBlockPos().equals(target);
    }
    static Path approach(Mob worker,BlockPos target){
        var stands=new HashSet<BlockPos>();
        for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)for(int dy=-1;dy<=1;dy++){
            if(dx==0&&dz==0||dx*dx+dz*dz>5)continue;
            var pos=target.offset(dx,dy,dz);
            if(worker.level().hasChunkAt(pos)&&visibleFrom(worker,new net.minecraft.world.phys.Vec3(pos.getX()+.5,pos.getY()+worker.getEyeHeight(),pos.getZ()+.5),target)&&!worker.level().getBlockState(pos.below()).getCollisionShape(worker.level(),pos.below()).isEmpty()&&
               worker.level().noCollision(worker,worker.getBoundingBox().move(pos.getX()+.5-worker.getX(),pos.getY()-worker.getY(),pos.getZ()+.5-worker.getZ())))stands.add(pos);
        }
        if(stands.isEmpty())return null;
        var path=worker.getNavigation().createPath(stands,0);
        return path!=null&&path.canReach()?path:null;
    }
}
