package asterra;
import com.realtectonics.sim.*;
import net.minecraft.world.phys.Vec3;
import java.nio.file.Path;
import java.util.Locale;

public final class SurveyFixtures {
    private static void check(boolean condition,String message){
        if(!condition)throw new AssertionError(message);
    }
    public static void main(String[] args)throws Exception{
        var d=PlanetData.load(Path.of(args[0]));
        Terrain t=new Terrain(d,42,1,1,2);
        int positions=0;
        for(Globe face:Globe.values()){
            int[] points={-4096,-4095,-3800,-2952,-129,-1,0,1,128,3712,4084,4094,4095};
            for(int x:points)for(int z:points){
                var geo=Geography.of(face.point(x+.5,z+.5));
                var site=geo.site();
                check(site.face()==face && site.x()==x && site.z()==z,"map address round trip "+site);
                positions++;
            }
        }
        check(new Geography(0,.5).site().equals(new Geography(1,.5).site()),"date line");
        check(new Geography(.75,0).site().face()==Globe.NORTH && new Geography(.25,1).site().face()==Globe.SOUTH,"poles");
        System.out.println("Exact map cell round trips: "+positions);
        var outlet=new Drainage(d);
        int edges=0,rivers=0;
        double error=0;
        for(Globe f:Globe.values())for(int dx:new int[]{-1,0,1})for(int dz:new int[]{-1,0,1}){
            if(Math.abs(dx)+Math.abs(dz)!=1)continue;
            var next=Globe.face(f.right.scale(dx).add(f.down.scale(dz)));
            for(int k=-4000;k<=4000;k+=8){
                int x=dx*4096+Math.abs(dz)*k,z=dz*4096+Math.abs(dx)*k;
                Vec3 n=f.point(x,z);
                double otherX=next.x(n),otherZ=next.z(n);
                error=Math.max(error,Globe.distance(n,next.point(otherX,otherZ)));
                for(Vec3 star:new Vec3[]{new Vec3(0,1,0),new Vec3(.8,0,.6)}){
                    var old=f.local(n,star);var fresh=next.local(n,star);
                    var targetEdge=new Vec3(f.normal.dot(next.right),0,f.normal.dot(next.down));
                    double angle=Math.atan2(-targetEdge.x,-targetEdge.z)-Math.atan2(dx,dz);
                    Vec3 rotated=new Vec3(old.x*Math.cos(angle)+old.z*Math.sin(angle),old.y,old.z*Math.cos(angle)-old.x*Math.sin(angle));
                    check(rotated.distanceTo(fresh)<1e-8,"star jumped at "+f+"/"+next);
                }
                if(f.ordinal()>=next.ordinal())continue;
                var a=f.atlas(t,Math.clamp(x,-4096,4095),Math.clamp(z,-4096,4095));
                var col=t.column(a.x(),a.z());
                if(col.biome()!=Biome.RIVER && col.biome()!=Biome.FROZEN_RIVER)continue;
                var b=next.atlas(t,Math.clamp((int)Math.round(otherX),-4096,4095),Math.clamp((int)Math.round(otherZ),-4096,4095));
                var col2=t.column(b.x(),b.z());
                if(col2.biome()!=col.biome() || col.water()!=col2.water() || col.water()<=col.ground())continue;
                if(rivers++==0 || rivers==20){
                    double[] pos=t.mapPosition(a.x(),a.z());
                    int id=outlet.outlets[(int)pos[0]+Math.clamp((int)pos[1],0,d.h-1)*d.w];
                    System.out.printf(Locale.ROOT,"river %s %d %d -> %s %.0f %.0f water Y %d outlet %d%n",f,x,z,next,otherX,otherZ,col.water(),id);
                }
            }
            edges++;
        }
        check(error<1e-8 && rivers>0,"seam survey failed");
        System.out.println(edges+" directed edges; "+rivers+" wet paired river samples; maximum distance error "+error);
        check(Math.abs(Globe.distance(Globe.NORTH.normal,Globe.SOUTH.normal)-16384)<1e-8,"half circumference");
        byte[] prospects=t.depositCells();
        for(int g=0;g<prospects.length;g++)if(prospects[g]==Deposits.Kind.PORPHYRY.ordinal()){
            int[] pos=t.blockOf(g);var l=t.lode(pos[0],pos[1],t.column(pos[0],pos[1]));
            if(l==null || l.stock()>=1)continue;
            double phi=Math.toRadians(t.latitude(pos[1])),lon=Math.toRadians(t.longitude(pos[0]));
            Vec3 n=new Vec3(Math.cos(phi)*Math.cos(lon),Math.sin(phi),Math.cos(phi)*Math.sin(lon));Globe face=Globe.face(n);
            System.out.printf(Locale.ROOT,"porphyry %s %.0f %.0f stock roof %d%n",face,face.x(n),face.z(n),l.stockTop());break;
        }
    }
}
