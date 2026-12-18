package dev.nimbus.module;

import java.util.*;
import org.joml.Matrix4fc;
import dev.nimbus.render.Batch;
import dev.nimbus.setting.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import dev.nimbus.gui.Draw;
import net.minecraft.world.phys.AABB;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;

/** Heuristic detector, using loaded chunk data only. */
public final class SusChunkFinder extends Module {
    public static SusChunkFinder INSTANCE;
    public final BoolSetting kelp, oceanOnly, amethyst, structures, dugouts, alerts, actionBar, throughWalls, storage, labels, showStorageCount;
    public final NumberSetting kelpHeight, kelpColumns, clusterCount, structureCount, dugoutWidth, dugoutHeight,
        radius, interval, scansPerTick, opacity, storageMinimum, fillOpacity, maxLabels;
    public final ColorSetting kelpColor, amethystColor, structureColor, dugoutColor, storageColor;
    public final ModeSetting volumeStyle, dugoutScope;
    private record Coord(int x,int z) {}
    private record StorageBand(int y,int count) {}
    private record Hit(int cx,int cz,int kelpY,int count,int tallest,int amethystY,int clusters,
                       int structureY,int built,int dugY,int dugWidth,int storages,List<StorageBand> bands) {}
    private record Marker(int cx,int cz,double y,double height,int color,String caption) {}
    private record Badge(int x,int y,int width,String text,int color) {}
    private final Map<Coord,Hit> hits=new LinkedHashMap<>();
    private final Map<Coord,Long> lastAlert=new HashMap<>();
    private final Map<Coord,Long> scannedAt=new HashMap<>();
    private final ArrayDeque<Coord> queue=new ArrayDeque<>();
    private ClientLevel lastLevel;
    private int delay, centerX, centerZ, lastRadius;
    private long serial;

