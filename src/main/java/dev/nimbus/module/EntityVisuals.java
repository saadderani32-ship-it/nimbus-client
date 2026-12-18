package dev.nimbus.module;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import dev.nimbus.gui.Draw;
import dev.nimbus.render.Batch;
import dev.nimbus.setting.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;

/** Inspection overlays for loaded entities in locally hosted worlds. */
public final class EntityVisuals extends Module {
    public enum Kind { MOBS, ITEMS, TRACERS, NAMES, DISTANCE }
    public final Kind kind;
    public final ColorSetting color;
    public final NumberSetting range,opacity,width,limit;
    public final BoolSetting throughWalls,showMobs,showItems,showPlayers;
    public EntityVisuals(String name,Kind kind) {
        super(name,switch(kind){
            case MOBS -> "Outline nearby loaded living creatures.";
            case ITEMS -> "Outline nearby dropped items.";
            case TRACERS -> "Draw lines to selected loaded entities.";
            case NAMES -> "Show entity and dropped item names.";
            case DISTANCE -> "Show distances to selected loaded entities.";
        },kind==Kind.DISTANCE?Category.PLAYER:Category.RENDER);
        this.kind=kind;
        requireLocalWorld();
        group("Display");
        color=add(new ColorSetting("Color",kind==Kind.ITEMS?0xF6CF83:0x93DAF5));
        range=add(new NumberSetting("Range",48,8,128,4," blocks"));
        limit=add(new NumberSetting("Maximum Markers",32,4,96,4,""));
        opacity=add(new NumberSetting("Opacity",90,10,100,5,"%"));
        width=add(new NumberSetting("Line Width",.03,.01,.1,.005,""));
        width.visibleWhen(()->!isLabel());
        throughWalls=add(new BoolSetting("Through Walls",false));
        throughWalls.visibleWhen(()->!isLabel());
        group("Targets");
        showMobs=add(new BoolSetting("Creatures",true));
        showItems=add(new BoolSetting("Items",true));
        showPlayers=add(new BoolSetting("Players",true));
        showMobs.visibleWhen(()->kind!=Kind.ITEMS&&kind!=Kind.MOBS);
        showItems.visibleWhen(()->kind!=Kind.ITEMS&&kind!=Kind.MOBS);
        showPlayers.visibleWhen(()->kind!=Kind.ITEMS&&kind!=Kind.MOBS);
    }
    public boolean isLabel(){return kind==Kind.NAMES||kind==Kind.DISTANCE;}
    private List<Entity> targets(Minecraft mc, Vec3 origin){
        List<Entity> out=new ArrayList<>();
        if(!isActive(mc))return out;
        double r2=range.get()*range.get();
        for(Entity e:mc.level.entitiesForRendering()){
            if(e==mc.player||e==mc.getCameraEntity()||!e.isAlive()||e.isInvisible()||e.isSpectator())continue;
            boolean item=e instanceof ItemEntity, player=e instanceof Player, mob=e instanceof LivingEntity&&!player;
            boolean match=switch(kind){
                case MOBS -> mob;
                case ITEMS -> item;
                default -> (item&&showItems.get())||(player&&showPlayers.get())||(mob&&showMobs.get());
            };
            if(match&&e.position().distanceToSqr(origin)<=r2)out.add(e);
        }
        out.sort(Comparator.comparingDouble(e->e.position().distanceToSqr(origin)));
        if(out.size()>limit.getInt())return out.subList(0,limit.getInt());
        return out;
    }
    public void render(Minecraft mc,Batch depth,Batch walls,Matrix4fc matrix,Vec3 cam,Vec3 look,float partial){
        if(isLabel()||!isActive(mc))return;
        Batch batch=throughWalls.get()?walls:depth;
        int rgb=color.getRGB();
        float r=((rgb>>16)&255)/255f,g=((rgb>>8)&255)/255f,b=(rgb&255)/255f,a=opacity.getF()/100;
        for(Entity e:targets(mc,cam)){
            Vec3 delta=e.getPosition(partial).subtract(e.position());
            AABB box=e.getBoundingBox().move(delta.x,delta.y,delta.z).inflate(.025);
            if(kind==Kind.TRACERS) FinderModule.traceRibbon(batch,matrix,cam.add(look.scale(.5)),look,
                (box.minX+box.maxX)/2,(box.minY+box.maxY)/2,(box.minZ+box.maxZ)/2,width.get(),r,g,b,a);
            else FinderModule.outline(batch,matrix,box,width.get(),false,.25,r,g,b,a);
        }
    }
    public void renderLabels(GuiGraphics g,Minecraft mc){
        if(!isLabel()||!isActive(mc))return;
        var camera=mc.gameRenderer.getMainCamera();Vec3 origin=camera.position();
        var f=camera.forwardVector();Vec3 forward=new Vec3(f.x(),f.y(),f.z());
        List<int[]> occupied=new ArrayList<>();
        for(Entity e:targets(mc,origin)){
            // Labels are not through-wall indicators; use vanilla player line of sight.
            if(!mc.player.hasLineOfSight(e))continue;
            Vec3 anchor=e.position().add(0,e.getBbHeight()+.35,0);
            if(anchor.subtract(origin).dot(forward)<=.1)continue;
            var p=mc.gameRenderer.projectPointToScreen(anchor);
            if(!Double.isFinite(p.x)||!Double.isFinite(p.y)||Math.abs(p.x)>1||Math.abs(p.y)>1)continue;
            String text=kind==Kind.DISTANCE?Math.round(e.position().distanceTo(origin))+"m":
                e instanceof ItemEntity item?item.getItem().getHoverName().getString()+" x"+item.getItem().getCount():e.getName().getString();
            int w=Math.min(g.guiWidth()-10,Draw.width(text)+12);
            int x=(int)((p.x+1)*g.guiWidth()/2)-w/2;
            int y=(int)((1-p.y)*g.guiHeight()/2)-(kind==Kind.NAMES?20:4);
            if(x<2||x+w>g.guiWidth()-2||y<2||y+13>g.guiHeight()-2)continue;
            boolean overlap=false;for(int[] o:occupied)if(x<o[0]+o[2]&&x+w>o[0]&&y<o[1]+14&&y+14>o[1]){overlap=true;break;}
            if(overlap)continue;occupied.add(new int[]{x,y,w});
            Draw.round(g,x,y,w,13,3,0x101722,.8f);
            Draw.text(g,Draw.clip(text,w-8),x+4,y+3,color.getRGB(),opacity.getF()/100);
        }
    }
}
