package asterra;

import net.minecraft.world.phys.Vec3;

/** Normalised equal-area map: u increases east, v increases south; prime meridian at u=0.5. */
public record Geography(double u,double v) {
    public Geography {u=wrap(u);v=Math.clamp(v,0,1);}
    public static double wrap(double u){return u-Math.floor(u);}
    public static double offset(double u,double origin){return wrap(u-origin+.5)-.5;}
    public static Geography of(Vec3 n){return new Geography(.5+Math.atan2(n.z,n.x)/(2*Math.PI),.5*(1-n.y));}
    public Vec3 normal(){
        double a=(u-.5)*2*Math.PI,y=1-2*v,c=Math.sqrt(Math.max(0,1-y*y));
        return new Vec3(c*Math.cos(a),y,c*Math.sin(a));
    }
    public record Site(Globe face,int x,int z){}
    public Site site(){
        var n=normal();var f=Globe.face(n);
        return new Site(f,block(f.x(n)),block(f.z(n)));
    }
    private static int block(double coord){return Math.clamp((int)Math.floor(coord),-Globe.HALF,Globe.HALF-1);}
    public double latitude(){return Math.toDegrees(Math.asin(1-2*v));}
    public double longitude(){return 360*(u-.5);}
}
