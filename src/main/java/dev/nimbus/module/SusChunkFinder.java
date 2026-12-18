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

/** Heuristic detector: one loaded chunk per scheduled scan, never requests unloaded chunks. */
public final class SusChunkFinder extends Module {
    public static SusChunkFinder INSTANCE;
    public final BoolSetting kelp, amethyst, structures, alerts, throughWalls;
    public final NumberSetting kelpHeight, kelpColumns, clusterCount, structureCount, radius, interval, opacity;
    public final ColorSetting kelpColor, amethystColor, structureColor;
    private record Hit(int cx, int cz, int y, boolean kelp, boolean amethyst, boolean structure) {}
    private final Map<Long,Hit> hits=new LinkedHashMap<>();
    private final Map<Long,Long> lastAlert=new HashMap<>();
    private ClientLevel lastLevel;
    private int cursor, delay, centerX,centerZ,lastRadius;
    private List<int[]> offsets=List.of();

    public SusChunkFinder() {
        super("Sus Chunk Finder","Detects unusual kelp, mature amethyst and constructed blocks.",Category.RENDER);
        INSTANCE=this;
        group("Detection");
        kelp=add(new BoolSetting("Ocean Kelp",true));
        kelpHeight=add(new NumberSetting("Kelp Height",18,5,32,1," blocks"));
        kelpHeight.visibleWhen(kelp::get);
        kelpColumns=add(new NumberSetting("Tall Kelp Columns",4,1,32,1,""));
        kelpColumns.visibleWhen(kelp::get);
        amethyst=add(new BoolSetting("Amethyst Clusters",true));
        clusterCount=add(new NumberSetting("Mature Cluster Count",20,2,100,1,""));
        clusterCount.visibleWhen(amethyst::get);
        structures=add(new BoolSetting("Constructed Blocks",true));
        structureCount=add(new NumberSetting("Constructed Block Count",20,5,150,1,""));
        structureCount.visibleWhen(structures::get);
        group("Scanning");
        radius=add(new NumberSetting("Chunk Radius",5,1,12,1," chunks"));
        interval=add(new NumberSetting("Scan Interval",2,1,20,1," ticks"));
        alerts=add(new BoolSetting("Coordinate Alerts",true));
        group("Rendering");
        throughWalls=add(new BoolSetting("Through Walls",true));
        opacity=add(new NumberSetting("Highlight Opacity",85,5,100,1,"%"));
        kelpColor=add(new ColorSetting("Kelp Color",0x59D7A4));
        amethystColor=add(new ColorSetting("Amethyst Color",0xCD9CFF));
        structureColor=add(new ColorSetting("Structure Color",0xFFB274));
    }

    @Override public void onEnable(){clear();}
    @Override public void onDisable(){clear();}
    private void clear(){hits.clear();lastAlert.clear();offsets=List.of();cursor=delay=0;lastLevel=null;}
    private static long key(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}
    private static boolean kelp(BlockState s){return s.is(Blocks.KELP)||s.is(Blocks.KELP_PLANT);}
    private static boolean constructed(BlockState s) {
        return s.is(Blocks.CRAFTING_TABLE)||s.is(Blocks.FURNACE)||s.is(Blocks.SMOKER)
            ||s.is(Blocks.BLAST_FURNACE)||s.is(Blocks.REDSTONE_WIRE)||s.is(Blocks.HOPPER)
            ||s.is(Blocks.PISTON)||s.is(Blocks.STICKY_PISTON)||s.is(Blocks.OBSERVER)
            ||s.is(Blocks.DROPPER)||s.is(Blocks.DISPENSER)||s.is(Blocks.LANTERN)
            ||s.is(Blocks.REDSTONE_TORCH)||s.is(Blocks.REPEATER)||s.is(Blocks.COMPARATOR);
    }

