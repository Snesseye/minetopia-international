package nl.minetopia.ui;
import java.util.*;
import nl.minetopia.MinetopiaPlugin;
import nl.minetopia.model.Motor.*;
import nl.minetopia.plot.Plots;
import nl.minetopia.model.Plot;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class RoadTest {
   World world;
   Road road;
   Plots plots;
   Player p;
   Location here;
   Block air,stone;
   @BeforeEach void setup() {
      world=mock(World.class);
      here=new Location(world,5.5,65,5.5);
      var plugin=mock(MinetopiaPlugin.class);
      plots=mock(Plots.class);p=mock(Player.class);
      when(plugin.plots()).thenReturn(plots);
      when(p.getUniqueId()).thenReturn(UUID.randomUUID());
      road=new Road(plugin);
      var border=mock(WorldBorder.class);
      when(world.getWorldBorder()).thenReturn(border);
      when(border.isInside(any())).thenReturn(true);
      when(world.isChunkLoaded(anyInt(),anyInt())).thenReturn(true);
      when(world.getMinHeight()).thenReturn(-64);
      when(world.getMaxHeight()).thenReturn(320);
      air=mock(Block.class);stone=mock(Block.class);
      when(air.isPassable()).thenReturn(true);
      when(stone.getBoundingBox()).thenReturn(new BoundingBox(0,64,0,16,65,16));
      when(world.getBlockAt(anyInt(),anyInt(),anyInt())).thenAnswer(call->(int)call.getArgument(1)==64?stone:air);
   }
   @Test void parkingChecksWallAndSurface() {
      assertTrue(road.clear(p,here,Model.RAM,true));
      var wall=mock(Block.class);
      when(wall.getBoundingBox()).thenReturn(new BoundingBox(5,65,7,6,66,8));
      when(world.getBlockAt(5,65,7)).thenReturn(wall);
      assertFalse(road.clear(p,here,Model.RAM,true));
      assertTrue(road.clear(p,here,Model.RAM,false));
      Block high=mock(Block.class);
      when(high.getBoundingBox()).thenReturn(new BoundingBox(5,66,7,6,67,8));
      when(world.getBlockAt(5,66,7)).thenReturn(high);
      assertFalse(road.clear(p,here,Model.RAM,false));
      assertFalse(road.clear(p,here.clone().add(0,4,0),Model.RAM,true));
   }
   @Test void roadFollowsCarpetSlabAndOneBlockInBothDirections() {
      var surface=mock(Block.class);
      when(world.getBlockAt(5,65,5)).thenReturn(surface);
      for(double height:new double[]{.0625,.5,1.0}){
         when(surface.getBoundingBox()).thenReturn(new BoundingBox(5,65,5,6,65+height,6));
         assertEquals(65+height,road.surface(p,here,Model.RAM,false));
         assertEquals(65,road.surface(p,here.clone().add(0,height,1),Model.RAM,false));
      }
      when(surface.getType()).thenReturn(Material.OAK_FENCE);
      assertFalse(road.clear(p,here,Model.RAM,false));
   }
   @Test void coveredCurbsAreTraversableInBothDirections(){
      var curb=mock(Block.class);var cover=mock(Block.class);
      when(world.getBlockAt(anyInt(),eq(65),intThat(z->z>=6))).thenReturn(curb);
      when(curb.getBoundingBox()).thenReturn(new BoundingBox(0,65,6,16,66,16));
      when(world.getBlockAt(anyInt(),eq(66),intThat(z->z>=6))).thenReturn(cover);
      when(cover.isPassable()).thenReturn(true);
      when(cover.getType()).thenReturn(Material.WHITE_CARPET);
      when(cover.getBoundingBox()).thenReturn(new BoundingBox(0,66,6,16,66.0625,16));
      assertEquals(66.0625,road.surface(p,here.clone().add(0,0,1),Model.COMPACT,false));
      var layers=mock(org.bukkit.block.data.type.Snow.class);
      when(cover.getType()).thenReturn(Material.SNOW);when(cover.getBlockData()).thenReturn(layers);
      when(cover.getY()).thenReturn(66);
      for(int i=1;i<=4;i++){
         when(layers.getLayers()).thenReturn(i);
         assertEquals(65,road.surface(p,here,Model.FORMULA,false));
         assertEquals(66+i/8.0,road.surface(p,here.clone().add(0,0,1),Model.FORMULA,false));
         assertEquals(66+i/8.0,Road.ground(world,5.5,66,6.5,1.26,1.13));
      }
   }
   @Test void pickupCrossesDownACurbWithRearTyresOnHigherRoad(){
      var curb=mock(Block.class);
      when(curb.getBoundingBox()).thenReturn(new BoundingBox(0,65,0,16,66,5));
      when(world.getBlockAt(anyInt(),eq(65),intThat(z->z<5))).thenReturn(curb);
      for(var m:Model.values()){
         for(double height:new double[]{.0625,.5,1.0}){
            when(curb.getBoundingBox()).thenReturn(new BoundingBox(0,65,0,16,65+height,5));
            var down=Road.stance(here,m);
            assertTrue(down.angle()<0);
            assertEquals(65+height,down.at(-m.rear),1e-5);
            assertTrue(down.at(m.front)>=65-.0001);
            var reverse=here.clone();reverse.setYaw(180);
            var up=Road.stance(reverse,m);
            assertTrue(up.angle()>0);
            assertEquals(65+height,up.at(m.front),1e-5);
            assertTrue(up.at(-m.rear)>=65-.0001);
            var flat=Road.stance(here.clone().add(0,0,3),m);
            assertEquals(65,flat.y());assertEquals(0,flat.angle());
         }
      }
   }
   @Test void cliffsAllowOverhangThenDropAndLandWithoutTunnelling(){
      when(world.getBlockAt(anyInt(),eq(64),intThat(z->z>=6))).thenReturn(air);
      assertTrue(road.clear(p,here,Model.RAM,false));
      assertFalse(road.clear(p,here,Model.RAM,true));
      assertEquals(65,road.descent(p.getUniqueId(),false,here.clone().add(0,0,1),Model.RAM,.5));
      var over=here.clone().add(0,0,4);
      assertEquals(64.5,road.descent(p.getUniqueId(),false,over,Model.RAM,.5));
      var slab=mock(Block.class);
      when(slab.getBoundingBox()).thenReturn(new BoundingBox(0,60,0,16,60.5,16));
      when(world.getBlockAt(anyInt(),eq(60),anyInt())).thenReturn(slab);
      over.setY(61.8);
      assertEquals(60.5,road.descent(p.getUniqueId(),false,over,Model.RAM,1.8));
      when(plots.at(any())).thenReturn(mock(Plot.class));
      assertTrue(Double.isNaN(road.descent(p.getUniqueId(),false,over,Model.RAM,1.8)));
   }
   @Test void respectPrivatePlotsAndUnloadedChunks() {
      var plot=mock(Plot.class);
      when(plots.at(any())).thenReturn(plot);
      assertFalse(road.clear(p,here,Model.COMPACT,true));
      when(plot.allows(p.getUniqueId())).thenReturn(true);
      assertTrue(road.clear(p,here,Model.COMPACT,true));
      when(world.isChunkLoaded(0,0)).thenReturn(false);
      assertFalse(road.clear(p,here,Model.COMPACT,false));
   }
   @Test void carFootprintsFollowRotation() {
      var next=here.clone().add(2.4,0,0);
      assertFalse(Road.overlaps(here,Model.MUSTANG,next,Model.RAM));
      next.setYaw(90);
      assertTrue(Road.overlaps(here,Model.MUSTANG,next,Model.RAM));
      assertFalse(Road.overlaps(here,Model.MUSTANG,next.add(0,3,0),Model.RAM));
   }
   @Test void legacySteeringWrapAndThrottle() {
      assertTrue(Road.lookInput(-179,179,1).steering()>0);
      assertEquals(1,Road.lookInput(10,20,1).throttle());
      assertEquals(-1,Road.lookInput(10,20,3).throttle());
      assertTrue(Road.lookInput(10,20,2).stop());
   }
}
