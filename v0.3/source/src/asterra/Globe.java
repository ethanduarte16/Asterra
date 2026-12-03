package asterra;

import com.realtectonics.sim.Terrain;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;

/** Right handed planetary frame: x is the prime meridian, y north, z east at longitude zero. */
public enum Globe {
    PRIME(1,0,0, 0,0,1, 0,-1,0), EAST(0,0,1, -1,0,0, 0,-1,0),
    FAR(-1,0,0, 0,0,-1, 0,-1,0), WEST(0,0,-1, 1,0,0, 0,-1,0),
    NORTH(0,1,0, 0,0,1, 1,0,0), SOUTH(0,-1,0, 0,0,1, -1,0,0);
    public final Vec3 normal,right,down;
    Globe(int a,int b,int c,int d,int e,int f,int g,int h,int i){
        normal=new Vec3(a,b,c);right=new Vec3(d,e,f);down=new Vec3(g,h,i);
    }
    // A fixed 8192-block face gives a nominal equatorial circumference of 32768 survey units.
    public static final int HALF=4096;
    public static final double RADIUS=4.0*HALF/PI;
    public Vec3 point(double x,double z){
        return normal.add(right.scale(x/HALF)).add(down.scale(z/HALF)).normalize();
    }
    public static Globe face(Vec3 point){
        Globe best=PRIME;
        for(Globe f:values())if(f.normal.dot(point)>best.normal.dot(point))best=f;
        return best;
    }
    public double x(Vec3 n){return HALF*n.dot(right)/n.dot(normal);}
    public double z(Vec3 n){return HALF*n.dot(down)/n.dot(normal);}
    public static double distance(Vec3 a,Vec3 b){return RADIUS*atan2(a.cross(b).length(),a.dot(b));}
    public record Address(int x,int z){}
    public Address atlas(Terrain terrain,int x,int z){
        Vec3 n=point(x+.5,z+.5);
        int east=(int)round(atan2(n.z,n.x)*terrain.circumference/(2*PI));
        int south=(int)round(terrain.northPoleZ()+(1-n.y)*.5*(terrain.southPoleZ()-terrain.northPoleZ()));
        return new Address(east,south);
    }
    public record Frame(Vec3 right,Vec3 up,Vec3 down){
        public Vec3 toLocal(Vec3 vector){return new Vec3(vector.dot(right),vector.dot(up),vector.dot(down));}
        public Vec3 toPlanet(Vec3 vector){return right.scale(vector.x).add(up.scale(vector.y)).add(down.scale(vector.z));}
    }
    public Vec3 local(Vec3 n,Vec3 star){return frame(n).toLocal(star);}
    /** Align the horizontal basis with the shared edge tangent on each ordinary face seam. */
    public Frame frame(Vec3 n){
        Vec3 alongX=right.subtract(n.scale(n.dot(right))).normalize();
        Vec3 alongZ=down.subtract(n.scale(n.dot(down))).normalize();
        Vec3 edgeX=n.cross(alongZ).normalize();
        if(edgeX.dot(right)<0)edgeX=edgeX.scale(-1);
        double dx=Math.max(0,HALF-Math.abs(x(n))),dz=Math.max(0,HALF-Math.abs(z(n)));
        double weight=(dx+dz)>1e-10?dz/(dx+dz):.5;
        Vec3 east=alongX.scale(1-weight).add(edgeX.scale(weight)).normalize();
        Vec3 south=n.cross(east);
        if(south.dot(down)<0)south=south.scale(-1);
        return new Frame(east,n,south);
    }
}
