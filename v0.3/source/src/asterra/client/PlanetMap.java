package asterra.client;

import asterra.*;
import com.mojang.blaze3d.platform.NativeImage;
import com.realtectonics.mod.client.MapScreen;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.Locale;

public final class PlanetMap extends Screen {
    private static int sequence;
    private MapService.Request pending,shown;
    private ResourceLocation texture;
    private int zoom=1,layer,frames,replay=-1;
    private double u=.5,v=.5;
    private long changed,requested,nextFrame;
    private Geography mark;
    private String message="";
    public PlanetMap(){super(Component.literal("Planet map"));}
    public static void install(){
        NeoForge.EVENT_BUS.addListener(PlanetMap::opening);
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Pre event)->Capture.frame());
        MapService.receive=p->{if(Minecraft.getInstance().screen instanceof PlanetMap m)m.accept(p);};
    }
    private static Globe face(){
        var level=Minecraft.getInstance().level;
        if(level==null)return null;
        var id=level.dimension().location();if(!id.getNamespace().equals("asterra"))return null;
        for(Globe f:Globe.values())if(f.name().equalsIgnoreCase(id.getPath()))return f;
        return null;
    }
    private static void opening(ScreenEvent.Opening e){
        if(e.getNewScreen() instanceof MapScreen && face()!=null)e.setNewScreen(new PlanetMap());
    }
    private int mapW(){return Math.max(2,Math.min(width-12,(height-52)*2)/2*2);}
    private int left(){return (width-mapW())/2;}
    private static final int TOP=17;
    private int bottom(){return TOP+mapW()/2;}
    private boolean inside(double x,double y){return x>=left()&&x<left()+mapW()&&y>=TOP&&y<bottom();}
    private Geography cursor(double x,double y){
        return new Geography(u+((x-left())/mapW()-.5)/zoom,v+((y-TOP)/(mapW()/2)-.5)/zoom);
    }
    private void center(double nu,double nv){u=Geography.wrap(nu);v=Math.clamp(nv,.5/zoom,1-.5/zoom);changed=System.nanoTime();}
    private int displayLayer(){return replay<0?layer:MapService.NAMES.length+replay;}
    private boolean matches(MapService.Request q){return q!=null && q.layer()==displayLayer()&&q.zoom()==zoom&&q.u()==u&&q.v()==v;}
    private void accept(MapService.Picture p){
        if(pending==null || pending.id()!=p.id())return;
        var request=pending;pending=null;frames=p.frames();
        if(!matches(request))return;
        if(p.rgb().length!=MapService.W*MapService.H*3){message="Map busy. Retrying…";changed=System.nanoTime()+800_000_000L;return;}
        var image=new NativeImage(MapService.W,MapService.H,false);
        int k=0;
        for(int y=0;y<MapService.H;y++)for(int x=0;x<MapService.W;x++){
            int r=p.rgb()[k++]&255,g=p.rgb()[k++]&255,b=p.rgb()[k++]&255;
            image.setPixelRGBA(x,y,0xff000000|(b<<16)|(g<<8)|r);
        }
        release();texture=minecraft.getTextureManager().register("asterra_map",new DynamicTexture(image));shown=request;
        message="";nextFrame=System.nanoTime()+220_000_000L;
    }
    public void removed(){release();}
    private void release(){if(texture!=null){minecraft.getTextureManager().release(texture);texture=null;}}
    public boolean isPauseScreen(){return false;}
    public void tick(){
        long now=System.nanoTime();
        if(pending!=null && now-requested>15_000_000_000L)pending=null;
        if(replay>=0&&matches(shown)&&now>nextFrame){if(++replay>=frames)replay=-1;}
        if(pending==null&&!matches(shown)&&now-changed>=90_000_000L){
            pending=new MapService.Request(++sequence,displayLayer(),zoom,u,v);requested=now;
            PacketDistributor.sendToServer(pending);
        }
    }
    private Geography here(){var p=minecraft.player;return Geography.of(face().point(p.getX(),p.getZ()));}
    public boolean keyPressed(int key,int scan,int mods){
        for(var binding:minecraft.options.keyMappings)if(binding.getName().equals("key.realtectonics.map")&&binding.matches(key,scan)){onClose();return true;}
        if(key==67){var p=here();zoom=Math.max(zoom,16);center(p.u(),p.v());mark=null;return true;}
        if(key==71){replay=-1;layer=(layer+1)%MapService.NAMES.length;return true;}
        if(key==82){if(replay>=0)replay=-1;else if(frames>0)replay=0;return true;}
        return super.keyPressed(key,scan,mods);
    }
    public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(!inside(x,y)||dy==0)return false;
        var at=cursor(x,y);zoom=Math.clamp(dy>0?zoom*2:zoom/2,1,128);
        center(at.u()-((x-left())/mapW()-.5)/zoom,at.v()-((y-TOP)/(mapW()/2)-.5)/zoom);return true;
    }
    public boolean mouseDragged(double x,double y,int btn,double dx,double dy){
        if(btn==0){center(u-dx/mapW()/zoom,v-dy/(mapW()/2)/zoom);return true;}return false;
    }
    public boolean mouseClicked(double x,double y,int btn){
        if(!inside(x,y))return false;
        var a=cursor(x,y);
        if(btn==0&&hasShiftDown()){mark=a;return true;}
        if(btn==1){
            if(!minecraft.player.hasPermissions(2)){message="Map travel requires cheats or operator permission.";return true;}
            if(!matches(shown)){message="Waiting for the selected map view…";return true;}
            minecraft.getConnection().sendCommand("asterra travel "+a.u()+" "+a.v());onClose();return true;
        }
        return super.mouseClicked(x,y,btn);
    }
    private int px(Geography a){return left()+(int)Math.round((.5+Geography.offset(a.u(),u)*zoom)*mapW());}
    private int py(Geography a){return TOP+(int)Math.round((.5+(a.v()-v)*zoom)*mapW()/2);}
    private void drawImage(GuiGraphics g){
        if(texture==null||shown==null)return;
        int size=mapW()*zoom/shown.zoom();
        int x=left()+mapW()/2+(int)Math.round(Geography.offset(shown.u(),u)*zoom*mapW())-size/2;
        int y=TOP+mapW()/4+(int)Math.round((shown.v()-v)*zoom*mapW()/2)-size/4;
        for(int n=-1;n<=1;n++)g.blit(texture,x+n*mapW()*zoom,y,size,size/2,0,0,MapService.W,MapService.H,MapService.W,MapService.H);
    }
    public void render(GuiGraphics g,int mx,int my,float delta){
        if(face()==null||minecraft.player==null){onClose();return;}
        g.fill(0,0,width,height,0xff12212b);
        String name=replay<0?(layer==0?(zoom>=8?"Local terrain":"Continental terrain"):MapService.NAMES[layer]):"Continental drift "+(replay+1)+"/"+frames;
        g.drawCenteredString(font,name+"   ×"+zoom,width/2,4,0xffffff);
        g.enableScissor(left(),TOP,left()+mapW(),bottom());drawImage(g);
        var p=here();int x=px(p),y=py(p);
        var pl=minecraft.player;double yaw=Math.toRadians(pl.getYRot());
        var ahead=Geography.of(face().point(pl.getX()-Math.sin(yaw),pl.getZ()+Math.cos(yaw)));
        double ax=Geography.offset(ahead.u(),p.u())*2,ay=ahead.v()-p.v(),len=Math.hypot(ax,ay);
        if(len>0)for(int j=4;j<=8;j++){
            int tx=x+(int)Math.round(ax*j/len),ty=y+(int)Math.round(ay*j/len);g.fill(tx-1,ty-1,tx+1,ty+1,-1);}
        g.fill(x-3,y-3,x+4,y+4,-1);g.fill(x-2,y-2,x+3,y+3,0xffdd3c33);
        if(mark!=null)g.fill(px(mark)-2,py(mark)-2,px(mark)+3,py(mark)+3,0xffffcb50);
        g.disableScissor();
        var a=inside(mx,my)?cursor(mx,my):p;
        String dist=mark==null?"":String.format(Locale.ROOT,"   %.0f survey units",Globe.distance(mark.normal(),a.normal()));
        g.drawCenteredString(font,String.format(Locale.ROOT,"%s  %.3f°, %.3f°%s",inside(mx,my)?"Cursor":"You",a.latitude(),a.longitude(),dist),width/2,bottom()+2,0xffffff);
        String controls="Scroll zoom · drag pan · C center · G layer · R drift";
        g.drawCenteredString(font,controls,width/2,bottom()+13,0xffc3d4dc);
        g.drawCenteredString(font,!message.isEmpty()?message:!matches(shown)?"Loading survey…":"Right-click travel · Shift-click measure",width/2,bottom()+24,0xffc3d4dc);
    }
}
