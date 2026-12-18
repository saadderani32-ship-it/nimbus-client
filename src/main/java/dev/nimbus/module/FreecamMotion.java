package dev.nimbus.module;

/** Camera-only displacement math, independent of the game runtime. */
public final class FreecamMotion {
    private FreecamMotion() {}
    public record Delta(double x,double y,double z) {}
    public static Delta step(double yawDegrees, double forward, double side, double up,
                             double blocksPerSecond, boolean sprint) {
        double radians = Math.toRadians(yawDegrees);
        double norm = Math.max(1,Math.sqrt(forward*forward+side*side+up*up));
        double rate = blocksPerSecond/20.0 * (sprint ? 2 : 1) / norm;
        return new Delta((-Math.sin(radians)*forward+Math.cos(radians)*side)*rate,
                up*rate,(Math.cos(radians)*forward+Math.sin(radians)*side)*rate);
    }
}
