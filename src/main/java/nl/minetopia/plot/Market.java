package nl.minetopia.plot;

import nl.minetopia.MinetopiaPlugin;
import nl.minetopia.model.*;
import nl.minetopia.storage.Store.Economy;
import org.bukkit.configuration.ConfigurationSection;

public final class Market {
   private Market(){}
   public record Quote(long price,long area,long blocks,int listed,int total) {}

   public static Quote quote(MinetopiaPlugin plugin,Plot plot){
      var cfg=plugin.getConfig();
      int listed=0,total=0;
      for(var p:plugin.store().plots.values())if(!p.civic && p.bounds.world().equals(plot.bounds.world())){
         total++;
         if(p.vacant())listed++;
      }
      return value(plot.bounds,plugin.store().economy(cfg.getLong("plots.opening-cash")),listed,total,cfg);
   }
   public static Quote value(Bounds region,Economy economy,int listed,int total,ConfigurationSection cfg) {
      long width=1L+region.maxX()-region.minX(),depth=1L+region.maxZ()-region.minZ();
      long height=1L+region.maxY()-region.minY();
      long area=Math.multiplyExact(width,depth),blocks=Math.multiplyExact(area,height);
      // One standard lot is 10 x 10 x 5. Vertical claims add a modest logarithmic premium.
      double scale=Math.pow(area/100.0,.73)*Math.clamp(1+.085*Math.log(height/5.0),.8,1.36);
      int players=Math.max(1,economy.players());
      double wealth=economy.supply()/players;
      double occupancy=(total-listed+1.0)/(total+2.0);
      double pressure=Math.clamp(Math.pow((players+3.0)/(listed+3.0),.22),.7,1.65);
      double price=wealth*cfg.getDouble("plots.standard-share-percent",35)*.01*scale*(.72+.56*occupancy)*pressure;
      return new Quote(Math.clamp(Math.round(price),cfg.getLong("plots.minimum-price",100),cfg.getLong("plots.maximum-price",1000000000)),area,blocks,listed,total);
   }
}