    @Override public void onTick(Minecraft mc) {
        if(mc.level==null||mc.player==null){clear();return;}
        if(mc.level!=lastLevel){clear();lastLevel=mc.level;}
        int cx=Mth.floor(mc.player.getX())>>4, cz=Mth.floor(mc.player.getZ())>>4, r=radius.getInt();
        if(offsets.isEmpty()||cx!=centerX||cz!=centerZ||r!=lastRadius){
            centerX=cx;centerZ=cz;lastRadius=r;cursor=0;
            List<int[]> order=new ArrayList<>();
            for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++) order.add(new int[]{x,z});
            order.sort(Comparator.comparingInt(a->a[0]*a[0]+a[1]*a[1]));
            offsets=order;
            hits.values().removeIf(h->Math.abs(h.cx-cx)>r||Math.abs(h.cz-cz)>r
                    ||mc.level.getChunkSource().getChunkNow(h.cx,h.cz)==null);
            lastAlert.keySet().removeIf(k->Math.abs((int)(k>>32)-cx)>r||Math.abs(k.intValue()-cz)>r);
        }
        if(++delay<interval.getInt())return;delay=0;
        int[] off=offsets.get(cursor++%offsets.size());
        if(cursor>=offsets.size())cursor=0;
        int x=cx+off[0], z=cz+off[1];
        long id=key(x,z);
        LevelChunk chunk=mc.level.getChunkSource().getChunkNow(x,z);
        if(chunk==null){hits.remove(id);return;}
        Hit hit=scan(mc.level,chunk,x,z);
        if(hit==null){hits.remove(id);return;}
        hits.put(id,hit);
        long now=System.currentTimeMillis();
        if(alerts.get()&&now-lastAlert.getOrDefault(id,0L)>60_000){
            String reasons=(hit.kelp?"tall ocean kelp, ":"")+(hit.amethyst?"mature amethyst, ":"")+(hit.structure?"constructed blocks, ":"");
            mc.player.displayClientMessage(Component.literal("[Nimbus] Sus chunk ("+(x*16)+", "+(z*16)+"): "+reasons.substring(0,reasons.length()-2)),false);
            lastAlert.put(id,now);
        }
    }

    private Hit scan(ClientLevel level,LevelChunk chunk,int cx,int cz) {
        boolean ocean=kelp.get()&&level.getBiome(new BlockPos(cx*16+8,62,cz*16+8)).is(BiomeTags.IS_OCEAN);
        int[] runs=new int[256], tallest=new int[256];
        int clusters=0, built=0, hitY=62;
        LevelChunkSection[] sections=chunk.getSections();
        for(int si=0;si<sections.length;si++){
            LevelChunkSection sec=sections[si];
            if(sec.hasOnlyAir()||!sec.maybeHas(s->(ocean&&kelp(s))||(amethyst.get()&&s.is(Blocks.AMETHYST_CLUSTER))||(structures.get()&&constructed(s)))){
                Arrays.fill(runs,0);continue;
            }
            int yBase=level.getSectionYFromSectionIndex(si)*16;
            for(int y=0;y<16;y++)for(int z=0;z<16;z++)for(int x=0;x<16;x++){
                BlockState state=sec.getBlockState(x,y,z);
                if(ocean){
                    int col=z*16+x;
                    if(kelp(state)){runs[col]++;tallest[col]=Math.max(tallest[col],runs[col]);}
                    else runs[col]=0;
                }
                if(amethyst.get()&&state.is(Blocks.AMETHYST_CLUSTER)){clusters++;hitY=yBase+y;}
                if(structures.get()&&constructed(state)){built++;hitY=yBase+y;}
            }
        }
        int tall=0;
        for(int h:tallest)if(h>=kelpHeight.getInt())tall++;
        boolean k=ocean&&tall>=kelpColumns.getInt(), a=amethyst.get()&&clusters>=clusterCount.getInt(), b=structures.get()&&built>=structureCount.getInt();
        return k||a||b?new Hit(cx,cz,k&&!a&&!b?62:hitY,k,a,b):null;
    }

    public void render(Batch depth,Batch walls,Matrix4fc matrix,Vec3 cam) {
        if(lastLevel==null)return;
        Batch b=throughWalls.get()?walls:depth;
        for(Hit h:hits.values()){
            if(lastLevel.getChunkSource().getChunkNow(h.cx,h.cz)==null)continue;
            boolean k=h.kelp&&kelp.get(),a=h.amethyst&&amethyst.get(),s=h.structure&&structures.get();
            if(!k&&!a&&!s)continue;
            int rgb=a?amethystColor.getRGB():k?kelpColor.getRGB():structureColor.getRGB();
            float r=((rgb>>16)&255)/255f,g=((rgb>>8)&255)/255f,bl=(rgb&255)/255f,alpha=opacity.getF()/100;
            double x=h.cx*16d,z=h.cz*16d,y=h.y+0.2,w=.095;
            b.box(matrix,x,y,z,x+16,y+w,z+w,r,g,bl,alpha);
            b.box(matrix,x,y,z+16-w,x+16,y+w,z+16,r,g,bl,alpha);
            b.box(matrix,x,y,z+w,x+w,y+w,z+16-w,r,g,bl,alpha);
            b.box(matrix,x+16-w,y,z+w,x+16,y+w,z+16-w,r,g,bl,alpha);
            b.box(matrix,x,y-.02,z,x+16,y+.01,z+16,r,g,bl,alpha*.10f);
        }
    }
}