    public SusChunkFinder(){
        super("Sus Chunk Finder","Highlights suspicious chunk sections and reports storage counts.",Category.BASE);
        INSTANCE=this;
        persistEnabled = false;
        group("Storage");
        storage=add(new BoolSetting("Storage Detection",true));
        storageMinimum=add(new NumberSetting("Minimum Storage Blocks",1,1,128,1,""));
        storageMinimum.visibleWhen(storage::get);
        showStorageCount=add(new BoolSetting("Show Storage Counts",true));
        group("Ocean Kelp");
        kelp=add(new BoolSetting("Ocean Kelp",true));
        // New setting names reset the old, restrictive 18 block / 4 column defaults.
        kelpHeight=add(new NumberSetting("Minimum Kelp Height",10,3,32,1," blocks"));
        kelpHeight.visibleWhen(kelp::get);
        kelpColumns=add(new NumberSetting("Minimum Tall Columns",1,1,32,1,""));
        kelpColumns.visibleWhen(kelp::get);
        oceanOnly=add(new BoolSetting("Ocean Biomes Only",false));
        oceanOnly.visibleWhen(kelp::get);
        group("Underground Activity");
        dugouts=add(new BoolSetting("Deep Dugouts",true));
        dugoutScope=add(new ModeSetting("Dugout Scan Height","Full Height","Full Height","Below Y=0"));
        dugoutScope.visibleWhen(dugouts::get);
        dugoutWidth=add(new NumberSetting("Minimum Dugout Width",6,4,12,1," blocks"));
        dugoutWidth.visibleWhen(dugouts::get);
        dugoutHeight=add(new NumberSetting("Minimum Dugout Height",3,2,6,1," blocks"));
        dugoutHeight.visibleWhen(dugouts::get);
        group("Other Detection");
        amethyst=add(new BoolSetting("Amethyst Clusters",true));
        clusterCount=add(new NumberSetting("Mature Cluster Count",20,2,100,1,""));
        clusterCount.visibleWhen(amethyst::get);
        structures=add(new BoolSetting("Constructed Blocks",true));
        structureCount=add(new NumberSetting("Constructed Block Count",20,5,150,1,""));
        structureCount.visibleWhen(structures::get);
        group("Scanning");
        radius=add(new NumberSetting("Chunk Radius",5,1,12,1," chunks"));
        interval=add(new NumberSetting("Scan Interval",1,1,20,1," ticks"));
        scansPerTick=add(new NumberSetting("Chunks Per Scan",1,1,3,1,""));
        alerts=add(new BoolSetting("Coordinate Alerts",true));
        actionBar=add(new BoolSetting("Action Bar Alerts",true));
        group("Rendering");
        throughWalls=add(new BoolSetting("Through Walls",true));
        volumeStyle=add(new ModeSetting("Chunk Style","Fill + Outline","Fill + Outline","Outline","Fill"));
        opacity=add(new NumberSetting("Highlight Opacity",85,5,100,1,"%"));
        opacity.visibleWhen(()->!volumeStyle.is("Fill"));
        fillOpacity=add(new NumberSetting("Volume Fill Opacity",24,0,100,1,"%"));
        fillOpacity.visibleWhen(()->!volumeStyle.is("Outline"));
        labels=add(new BoolSetting("Chunk Labels",true));
        maxLabels=add(new NumberSetting("Maximum Labels",32,4,80,1,""));
        maxLabels.visibleWhen(labels::get);
        storageColor=add(new ColorSetting("Storage Color",0xFF8A48));
        kelpColor=add(new ColorSetting("Kelp Color",0x59D7A4));
        amethystColor=add(new ColorSetting("Amethyst Color",0xCD9CFF));
        structureColor=add(new ColorSetting("Structure Color",0xFFB274));
        dugoutColor=add(new ColorSetting("Dugout Color",0x74B5FF));
    }
    @Override public void onEnable(){clear();}
    @Override public void onDisable(){clear();}
    private void clear(){hits.clear();lastAlert.clear();scannedAt.clear();queue.clear();delay=0;lastLevel=null;serial=0;}
    private static boolean kelp(BlockState s){return s.is(Blocks.KELP)||s.is(Blocks.KELP_PLANT);}
    private static boolean constructed(BlockState s){
        return s.is(Blocks.CRAFTING_TABLE)||s.is(Blocks.FURNACE)||s.is(Blocks.SMOKER)
            ||s.is(Blocks.BLAST_FURNACE)||s.is(Blocks.REDSTONE_WIRE)||s.is(Blocks.HOPPER)
            ||s.is(Blocks.PISTON)||s.is(Blocks.STICKY_PISTON)||s.is(Blocks.OBSERVER)||s.is(Blocks.LEVER)
            ||s.is(Blocks.DROPPER)||s.is(Blocks.DISPENSER)||s.is(Blocks.LANTERN)
            ||s.is(Blocks.REDSTONE_TORCH)||s.is(Blocks.REPEATER)||s.is(Blocks.COMPARATOR);
    }
    private static boolean floor(BlockState s) {
        return s.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)||s.is(net.minecraft.tags.BlockTags.PLANKS)
            ||s.is(net.minecraft.tags.BlockTags.STONE_BRICKS)||s.is(Blocks.COBBLED_DEEPSLATE)||s.is(Blocks.POLISHED_DEEPSLATE)
            ||s.is(Blocks.DEEPSLATE_BRICKS)||s.is(Blocks.DEEPSLATE_TILES)||s.is(Blocks.COBBLESTONE)
            ||s.is(Blocks.SMOOTH_STONE)||s.is(Blocks.DEEPSLATE_DIAMOND_ORE)||s.is(Blocks.DEEPSLATE_IRON_ORE)
            ||s.is(Blocks.DEEPSLATE_GOLD_ORE)||s.is(Blocks.DEEPSLATE_REDSTONE_ORE)||s.is(Blocks.DEEPSLATE_LAPIS_ORE)
            ||s.is(Blocks.DEEPSLATE_COAL_ORE)||s.is(Blocks.DEEPSLATE_COPPER_ORE)||s.is(Blocks.DEEPSLATE_EMERALD_ORE);
    }
    private boolean inRange(Coord c,int x,int z,int r){return Math.abs(c.x-x)<=r&&Math.abs(c.z-z)<=r;}
    @Override public void onTick(Minecraft mc){
        if(mc.level==null||mc.player==null){clear();return;}
        if(mc.level!=lastLevel){clear();lastLevel=mc.level;}
        int cx=Mth.floor(mc.player.getX())>>4,cz=Mth.floor(mc.player.getZ())>>4,r=radius.getInt();
        if(queue.isEmpty()||cx!=centerX||cz!=centerZ||r!=lastRadius){
            centerX=cx;centerZ=cz;lastRadius=r;
            hits.keySet().removeIf(c->!inRange(c,cx,cz,r)||mc.level.getChunkSource().getChunkNow(c.x,c.z)==null);
            scannedAt.keySet().removeIf(c->!inRange(c,cx,cz,r));
            lastAlert.keySet().removeIf(c->!inRange(c,cx,cz,r));
            List<Coord> order=new ArrayList<>();
            for(int dx=-r;dx<=r;dx++)for(int dz=-r;dz<=r;dz++)
                if(mc.level.getChunkSource().getChunkNow(cx+dx,cz+dz)!=null)order.add(new Coord(cx+dx,cz+dz));
            // Prioritize unscanned chunks, then oldest, then nearest. Moving no longer repeatedly rechecks only the center.
            order.sort(Comparator.<Coord>comparingLong(c->scannedAt.getOrDefault(c,-1L))
                .thenComparingInt(c->(c.x-cx)*(c.x-cx)+(c.z-cz)*(c.z-cz)));
            queue.clear();queue.addAll(order);
        }
        if(++delay<interval.getInt())return;
        delay=0;
        for(int i=0;i<scansPerTick.getInt()&&!queue.isEmpty();i++){
            Coord c=queue.removeFirst();
            LevelChunk chunk=mc.level.getChunkSource().getChunkNow(c.x,c.z);
            if(chunk==null){hits.remove(c);continue;}
            scannedAt.put(c,++serial);
            Hit h=scan(mc.level,chunk,c.x,c.z);
            if(h==null){hits.remove(c);continue;}
            hits.put(c,h);
            long now=System.currentTimeMillis();
            if(now-lastAlert.getOrDefault(c,0L)>60_000&&(alerts.get()||actionBar.get())){
                String msg="[Nimbus] Sus chunk ("+(c.x*16)+", "+(c.z*16)+"): "+reasons(h);
                if(alerts.get())mc.player.displayClientMessage(Component.literal(msg),false);
                if(actionBar.get())mc.player.displayClientMessage(Component.literal(msg),true);
                lastAlert.put(c,now);
            }
        }
    }
    private String reasons(Hit h){
        List<String> s=new ArrayList<>();
        if(h.storages>0&&showStorageCount.get())s.add(h.storages+" storage blocks");
        else if(storage.get()&&h.storages>=storageMinimum.getInt())s.add("storage detected");
        if(h.count>0)s.add("kelp "+h.tallest+" blocks ("+h.count+" columns)");
        if(h.clusters>0)s.add("mature amethyst "+h.clusters);
        if(h.built>0)s.add("constructed blocks "+h.built);
        if(h.dugWidth>0)s.add("possible "+h.dugWidth+"x"+h.dugWidth+" dugout at Y "+h.dugY);
        return String.join(", ",s);
    }

    private Hit scan(ClientLevel level,LevelChunk chunk,int cx,int cz){
        ChunkHeuristics.KelpColumns tracker=new ChunkHeuristics.KelpColumns();
        int clusters=0,built=0,amethystY=0,structureY=0,storages=0;
        int strongestAmethyst=0,strongestBuilt=0;
        List<StorageBand> bands=new ArrayList<>();
        boolean countStorage=storage.get()||showStorageCount.get();
        LevelChunkSection[] sections=chunk.getSections();
        for(int si=0;si<sections.length;si++){
            LevelChunkSection sec=sections[si];
            if(sec.hasOnlyAir()||!sec.maybeHas(s->(kelp.get()&&kelp(s))||(amethyst.get()&&s.is(Blocks.AMETHYST_CLUSTER))||(structures.get()&&constructed(s))||(countStorage&&TargetType.isStorageBlock(s)))){
                tracker.gap();continue;
            }
            int base=level.getSectionYFromSectionIndex(si)*16;
            int sectionStorage=0,sectionAmethyst=0,sectionBuilt=0;
            for(int y=0;y<16;y++)for(int z=0;z<16;z++)for(int x=0;x<16;x++){
                BlockState state=sec.getBlockState(x,y,z);
                if(kelp.get())tracker.sample(x,z,base+y,kelp(state));
                if(amethyst.get()&&state.is(Blocks.AMETHYST_CLUSTER))sectionAmethyst++;
                if(structures.get()&&constructed(state))sectionBuilt++;
                if(countStorage&&TargetType.isStorageBlock(state))sectionStorage++;
            }
            if(sectionStorage>0){storages+=sectionStorage;bands.add(new StorageBand(base,sectionStorage));}
            clusters+=sectionAmethyst; built+=sectionBuilt;
            if(sectionAmethyst>strongestAmethyst){strongestAmethyst=sectionAmethyst;amethystY=base;}
            if(sectionBuilt>strongestBuilt){strongestBuilt=sectionBuilt;structureY=base;}
        }
        int tall=0,tallest=0,kelpY=62;
        if(kelp.get())for(int z=0;z<16;z++)for(int x=0;x<16;x++){
            int height=tracker.height(x,z), top=tracker.topY(x,z);
            if(height<kelpHeight.getInt())continue;
            // Test the exact kelp column/biome, not a single center point at an arbitrary height.
            if(oceanOnly.get()&&!level.getBiome(new BlockPos(cx*16+x,top,cz*16+z)).is(BiomeTags.IS_OCEAN))continue;
            tall++;
            if(height>tallest){tallest=height;kelpY=top;}
        }
        if(tall<kelpColumns.getInt())tall=0;
        if(clusters<clusterCount.getInt())clusters=0;
        if(built<structureCount.getInt())built=0;
        int dugWidth=0,dugY=0;
        if(dugouts.get()){
            int min=level.getMinY(), max=level.getMaxY();
            int base=level.getSectionYFromSectionIndex(0)*16;
            boolean[] flat=new boolean[256];
            var cavity=new ChunkHeuristics.CavityColumns();
            int required=dugoutWidth.getInt(), headroom=dugoutHeight.getInt();
            boolean full=dugoutScope.is("Full Height");
            // Scan from build ceiling to bedrock, keeping per-column contiguous covered air runs.
            // Open sky is not a roof; wide outdoor flat surfaces do not trigger the dugout check.
            for(int si=sections.length-1;si>=0;si--){
                LevelChunkSection section=sections[si];
                int sy=base+si*16, top=Math.min(15,max-sy), bottom=Math.max(0,min-sy);
                if(top<bottom)continue;
                if(section.hasOnlyAir()){
                    cavity.skipAir(top-bottom+1);
                    continue;
                }
                boolean containsAir=section.maybeHas(BlockState::isAir);
                for(int localY=top;localY>=bottom;localY--){
                    int y=sy+localY, count=0;
                    for(int z=0;z<16;z++)for(int x=0;x<16;x++){
                        BlockState block=section.getBlockState(x,localY,z);
                        boolean air=block.isAir();
                        int run=cavity.sample(x,z,air,!air&&block.getFluidState().isEmpty());
                        boolean candidate=(!air&&(full||y<0)&&run>=headroom&&run<=32&&floor(block));
                        flat[z*16+x]=candidate;
                        if(candidate)count++;
                    }
                    if(count>=required*required){
                        int square=ChunkHeuristics.largestSquare(flat,16,16);
                        if(square>=required&&square>dugWidth){dugWidth=square;dugY=y+1;}
                    }
                    // In a section with no air, only its upper boundary could support a cavity;
                    // sample the bottom as well to preserve the proper roof for the next section.
                    if(!containsAir&&localY>bottom+1)localY=bottom+1;
                }
            }
        }
        boolean storageHit=storage.get()&&storages>=storageMinimum.getInt();
        return tall>0||clusters>0||built>0||dugWidth>0||storageHit?
            new Hit(cx,cz,kelpY,tall,tallest,amethystY,clusters,structureY,built,dugY,dugWidth,storages,List.copyOf(bands)):null;
    }
    private List<Marker> markers(){
        List<Marker> out=new ArrayList<>();
        if(lastLevel==null)return out;
        for(Hit h:hits.values()){
            if(lastLevel.getChunkSource().getChunkNow(h.cx,h.cz)==null)continue;
            boolean storageHit=storage.get()&&h.storages>=storageMinimum.getInt();
            if(storageHit)for(StorageBand band:h.bands){
                String label=showStorageCount.get()?band.count+" storage"+(band.count==1?"":"s"):"Storage";
                if(showStorageCount.get()&&band.count!=h.storages)label+=" / "+h.storages+" total";
                out.add(new Marker(h.cx,h.cz,band.y,16,storageColor.getRGB(),label));
            }
            String count=showStorageCount.get()&&h.storages>0&&!storageHit?"  |  "+h.storages+" storage":"";
            if(h.count>=kelpColumns.getInt()&&h.tallest>=kelpHeight.getInt()&&kelp.get())
                out.add(new Marker(h.cx,h.cz,h.kelpY+1,3,kelpColor.getRGB(),h.count+" tall kelp"+count));
            if(h.clusters>=clusterCount.getInt()&&amethyst.get())
                out.add(new Marker(h.cx,h.cz,h.amethystY,16,amethystColor.getRGB(),h.clusters+" amethyst"+count));
            if(h.built>=structureCount.getInt()&&structures.get())
                out.add(new Marker(h.cx,h.cz,h.structureY,16,structureColor.getRGB(),h.built+" constructed"+count));
            if(h.dugWidth>=dugoutWidth.getInt()&&dugouts.get())
                out.add(new Marker(h.cx,h.cz,h.dugY,dugoutHeight.getInt()+1,dugoutColor.getRGB(),h.dugWidth+"x"+h.dugWidth+" dugout"+count));
        }
        return out;
    }
    public void render(Batch depth,Batch walls,Matrix4fc matrix,Vec3 cam){
        if(lastLevel==null)return;
        Batch batch=throughWalls.get()?walls:depth;
        for(Marker marker:markers()){
            double x=marker.cx*16d,z=marker.cz*16d,y=marker.y,high=y+marker.height;
            int rgb=marker.color;
            float r=((rgb>>16)&255)/255f,g=((rgb>>8)&255)/255f,b=(rgb&255)/255f;
            // Filled 3D section volumes, and a separate outline; the volume represents the evidence band.
            if(!volumeStyle.is("Outline"))batch.box(matrix,x,y,z,x+16,high,z+16,r,g,b,fillOpacity.getF()/100f);
            if(!volumeStyle.is("Fill"))FinderModule.outline(batch,matrix,new AABB(x,y,z,x+16,high,z+16),
                .12,false,.3,r,g,b,opacity.getF()/100f);
        }
    }

    public void renderLabels(GuiGraphics g,Minecraft mc){
        if(!labels.get()||!throughWalls.get()||lastLevel==null||lastLevel!=mc.level)return;
        // Screen-projected labels, with front-of-camera and viewport checks, avoid label clipping and mirrored labels.
        var camera=mc.gameRenderer.getMainCamera();
        Vec3 origin=camera.position();
        var f=camera.forwardVector();
        Vec3 forward=new Vec3(f.x(),f.y(),f.z());
        var font=mc.font;
        List<Marker> sorted=markers();
        sorted.sort(Comparator.comparingDouble(m->new Vec3(m.cx*16d+8,m.y+m.height/2,m.cz*16d+8).distanceToSqr(origin)));
        List<Badge> badges=new ArrayList<>();
        for(Marker m:sorted){
            if(badges.size()>=maxLabels.getInt())break;
            Vec3 anchor=new Vec3(m.cx*16d+8,m.y+m.height/2d,m.cz*16d+8);
            if(anchor.subtract(origin).dot(forward)<=.1)continue;
            Vec3 projected=mc.gameRenderer.projectPointToScreen(anchor);
            if(!Double.isFinite(projected.x)||!Double.isFinite(projected.y)||Math.abs(projected.x)>1||Math.abs(projected.y)>1)continue;
            int w=font.width(m.caption)+12;
            int px=(int)Math.round((projected.x+1)*g.guiWidth()/2)-w/2;
            int py=(int)Math.round((1-projected.y)*g.guiHeight()/2)-7;
            if(px<2||px+w>g.guiWidth()-2||py<2||py+14>g.guiHeight()-2)continue;
            boolean overlap=false;
            for(Badge b:badges)if(px<b.x+b.width+3&&px+w+3>b.x&&py<b.y+17&&py+17>b.y){overlap=true;break;}
            if(!overlap)badges.add(new Badge(px,py,w,m.caption,m.color));
        }
        if(badges.isEmpty())return;
        g.nextStratum();
        for(Badge b:badges){
            Draw.round(g,b.x,b.y,b.width,14,3,0x17141D,.88f);
            Draw.rect(g,b.x+2,b.y+2,2,10,b.color,1);
        }
        g.nextStratum();
        for(Badge b:badges)g.drawString(font,b.text,b.x+7,b.y+3,0xFFFFFFFF,true);
    }
}
