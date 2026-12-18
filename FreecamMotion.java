package dev.nimbus.module;

/** Camera-only displacement math, independent of the game runtime. */
public final class FreecamMotion {
    private FreecamMotion() {}
    public record Delta(double x,double y,double z) {}
    public record Look(float yaw,float pitch) {}
    public static Look turn(float yaw,float pitch,double dx,double dy){
        return new Look((float)((yaw+dx*.15)%360),(float)Math.max(-90,Math.min(90,pitch+dy*.15)));
    }
    public static Delta step(double yawDegrees, double forward, double side, double up,
                             double blocksPerSecond, boolean sprint) {
        double radians = Math.toRadians(yawDegrees);
        double norm = Math.max(1,Math.sqrt(forward*forward+side*side+up*up));
        double rate = blocksPerSecond/20.0 * (sprint ? 2 : 1) / norm;
        return new Delta((-Math.sin(radians)*forward+Math.cos(radians)*side)*rate,
                up*rate,(Math.cos(radians)*forward+Math.sin(radians)*side)*rate);
    }
}
