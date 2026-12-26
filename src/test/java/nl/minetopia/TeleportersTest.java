package nl.minetopia;

import java.util.*;
import nl.minetopia.plot.Plots;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.sign.*;
import org.bukkit.entity.Player;
import org.bukkit.event.block.*;
import org.bukkit.event.player.*;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TeleportersTest {
   private static final String[] LEGACY={"§f[§aTeleporter§f]","GRAYDALE","-375;79;-256","-3;-95"};
   private World world;
   private Block air,plate,board;
   private Sign sign;
   private Player player;
   private MinetopiaPlugin plugin;
   private Teleporters service;
   @BeforeEach void setup(){
      plugin=mock(MinetopiaPlugin.class);
      service=new Teleporters(plugin);
      when(plugin.plots()).thenReturn(mock(Plots.class));when(plugin.cuffs()).thenReturn(mock(Cuffs.class));
      world=mock(World.class);when(world.getName()).thenReturn("Graydale");
      var border=mock(WorldBorder.class);when(border.isInside(any())).thenReturn(true);
      when(world.getWorldBorder()).thenReturn(border);
      when(world.isChunkLoaded(anyInt(),anyInt())).thenReturn(true);
      when(world.isChunkGenerated(anyInt(),anyInt())).thenReturn(true);
      when(world.getMinHeight()).thenReturn(-64);when(world.getMaxHeight()).thenReturn(320);
      player=mock(Player.class);when(player.getUniqueId()).thenReturn(UUID.randomUUID());
      when(player.getWorld()).thenReturn(world);when(player.getLocation()).thenReturn(new Location(world,.5,64,.5));
      when(player.isOnline()).thenReturn(true);when(player.getGameMode()).thenReturn(GameMode.SURVIVAL);
      plate=mock(Block.class);when(plate.getType()).thenReturn(Material.HEAVY_WEIGHTED_PRESSURE_PLATE);
      when(plate.getY()).thenReturn(64);when(plate.getWorld()).thenReturn(world);
      air=mock(Block.class);when(air.getType()).thenReturn(Material.AIR);when(air.isPassable()).thenReturn(true);
      when(world.getBlockAt(anyInt(),anyInt(),anyInt())).thenReturn(air);
      sign=mock(Sign.class);var front=mock(SignSide.class);var back=mock(SignSide.class);
      when(sign.getSide(Side.FRONT)).thenReturn(front);when(sign.getSide(Side.BACK)).thenReturn(back);
      when(front.getLines()).thenReturn(LEGACY);when(back.getLines()).thenReturn(new String[]{"","","",""});
      board=mock(Block.class);when(board.getType()).thenReturn(Material.OAK_WALL_SIGN);when(board.getState()).thenReturn(sign);
   }
   @Test void coloredLegacySignPreservesBlockAndFacing(){
      var d=Teleporters.parse(LEGACY);assertNotNull(d);
      var dest=d.at(world,player.getLocation());
      assertEquals(-375,dest.getBlockX());assertEquals(79,dest.getY());assertEquals(-256,dest.getBlockZ());
      assertEquals(-3,dest.getPitch());assertEquals(-95,dest.getYaw());
      assertTrue(Teleporters.title(" &a[TELEPORTER] "));
      var raw=Teleporters.parse(new String[]{"Teleporter","world","2.25, 70, -5.75",""});
      assertEquals(2.25,raw.x());assertEquals(-5.75,raw.z());assertNull(raw.pitch());
      assertNull(Teleporters.parse(new String[]{"[shop]","world","12;67;1",""}));
      assertNull(Teleporters.parse(new String[]{"Teleporter","world","NaN;67;2",""}));
   }
   @Test void recognizesBothFacesAndOffsetsWithoutRegistering(){
      assertNull(Teleporters.find(plate));
      when(world.getBlockAt(0,66,0)).thenReturn(board);
      assertEquals(Teleporters.parse(LEGACY),Teleporters.find(plate).dest());
      when(world.getBlockAt(0,66,0)).thenReturn(air);
      when(world.getBlockAt(1,65,0)).thenReturn(board);
      when(sign.getSide(Side.FRONT).getLines()).thenReturn(new String[]{"","","",""});
      when(sign.getSide(Side.BACK).getLines()).thenReturn(LEGACY);
      assertEquals(Teleporters.parse(LEGACY),Teleporters.find(plate).dest());
      when(world.isChunkLoaded(0,0)).thenReturn(false);assertNull(Teleporters.find(plate));
   }
   @Test void signEditsAreForStaff(){
      var edit=mock(SignChangeEvent.class);
      when(edit.getPlayer()).thenReturn(player);when(edit.getLine(0)).thenReturn(LEGACY[0]);
      service.protect(edit);verify(edit).setCancelled(true);
      when(player.hasPermission("minetopia.staff")).thenReturn(true);
      service.protect(edit);verify(edit,times(1)).setCancelled(true);
   }
   @Test void staffCommandWritesTheLegacyFormat(){
      var floor=mock(Block.class);when(floor.getType()).thenReturn(Material.STONE);
      when(floor.getBoundingBox()).thenReturn(new BoundingBox(-375,78,-256,-374,79,-255));
      var feet=mock(Block.class);when(feet.getType()).thenReturn(Material.AIR);when(feet.isPassable()).thenReturn(true);
      when(feet.getRelative(BlockFace.UP)).thenReturn(air);when(feet.getRelative(BlockFace.DOWN)).thenReturn(floor);
      when(world.getBlockAt(any(Location.class))).thenReturn(feet);
      when(player.getTargetBlockExact(7)).thenReturn(board);
      when(sign.update(false,true)).thenReturn(true);
      var face=sign.getSide(Side.FRONT);
      when(face.getLines()).thenReturn(new String[]{"","","",""});
      String[] args={"create","GRAYDALE","-375","79","-256","-95","-3"};
      try(var api=mockStatic(Bukkit.class)){
         api.when(Bukkit::getWorlds).thenReturn(List.of(world));
         service.onCommand(player,null,"teleporter",args);
         verify(sign,never()).update(anyBoolean(),anyBoolean());
         when(player.hasPermission("minetopia.staff")).thenReturn(true);
         service.onCommand(player,null,"teleporter",args);
         for(int i=0;i<4;i++)verify(face).setLine(i,LEGACY[i]);
         verify(sign).update(false,true);
         when(air.isPassable()).thenReturn(false);
         when(world.getBlockAt(any(Location.class))).thenAnswer(call->{
            var at=call.<Location>getArgument(0);
            return at.getBlockY()==79?feet:at.getBlockY()==78?floor:air;
         });
         when(air.getBoundingBox()).thenReturn(new BoundingBox(-375,80,-256,-374,81,-255));
         when(floor.getRelative(BlockFace.UP)).thenReturn(feet);
         when(air.getRelative(BlockFace.UP)).thenReturn(air);
         assertNull(service.landing(player,Teleporters.parse(LEGACY)));
      }
   }
   @Test void crossingThePlateChecksLandingAndDoesNotBounce(){
      when(world.getBlockAt(0,65,0)).thenReturn(board);
      var floor=mock(Block.class);when(floor.getType()).thenReturn(Material.STONE);
      when(floor.getBoundingBox()).thenReturn(new BoundingBox(-375,78,-256,-374,79,-255));
      var arrival=mock(Block.class);when(arrival.getType()).thenReturn(Material.HEAVY_WEIGHTED_PRESSURE_PLATE);
      when(arrival.isPassable()).thenReturn(true);when(arrival.getWorld()).thenReturn(world);
      when(arrival.getRelative(BlockFace.UP)).thenReturn(air);when(arrival.getRelative(BlockFace.DOWN)).thenReturn(floor);
      when(world.getBlockAt(-375,79,-256)).thenReturn(arrival);
      when(world.getBlockAt(any(Location.class))).thenReturn(arrival);
      var scheduler=mock(BukkitScheduler.class);
      doAnswer(call->{call.<Runnable>getArgument(1).run();return null;}).when(scheduler).runTask(eq(plugin),any(Runnable.class));
      var press=mock(PlayerInteractEvent.class);when(press.getPlayer()).thenReturn(player);
      when(press.getClickedBlock()).thenReturn(plate);when(press.getAction()).thenReturn(Action.PHYSICAL);
      when(player.teleport(any(Location.class),any())).thenReturn(true);
      try(var api=mockStatic(Bukkit.class)){
         api.when(Bukkit::getWorlds).thenReturn(List.of(world));
         api.when(Bukkit::getScheduler).thenReturn(scheduler);
         service.press(press);
         verify(player).teleport(eq(new Location(world,-374.5,79,-255.5,-95,-3)),eq(PlayerTeleportEvent.TeleportCause.PLUGIN));
         when(press.getClickedBlock()).thenReturn(arrival);
         service.press(press);verify(scheduler,times(1)).runTask(eq(plugin),any(Runnable.class));
         when(world.isChunkGenerated(anyInt(),anyInt())).thenReturn(false);
         assertNull(service.landing(player,Teleporters.parse(LEGACY)));
      }
   }
}
