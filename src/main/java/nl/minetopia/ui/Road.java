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
      if(dx*dx+dz*dz>49)return false;
      double ax=x(a.getYaw()),az=z(a.getYaw()),bx=x(b.getYaw()),bz=z(b.getYaw());
      double cos=Math.abs(ax*bx+az*bz),sin=Math.abs(ax*bz-az*bx);
      return Math.abs(dx*ax+dz*az)*2 < first.length+cos*second.length+sin*second.width
         && Math.abs(dx*az-dz*ax)*2 < first.width+cos*second.width+sin*second.length
         && Math.abs(dx*bx+dz*bz)*2 < second.length+cos*first.length+sin*first.width
         && Math.abs(dx*bz-dz*bx)*2 < second.width+cos*first.width+sin*first.length;
   }

   static boolean separating(Location start,Location next,Model model,Location parked,Model other){
      return overlaps(start,model,parked,other) && next.distanceSquared(parked)>start.distanceSquared(parked)+1e-8;
   }

   boolean clear(Player driver,Location pos,Model type,boolean placing) {
      return Double.isFinite(surface(driver,pos,type,placing));
   }

   // The centre gives the reference height for the next collision probe.
   // Suspension is solved separately at the tyres, including when parked.
   record Stance(double y,double angle) {
      double at(double along){return y+along*Math.sin(angle);}
   }
   static Stance fit(Model m,double center,double front,double rear){
      double grade=Math.clamp((front-rear)/(m.front+m.rear),-.235,.235);
      double base=Math.max(front-grade*m.front,rear+grade*m.rear);
      // Keep the sill clear on a crest without pushing a wheel below the road.
      if(base<center-.10){
         base=center-.10;
         grade=Math.clamp(grade,(front-base)/m.front,(base-rear)/m.rear);
      }
      return new Stance(base,Math.asin(grade));
   }
   static Stance stance(Location pos,Model type){
      World w=pos.getWorld();
      double y=pos.getY();
      if(w==null || !w.isChunkLoaded(pos.getBlockX()>>4,pos.getBlockZ()>>4))return new Stance(y,0);
      double center=ground(w,pos.getX(),y,pos.getZ(),1.26,1.13);
      if(!Double.isFinite(center))return new Stance(y,0);
      double dx=x(pos.getYaw()),dz=z(pos.getYaw());
      double front=Double.NEGATIVE_INFINITY,rear=front;
      double track=type.width*.5-.14;
      // Include the tyre edges and the bumpers. A wheel may still be on a
      // curb for more than a block after the driver has crossed its edge.
      for(int end:new int[]{-1,1}){
         double axle=end>0?type.front:type.rear;
         for(double offset:new double[]{axle-type.radius,axle,axle+type.radius,type.length*.5-.04}){
            double along=offset*end;
            for(int j=-1;j<=1;j++){
               double px=pos.getX()+dx*along+dz*track*j,pz=pos.getZ()+dz*along-dx*track*j;
               if(!w.isChunkLoaded((int)Math.floor(px)>>4,(int)Math.floor(pz)>>4))return new Stance(y,0);
               double h=ground(w,px,center,pz,1.26,1.13);
               if(!Double.isFinite(h))continue;
               if(end>0)front=Math.max(front,h);else rear=Math.max(rear,h);
            }
         }
      }
      if(!Double.isFinite(front)||!Double.isFinite(rear))return new Stance(y,0);
      return fit(type,center,front,rear);
   }

   // Check the whole swept cabin and the rotor disc, keeping clear of unloaded chunks and locked plots.
   boolean airspace(Player pilot,Location at,Model type){
      return airspace(pilot.getUniqueId(),nl.minetopia.plot.Plots.bypasses(pilot),at);
   }
   boolean airspace(java.util.UUID id,boolean bypass,Location at){
      var w=at.getWorld();
      if(at.getY()<w.getMinHeight()+1 || at.getY()+2.72>=w.getMaxHeight())return false;
      double dx=x(at.getYaw()),dz=z(at.getYaw());
      var probe=at.clone();
      for(int i=-5;i<=5;i++)for(int j=-5;j<=5;j++){
         double along=i*.55,across=j*.54;
         boolean cabin=Math.abs(across)<1.07;
         if(!cabin && along*along+across*across>7.5)continue;
         double px=at.getX()+dx*along+dz*across,pz=at.getZ()+dz*along-dx*across;
         probe.setX(px);probe.setZ(pz);
         int bx=probe.getBlockX(),bz=probe.getBlockZ();
         if(!w.isChunkLoaded(bx>>4,bz>>4)||!w.getWorldBorder().isInside(probe))return false;
         double bottom=at.getY()+(cabin?.01:2.33);
         for(int by=(int)Math.floor(bottom);by<=Math.floor(at.getY()+2.68);by++){
            probe.setY(by+.01);
            var plot=plugin.plots().at(probe);
            if(plot!=null && !plot.civic && !plot.allows(id) && !bypass)return false;
            Block block=w.getBlockAt(bx,by,bz);
            if(block.isLiquid())return false;
            if(cover(block) && cabin && by<=bottom && top(block,block.getBoundingBox())<=bottom+.5)continue;
            if(!block.isPassable() && block.getBoundingBox().getMaxY()>bottom)return false;
         }
      }
      return true;
   }

   double surface(Player driver,Location pos,Model type,boolean placing) {
      World w=pos.getWorld();
      double dx=x(pos.getYaw()), dz=z(pos.getYaw()),y=pos.getY();
      if(y<w.getMinHeight()+2 || y>w.getMaxHeight()-4 || !w.isChunkLoaded(pos.getBlockX()>>4,pos.getBlockZ()>>4))return Double.NaN;
      double floor=ground(w,pos.getX(),y,pos.getZ(),placing?.61:1.63,placing?.51:1.13);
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
            if(plot!=null && !plot.civic && !plot.allows(driver.getUniqueId()) && !nl.minetopia.plot.Plots.bypasses(driver))return Double.NaN;
            Block block=w.getBlockAt(bx,by,bz);
            if(block.isLiquid())return Double.NaN;
            if(skip(block))continue;
            BoundingBox bounds=block.getBoundingBox();
            if(!inside(bounds,px,pz))continue;
            double limit=floor+(placing?.51:1.13);
            // A snow layer sitting on a curb is a thin cover, not a second wall.
            if(top(block,bounds)>limit+.001 && (!cover(block) || by>limit+.001)
               && bounds.getMinY()<Math.max(floor,y)+1.9)return Double.NaN;
            if(bounds.getMaxY()>floor+.13 && (barrier(block)||block.getType()==Material.BARRIER))return Double.NaN;
         }
         if(placing && (i==0 || i==slices) && Math.abs(j)==1 &&
            !Double.isFinite(ground(w,px,floor,pz,placing?.61:1.26,placing?.51:1.13)))return Double.NaN;
      }
      return floor;
   }
   // Sweep the complete underbody vertically. A drop is free air, whereas a
   // wall, an unloaded chunk or another shop's boundary must still stop motion.
   double descent(java.util.UUID id,boolean bypass,Location pos,Model type,double drop){
      var w=pos.getWorld();
      double y=pos.getY(),bottom=Math.max(w.getMinHeight()+2,y-drop);
      if(y<bottom || y>w.getMaxHeight()-4)return Double.NaN;
      double dx=x(pos.getYaw()),dz=z(pos.getYaw()),reach=type.length*.5-.07,half=type.width*.5-.07;
      int slices=(int)Math.ceil(reach*2/.55);
      var probe=pos.clone();
      double landing=bottom;
      for(int i=0;i<=slices;i++)for(int j=-2;j<=2;j++){
         double along=reach*(2.0*i/slices-1),across=half*j*.5;
         double px=pos.getX()+dx*along+dz*across,pz=pos.getZ()+dz*along-dx*across;
         probe.setX(px);probe.setZ(pz);
         int bx=probe.getBlockX(),bz=probe.getBlockZ();
         if(!w.isChunkLoaded(bx>>4,bz>>4)||!w.getWorldBorder().isInside(probe))return Double.NaN;
         for(int by=(int)Math.floor(bottom-.001);by<=Math.floor(y+1.93);by++){
            probe.setY(by+.05);
            if(!bypass && by+1>bottom){
               var plot=plugin.plots().at(probe);
               if(plot!=null && !plot.civic && !plot.allows(id)){
                  if(by+1>y+.001)return Double.NaN;
                  landing=Math.max(landing,by+1);
               }
            }
            Block block=w.getBlockAt(bx,by,bz);
            if(block.isLiquid()){if(by+1>y+.001)return Double.NaN;landing=Math.max(landing,by+1);continue;}
            if(skip(block))continue;
            var bounds=block.getBoundingBox();
            if(!inside(bounds,px,pz)||bounds.getMinY()>=y+1.93)continue;
            double top=top(block,bounds);
            if(top>y+.001)return Double.NaN;
            landing=Math.max(landing,top);
         }
      }
      return Math.min(y,landing);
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
   static boolean cover(Block b){
      Material m=b.getType();
      return m==Material.SNOW || m!=null && m.name().endsWith("_CARPET");
   }
   private static boolean skip(Block b){return b.isPassable() && !cover(b);}
   static double top(Block b,BoundingBox bounds){
      if(b.getType()==Material.SNOW && b.getBlockData() instanceof org.bukkit.block.data.type.Snow snow)
         return b.getY()+snow.getLayers()/8.0;
      return bounds.getMaxY();
   }
   static double ground(World w,double x,double y,double z,double maxDrop,double maxRise) {
      for(int by=(int)Math.floor(y+maxRise);by>=Math.floor(y-maxDrop-.04);by--) {
         Block b=w.getBlockAt((int)Math.floor(x),by,(int)Math.floor(z));
         if(b.isLiquid())return Double.NaN;
         if(skip(b))continue;
         BoundingBox box=b.getBoundingBox();
         if(!inside(box,x,z))continue;
         double h=top(b,box);
         if(barrier(b) || b.getType()==Material.BARRIER || h>y+maxRise+.001 && (!cover(b) || by>y+maxRise+.001))return Double.NaN;
         if(h>=y-maxDrop)return h;
      }
      return Double.NaN;
   }
}
