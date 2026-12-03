package asterra;
import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realtectonics.mod.RealTectonics;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.*;
import java.util.stream.Stream;

public final class FaceBiomes extends BiomeSource {
    public static final MapCodec<FaceBiomes> CODEC=RecordCodecBuilder.mapCodec(i->i.group(
        Codec.intRange(0,5).fieldOf("face").forGetter(b->b.face.ordinal()),
        BiomeSource.CODEC.fieldOf("source").forGetter(b->b.source)).apply(i,FaceBiomes::new));
    public final Globe face;
    private final BiomeSource source;
    public FaceBiomes(int number,BiomeSource source){face=Globe.values()[number];this.source=source;}
    protected MapCodec<? extends BiomeSource> codec(){return CODEC;}
    protected Stream<Holder<Biome>> collectPossibleBiomes(){return source.possibleBiomes().stream();}
    public Holder<Biome> getNoiseBiome(int x,int y,int z,Climate.Sampler sampler){
        var a=face.atlas(RealTectonics.terrain(),x*4,z*4);
        return Scope.nativeSample(()->source.getNoiseBiome(Math.floorDiv(a.x(),4),y,Math.floorDiv(a.z(),4),sampler));
    }
}
