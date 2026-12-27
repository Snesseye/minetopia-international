package nl.minetopia;

import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.persistence.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.scoreboard.Scoreboard;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GunsTest {
   @Test void onlyMarkedWeaponsDealCityDamage(){
      assertTrue(Guns.scoped("marksman"));assertTrue(Guns.scoped("carbine"));
      assertFalse(Guns.scoped("pistol"));assertFalse(Guns.scoped("smg"));
      var plugin=mock(MinetopiaPlugin.class);
      var w=mock(World.class);
      when(plugin.active(w)).thenReturn(true);
      var cfg=new YamlConfiguration();
      when(plugin.getConfig()).thenReturn(cfg);
      var gun=new Guns(plugin);
      var event=mock(org.bukkit.event.entity.EntityDamageByEntityEvent.class);
      var p=mock(Player.class);var target=mock(Player.class);
      var inv=mock(org.bukkit.inventory.PlayerInventory.class);
      var tool=mock(org.bukkit.inventory.ItemStack.class);
      when(p.getInventory()).thenReturn(inv);when(inv.getItemInMainHand()).thenReturn(tool);
      when(event.getEntity()).thenReturn(target);when(target.getWorld()).thenReturn(w);
      when(event.getCause()).thenReturn(org.bukkit.event.entity.EntityDamageEvent.DamageCause.ENTITY_ATTACK);
      when(event.getDamager()).thenReturn(p);
      when(tool.getType()).thenReturn(Material.IRON_SWORD);
      gun.combat(event);verify(event).setCancelled(true);
      var meta=mock(org.bukkit.inventory.meta.ItemMeta.class);
      var pdc=mock(PersistentDataContainer.class);
      when(tool.hasItemMeta()).thenReturn(true);when(tool.getItemMeta()).thenReturn(meta);
      when(meta.getPersistentDataContainer()).thenReturn(pdc);
      for(String id:java.util.List.of("knife","combat_knife","baton")){
         clearInvocations(event);
         when(tool.getType()).thenReturn(id.equals("baton")?Material.STONE_SWORD:Material.IRON_SWORD);
         when(pdc.getOrDefault(Gear.key("gear"),PersistentDataType.STRING,"")).thenReturn(id);
         gun.combat(event);verify(event,never()).setCancelled(true);
      }
      var arrow=mock(Arrow.class);when(arrow.getShooter()).thenReturn(p);when(event.getDamager()).thenReturn(arrow);
      gun.combat(event);verify(event).setCancelled(true);
      cfg.set("protection.weapon-only-pvp",false);
      clearInvocations(event);gun.combat(event);verify(event,never()).setCancelled(true);
   }
   @Test void wearAndAmmunitionAreIndependent() {
      var gun=new Guns.State(2,12,1,250,5);
      var used=gun.shot();
      assertEquals("§bAmmo: §f1/12\n§bDurability: §f0/250",used.status());
      assertFalse(used.ready());
      assertThrows(IllegalArgumentException.class,used::shot);
      assertEquals(1,used.repair().ammo());
      assertEquals(250,used.repair().wear());
      assertEquals(12,used.reload(64).ammo());
      assertEquals(3,used.reload(2).ammo());
      assertEquals(5,used.power());
      assertFalse(new Guns.State(0,12,200,250,5).ready());
   }

   @Test void meshFollowsFlightInAllDirections() {
      for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++){
         if(x==0 && y==0 && z==0)continue;
         var v=new org.bukkit.util.Vector(x,y,z).normalize();
         var tip=Guns.axis(v).transform(new org.joml.Vector3f(-1,0,0));
         assertEquals(v.getX(),tip.x,1e-5);assertEquals(v.getY(),tip.y,1e-5);assertEquals(v.getZ(),tip.z,1e-5);
      }
   }

   @Test void invalidGunSettingsFailValidation() throws Exception {
      var cfg=new YamlConfiguration();
      try(var stream=getClass().getResourceAsStream("/config.yml")) {
         cfg.load(new java.io.InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8));
      }
      Guns.validate(cfg);
      cfg.set("guns.pistol-power",Double.NaN);
      assertThrows(IllegalArgumentException.class,()->Guns.validate(cfg));
      cfg.set("guns.pistol-power",5);
      cfg.set("guns.carbine-capacity",-1);
      assertThrows(IllegalArgumentException.class,()->Guns.validate(cfg));
   }

   @Test void taggedShotRespectsPvPAndRegularSnowballs() {
      var plugin=mock(MinetopiaPlugin.class);
      var guns=new Guns(plugin);
      var w=mock(World.class);
      var source=mock(Player.class);
      var target=mock(Player.class);
      var ball=mock(Snowball.class);
      var e=mock(ProjectileHitEvent.class);
      var pdc=mock(PersistentDataContainer.class);
      when(e.getEntity()).thenReturn(ball);
      when(e.getHitEntity()).thenReturn(target);
      when(ball.getPersistentDataContainer()).thenReturn(pdc);
      when(ball.getShooter()).thenReturn(source);
      when(source.getWorld()).thenReturn(w);
      when(source.isOnline()).thenReturn(true);
      when(source.getScoreboard()).thenReturn(mock(Scoreboard.class));
      when(target.getWorld()).thenReturn(w);
      when(target.getGameMode()).thenReturn(GameMode.SURVIVAL);
      when(plugin.active(w)).thenReturn(true);
      when(plugin.getConfig()).thenReturn(new YamlConfiguration());
      guns.impact(e);
      verify(ball,never()).remove();
      when(pdc.get(Gear.key("shot-power"),PersistentDataType.DOUBLE)).thenReturn(7.0);
      guns.impact(e);
      verify(target,never()).damage(anyDouble(),any(Entity.class));
      when(w.getPVP()).thenReturn(true);
      guns.impact(e);
      verify(target).damage(7.0,ball);
      verify(ball,times(2)).remove();
   }
}
