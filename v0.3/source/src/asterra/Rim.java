package asterra;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Resolve one-block neighbor accesses on active seams without loading a remote chunk during physics. */
public final class Rim {
    public record Peer(ServerLevel world,BlockPos position,Rotation rotation,Direction inward){}
    private record Notification(ServerLevel level,BlockPos target,BlockPos source){}
    private static final Map<Notification,Block> changes=new LinkedHashMap<>();
    private static final int H=Globe.HALF;

    public static Peer peer(Level level,BlockPos pos){
        int x=pos.getX(),z=pos.getZ();
        int dx=x==-H-1?-1:x==H?1:0,dz=z==-H-1?-1:z==H?1:0;
        if(Math.abs(dx)+Math.abs(dz)!=1)return null;
        if((dx!=0 && (z< -H || z>=H)) || (dz!=0 && (x< -H || x>=H)))return null;
        if(!(level instanceof ServerLevel src) || !src.getServer().isSameThread())return null;
        Globe face=Surface.face(src);if(face==null)return null;
        var dstFace=Globe.face(face.right.scale(dx).add(face.down.scale(dz)));
        var dst=src.getServer().getLevel(Surface.key(dstFace));if(dst==null)return null;
        Vec3 edge=Surface.dimVector(dstFace,face.normal);
        int ex=(int)edge.x,ez=(int)edge.z;
        int cos=-dx*ex-dz*ez,sin=-dz*ex+dx*ez;
        double u=x+.5-dx*H,v=z+.5-dz*H;
        var target=BlockPos.containing(ex*H+cos*u+sin*v,pos.getY(),ez*H-sin*u+cos*v);
        if(dst.getChunkSource().getChunkNow(target.getX()>>4,target.getZ()>>4)==null)return null;
        Rotation rot=cos==1?Rotation.NONE:cos==-1?Rotation.CLOCKWISE_180:sin==1?Rotation.COUNTERCLOCKWISE_90:Rotation.CLOCKWISE_90;
        return new Peer(dst,target,rot,Direction.fromDelta(-ex,0,-ez));
    }
    public static Rotation inverse(Rotation r){
        return r==Rotation.CLOCKWISE_90?Rotation.COUNTERCLOCKWISE_90:r==Rotation.COUNTERCLOCKWISE_90?Rotation.CLOCKWISE_90:r;
    }
    public static void neighbors(BlockEvent.NeighborNotifyEvent e){
        var pos=e.getPos();
        if(pos.getX()!=-H && pos.getX()!=H-1 && pos.getZ()!=-H && pos.getZ()!=H-1)return;
        if(!(e.getLevel() instanceof ServerLevel level)|| !level.getServer().isSameThread())return;
        for(Direction dir:e.getNotifiedSides()){
            Peer peer=peer(level,pos.relative(dir));if(peer==null)continue;
            changes.put(new Notification(peer.world,peer.position,peer.position.relative(peer.inward.getOpposite())),e.getState().getBlock());
        }
    }
    public static void flush(ServerTickEvent.Post event){
        if(changes.isEmpty())return;
        var batch=new LinkedHashMap<>(changes);changes.clear();
        batch.forEach((n,block)->{
            if(n.level.getServer()!=event.getServer() || !n.level.isLoaded(n.target))return;
            n.level.neighborChanged(n.target,block,n.source);
            var fluid=n.level.getFluidState(n.target);
            if(!fluid.isEmpty())n.level.scheduleTick(n.target,fluid.getType(),fluid.getType().getTickDelay(n.level));
        });
    }
    public static void clear(){changes.clear();}
}
