package nl.minetopia;
import java.util.UUID;
import nl.minetopia.model.Bounds;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class TravelTest {
   @Test void visitorsLandOutsideAndKeyHoldersInside(){
      for(int width:new int[]{0,1,5,50}){
         var b=new Bounds(UUID.randomUUID(),-17,-64,-140,-17+width,320,-140+width);
         for(boolean inside:new boolean[]{true,false}){
            var positions=PlotTravel.columns(b,inside);
            assertFalse(positions.isEmpty());
            for(var p:positions)assertEquals(inside,b.contains(b.world(),p[0],64,p[1]));
         }
      }
   }
   @Test void packUsesPinnedUrlAndDoesNotConfuseOtherPacks(){
      var p=mock(org.bukkit.entity.Player.class);
      var city=new CityPack(mock(MinetopiaPlugin.class));
      var decline=org.bukkit.event.player.PlayerResourcePackStatusEvent.Status.DECLINED;
      city.status(new org.bukkit.event.player.PlayerResourcePackStatusEvent(p,UUID.randomUUID(),decline));
      verify(p,never()).kickPlayer(anyString());
      city.status(new org.bukkit.event.player.PlayerResourcePackStatusEvent(p,CityPack.ID,decline));
      verify(p).kickPlayer(anyString());
      assertEquals(20,java.util.HexFormat.of().parseHex(CityPack.SHA1).length);
      assertTrue(CityPack.URL.startsWith("https://raw.githubusercontent.com/"));
   }
}
