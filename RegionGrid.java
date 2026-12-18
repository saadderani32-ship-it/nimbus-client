package dev.nimbus.module;

/** Static, coordinate-only shard grid from the publicly published DonutMarket shard map. */
public final class RegionGrid {
    public static final int MIN = -225000, MAX = 225000, CELL = 50000, SIDE = 9;
    private static final int[][] IDS = {
        {82,100,101,102,103,104,105,106,91},
        {83,44,75,42,41,40,39,38,92},
        {84,45,14,13,12,11,10,37,93},
        {85,46,74,3,2,1,25,36,94},
        {86,47,72,71,5,4,24,35,95},
        {87,51,17,9,8,7,23,34,96},
        {88,54,18,61,62,21,22,33,97},
        {89,26,27,28,29,30,59,32,98},
        {90,107,108,109,110,111,112,113,99}
    };
    private RegionGrid() {}
    public static int cell(double coordinate) {
        if (!Double.isFinite(coordinate) || coordinate < MIN || coordinate >= MAX) return -1;
        return (int)Math.floor((coordinate - MIN) / CELL);
    }
    public static int id(int col, int row) {
        return col < 0 || row < 0 || col >= SIDE || row >= SIDE ? -1 : IDS[row][col];
    }
    public static double borderDistance(double coordinate) {
        int cell = cell(coordinate);
        if (cell < 0) return Double.POSITIVE_INFINITY;
        double offset = coordinate - (MIN + cell * CELL);
        return Math.min(offset, CELL - offset);
    }
}
