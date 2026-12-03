package asterra.mix;
import asterra.*;
import com.realtectonics.sim.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(value=Terrain.class,remap=false)
abstract class Samples {
    @Inject(method="column",at=@At("HEAD"),cancellable=true)
    private void asterra_column(int x,int z,CallbackInfoReturnable<Terrain.Column> result){
        Globe face=Scope.active();
        if(face==null)return;
        Terrain terrain=(Terrain)(Object)this;
        var at=face.atlas(terrain,x,z);
        result.setReturnValue(Scope.nativeSample(()->PolarCap.close(terrain,face,x,z,terrain.column(at.x(),at.z()))));
    }
    @Inject(method="lode",at=@At("HEAD"),cancellable=true)
    private void asterra_lode(int x,int z,Terrain.Column c,CallbackInfoReturnable<Deposits.Lode> result){
        Globe face=Scope.active();
        if(face==null)return;
        Terrain terrain=(Terrain)(Object)this;
        var at=face.atlas(terrain,x,z);
        result.setReturnValue(Scope.nativeSample(()->terrain.lode(at.x(),at.z(),c)));
    }
    @Inject(method="magmaPatch",at=@At("HEAD"),cancellable=true)
    private void asterra_magmaPatch(int x,int z,CallbackInfoReturnable<Boolean> result){
        Globe face=Scope.active();
        if(face==null)return;
        Terrain terrain=(Terrain)(Object)this;
        var at=face.atlas(terrain,x,z);
        result.setReturnValue(Scope.nativeSample(()->terrain.magmaPatch(at.x(),at.z())));
    }
    @Inject(method="patch",at=@At("HEAD"),cancellable=true)
    private void asterra_patch(int x,int z,CallbackInfoReturnable<Float> result){
        Globe face=Scope.active();
        if(face==null)return;
        Terrain terrain=(Terrain)(Object)this;
        var at=face.atlas(terrain,x,z);
        result.setReturnValue(Scope.nativeSample(()->terrain.patch(at.x(),at.z())));
    }
    @Inject(method="aridity",at=@At("HEAD"),cancellable=true)
    private void asterra_aridity(int x,int z,float y,CallbackInfoReturnable<Float> result){
        Globe face=Scope.active();
        if(face==null)return;
        Terrain terrain=(Terrain)(Object)this;
        var at=face.atlas(terrain,x,z);
        result.setReturnValue(Scope.nativeSample(()->terrain.aridity(at.x(),at.z(),y)));
    }
    @Inject(method="snowTemperature",at=@At("HEAD"),cancellable=true)
    private void asterra_snowTemperature(int x,int z,float y,CallbackInfoReturnable<Float> result){
        Globe face=Scope.active();
        if(face==null)return;
        Terrain terrain=(Terrain)(Object)this;
        var at=face.atlas(terrain,x,z);
        result.setReturnValue(Scope.nativeSample(()->terrain.snowTemperature(at.x(),at.z(),y)));
    }
    @Inject(method="relaxedColumns",at=@At("HEAD"),cancellable=true)
    private void asterra_grid(int x,int z,int w,int h,CallbackInfoReturnable<Terrain.Column[]> result){
        if(Scope.active()==null)return;
        Terrain t=(Terrain)(Object)this;
        var cols=new Terrain.Column[w*h];
        for(int j=0;j<h;j++)for(int i=0;i<w;i++)cols[j*w+i]=t.column(x+i,z+j);
        result.setReturnValue(cols);
    }
}
