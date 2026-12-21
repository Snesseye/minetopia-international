package nl.minetopia;
import nl.minetopia.model.Profile;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.bukkit.World;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.configuration.file.YamlConfiguration;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
class FitnessTest {
   @Test void onlyPlainWaterHasCooldown() {
      MinetopiaPlugin plugin=mock(MinetopiaPlugin.class);
      World w=mock(World.class);
      Player player=mock(Player.class);
      Profile data=new Profile(UUID.randomUUID(),"A",40);
      when(player.getWorld()).thenReturn(w);
      when(plugin.active(w)).thenReturn(true);
      when(plugin.profile(player)).thenReturn(data);
      when(plugin.getConfig()).thenReturn(new YamlConfiguration());
      ItemStack bottle=mock(ItemStack.class);
      PotionMeta meta=mock(PotionMeta.class);
      when(bottle.getType()).thenReturn(Material.POTION);
      when(bottle.getItemMeta()).thenReturn(meta);
      when(meta.getBasePotionType()).thenReturn(PotionType.WATER);
      var e=mock(PlayerItemConsumeEvent.class);
      when(e.getItem()).thenReturn(bottle);
      when(e.getPlayer()).thenReturn(player);
      Fitness f=new Fitness(plugin);
      data.thirstySeconds=795;
      f.limitWater(e);
      verify(e,never()).setCancelled(true);
      f.consume(e);
      assertEquals(0,data.thirstySeconds);
      assertTrue(data.lastDrink>0);
      f.limitWater(e);
      verify(e).setCancelled(true);
      when(meta.getBasePotionType()).thenReturn(PotionType.AWKWARD);
      f.limitWater(e);
      verify(e,times(1)).setCancelled(true);
      verify(player,never()).damage(anyDouble());
   }
   @Test void bonusesScaleAndFallAwayWithCondition(){
      assertEquals(0,Fitness.jumpTier(149.99,250,60,92));
      assertEquals(1,Fitness.jumpTier(150,250,60,92));
      assertEquals(1,Fitness.jumpTier(229.99,250,60,92));
      assertEquals(2,Fitness.jumpTier(230,250,60,92));
      assertEquals(2,Fitness.jumpTier(250,250,60,92));
      assertEquals(1,Fitness.jumpTier(90,100,75,95));
   }
   @Test void cooldownBoundaries() {
      Profile p=new Profile(UUID.randomUUID(),"A",40);
      assertEquals(0,Fitness.remaining(p,1234,300));
      p.lastDrink=1000;
      assertEquals(300,Fitness.remaining(p,1000,300));
      assertEquals(1,Fitness.remaining(p,300999,300));
      assertEquals(0,Fitness.remaining(p,301000,300));
   }
   @Test void hydrationOnlyAffectsConditionAfterGrace() {
      Profile p=new Profile(UUID.randomUUID(),"A",0.15);
      for(int i=0;i<659;i++) assertFalse(Fitness.drain(p,600,.1));
      assertEquals(.15,p.fitness);
      assertTrue(Fitness.drain(p,600,.1));
      assertEquals(.05,p.fitness,.0001);
      for(int i=0;i<60;i++) Fitness.drain(p,600,.1);
      assertEquals(0,p.fitness);
   }
}
