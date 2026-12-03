package asterra;

import com.realtectonics.sim.Terrain;
import java.util.Arrays;
import java.util.Comparator;

/** The upstream equal-area grid has a finite-width last row. Close that row at a single height. */
public final class PolarCap {
    private record Ends(Terrain owner,Terrain.Column north,Terrain.Column south){}
    private static volatile Ends cache;
    private static Terrain.Column representative(Terrain t,int z){
        var samples=new Terrain.Column[33];
        for(int i=0;i<samples.length;i++)samples[i]=t.column(i*t.circumference/samples.length,z);
        Arrays.sort(samples,Comparator.comparingInt(Terrain.Column::ground));
        return samples[samples.length/2];
    }
    private static synchronized Ends ends(Terrain t){
        if(cache==null || cache.owner!=t)
            cache=new Ends(t,representative(t,t.northPoleZ()+16),representative(t,t.southPoleZ()-16));
        return cache;
    }
    public static Terrain.Column close(Terrain t,Globe f,int x,int z,Terrain.Column raw){
        if(f!=Globe.NORTH && f!=Globe.SOUTH)return raw;
        double r=Math.hypot(x+.5,z+.5);
        if(r>=320)return raw;
        Ends ends=cache;if(ends==null || ends.owner!=t)ends=ends(t);
        var core=f==Globe.NORTH?ends.north:ends.south;
        double w=Math.clamp((r-48)/272,0,1);w=w*w*(3-2*w);
        if(w==0)return core;
        int ground=(int)Math.round(core.ground()*(1-w)+raw.ground()*w);
        var cover=w<.5?core:raw;
        int water=ground<63?Math.max(63,cover.water()):cover.water();
        if(water<=ground)water=Integer.MIN_VALUE;
        int ice=cover.ice()==Integer.MIN_VALUE?Integer.MIN_VALUE:ground+Math.max(0,cover.ice()-cover.ground());
        return new Terrain.Column(ground,water,cover.lava(),ice,cover.biome(),cover.fold(),cover.volcanic(),cover.rock(),cover.cover());
    }
}
