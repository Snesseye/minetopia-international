package nl.minetopia.ui;

import java.lang.reflect.Method;
import nl.minetopia.MinetopiaPlugin;
import nl.minetopia.model.Motor;
import nl.minetopia.model.Motor.Model;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;

/** Samples the oriented footprint before movement, without loading distant chunks. */
final class Road {
   private final MinetopiaPlugin plugin;
   private Method current,forward,back,left,right,jump;
   Road(MinetopiaPlugin plugin) {
      this.plugin=plugin;
      try {
         Class<?> keys=Class.forName("org.bukkit.Input");
         forward=keys.getMethod("isForward"); back=keys.getMethod("isBackward");
         left=keys.getMethod("isLeft"); right=keys.getMethod("isRight");
         jump=keys.getMethod("isJump");
         current=Player.class.getMethod("getCurrentInput");
      } catch(ReflectiveOperationException ignored) { current=null; }
   }
   boolean keyboard() {return current!=null;}
   Motor.Input input(Player p,float yaw,int gear) {
      if(keyboard()) {
         try {
            Object k=current.invoke(p);
            return new Motor.Input(pressed(forward,k)-pressed(back,k),pressed(right,k)-pressed(left,k),pressed(jump,k)!=0);
         } catch(ReflectiveOperationException ex) {
            current=null;
            plugin.tell(p,"&7Steer with your view. Press F to select drive, stop or reverse.");
         }
      }
      return lookInput(p.getLocation().getYaw(),yaw,gear);
   }
   private static int pressed(Method method,Object keys) throws ReflectiveOperationException {
      return (boolean)method.invoke(keys)?1:0;
   }
   static Motor.Input lookInput(float facing,float yaw,int gear) {
      double angle=Math.IEEEremainder(facing-yaw,360);
      return new Motor.Input(gear==1?1:gear==3?-1:0,Math.clamp(angle/18,-1,1),gear==0 || gear==2);
   }
   static double x(float yaw) { return -Math.sin(Math.toRadians(yaw)); }
   static double z(float yaw) { return Math.cos(Math.toRadians(yaw)); }

   static boolean overlaps(Location a,Model first,Location b,Model second) {
      if(a.getWorld()!=b.getWorld() || Math.abs(a.getY()-b.getY())>1.8) return false;
      double dx=b.getX()-a.getX(),dz=b.getZ()-a.getZ();
      if(dx*dx+dz*dz>36)return false;
      double ax=x(a.getYaw()),az=z(a.getYaw()),bx=x(b.getYaw()),bz=z(b.getYaw());
      double cos=Math.abs(ax*bx+az*bz),sin=Math.abs(ax*bz-az*bx);
      return Math.abs(dx*ax+dz*az)*2 < first.length+cos*second.length+sin*second.width
         && Math.abs(dx*az-dz*ax)*2 < first.width+cos*second.width+sin*second.length
         && Math.abs(dx*bx+dz*bz)*2 < second.length+cos*first.length+sin*first.width
         && Math.abs(dx*bz-dz*bx)*2 < second.width+cos*first.width+sin*first.length;
   }

   boolean clear(Player driver,Location pos,Model type,boolean placing) {
      return Double.isFinite(surface(driver,pos,type,placing));
   }

   // The centre chooses the new road height. Allow the front and rear to
   // straddle the transition until the middle has crossed it.
   double surface(Player driver,Location pos,Model type,boolean placing) {
      World w=pos.getWorld();
      double dx=x(pos.getYaw()), dz=z(pos.getYaw()),y=pos.getY();
      if(y<w.getMinHeight()+2 || y>w.getMaxHeight()-4 || !w.isChunkLoaded(pos.getBlockX()>>4,pos.getBlockZ()>>4))return Double.NaN;
      double floor=ground(w,pos.getX(),y,pos.getZ(),placing?.15:1.26,placing?.1:1.13);
      if(!Double.isFinite(floor))return Double.NaN;
      double reach=type.length*.5-.07,half=type.width*.5-.07;
      int slices=(int)Math.ceil(reach*2/.69);
      Location probe=new Location(w,0,floor+.05,0);
      var border=w.getWorldBorder();
      for(int i=0;i<=slices;i++) for(int j=-2;j<=2;j++) {
         double along=reach*(2.0*i/slices-1),across=half*j*.5;
         double px=pos.getX()+dx*along+dz*across,pz=pos.getZ()+dz*along-dx*across;
         int bx=(int)Math.floor(px),bz=(int)Math.floor(pz);
         if(!w.isChunkLoaded(bx>>4,bz>>4))return Double.NaN;
         probe.setX(px);probe.setZ(pz);probe.setY(floor+.05);
         if(!border.isInside(probe))return Double.NaN;
         for(int by=probe.getBlockY();by<=Math.floor(Math.max(floor,y)+1.93);by++) {
            probe.setY(by+.05);
            var plot=plugin.plots().at(probe);
            if(plot!=null && !plot.allows(driver.getUniqueId()) && !driver.hasPermission("minetopia.bypass"))return Double.NaN;
            Block block=w.getBlockAt(bx,by,bz);
            if(block.isLiquid())return Double.NaN;
            if(block.isPassable())continue;
            BoundingBox bounds=block.getBoundingBox();
            if(!inside(bounds,px,pz))continue;
            if(bounds.getMaxY()>floor+(placing?.13:1.13) && bounds.getMinY()<Math.max(floor,y)+1.9)return Double.NaN;
            if(bounds.getMaxY()>floor+.13 && barrier(block))return Double.NaN;
         }
         if((i==0 || i==slices) && Math.abs(j)==1 &&
            !Double.isFinite(ground(w,px,floor,pz,placing?.61:1.26,placing?.13:1.13)))return Double.NaN;
      }
      return floor;
   }
   private static boolean barrier(Block block) {
      Material type=block.getType();
      if(type==null)return false;
      String id=type.name();
      return id.endsWith("_FENCE")||id.endsWith("_WALL")||id.endsWith("_FENCE_GATE")||
         id.endsWith("_PANE")||type==Material.IRON_BARS||id.endsWith("_DOOR");
   }
   private static boolean inside(BoundingBox b,double x,double z) {
      return x>=b.getMinX() && x<=b.getMaxX() && z>=b.getMinZ() && z<=b.getMaxZ();
   }
   static double ground(World w,double x,double y,double z,double maxDrop,double maxRise) {
      for(int by=(int)Math.floor(y+maxRise);by>=Math.floor(y-maxDrop-.04);by--) {
         Block b=w.getBlockAt((int)Math.floor(x),by,(int)Math.floor(z));
         if(b.isLiquid())return Double.NaN;
         if(b.isPassable())continue;
         BoundingBox box=b.getBoundingBox();
         if(!inside(box,x,z))continue;
         if(barrier(b) || box.getMaxY()>y+maxRise+.001)return Double.NaN;
         if(box.getMaxY()>=y-maxDrop)return box.getMaxY();
      }
      return Double.NaN;
   }
}
