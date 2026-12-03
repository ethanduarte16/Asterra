package asterra;

import com.realtectonics.mod.RealTectonics;
import com.realtectonics.sim.*;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

public final class MapService {
    public static final int W=320,H=160;
    public static final String[] NAMES={"Terrain","Geology","Plates","Rainfall","Temperature","Mineral prospects","Relief","Drainage"};
    public static Consumer<Picture> receive=p->{};
    public record Request(int id,int layer,int zoom,double u,double v) implements CustomPacketPayload {
        static final Type<Request> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("asterra","view"));
        static final StreamCodec<RegistryFriendlyByteBuf,Request> CODEC=StreamCodec.of((b,r)->{
            b.writeInt(r.id);b.writeInt(r.layer);b.writeInt(r.zoom);b.writeDouble(r.u);b.writeDouble(r.v);
        },b->new Request(b.readInt(),b.readInt(),b.readInt(),b.readDouble(),b.readDouble()));
        public Type<Request> type(){return TYPE;}
    }
    public record Picture(int id,int frames,byte[] rgb) implements CustomPacketPayload {
        static final Type<Picture> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("asterra","picture"));
        static final StreamCodec<RegistryFriendlyByteBuf,Picture> CODEC=StreamCodec.of((b,p)->{
            b.writeInt(p.id);b.writeInt(p.frames);b.writeByteArray(p.rgb);
        },b->new Picture(b.readInt(),b.readInt(),b.readByteArray(W*H*3)));
        public Type<Picture> type(){return TYPE;}
    }
    private static final Set<UUID> busy=new HashSet<>();
    private static ThreadPoolExecutor worker;
    private record Layer(Terrain owner,int index,int[] colors){}
    private static final ThreadLocal<Layer> lastLayer=new ThreadLocal<>();
    private static final net.minecraft.server.level.TicketType<UUID> TRAVEL=net.minecraft.server.level.TicketType.create("asterra_map_travel",UUID::compareTo);
    private record Landing(ServerPlayer player,net.minecraft.server.level.ServerLevel origin,net.minecraft.server.level.ServerLevel target,
                           Geography geo,Geography.Site site,net.minecraft.world.level.ChunkPos chunk,long started){
        void release(){target.getChunkSource().removeRegionTicket(TRAVEL,chunk,1,player.getUUID());}
    }
    private static final Map<UUID,Landing> landings=new HashMap<>();
    public static void register(RegisterPayloadHandlersEvent e){
        var r=e.registrar("0.3.1");r.playToClient(Picture.TYPE,Picture.CODEC,(p,c)->receive.accept(p));
        r.playToServer(Request.TYPE,Request.CODEC,(q,c)->request((ServerPlayer)c.player(),q));
    }
    public static void start(){
        worker=new ThreadPoolExecutor(1,1,5,TimeUnit.SECONDS,new ArrayBlockingQueue<>(32),r->{
            Thread t=new Thread(r,"Asterra map raster");t.setDaemon(true);return t;});
    }
    public static void stop(){if(worker!=null)worker.shutdownNow();worker=null;busy.clear();landings.values().forEach(Landing::release);landings.clear();}
    private static void request(ServerPlayer p,Request q){
        var t=RealTectonics.terrainOrNull();
        if(t==null||Surface.face(p.serverLevel())==null||!Double.isFinite(q.u)||!Double.isFinite(q.v)
            ||q.u<0||q.u>1||q.v<0||q.v>1||q.zoom<1||q.zoom>128||Integer.bitCount(q.zoom)!=1||q.layer<0||q.layer>=NAMES.length+Math.max(t.data.drift.size(),1))return;
        var server=p.server;var pool=worker;UUID id=p.getUUID();
        if(pool==null||!busy.add(id))return;
        try{pool.execute(()->{
            byte[] bytes;
            try{bytes=raster(t,q);}catch(RuntimeException ex){com.mojang.logging.LogUtils.getLogger().error("Map sampling failed",ex);bytes=new byte[0];}
            Picture result=new Picture(q.id,t.data.drift.size(),bytes);
            server.execute(()->{if(pool!=worker)return;busy.remove(id);
                if(server.getPlayerList().getPlayer(id)==p)PacketDistributor.sendToPlayer(p,result);});
        });}catch(RejectedExecutionException ex){busy.remove(id);PacketDistributor.sendToPlayer(p,new Picture(q.id,0,new byte[0]));}
    }
    private static int[] layer(Terrain t,int index){
        var old=lastLayer.get();if(old!=null && t==old.owner && index==old.index)return old.colors;
        var d=t.data;
        int[] made=switch(index){
            case 0,6 -> MapLayers.height(d);
            case 1 -> {int[] c=new int[d.w*d.h];for(int i=0;i<c.length;i++)c[i]=Rock.of(d.rock[i]).color;yield c;}
            case 2 -> MapLayers.plates(d);
            case 3 -> MapLayers.rain(d);
            case 4 -> MapLayers.temperature(d);
            case 5 -> t.depositColors();
            case 7 -> new Drainage(d).map;
            default -> d.drift.isEmpty()?MapLayers.height(d):d.drift.get(index-NAMES.length).colors();
        };
        lastLayer.set(new Layer(t,index,made));return made;
    }
    private static byte[] raster(Terrain t,Request q){
        var d=t.data;int[] base=layer(t,q.layer);
        boolean replay=q.layer>=NAMES.length && !d.drift.isEmpty();
        int w=replay?d.drift.get(q.layer-NAMES.length).w():d.w,h=replay?d.drift.get(q.layer-NAMES.length).h():d.h;
        double shift=t.mapPosition(0,0)[0]/d.w-.5;
        byte[] bytes=new byte[W*H*3];int out=0;
        for(int j=0;j<H;j++){
            if(Thread.currentThread().isInterrupted())return new byte[0];
            double v=Math.clamp(q.v+((j+.5)/H-.5)/q.zoom,0,1);
            int row=Math.min((int)(v*h),h-1)*w;
            for(int i=0;i<W;i++){
                double u=q.u+((i+.5)/W-.5)/q.zoom;
                int cell=row+(int)(Geography.wrap(u+shift)*w),rgb=base[cell];
                if(q.layer==0){
                    if(q.zoom>=8){
                        var at=new Geography(u,v).site();
                        Scope.FACE.set(at.face());
                        try{
                            var c=t.column(at.x(),at.z());
                            rgb=c.ice()>c.ground()?0xddeef4:c.water()>c.ground()?(c.ground()<50?0x28557b:0x448eac):c.biome().color;
                        }finally{Scope.FACE.remove();}
                    }else if(d.metres[cell]>=0 && d.flow[cell]>=20)rgb=0x499fc6;
                }
                bytes[out++]=(byte)(rgb>>16);bytes[out++]=(byte)(rgb>>8);bytes[out++]=(byte)rgb;
            }
        }
        return bytes;
    }
    public static void commands(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("asterra").then(Commands.literal("travel").requires(s->s.hasPermission(2))
            .then(Commands.argument("u",DoubleArgumentType.doubleArg(0,1)).then(Commands.argument("v",DoubleArgumentType.doubleArg(0,1)).executes(c->{
                var p=c.getSource().getPlayerOrException();
                if(Surface.face(p.serverLevel())==null){p.sendSystemMessage(Component.literal("Open the planet map on the globe."));return 0;}
                var geo=new Geography(DoubleArgumentType.getDouble(c,"u"),DoubleArgumentType.getDouble(c,"v"));
                var at=geo.site();var level=p.server.getLevel(Surface.key(at.face()));if(level==null)return 0;
                var pos=new net.minecraft.world.level.ChunkPos(at.x()>>4,at.z()>>4);
                var old=landings.remove(p.getUUID());if(old!=null)old.release();
                var landing=new Landing(p,p.serverLevel(),level,geo,at,pos,System.nanoTime());
                level.getChunkSource().addRegionTicket(TRAVEL,pos,1,p.getUUID());
                landings.put(p.getUUID(),landing);
                p.sendSystemMessage(Component.literal("Locating the landing surface…"));return 1;
            })))));
    }
    public static void travelTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event){
        for(var it=landings.values().iterator();it.hasNext();){
            var l=it.next();var p=l.player;var at=l.site;
            if(p.serverLevel()!=l.origin||p.server.getPlayerList().getPlayer(p.getUUID())!=p||!p.isAlive()){
                l.release();it.remove();continue;
            }
            var chunk=l.target.getChunkSource().getChunkNow(l.chunk.x,l.chunk.z);
            if(chunk==null && System.nanoTime()-l.started<120_000_000_000L)continue;
            try{
                if(chunk==null){p.sendSystemMessage(Component.literal("Destination is still generating. Try the map again."));continue;}
                int y=l.target.getHeight(Heightmap.Types.MOTION_BLOCKING,at.x(),at.z());
                if(y<=l.target.getMinBuildHeight()||y+1>=l.target.getMaxBuildHeight()||l.target.getFluidState(new BlockPos(at.x(),y-1,at.z())).is(FluidTags.LAVA)){
                    p.sendSystemMessage(Component.literal("No landing surface here. Choose another point."));continue;}
                p.teleportTo(l.target,at.x()+.5,y,at.z()+.5,p.getYRot(),p.getXRot());
                p.fallDistance=0;
                p.sendSystemMessage(Component.literal(String.format(Locale.ROOT,"Map arrival: %.3f°, %.3f°",l.geo.latitude(),l.geo.longitude())));
            }finally{l.release();it.remove();}
        }
    }
}
