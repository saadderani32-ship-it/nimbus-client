package dev.nimbus.module;

import java.util.Arrays;

/** Pure, testable calculations used by the loaded-chunk detector. */
public final class ChunkHeuristics {
    private ChunkHeuristics() {}
    public static double rangeSquared(double dx,double dy,double dz,boolean fullHeight){
        return dx*dx+dz*dz+(fullHeight?0:dy*dy);
    }
    public static final class KelpColumns {
        private final int[] run=new int[256], max=new int[256], tops=new int[256];
        public void gap(){Arrays.fill(run,0);}
        public void sample(int x,int z,int y,boolean kelp){
            int c=z*16+x;
            if(kelp){
                int n=++run[c];
                if(n>=max[c]){max[c]=n;tops[c]=y;}
            }else run[c]=0;
        }
        public int height(int x,int z){return max[z*16+x];}
        public int topY(int x,int z){return tops[z*16+x];}
    }
    /** Tracks covered air runs while scanning each chunk from the sky down. */
    public static final class CavityColumns {
        private final int[] run=new int[256];
        public CavityColumns(){Arrays.fill(run,-1);}
        public void skipAir(int height){
            for(int c=0;c<run.length;c++)if(run[c]>=0)run[c]+=height;
        }
        public int sample(int x,int z,boolean air,boolean dryCover){
            int c=z*16+x;
            if(air){
                if(run[c]>=0)run[c]++;
                return -1;
            }
            int previous=run[c];
            run[c]=dryCover?0:-1;
            return previous;
        }
    }
    /** Largest square of simultaneously flat supported floor and adequate overhead air. */
    public static int largestSquare(boolean[] cells,int width,int height){
        if(cells.length!=width*height)throw new IllegalArgumentException("grid size");
        int[] previous=new int[width+1], current=new int[width+1];
        int best=0;
        for(int z=1;z<=height;z++){
            for(int x=1;x<=width;x++){
                current[x]=cells[(z-1)*width+x-1]?1+Math.min(previous[x-1],Math.min(previous[x],current[x-1])):0;
                best=Math.max(best,current[x]);
            }
            int[] tmp=previous;previous=current;current=tmp;
            Arrays.fill(current,0);
        }
        return best;
    }
}
