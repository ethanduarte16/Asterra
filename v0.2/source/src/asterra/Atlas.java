package asterra;
import com.realtectonics.mod.RealTectonics;
import com.realtectonics.sim.MapLayers;
import com.realtectonics.sim.Terrain;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.Level;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Mod("asterra")
public final class Atlas {
    public Atlas(){NeoForge.EVENT_BUS.addListener(this::commands);}
    private void commands(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("asterra").then(Commands.literal("atlas")
          .requires(s->s.hasPermission(2)).executes(ctx->{
            var s=ctx.getSource(); Terrain t=RealTectonics.terrainOrNull();
            if(t==null || s.getLevel().dimension()!=Level.OVERWORLD){
                s.sendFailure(Component.literal("Open a Tectonic Planet Overworld."));return 0;}
            Path folder=s.getServer().getWorldPath(LevelResource.ROOT);
            try{
                export(t,folder,s.getLevel().getSeed());
                s.sendSuccess(()->Component.literal("Open asterra-globe.html in "+folder.toAbsolutePath().normalize()),false);
                return 1;
            }catch(IOException | RuntimeException ex){com.mojang.logging.LogUtils.getLogger().error("Atlas export failed",ex);s.sendFailure(Component.literal(ex.toString()));return 0;}
          })));
    }
    private static String png(int[] rgb,int w,int h) throws IOException{
        int step=Math.max(1,w/1024),width=w/step,height=h/step;
        var img=new BufferedImage(width,height,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<height;y++)for(int x=0;x<width;x++)img.setRGB(x,y,rgb[y*step*w+x*step]);
        var out=new ByteArrayOutputStream();ImageIO.write(img,"PNG",out);
        return "\"data:image/png;base64,"+Base64.getEncoder().encodeToString(out.toByteArray())+"\"";
    }
    static void export(Terrain t,Path folder,long seed)throws IOException{
        var d=t.data;String html;
        try(var in=Atlas.class.getResourceAsStream("globe.html")){
            html=new String(Objects.requireNonNull(in).readAllBytes(),StandardCharsets.UTF_8);}
        var layers=new StringJoiner(",","[","]");
        layers.add(png(MapLayers.height(d),d.w,d.h));
        layers.add(png(MapLayers.plates(d),d.w,d.h));
        int[] rocks=new int[d.rock.length];
        for(int i=0;i<rocks.length;i++)rocks[i]=com.realtectonics.sim.Rock.of(d.rock[i]).color;
        layers.add(png(rocks,d.w,d.h));
        double[] origin=t.mapPosition(0,0);
        html=html.replace("LAYER_DATA",layers.toString()).replace("MODEL_DATA",
            String.format(Locale.ROOT,"{w:%d,h:%d,step:%d,u:%f,v:%f,seed:'%d'}",d.w,d.h,t.blocksPerCell,origin[0],origin[1],seed));
        Path temp=Files.createTempFile(folder,"atlas-",".tmp");
        try {Files.writeString(temp,html);Files.move(temp,folder.resolve("asterra-globe.html"),StandardCopyOption.REPLACE_EXISTING);}
        finally{Files.deleteIfExists(temp);}
    }
}
