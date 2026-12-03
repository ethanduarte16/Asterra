package asterra;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import jdk.jfr.Configuration;
import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordingFile;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.LongAdder;

public final class Capture {
    private static volatile Capture active;
    private final MinecraftServer server;
    private final long start=System.nanoTime();
    private final long duration;
    private final Recording recording;
    private final Path folder;
    private long tickStart,lastFrame;
    private final LongAdder fresh=new LongAdder(),loaded=new LongAdder();
    private final Metric[] metrics={new Metric("Terrain fill"),new Metric("Carving"),new Metric("Decoration"),
        new Metric("Server tick work"),new Metric("Client frame interval")};

    private static final class Metric {
        final String name;
        final long[] buckets=new long[5001];
        long count,total,max;
        Metric(String name){this.name=name;}
        synchronized void add(long ns){
            buckets[(int)Math.min((ns+999999)/1000000,5000)]++;
            count++;total+=ns;max=Math.max(ns,max);
        }
        synchronized String line(){
            if(count==0)return name+": no observations";
            long sum=0;int i=0;
            while(i<buckets.length && (sum+=buckets[i])<Math.ceil(count*.95))i++;
            return String.format(Locale.ROOT,"%s: n=%d  mean=%.2f ms  p95 %s%d ms  max=%.2f ms",name,count,
                total/1e6/count,i==5000?">=":"<=",i,max/1e6);
        }
    }
    private Capture(MinecraftServer server,int seconds)throws Exception{
        this.server=server;duration=seconds*1000000000L;
        folder=Files.createDirectories(server.getWorldPath(LevelResource.ROOT).resolve("asterra-profiles"));
        recording=new Recording(Configuration.getConfiguration("profile"));
        try{recording.setMaxSize(96L<<20);recording.start();}catch(RuntimeException e){recording.close();throw e;}
    }
    public static long begin(){return active==null?0:System.nanoTime();}
    public static void end(int stage,long before){var c=active;if(c!=null && before>=c.start)c.metrics[stage].add(System.nanoTime()-before);}
    public static void frame(){var c=active;if(c!=null){long now=System.nanoTime();if(c.lastFrame!=0)c.metrics[4].add(now-c.lastFrame);c.lastFrame=now;}}
    public static void chunk(ChunkEvent.Load e){
        var c=active;if(c!=null&&!e.getLevel().isClientSide()){if(e.isNewChunk())c.fresh.increment();else c.loaded.increment();}
    }
    public static void pre(ServerTickEvent.Pre e){var c=active;if(c!=null)c.tickStart=System.nanoTime();}
    public static void post(ServerTickEvent.Post e){
        var c=active;if(c!=null){long now=System.nanoTime();if(c.tickStart!=0)c.metrics[3].add(now-c.tickStart);
            if(now-c.start>=c.duration)finish(e.getServer());}
    }
    public static void commands(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("asterra").then(Commands.literal("profile").requires(s->s.hasPermission(2))
          .then(Commands.literal("start").executes(c->start(c.getSource(),60))
            .then(Commands.argument("seconds",IntegerArgumentType.integer(10,180)).executes(c->start(c.getSource(),IntegerArgumentType.getInteger(c,"seconds")))))
          .then(Commands.literal("stop").executes(c->{if(active==null){c.getSource().sendFailure(Component.literal("No active capture."));return 0;}
            finish(c.getSource().getServer());return 1;}))));
    }
    private static int start(net.minecraft.commands.CommandSourceStack source,int seconds){
        if(active!=null){source.sendFailure(Component.literal("A capture is already running."));return 0;}
        try{active=new Capture(source.getServer(),seconds);source.sendSuccess(()->Component.literal("Recording "+seconds+" seconds. Travel your test route."),false);return 1;}
        catch(Exception ex){source.sendFailure(Component.literal("Could not start Java Flight Recorder: "+ex));return 0;}
    }
    public static void finish(MinecraftServer server){
        var c=active;if(c==null||c.server!=server)return;active=null;
        double elapsed=(System.nanoTime()-c.start)/1e9;
        String stem=Instant.now().toString().replace(':','-');
        Path jfr=c.folder.resolve(stem+".jfr"),txt=c.folder.resolve(stem+".txt");
        StringBuilder b=new StringBuilder(String.format(Locale.ROOT,"Asterra capture, %.2f seconds%n",elapsed));
        var rt=Runtime.getRuntime();
        b.append(System.getProperty("os.name")).append(" | Java ").append(System.getProperty("java.version"))
         .append(" | JVM processors ").append(rt.availableProcessors()).append(" | max heap MiB ").append(rt.maxMemory()>>20).append('\n');
        ModList.get().getMods().forEach(m->b.append(m.getModId()).append('=').append(m.getVersion()).append(' '));
        Path config=net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get().resolve("DistantHorizons.toml");
        if(Files.isRegularFile(config))try(var lines=Files.lines(config)){
            b.append("\nDistant Horizons settings in this process:\n");
            lines.map(String::trim).filter(line->line.matches("(generatorPlan|numberOfThreads|enableRendering|lodChunkRenderDistanceRadius)\\s*=.*"))
                .forEach(line->b.append(line).append('\n'));
        }catch(java.io.IOException ex){b.append("Config unavailable\n");}
        b.append("\nNew full chunks: ").append(c.fresh.sum()).append("  Existing chunk loads: ").append(c.loaded.sum()).append('\n');
        for(var metric:c.metrics)b.append(metric.line()).append('\n');
        b.append("Stage intervals are worker wall times and can overlap. Frames are sampled only for a local integrated client.\n");
        // Stop at the actual end of the interval. Disk writing and stack aggregation can run off-thread.
        c.recording.stop();
        new Thread(()->{
            try(var rec=c.recording){
                rec.dump(jfr);
                Map<String,Integer> counts=new HashMap<>();int samples=0;
                try(var events=new RecordingFile(jfr)){
                    while(events.hasMoreEvents()){
                        var ev=events.readEvent();
                        if(!ev.getEventType().getName().equals("jdk.ExecutionSample")||ev.getStackTrace()==null)continue;
                        var frames=ev.getStackTrace().getFrames();if(frames.isEmpty())continue;
                        var m=frames.getFirst().getMethod();var thread=ev.getThread("sampledThread");
                        String key=(thread==null?"?":thread.getJavaName())+" | "+m.getType().getName()+"."+m.getName();
                        counts.merge(key,1,Integer::sum);samples++;
                    }
                }
                b.append("Java execution samples: ").append(samples).append("\nMost sampled thread / leaf method pairs (counts):\n");
                counts.entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed()).limit(30)
                    .forEach(row->b.append(row.getValue()).append("  ").append(row.getKey()).append('\n'));
                Files.writeString(txt,b.toString());var msg=Component.literal("Profile saved in "+txt.toAbsolutePath().normalize());
                com.mojang.logging.LogUtils.getLogger().info(msg.getString());
                if(server.isRunning())server.execute(()->server.getPlayerList().broadcastSystemMessage(msg,false));
            }catch(Exception ex){com.mojang.logging.LogUtils.getLogger().error("Could not write profile",ex);}
        },"Asterra profile writer").start();
    }
}
