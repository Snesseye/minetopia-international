package nl.minetopia.ui;
import nl.minetopia.*;
import org.bukkit.entity.*;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
class CitizensTest {
   @Test void noSkippingOrPrematureUpgrade() {
      assertEquals(6,Citizens.upgrade(5,9));
      assertThrows(IllegalArgumentException.class,()->Citizens.upgrade(5,5));
      assertThrows(IllegalArgumentException.class,()->Citizens.upgrade(7,3));
   }
   @Test void workerTurnsToNearestVisibleCitizen(){
      var w=mock(org.bukkit.World.class);
      var eye=new org.bukkit.Location(w,0,66,0);
      var far=mock(Player.class);var close=mock(Player.class);
      when(far.getEyeLocation()).thenReturn(eye.clone().add(8,0,0));
      when(close.getEyeLocation()).thenReturn(eye.clone().add(2,0,0));
      var players=java.util.List.of(far,close);
      assertSame(close,Citizens.nearest(players,eye,10));
      when(close.isInvisible()).thenReturn(true);
      assertSame(far,Citizens.nearest(players,eye,10));
      assertNull(Citizens.nearest(players,eye,7));
      when(far.getGameMode()).thenReturn(org.bukkit.GameMode.SPECTATOR);
      assertNull(Citizens.nearest(players,eye,10));
   }

   @Test void onlyStaffCanSpawnOrRemove() {
      var plugin=mock(MinetopiaPlugin.class);
      var service=new Citizens(plugin);
      var p=mock(Player.class);
      var npc=mock(Entity.class);
      assertThrows(IllegalArgumentException.class,()->service.spawn(p,"mayor"));
      assertThrows(IllegalArgumentException.class,()->service.remove(p,npc));
      verify(npc,never()).remove();
   }
}
