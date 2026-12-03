package asterra;
import net.minecraft.core.BlockPos;
import net.minecraft.commands.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import qouteall.imm_ptl.core.api.PortalAPI;
import qouteall.imm_ptl.core.portal.Portal;
import qouteall.imm_ptl.core.portal.global_portals.GlobalPortalStorage;
import qouteall.q_misc_util.my_util.DQuaternion;
import static java.lang.Math.*;
import java.util.Locale;

public final class Surface {
    static final Vec3 UP=new Vec3(0,1,0);
    static final String STARS="asterra.test_stars";
    static String name(Globe face){return face.name().toLowerCase(Locale.ROOT);}
    static ResourceKey<Level> key(Globe f){
        return ResourceKey.create(Registries.DIMENSION,ResourceLocation.fromNamespaceAndPath("asterra",name(f)));
    }
    public static Globe face(ServerLevel l){
        return l.getChunkSource().getGenerator().getBiomeSource() instanceof FaceBiomes b?b.face:null;
    }
    static Vec3 dimVector(Globe face,Vec3 v){return new Vec3(v.dot(face.right),0,v.dot(face.down));}
    public static void opened(ServerStartedEvent event){
        MinecraftServer s=event.getServer();
        for(Globe face:Globe.values()){
            var level=s.getLevel(key(face));
            if(level==null || face(level)!=face)continue;
            for(int[] dir:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
                int dx=dir[0],dz=dir[1];
                String tag="asterra.edge."+dx+"."+dz;
                if(GlobalPortalStorage.get(level).data.stream().anyMatch(p->p.getTags().contains(tag)))continue;
                Vec3 outward=face.right.scale(dx).add(face.down.scale(dz));
                Globe target=Globe.face(outward);
                if(s.getLevel(key(target))==null)continue;
                Vec3 targetEdge=dimVector(target,face.normal);
                double yaw=atan2(-targetEdge.x,-targetEdge.z)-atan2(dx,dz);
                int half=Globe.HALF;
                double height=level.getHeight(),mid=level.getMinBuildHeight()+height*.5;
                Portal p=new Portal(Portal.ENTITY_TYPE,level);
                p.setOriginPos(new Vec3(half*dx,mid,half*dz));
                p.setOrientationAndSize(new Vec3(-dz,0,dx),UP,2*half,height);
                PortalAPI.setPortalTransformation(p,key(target),new Vec3(half*targetEdge.x,mid,half*targetEdge.z),DQuaternion.rotationByDegrees(UP,toDegrees(yaw)),1);
                p.addTag(tag);PortalAPI.addGlobalPortal(level,p);
            }
        }
    }
    private static int report(CommandSourceStack source){
        Globe f=face(source.getLevel());
        if(f==null){source.sendFailure(Component.literal("Enter the Asterra Globe using /asterra enter."));return 0;}
        Vec3 pos=source.getPosition(),n=f.point(pos.x,pos.z);
        source.sendSuccess(()->Component.literal(String.format(Locale.ROOT,"%s | %.4f° latitude, %.4f° longitude | pole star altitude %.4f°",name(f),toDegrees(asin(n.y)),toDegrees(atan2(n.z,n.x)),toDegrees(asin(n.y)))),false);
        return 1;
    }
    public static void commands(RegisterCommandsEvent e){
        var cmd=Commands.literal("asterra");
        cmd.then(Commands.literal("where").executes(c->report(c.getSource())));
        cmd.then(Commands.literal("stars").executes(c->{
            ServerPlayer p=c.getSource().getPlayerOrException();if(face(p.serverLevel())==null)return report(c.getSource());
            if(!p.removeTag(STARS))p.addTag(STARS);
            p.sendSystemMessage(Component.literal("Test stars "+(p.getTags().contains(STARS)?"on":"off")));return 1;
        }));
        cmd.then(Commands.literal("enter").executes(c->{
            ServerPlayer p=c.getSource().getPlayerOrException();
            if(face(p.serverLevel())!=null){p.sendSystemMessage(Component.literal("You are already on the globe."));return 0;}
            return enter(p)?1:0;
        }));
        e.getDispatcher().register(cmd);
    }
    static boolean enter(ServerPlayer p){
        var terrain=com.realtectonics.mod.RealTectonics.terrainOrNull();
        if(terrain==null || p.server.getLevel(key(Globe.PRIME))==null){
            p.sendSystemMessage(Component.literal("Choose the Asterra Globe world preset."));return false;
        }
        double lat=toRadians(terrain.latitude(0));
        Vec3 n=new Vec3(cos(lat),sin(lat),0);
        Globe f=Globe.face(n);
        var l=p.server.getLevel(key(f));
        int x=(int)floor(f.x(n)),z=(int)floor(f.z(n));
        l.getChunk(Math.floorDiv(x,16),Math.floorDiv(z,16));
        int y=l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
        p.teleportTo(l,x+.5,y+1,z+.5,p.getYRot(),0);
        p.setRespawnPosition(key(f),new BlockPos(x,y+1,z),0,true,false);
        p.addTag("asterra.arrived");return true;
    }
    /** A diagonal through a three-face vertex can miss both finite portal rectangles. */
    private static void recoverEdge(ServerPlayer p,Globe old){
        if(Math.max(abs(p.getX()),abs(p.getZ()))<=Globe.HALF+1)return;
        Vec3 n=old.point(p.getX(),p.getZ());
        Globe next=Globe.face(n);
        if(old==next)return;
        var target=p.server.getLevel(key(next));if(target==null)return;
        var a=old.frame(n);var b=next.frame(n);
        double yaw=toRadians(p.getYRot());
        Vec3 heading=b.toLocal(a.toPlanet(new Vec3(-sin(yaw),0,cos(yaw))));
        Vec3 speed=b.toLocal(a.toPlanet(p.getDeltaMovement()));
        double x=Math.clamp(next.x(n),-Globe.HALF+.35,Globe.HALF-.35);
        double z=Math.clamp(next.z(n),-Globe.HALF+.35,Globe.HALF-.35);
        float newYaw=(float)toDegrees(atan2(-heading.x,heading.z));
        float pitch=p.getXRot();
        PortalAPI.teleportEntity(p,target,new Vec3(x,p.getY(),z));
        p.connection.teleport(x,p.getY(),z,newYaw,pitch);
        p.setDeltaMovement(speed);p.hurtMarked=true;
    }
    public static void tick(PlayerTickEvent.Post e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        if(p.tickCount==10 && p.serverLevel().dimension()==Level.OVERWORLD && !p.getTags().contains("asterra.arrived") && p.server.getLevel(key(Globe.PRIME))!=null)enter(p);
        Globe face=face(p.serverLevel());if(face==null)return;
        recoverEdge(p,face);
        if(p.tickCount%4!=0||!p.getTags().contains(STARS))return;
        face=face(p.serverLevel());
        Vec3 n=face.point(p.getX(),p.getZ());
        // Frozen meridian fixture: the stars stay fixed in planet coordinates during a walking experiment.
        for(Vec3 star:new Vec3[]{UP,new Vec3(.8,0,.6)}){
            Vec3 v=face.local(n,star);if(v.y<0)continue;
            Vec3 spot=p.getEyePosition().add(v.scale(40));
            p.serverLevel().sendParticles(p,star==UP?ParticleTypes.END_ROD:ParticleTypes.FLAME,true,spot.x,spot.y,spot.z,1,0,0,0,0);
        }
    }
}
