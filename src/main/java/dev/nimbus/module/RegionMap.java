package dev.nimbus.module;

import dev.nimbus.gui.Draw;
import dev.nimbus.setting.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import java.util.Map;
import java.util.HashMap;
import java.nio.file.*;
import net.fabricmc.loader.api.FabricLoader;

public final class RegionMap extends Module {
    public static RegionMap INSTANCE;
    public final NumberSetting mapSize, opacity, borderDistance;
    public final BoolSetting labels, borderAlerts;
    public final ColorSetting cellColor, markerColor;
    private int previous = -1;
    private Object lastLevel;
    private boolean near;
    private final Map<Integer,String> regionNames = new HashMap<>();

    public RegionMap() {
        super("Region Map", "Top-left 9 x 9 shard map and coordinate border alerts.", Category.CLIENT);
        INSTANCE = this;
        group("Map");
        mapSize = add(new NumberSetting("Map Size", 135, 90, 225, 9, " px"));
        opacity = add(new NumberSetting("Map Opacity", 80, 20, 100, 1, "%"));
        labels = add(new BoolSetting("Shard Numbers", true));
        cellColor = add(new ColorSetting("Grid Color", 0x405851));
        markerColor = add(new ColorSetting("Marker Color", 0xFFFFFF));
        group("Alerts");
        borderAlerts = add(new BoolSetting("Border Alerts", true));
        borderDistance = add(new NumberSetting("Warning Distance", 500, 50, 5000, 50, " blocks"));
    }

    @Override public void onEnable() {
        previous = -1; near = false; lastLevel = null;
        regionNames.clear();
        regionNames.put(5, "NA East");
        Path file = FabricLoader.getInstance().getConfigDir().resolve("nimbus-regions.properties");
        // Optional user-maintained hosting-region labels; no remote requests or live status claims.
        if (Files.isRegularFile(file)) try (var reader = Files.newBufferedReader(file)) {
            var props = new java.util.Properties();
            props.load(reader);
            for (String key : props.stringPropertyNames()) try {
                regionNames.put(Integer.parseInt(key), props.getProperty(key).strip());
            } catch (NumberFormatException ignored) {}
        } catch (Exception ignored) {}
    }
    private String name(int id) {
        return id < 0 ? "Outside grid" : "Shard " + id + (regionNames.containsKey(id) ? " / " + regionNames.get(id) : "");
    }
    private int hostColor(int shard){
        String label=regionNames.getOrDefault(shard,"").toLowerCase(java.util.Locale.ROOT);
        if(label.startsWith("na"))return 0x3F6484;
        if(label.startsWith("eu"))return 0x477A60;
        if(label.startsWith("asia"))return 0x987B4B;
        if(label.startsWith("oceania"))return 0x795D97;
        return cellColor.getRGB();
    }
    private boolean available(Minecraft mc) {
        return mc.player != null && mc.level != null && mc.level.dimension().equals(Level.OVERWORLD);
    }
    @Override public void onTick(Minecraft mc) {
        if (!available(mc)) { previous = -1; near = false; lastLevel = null; return; }
        if (lastLevel != mc.level) { previous = -1; near = false; lastLevel = mc.level; }
        int shard = RegionGrid.id(RegionGrid.cell(mc.player.getX()), RegionGrid.cell(mc.player.getZ()));
        boolean isNear = shard >= 0 && Math.min(RegionGrid.borderDistance(mc.player.getX()),
                RegionGrid.borderDistance(mc.player.getZ())) <= borderDistance.get();
        if (borderAlerts.get()) {
            if (previous != -1 && shard != previous) mc.player.displayClientMessage(Component.literal("Nimbus: " + name(shard)), true);
            else if (isNear && !near) mc.player.displayClientMessage(Component.literal("Nimbus: approaching shard border"), true);
        }
        previous = shard; near = isNear;
    }
    public void renderHud(GuiGraphics g, Minecraft mc) {
        if (!available(mc)) return;
        int size = Math.min(mapSize.getInt(), Math.max(72, Math.min(g.guiWidth()/2 - 20, g.guiHeight()-58)));
        int cell = size / 9; size = cell * 9;
        int x=8, y=8, gx=x+6, gy=y+19;
        float alpha=opacity.getF()/100;
        int col=RegionGrid.cell(mc.player.getX()), row=RegionGrid.cell(mc.player.getZ());
        int shard=RegionGrid.id(col,row);
        Draw.round(g,x,y,size+12,size+43,5,0x111817,alpha);
        Draw.bold(g,"REGION MAP",gx,y+6,0xFFFFFF,1);
        for (int r=0;r<9;r++) for (int c=0;c<9;c++) {
            int bx=gx+c*cell, by=gy+r*cell;
            boolean current=c==col&&r==row;
            Draw.round(g,bx,by,cell-1,cell-1,2,current?0x91B9A5:hostColor(RegionGrid.id(c,r)),alpha);
            String label=Integer.toString(RegionGrid.id(c,r));
            if (labels.get() && cell >= Draw.width(label)+2 && cell>=11)
                Draw.text(g,label,bx+(cell-Draw.width(label))/2,by+(cell-8)/2,current?0x18211D:0xE5EFE9,1);
        }
        if (shard>=0) {
            int mx=gx+(int)((mc.player.getX()-RegionGrid.MIN)/(RegionGrid.MAX-RegionGrid.MIN)*size);
            int my=gy+(int)((mc.player.getZ()-RegionGrid.MIN)/(RegionGrid.MAX-RegionGrid.MIN)*size);
            Draw.round(g,mx-3,my-3,7,7,3,0x151918,1);
            Draw.round(g,mx-2,my-2,5,5,2,markerColor.getRGB(),1);
        }
        Draw.text(g,Draw.clip(name(shard),size),gx,gy+size+4,0xFFFFFF,1);
        Draw.text(g,near?"Near border":"Static shard grid",gx,gy+size+15,near?0xFFC36A:0xB6C4BC,1);
    }
}
