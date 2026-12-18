package dev.nimbus.module;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.nimbus.setting.ColorSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.level.storage.LevelResource;

public final class Waypoints extends Module {
    private record Point(String dimension,int x,int y,int z) {}
    private final List<Point> points=new ArrayList<>();
    private final Gson gson=new GsonBuilder().setPrettyPrinting().create();
    private Path file;
    private final ColorSetting color;
    private String message="Mark your own locations from this menu.";
    public Waypoints(){
        super("Base Waypoints","Save and navigate to your own marked locations.",Category.BASE);
        requireLocalWorld();
        color=add(new ColorSetting("Marker Color",0xF0C77C));
    }
    private boolean loadWorld(Minecraft mc){
        if(!WorldScope.local(mc))return false;
        Path next=mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT).resolve("nimbus-waypoints.json");
        if(next.equals(file))return true;
        file=next;points.clear();
        if(!Files.exists(file))return true;
        try{
            for(var e:JsonParser.parseString(Files.readString(file)).getAsJsonArray()){
                if(points.size()>=64)break;
                JsonObject obj=e.getAsJsonObject();
                points.add(new Point(obj.get("dimension").getAsString(),obj.get("x").getAsInt(),obj.get("y").getAsInt(),obj.get("z").getAsInt()));
            }
        }catch(Exception ex){points.clear();message="Could not read waypoints.";}
        return true;
    }
    private String dimension(Minecraft mc){return mc.level.dimension().identifier().toString();}
    private void save(){
        JsonArray all=new JsonArray();
        for(Point p:points){
            JsonObject o=new JsonObject();o.addProperty("dimension",p.dimension);o.addProperty("x",p.x);
            o.addProperty("y",p.y);o.addProperty("z",p.z);all.add(o);
        }
        try{
            Path tmp=file.resolveSibling("nimbus-waypoints.json.tmp");
            Files.writeString(tmp,gson.toJson(all));
            Files.move(tmp,file,java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }catch(Exception ex){message="Could not save waypoints.";}
    }
    public void mark(){
        Minecraft mc=Minecraft.getInstance();
        if(!loadWorld(mc)){message="Host a local world to mark a location.";return;}
        var p=mc.player.blockPosition();
        Point point=new Point(dimension(mc),p.getX(),p.getY(),p.getZ());
        if(points.contains(point)){message="Already marked.";return;}
        if(points.size()>=64){message="64 waypoint limit reached.";return;}
        points.add(point);message="Waypoint saved.";save();
    }
    private double distance(Point point,Minecraft mc){
        var p=mc.player.position();double dx=point.x-p.x,dy=point.y-p.y,dz=point.z-p.z;
        return Math.sqrt(dx*dx+dy*dy+dz*dz);
    }
    private List<Point> nearest(Minecraft mc){
        return points.stream().filter(p->p.dimension.equals(dimension(mc)))
            .sorted(Comparator.comparingDouble(p->distance(p,mc))).toList();
    }
    public void removeNearest(){
        Minecraft mc=Minecraft.getInstance();
        if(!loadWorld(mc)){message="Host a local world to edit markers.";return;}
        var nearby=nearest(mc);
        if(nearby.isEmpty()){message="No markers in this dimension.";return;}
        points.remove(nearby.getFirst());message="Nearest marker removed.";save();
    }
    public String status(){return message;}
    public int render(GuiGraphics g,Minecraft mc,int bottom){
        if(!loadWorld(mc))return bottom;
        List<String> rows=new ArrayList<>();
        for(Point p:nearest(mc)){
            if(rows.size()>=3)break;
            double yaw=Math.toDegrees(Math.atan2(-(p.x-mc.player.getX()),p.z-mc.player.getZ()));
            rows.add(DirectionHud.cardinal(yaw)+" "+p.x+", "+p.y+", "+p.z+"  ("+Math.round(distance(p,mc))+"m)");
        }
        if(rows.isEmpty())rows.add("No waypoints in this dimension");
        return HudPanel.draw(g,bottom,"WAYPOINTS",rows,color.getRGB());
    }
}
