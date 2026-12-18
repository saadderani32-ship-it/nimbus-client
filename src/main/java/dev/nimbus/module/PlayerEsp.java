package dev.nimbus.module;

import dev.nimbus.render.Batch;
import dev.nimbus.setting.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;

/** Adjustable bounding-box outlines and optional tracers for loaded player entities. */
public final class PlayerEsp extends Module {
    public static PlayerEsp INSTANCE;
    public final ColorSetting color,tracerColor;
    public final BoolSetting throughWalls,tracers,showInvisibles,fill;
    public final ModeSetting outlineStyle,tracerOrigin;
    public final NumberSetting range,outlineWidth,outlineOpacity,fillOpacity,tracerWidth,tracerOpacity;
    public PlayerEsp(){
        super("Player ESP","Draws outlines around nearby loaded players, with optional tracers.",Category.PLAYER);
        INSTANCE=this;
        persistEnabled = false;
        group("Outline");
        color=add(new ColorSetting("Outline Color",0x66E4FF));
        outlineStyle=add(new ModeSetting("Outline Style","Box","Box","Corners"));
        outlineWidth=add(new NumberSetting("Outline Width",.024,.008,.1,.004,""));
        outlineOpacity=add(new NumberSetting("Outline Opacity",95,10,100,1,"%"));
        fill=add(new BoolSetting("Fill Box",false));
        fillOpacity=add(new NumberSetting("Fill Opacity",12,0,100,1,"%"));
        fillOpacity.visibleWhen(fill::get);
        group("Visibility");
        throughWalls=add(new BoolSetting("Through Walls",true));
        range=add(new NumberSetting("Range",128,16,256,8," blocks"));
        showInvisibles=add(new BoolSetting("Show Invisible Players",false));
        group("Tracers");
        tracers=add(new BoolSetting("Tracers",true));
        tracerOrigin=add(new ModeSetting("Tracer Origin","Crosshair","Crosshair","Feet"));
        tracerOrigin.visibleWhen(tracers::get);
        tracerColor=add(new ColorSetting("Tracer Color",0xFFFFFF));
        tracerColor.visibleWhen(tracers::get);
        tracerWidth=add(new NumberSetting("Tracer Width",.024,.008,.1,.004,""));
        tracerWidth.visibleWhen(tracers::get);
        tracerOpacity=add(new NumberSetting("Tracer Opacity",85,5,100,1,"%"));
        tracerOpacity.visibleWhen(tracers::get);
    }
    public void render(Minecraft mc,Batch depth,Batch walls,Matrix4fc matrix,Vec3 cam,Vec3 look,Vec3 feet,float partial){
        if(mc.level==null||mc.player==null)return;
        Batch batch=throughWalls.get()?walls:depth;
        int rgb=color.getRGB(),line=tracerColor.getRGB();
        float r=red(rgb),g=green(rgb),b=blue(rgb);
        for(var player:mc.level.players()){
            if(player==mc.player||player==mc.getCameraEntity()||!player.isAlive()||player.isSpectator())continue;
            if(player.isInvisible()&&!showInvisibles.get())continue;
            Vec3 p=player.getPosition(partial);
            if(p.distanceToSqr(cam)>range.get()*range.get())continue;
            Vec3 delta=p.subtract(player.position());
            AABB box=player.getBoundingBox().move(delta.x,delta.y,delta.z).inflate(.025);
            double dist=Math.sqrt(p.distanceToSqr(cam));
            double width=outlineWidth.get()*Math.min(12,Math.max(1,dist/18));
            FinderModule.outline(batch,matrix,box,width,outlineStyle.is("Corners"),.27,r,g,b,outlineOpacity.getF()/100);
            if(fill.get())batch.box(matrix,box.minX,box.minY,box.minZ,box.maxX,box.maxY,box.maxZ,r,g,b,fillOpacity.getF()/100);
            if(tracers.get()){
                Vec3 start=tracerOrigin.is("Feet")?feet.add(0,.12,0):cam.add(look.scale(.5));
                FinderModule.traceRibbon(batch,matrix,start,look,(box.minX+box.maxX)/2,(box.minY+box.maxY)/2,
                    (box.minZ+box.maxZ)/2,tracerWidth.get(),red(line),green(line),blue(line),tracerOpacity.getF()/100);
            }
        }
    }
    private static float red(int c){return ((c>>16)&255)/255f;}
    private static float green(int c){return ((c>>8)&255)/255f;}
    private static float blue(int c){return (c&255)/255f;}
}
