package dev.nimbus.module;

import java.util.*;
import org.joml.Matrix4fc;
import dev.nimbus.render.Batch;
import dev.nimbus.setting.*;
import net.minecraft.client.Minecraft;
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
    public final BoolSetting kelp, oceanOnly, amethyst, structures, dugouts, alerts, actionBar, throughWalls;
    public final NumberSetting kelpHeight, kelpColumns, clusterCount, structureCount, dugoutWidth, dugoutHeight,
        radius, interval, scansPerTick, opacity;
    public final ColorSetting kelpColor, amethystColor, structureColor, dugoutColor;
    private record Coord(int x,int z) {}
    private record Hit(int cx,int cz,int kelpY,int count,int tallest,int amethystY,int clusters,
                       int structureY,int built,int dugY,int dugWidth) {}
    private final Map<Coord,Hit> hits=new LinkedHashMap<>();
    private final Map<Coord,Long> lastAlert=new HashMap<>();
    private final Map<Coord,Long> scannedAt=new HashMap<>();
    private final ArrayDeque<Coord> queue=new ArrayDeque<>();
    private ClientLevel lastLevel;
    private int delay, centerX, centerZ, lastRadius;
    private long serial;

    public SusChunkFinder(){
        super("Sus Chunk Finder","Detects tall kelp, mature amethyst, constructed blocks and deep dugouts.",Category.RENDER);
        INSTANCE=this;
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
        opacity=add(new NumberSetting("Highlight Opacity",85,5,100,1,"%"));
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
        if(h.count>0)s.add("kelp "+h.tallest+" blocks ("+h.count+" columns)");
        if(h.clusters>0)s.add("mature amethyst "+h.clusters);
        if(h.built>0)s.add("constructed blocks "+h.built);
        if(h.dugWidth>0)s.add("possible "+h.dugWidth+"x"+h.dugWidth+" dugout at Y "+h.dugY);
        return String.join(", ",s);
    }

    private Hit scan(ClientLevel level,LevelChunk chunk,int cx,int cz){
        ChunkHeuristics.KelpColumns tracker=new ChunkHeuristics.KelpColumns();
        int clusters=0,built=0,amethystY=0,structureY=0;
        LevelChunkSection[] sections=chunk.getSections();
        for(int si=0;si<sections.length;si++){
            LevelChunkSection sec=sections[si];
            if(sec.hasOnlyAir()||!sec.maybeHas(s->(kelp.get()&&kelp(s))||(amethyst.get()&&s.is(Blocks.AMETHYST_CLUSTER))||(structures.get()&&constructed(s)))){
                tracker.gap();continue;
            }
            int base=level.getSectionYFromSectionIndex(si)*16;
            for(int y=0;y<16;y++)for(int z=0;z<16;z++)for(int x=0;x<16;x++){
                BlockState state=sec.getBlockState(x,y,z);
                if(kelp.get())tracker.sample(x,z,base+y,kelp(state));
                if(amethyst.get()&&state.is(Blocks.AMETHYST_CLUSTER)){clusters++;amethystY=base+y;}
                if(structures.get()&&constructed(state)){built++;structureY=base+y;}
            }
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
        if(dugouts.get()&&level.getMinY()<0){
            int min=Math.max(level.getMinY()+1,-60), max=Math.min(-1,level.getMaxY()-dugoutHeight.getInt()-1);
            int base=level.getSectionYFromSectionIndex(0)*16;
            boolean[] flat=new boolean[256];
            for(int y=min;y<=max;y++){
                int idx=(y-base)>>4;
                if(idx<0||idx>=sections.length||sections[idx].hasOnlyAir()||!sections[idx].maybeHas(SusChunkFinder::floor))continue;
                int count=0;
                for(int z=0;z<16;z++)for(int x=0;x<16;x++){
                    boolean candidate=floor(state(sections,base,x,y,z));
                    for(int dy=1;candidate&&dy<=dugoutHeight.getInt();dy++)candidate=state(sections,base,x,y+dy,z).isAir();
                    flat[z*16+x]=candidate;
                    if(candidate)count++;
                }
                int required=dugoutWidth.getInt();
                if(count<required*required)continue;
                int square=ChunkHeuristics.largestSquare(flat,16,16);
                if(square>=required&&square>dugWidth){dugWidth=square;dugY=y+1;}
            }
        }
        return tall>0||clusters>0||built>0||dugWidth>0?
            new Hit(cx,cz,kelpY,tall,tallest,amethystY,clusters,structureY,built,dugY,dugWidth):null;
    }
    private BlockState state(LevelChunkSection[] sections,int base,int x,int y,int z){
        int i=(y-base)>>4;
        return i<0||i>=sections.length?Blocks.BEDROCK.defaultBlockState():sections[i].getBlockState(x,(y-base)&15,z);
    }
    public void render(Batch depth,Batch walls,Matrix4fc matrix,Vec3 cam){
        if(lastLevel==null)return;
        Batch batch=throughWalls.get()?walls:depth;
        for(Hit h:hits.values()){
            if(lastLevel.getChunkSource().getChunkNow(h.cx,h.cz)==null)continue;
            if(h.count>=kelpColumns.getInt()&&h.tallest>=kelpHeight.getInt()&&kelp.get())frame(batch,matrix,h.cx,h.cz,h.kelpY+1,kelpColor.getRGB());
            if(h.clusters>=clusterCount.getInt()&&amethyst.get())frame(batch,matrix,h.cx,h.cz,h.amethystY,amethystColor.getRGB());
            if(h.built>=structureCount.getInt()&&structures.get())frame(batch,matrix,h.cx,h.cz,h.structureY,structureColor.getRGB());
            if(h.dugWidth>=dugoutWidth.getInt()&&dugouts.get())frame(batch,matrix,h.cx,h.cz,h.dugY,dugoutColor.getRGB());
        }
    }
    private void frame(Batch b,Matrix4fc m,int cx,int cz,double y,int rgb){
        float r=((rgb>>16)&255)/255f,g=((rgb>>8)&255)/255f,bl=(rgb&255)/255f,a=opacity.getF()/100f;
        double x=cx*16d,z=cz*16d,w=.15,top=y+3;
        // Two vivid horizontal outlines and four vertical corner posts stay visible at eye level.
        for(double yy:new double[]{y,top}){
            b.box(m,x,yy,z,x+16,yy+w,z+w,r,g,bl,a);
            b.box(m,x,yy,z+16-w,x+16,yy+w,z+16,r,g,bl,a);
            b.box(m,x,yy,z+w,x+w,yy+w,z+16-w,r,g,bl,a);
            b.box(m,x+16-w,yy,z+w,x+16,yy+w,z+16-w,r,g,bl,a);
        }
        for(double xx:new double[]{x,x+16-w})for(double zz:new double[]{z,z+16-w})
            b.box(m,xx,y,zz,xx+w,top,zz+w,r,g,bl,a);
        b.box(m,x,y-.02,z,x+16,y+.01,z+16,r,g,bl,a*.12f);
    }
}
