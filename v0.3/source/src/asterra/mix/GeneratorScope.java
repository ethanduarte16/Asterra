package asterra.mix;
import asterra.*;
import com.realtectonics.mod.TectonicChunkGenerator;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.level.*;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.*;
import org.spongepowered.asm.mixin.*;
@Mixin(value=TectonicChunkGenerator.class,remap=false)
abstract class GeneratorScope {
    @WrapMethod(method="fill")
    private ChunkAccess asterra_fill(RandomState random,StructureManager structures,ChunkAccess chunk,Operation<ChunkAccess> original){
        long started=Capture.begin();
        try{return Scope.with((ChunkGenerator)(Object)this,()->original.call(random,structures,chunk));}finally{Capture.end(0,started);}
    }
    @WrapMethod(method="applyCarvers")
    private void asterra_applyCarvers(WorldGenRegion region,long seed,RandomState random,BiomeManager biomes,StructureManager structures,ChunkAccess chunk,GenerationStep.Carving step,Operation<Void> original){
        long started=Capture.begin();
        try{Scope.with((ChunkGenerator)(Object)this,()->original.call(region,seed,random,biomes,structures,chunk,step));}finally{Capture.end(1,started);}
    }
    @WrapMethod(method="applyBiomeDecoration")
    private void asterra_applyBiomeDecoration(WorldGenLevel level,ChunkAccess chunk,StructureManager structures,Operation<Void> original){
        long started=Capture.begin();
        try{Scope.with((ChunkGenerator)(Object)this,()->original.call(level,chunk,structures));}finally{Capture.end(2,started);}
    }
    @WrapMethod(method="getBaseHeight")
    private int asterra_getBaseHeight(int x,int z,Heightmap.Types type,LevelHeightAccessor level,RandomState random,Operation<Integer> original){
        return Scope.with((ChunkGenerator)(Object)this,()->original.call(x,z,type,level,random));
    }
    @WrapMethod(method="getBaseColumn")
    private NoiseColumn asterra_getBaseColumn(int x,int z,LevelHeightAccessor level,RandomState random,Operation<NoiseColumn> original){
        return Scope.with((ChunkGenerator)(Object)this,()->original.call(x,z,level,random));
    }
}
