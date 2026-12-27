package nl.minetopia;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StreetItemsTest {
   @Test void chargeIndicatorTracksTheShotDeadline(){
      for(int n=0;n<6;n++){
         assertEquals(n,StreetItems.bars(12000,n*2000));
         assertEquals(n,StreetItems.bars(12000,n*2000+1999));
      }
      assertEquals(6,StreetItems.bars(12000,12000));
      assertEquals(6,StreetItems.bars(12000,12345));
   }
   @Test void switchingItemsDoesNotBypassTheSharedCooldown(){
      var times=new HashMap<UUID,Long>();
      UUID a=UUID.randomUUID(),b=UUID.randomUUID();
      assertTrue(StreetItems.take(times,a,100,45000));
      assertFalse(StreetItems.take(times,a,45099,12000));
      assertTrue(StreetItems.take(times,b,45099,12000));
      assertTrue(StreetItems.take(times,a,45100,12000));
   }
   @Test void stunProtectionOutlastsTaserRecharge(){
      var shot=new HashMap<UUID,Long>();var immune=new HashMap<UUID,Long>();
      UUID target=UUID.randomUUID(),officer=UUID.randomUUID();
      assertTrue(StreetItems.take(shot,officer,0,12000));
      assertTrue(StreetItems.take(immune,target,0,15000));
      assertTrue(StreetItems.take(shot,officer,12000,12000));
      assertFalse(StreetItems.take(immune,target,12000,15000));
   }
}
