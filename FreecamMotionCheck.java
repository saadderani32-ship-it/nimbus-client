import dev.nimbus.module.FreecamMotion;
public final class FreecamMotionCheck {
    static void close(double actual,double expected,String msg) {
        if(Math.abs(actual-expected)>1e-9) throw new AssertionError(msg+": "+actual);
    }
    public static void main(String[] args) {
        var d = FreecamMotion.step(0,1,0,0,20,false);
        close(d.x(),0,"yaw 0 x"); close(d.z(),1,"yaw 0 forward");
        d=FreecamMotion.step(90,1,0,0,20,false);
        close(d.x(),-1,"yaw 90 forward"); close(d.z(),0,"yaw 90 z");
        d=FreecamMotion.step(0,0,1,0,20,false);
        close(d.x(),1,"left");
        d=FreecamMotion.step(0,1,1,1,20,false);
        close(Math.sqrt(d.x()*d.x()+d.y()*d.y()+d.z()*d.z()),1,"normalized diagonal");
        d=FreecamMotion.step(0,0,0,-1,12,true);
        close(d.y(),-1.2,"sprint downward");
        d=FreecamMotion.step(45,0,0,0,40,true);
        close(d.x()+d.y()+d.z(),0,"idle");
        var look = FreecamMotion.turn(0,0,600,600);
        close(look.yaw(),90,"independent yaw");
        close(look.pitch(),90,"pitch clamp");
        look=FreecamMotion.turn(350,0,200,-1000);
        close(look.yaw(),20,"wrapped yaw");close(look.pitch(),-90,"negative pitch clamp");
        System.out.println("12 Freecam movement/look checks passed");
    }
}
