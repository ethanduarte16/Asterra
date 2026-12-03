package asterra.mix;
import asterra.Scope;
import com.realtectonics.sim.Terrain;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=Terrain.class,remap=false)
abstract class Coasts {
    @Shadow private float[] barriers;
    @Shadow private float[] cliffy;
    @Shadow protected abstract float cubic(float[] map,double u,double v);
    @Shadow protected abstract float noise(double x,double z,int scale,int salt);
    private static double ramp(double value){double t=Math.clamp(value,0,1);return t*t*(3-2*t);}
    @Inject(method="coast",at=@At("RETURN"),cancellable=true)
    private void asterra_coast(double x,double z,double u,double v,float shore,float natural,CallbackInfoReturnable<Float> result){
        if(Scope.FACE.get()==null || shore>=0 || shore<-.36)return;
        double cliff=cubic(cliffy,u,v)*ramp((noise(x,z,256,31)+.35)/.3);
        if(cliff>.05)return;
        double strength=cubic(barriers,u,v)*(1-cliff)*ramp(noise(x,z,512,36)*2);
        if(strength<.14)return;
        double center=.22+.018*noise(x,z,85,71);
        double belt=ramp(1-Math.abs(-shore-center)/.082);
        double along=ramp((noise(x,z,128,33)+.73)/.48);
        double base=Math.min(natural,61.5);
        double crest=64.5+1.7*noise(x,z,32,79);
        double bar=base+(crest-base)*belt*along*ramp((strength-.14)/.31);
        double influence=ramp((strength-.14)/.16)*ramp((.36+shore)/.06)*ramp(-shore/.055);
        result.setReturnValue((float)(result.getReturnValue()*(1-influence)+bar*influence));
    }
}
