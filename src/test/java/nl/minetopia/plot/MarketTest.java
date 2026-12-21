package nl.minetopia.plot;
import java.util.UUID;
import nl.minetopia.model.Bounds;
import nl.minetopia.storage.Store.Economy;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MarketTest {
   UUID world=UUID.randomUUID();
   YamlConfiguration cfg=new YamlConfiguration();
   Bounds home=new Bounds(world,1,1,1,10,5,10);
   long price(Bounds b,int n,long supply,int forSale){
      return Market.value(b,new Economy(n,supply),forSale,10,cfg).price();
   }
   @Test void sizeAndScarcityAffectPrice(){
      long normal=price(home,10,100000,5);
      assertTrue(price(home,10,100000,2)>normal);
      assertTrue(price(home,10,100000,9)<normal);
      assertTrue(price(home,10,120000,5)>normal);
      assertTrue(price(home,20,200000,5)>normal);
      assertTrue(price(home,20,100000,5)<normal);
      assertTrue(price(new Bounds(world,1,1,1,20,5,10),10,100000,5)>normal);
      var tall=price(home.vertical(-64,320),10,100000,5);
      assertTrue(tall>normal && tall<normal*1.4);
      assertEquals(500,Market.value(home,new Economy(10,100000),5,10,cfg).blocks());
   }
   @Test void priceLimitsPreventFreeOrExcessiveSales(){
      assertEquals(100,price(home,0,0,10));
      cfg.set("plots.maximum-price",20000);
      assertEquals(20000,price(home,1,999999999999L,1));
   }
}
