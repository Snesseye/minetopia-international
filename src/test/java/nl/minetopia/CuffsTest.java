package nl.minetopia;
import org.bukkit.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.*;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.UUID;

class CuffsTest{
   MinetopiaPlugin plugin=mock(MinetopiaPlugin.class);
   Player officer=mock(Player.class),other=mock(Player.class);
   World w=mock(World.class);
   Cuffs cuffs=new Cuffs(plugin);
   @BeforeEach void setup(){
      for(var p:new Player[]{officer,other}){
         when(p.getUniqueId()).thenReturn(UUID.randomUUID());
         when(p.getWorld()).thenReturn(w);
         when(p.isOnline()).thenReturn(true);
         when(p.getGameMode()).thenReturn(GameMode.SURVIVAL);
         when(p.getLocation()).thenAnswer(call->new Location(w,p==other?2:0,66,2));
      }
      var inv=mock(PlayerInventory.class);
      var stack=mock(ItemStack.class);
      var meta=mock(ItemMeta.class);
      var tags=mock(PersistentDataContainer.class);
      when(stack.hasItemMeta()).thenReturn(true);
      when(stack.getItemMeta()).thenReturn(meta);
      when(meta.getPersistentDataContainer()).thenReturn(tags);
      when(tags.getOrDefault(Gear.key("gear"),PersistentDataType.STRING,"")).thenReturn("cuffs");
      when(inv.getItemInMainHand()).thenReturn(stack);
      when(officer.getInventory()).thenReturn(inv);
      when(plugin.active(w)).thenReturn(true);
      when(plugin.getConfig()).thenReturn(new YamlConfiguration());
   }
   void hit(boolean cancelled){
      var e=mock(EntityDamageByEntityEvent.class);
      when(e.getDamager()).thenReturn(officer);
      when(e.getEntity()).thenReturn(other);
      when(e.isCancelled()).thenReturn(cancelled);
      when(e.getCause()).thenReturn(EntityDamageEvent.DamageCause.ENTITY_ATTACK);
      cuffs.hit(e);
      verify(e).setCancelled(true);
   }
   @Test void onlyAuthorizedCuffsNoDamageThenRelease(){
      hit(false);assertFalse(cuffs.held(other));
      when(officer.hasPermission("minetopia.police")).thenReturn(true);
      hit(true);assertFalse(cuffs.held(other));
      hit(false);assertTrue(cuffs.held(other));
      verify(other).sendTitle(contains("You're handcuffed"),anyString(),anyInt(),anyInt(),anyInt());
      hit(false);assertFalse(cuffs.held(other));
   }
   @Test void disconnectClearsBothSides(){
      when(officer.hasPermission("minetopia.staff")).thenReturn(true);
      hit(false);
      var e=mock(PlayerQuitEvent.class);
      when(e.getPlayer()).thenReturn(officer);
      cuffs.quit(e);
      assertFalse(cuffs.held(other));
      hit(false);assertTrue(cuffs.held(other));
      cuffs.shutdown();assertFalse(cuffs.held(other));
   }
   @Test void escortAccelerationIsBoundedAndFollowsSteps(){
      var flat=Cuffs.pull(new Vector(-12,0,6),-.04,true);
      assertTrue(flat.getX()<0 && flat.getZ()>0);
      assertEquals(.52,Math.hypot(flat.getX(),flat.getZ()),.0001);
      assertEquals(-.04,flat.getY());
      assertEquals(.43,Cuffs.pull(new Vector(1,1,1),0,true).getY());
      assertEquals(.15,Cuffs.pull(new Vector(1,1,1),.15,false).getY());
   }
}
