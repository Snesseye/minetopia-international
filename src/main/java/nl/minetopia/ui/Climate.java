package nl.minetopia.ui;

import java.util.*;
import org.bukkit.*;
import org.bukkit.block.data.Lightable;
import org.bukkit.entity.Player;

/** Local surface temperature estimate. Only read already loaded columns near the player. */
final class Climate {
   private record Reading(Location at,long time,long degrees){}
   private final Map<UUID,Reading> recent=new HashMap<>();
   void forget(Player p){recent.remove(p.getUniqueId());}
   long degrees(Player p,boolean local){
      Location pos=p.getLocation();
      var foot=pos.getBlock();
      if(!local)return Math.round(foot.getTemperature()*20+4);
      long now=System.nanoTime();
      Reading last=recent.get(p.getUniqueId());
      if(last!=null && last.at.getWorld()==pos.getWorld() && now-last.time<2_000_000_000L && last.at.distanceSquared(pos)<3)return last.degrees;
      World w=pos.getWorld();
      double total=0,thermal=0;
      for(int dx=-3;dx<=3;dx++)for(int dz=-3;dz<=3;dz++){
         int x=pos.getBlockX()+dx,z=pos.getBlockZ()+dz;
         if(!w.isChunkLoaded(x>>4,z>>4))continue;
         double weight=1.0/(1+.24*(dx*dx+dz*dz));
         total+=weight;
         for(int dy=1;dy>=-3;dy--){
            int y=pos.getBlockY()+dy;
            if(y<w.getMinHeight() || y>=w.getMaxHeight())continue;
            var block=w.getBlockAt(x,y,z);
            Material m=block.getType();
            if(m.isAir())continue;
            double effect=offset(m);
            if(effect!=0){
               if((m==Material.CAMPFIRE||m==Material.SOUL_CAMPFIRE) && block.getBlockData() instanceof Lightable fire && !fire.isLit())break;
               thermal+=weight*effect;break;
            }
            if(m.isSolid())break;
         }
      }
      double sky=foot.getLightFromSky()/15.0;
      boolean wet=w.hasStorm() && foot.getTemperature()<1.5;
      long result=estimate(foot.getTemperature(),thermal/Math.max(1,total),w.getTime(),sky,wet);
      recent.put(p.getUniqueId(),new Reading(pos,now,result));
      return result;
   }
   static double offset(Material m){
      return switch(m){
         case SAND,RED_SAND -> 9;
         case SANDSTONE,RED_SANDSTONE,CUT_SANDSTONE,SMOOTH_SANDSTONE -> 4;
         case SNOW,SNOW_BLOCK,POWDER_SNOW -> -17;
         case ICE,FROSTED_ICE,PACKED_ICE,BLUE_ICE -> -13;
         case WATER -> -4;
         case MAGMA_BLOCK -> 13;
         case FIRE,SOUL_FIRE,LAVA,CAMPFIRE,SOUL_CAMPFIRE -> 29;
         default -> 0;
      };
   }
   static long estimate(double biome,double influence,long time,double sky,boolean storm) {
      double sun=Math.cos((time-6500)*Math.PI/12000.0);
      double daylight=sky*(3.25*sun-(storm?3.5:0));
      double cooling=influence<0?influence:influence*(.76+.24*sun);
      return Math.round(Math.clamp(biome*20+4+cooling+daylight,-40,65));
   }
}
