package asterra;

import net.minecraft.world.level.chunk.ChunkGenerator;
import java.util.function.Supplier;
public final class Scope {
    private Scope(){}
    public static final ThreadLocal<Globe> FACE=new ThreadLocal<>();
    public static final ThreadLocal<Boolean> PROJECTING=new ThreadLocal<>();
    public static <T> T with(ChunkGenerator g,Supplier<T> work){
        Globe old=FACE.get();
        if(g.getBiomeSource() instanceof FaceBiomes b)FACE.set(b.face);else FACE.remove();
        try{return work.get();}finally{if(old==null)FACE.remove();else FACE.set(old);}
    }
    public static Globe active(){return PROJECTING.get()==null?FACE.get():null;}
    public static <T>T nativeSample(Supplier<T> sample){
        if(PROJECTING.get()!=null)return sample.get();
        PROJECTING.set(true);try{return sample.get();}finally{PROJECTING.remove();}
    }
}
