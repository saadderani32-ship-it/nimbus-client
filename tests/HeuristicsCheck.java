import dev.nimbus.module.ChunkHeuristics;
import dev.nimbus.module.RegionGrid;
import java.util.Arrays;
public final class HeuristicsCheck {
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    public static void main(String[] args){
        var k=new ChunkHeuristics.KelpColumns();
        for(int y=10;y<30;y++) k.sample(3,5,y,true);
        check(k.height(3,5)==20&&k.topY(3,5)==29,"kelp crosses section boundary");
        k.gap();
        for(int y=34;y<42;y++)k.sample(3,5,y,true);
        check(k.height(3,5)==20,"gaps do not combine separate kelp stems");
        check(k.height(5,3)==0,"coordinates stay separate");
        for(int y=48;y<58;y++)k.sample(4,5,y,true);
        check(k.height(4,5)==10&&k.topY(4,5)==57,"second column");
        boolean[] floor=new boolean[256];
        check(ChunkHeuristics.largestSquare(floor,16,16)==0,"empty floor mask");
        for(int z=3;z<9;z++)for(int x=2;x<8;x++)floor[z*16+x]=true;
        check(ChunkHeuristics.largestSquare(floor,16,16)==6,"six by six excavated room");
        floor[5*16+4]=false;
        check(ChunkHeuristics.largestSquare(floor,16,16)<6,"obstruction disqualifies room");
        Arrays.fill(floor,false);
        for(int x=0;x<16;x++)floor[4*16+x]=true;
        check(ChunkHeuristics.largestSquare(floor,16,16)==1,"narrow tunnel does not flag as wide room");
        Arrays.fill(floor,true);
        check(ChunkHeuristics.largestSquare(floor,16,16)==16,"full flat excavation");
        check(RegionGrid.id(4,4)==5&&RegionGrid.cell(-225000)==0&&RegionGrid.cell(225000)==-1,"region grid unchanged");
        check(ChunkHeuristics.rangeSquared(12,383,5,true)==169,"full-height range ignores vertical distance");
        check(ChunkHeuristics.rangeSquared(12,383,5,false)==169+383*383,"normal range includes vertical distance");
        var cavity=new ChunkHeuristics.CavityColumns();
        cavity.skipAir(32);
        check(cavity.sample(0,0,false,true)==-1,"open sky does not count as a covered dugout");
        cavity.skipAir(16);
        check(cavity.sample(0,0,false,true)==16,"covered air across an entire section detected");
        cavity.sample(1,1,false,true);
        for(int i=0;i<3;i++)cavity.sample(1,1,true,false);
        check(cavity.sample(1,1,false,true)==3,"covered three-block cavity detected");
        cavity.sample(2,2,false,false);
        for(int i=0;i<3;i++)cavity.sample(2,2,true,false);
        check(cavity.sample(2,2,false,true)==-1,"water does not serve as roof");
        System.out.println("All 16 standalone heuristic/grid checks passed.");
    }
}
