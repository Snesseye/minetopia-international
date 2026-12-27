package nl.minetopia.ui;

import java.util.*;
import nl.minetopia.*;
import nl.minetopia.bank.Cash;
import nl.minetopia.model.Motor;
import nl.minetopia.plot.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerSignOpenEvent;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ExpansionTest {
   @Test void upgradeBeforeExplicitFallbackValidation() throws Exception{
      var cfg=new YamlConfiguration();
      var defaults=new YamlConfiguration();
      try(var stream=getClass().getResourceAsStream("/config.yml")){
         defaults.load(new java.io.InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8));
      }
      cfg.loadFromString("cars:\n  compact-speed: 9.0\nitems:\n  pistol: Original");
      cfg.setDefaults(defaults);
      MinetopiaPlugin.fillDefaults(cfg);
      Motor.validate(cfg);
      LuckyBags.validate(cfg);
      assertEquals(20,cfg.getInt("lucky-bags.glow-percent"));
      cfg.set("lucky-bags.glow-percent",101);
      assertThrows(IllegalArgumentException.class,()->LuckyBags.validate(cfg));
      cfg.set("lucky-bags.glow-percent",0);
      LuckyBags.validate(cfg);
      assertEquals(14,cfg.getDouble("cars.atlas-speed",Double.NaN));
      assertEquals(9,cfg.getDouble("cars.compact-speed",Double.NaN));
      assertEquals("Original",cfg.getString("items.pistol",""));
      assertEquals("Swift SMG",cfg.getString("items.smg",""));
   }
   @Test void migrateOnlyOriginalCashTable() throws Exception{
      var cfg=new YamlConfiguration();
      var defaults=new YamlConfiguration();
      try(var stream=getClass().getResourceAsStream("/config.yml")){
         defaults.load(new java.io.InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8));
      }
      cfg.loadFromString("bank:\n  denominations:\n    IRON_BLOCK: 100\n    GOLD_BLOCK: 500\n    DIAMOND_BLOCK: 2500\n    EMERALD_BLOCK: 10000");
      cfg.setDefaults(defaults);
      Cash.upgradeNotes(cfg);Cash.upgradeNotes(cfg);
      assertEquals(7,cfg.getConfigurationSection("bank.denominations").getKeys(false).size());
      for(String k:List.of("COAL_BLOCK","COPPER_BLOCK","LAPIS_BLOCK"))
         assertTrue(cfg.contains("bank.denominations."+k,true));
      Cash.addThousand(cfg);Cash.addThousand(cfg);
      assertEquals(1000,cfg.getLong("bank.denominations.REDSTONE_BLOCK"));
      cfg.set("bank.denominations.REDSTONE_BLOCK",null);
      cfg.set("bank.denominations.IRON_BLOCK",25);
      Cash.addThousand(cfg);
      assertFalse(cfg.contains("bank.denominations.REDSTONE_BLOCK",true));
      cfg.set("bank.denominations.COAL_BLOCK",null);
      cfg.set("bank.denominations.COPPER_BLOCK",null);
      cfg.set("bank.denominations.LAPIS_BLOCK",null);
      cfg.set("bank.denominations.IRON_BLOCK",25);
      Cash.upgradeNotes(cfg);
      assertFalse(cfg.contains("bank.denominations.COAL_BLOCK",true));
      assertEquals(25,cfg.getLong("bank.denominations.IRON_BLOCK"));
   }
   @Test void amberLabelsWhiteBody(){
      assertEquals("§6Left click §f→ deposit §f$50",MenuArt.tint("§aLeft click §7→ deposit §f$50","§6"));
      assertEquals("§fAvailable balance",MenuArt.tint("§7Available balance","§b"));
   }
   @Test void noExtraPageCanBlockSigning(){
      assertEquals("Alex",Permits.parse(List.of(">Alex",">Van",">None",">30","","unused")).holder());
      assertEquals("Van hire",Permits.answer(1,"  Van   hire  "));
      for(String days:List.of("0","366","-1","1.5","§21"))assertThrows(IllegalArgumentException.class,()->Permits.answer(3,days));
      assertThrows(IllegalArgumentException.class,()->Permits.answer(0,"Two Names"));
      assertEquals("365",Permits.answer(3,"365"));
   }
   @Test void prizeWeightsAreExact(){
      int[] counts=new int[7];
      for(int i=0;i<100;i++)counts[LuckyBags.prize(i).ordinal()]++;
      assertArrayEquals(new int[]{32,20,15,8,2,13,10},counts);
      assertThrows(IllegalArgumentException.class,()->LuckyBags.prize(100));
      assertEquals("ammo",Guns.rounds("carbine"));
      assertEquals("compact_ammo",Guns.rounds("smg"));
      assertEquals("heavy_ammo",Guns.rounds("marksman"));
   }
   @Test void existingMachinesAcceptBothHalves(){
      var w=mock(World.class);var top=mock(Block.class);var bottom=mock(Block.class);
      when(w.getMaxHeight()).thenReturn(320);when(w.getMinHeight()).thenReturn(-64);
      when(bottom.getWorld()).thenReturn(w);when(top.getWorld()).thenReturn(w);
      when(top.getType()).thenReturn(Material.BARRIER);when(bottom.getType()).thenReturn(Material.PISTON);
      when(bottom.getRelative(BlockFace.UP)).thenReturn(top);when(top.getRelative(BlockFace.DOWN)).thenReturn(bottom);
      assertSame(bottom,LuckyBags.base(top));assertSame(bottom,LuckyBags.base(bottom));
      when(top.getType()).thenReturn(Material.AIR);assertNull(LuckyBags.base(bottom));
   }
   @Test void fourIndependentSeatsTurnWithBothSuvs(){
      var w=mock(World.class);
      for(var model:List.of(Motor.Model.ATLAS,Motor.Model.SUMMIT))for(int yaw:new int[]{0,90,150,225,330}){
         var base=new Location(w,10,65,21,yaw,0);
         List<Location> seats=new ArrayList<>(List.of(base));
         for(int i=0;i<3;i++){
            var rider=Cars.passenger(base,model,i);
            double x=rider.getX()-10,z=rider.getZ()-21;
            assertEquals(-1.03,x*Road.x(yaw)+z*Road.z(yaw),1e-5);
            for(var existing:seats)assertTrue(existing.distance(rider)>.62);
            seats.add(rider);
         }
         assertEquals(model.seats(),seats.size());
      }
   }
   @Test void streetSignEditorChecksBuildingRights(){
      var plugin=mock(MinetopiaPlugin.class);
      var plots=mock(Plots.class);when(plugin.plots()).thenReturn(plots);
      var e=mock(PlayerSignOpenEvent.class);var p=mock(Player.class);var sign=mock(Sign.class);
      when(e.getPlayer()).thenReturn(p);when(e.getSign()).thenReturn(sign);
      var at=new Location(mock(World.class),1,65,9);when(sign.getLocation()).thenReturn(at);
      var guard=new Protection(plugin);
      guard.openSign(e);verify(e).setCancelled(true);
      clearInvocations(e);
      when(plots.allowed(p,at)).thenReturn(true);
      guard.openSign(e);verify(e,never()).setCancelled(true);
   }
   @Test void guideLines(){
      assertEquals("§3§lCITY BANK\n\n§fATM\n§fCards",CityGuides.lines(CityGuides.Site.BANK,"§3","ATM | Cards"));
      assertTrue(CityGuides.lines(CityGuides.Site.TOWNHALL,"§b","").contains("mayor"));
      assertThrows(IllegalArgumentException.class,()->CityGuides.lines(CityGuides.Site.BANK,"§b","a|b|c|d|e|f"));
   }

   @Test void institutionsHaveCompleteGuidesAndBulkPricesRoundUp(){
      var art=new java.util.HashSet<String>();
      for(var site:CityGuides.Site.values()){
         assertTrue(art.add(site.art));
         assertEquals(7,CityGuides.lines(site,"§a","").split("\n").length);
         assertSame(site,CityGuides.Site.find(site.id()));
      }
      assertEquals(8,art.size());
      assertEquals(120,CityGuides.wholesale(10,16,25));
      assertEquals(22,CityGuides.wholesale(1,32,33));
      assertEquals(64000000,CityGuides.wholesale(1000000,64,0));
      assertThrows(IllegalArgumentException.class,()->CityGuides.wholesale(1,65,20));
      assertThrows(IllegalArgumentException.class,()->CityGuides.wholesale(1,16,100));
   }
}
