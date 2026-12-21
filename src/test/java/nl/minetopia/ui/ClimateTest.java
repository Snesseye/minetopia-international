package nl.minetopia.ui;
import static org.junit.jupiter.api.Assertions.*;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

class ClimateTest {
   @Test void localBlocksChangeTemperature(){
      long normal=Climate.estimate(.8,0,6500,1,false);
      assertTrue(Climate.estimate(.8,Climate.offset(Material.SAND),6500,1,false)>normal);
      assertTrue(Climate.estimate(.8,Climate.offset(Material.SNOW_BLOCK),6500,1,false)<normal);
      assertTrue(Climate.estimate(.8,Climate.offset(Material.ICE),6500,1,false)<normal);
      assertEquals(0,Climate.offset(Material.GRASS_BLOCK));
   }
   @Test void exposureAndWeather(){
      long sunny=Climate.estimate(.7,0,6500,1,false);
      assertTrue(Climate.estimate(.7,0,6500,1,true)<sunny);
      assertTrue(Climate.estimate(.7,0,18500,1,false)<sunny);
      assertEquals(Climate.estimate(.7,0,6500,0,true),Climate.estimate(.7,0,18500,0,false));
   }
}
