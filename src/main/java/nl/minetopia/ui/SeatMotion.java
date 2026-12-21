package nl.minetopia.ui;

import java.lang.reflect.Method;
import org.bukkit.Location;
import org.bukkit.entity.ArmorStand;
import org.bukkit.util.Vector;

/** Keep the passenger attached while moving an otherwise immobile stand. */
final class SeatMotion {
   private Method handle,position;
   private boolean checked;
   boolean direct(ArmorStand seat) {
      if(!checked) {
         checked=true;
         try {
            handle=seat.getClass().getMethod("getHandle");
            var entity=handle.invoke(seat);
            if(entity==null)return false;
            position=entity.getClass().getMethod("setPos",double.class,double.class,double.class);
         } catch(ReflectiveOperationException ignored) { position=null; }
      }
      return position!=null;
   }
   boolean move(ArmorStand seat,Location here,Location target) {
      seat.setRotation(target.getYaw(),0);
      if(direct(seat)) {
         try {
            position.invoke(handle.invoke(seat),target.getX(),target.getY(),target.getZ());
            return true;
         } catch(ReflectiveOperationException ex) {
            position=null;
            seat.setGravity(true);
         }
      }
      // Older Spigot servers without a mapped setPos use native step physics.
      double dy=target.getY()-here.getY();
      double vy=seat.getVelocity().getY();
      if(dy>.02 && seat.isOnGround())vy=dy>.6?.45:.31;
      seat.setVelocity(new Vector(target.getX()-here.getX(),vy,target.getZ()-here.getZ()));
      return false;
   }
}
