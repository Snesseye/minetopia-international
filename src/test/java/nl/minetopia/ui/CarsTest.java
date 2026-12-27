package nl.minetopia.ui;

import java.util.*;
import nl.minetopia.Gear;
import nl.minetopia.MinetopiaPlugin;
import nl.minetopia.model.Motor;
import org.bukkit.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.bukkit.persistence.PersistentDataType.*;

class CarsTest {
   private final MinetopiaPlugin plugin=mock(MinetopiaPlugin.class);
   public interface Seat extends ArmorStand { Mount getHandle(); }
   public static class Mount {
      Location at;
      Mount(Location start){at=start.clone();}
      public void setPos(double x,double y,double z){at.setX(x);at.setY(y);at.setZ(z);}
   }
   private final Seat seat=mock(Seat.class);
   private final Player player=mock(Player.class);
   private final PlayerInventory inventory=mock(PlayerInventory.class);
   private final PersistentDataContainer data=mock(PersistentDataContainer.class);
   private final UUID owner=UUID.randomUUID();
   private final Motor motor=new Motor(Motor.Model.RAM,UUID.randomUUID(),0,0);
   private final Cars cars=new Cars(plugin);

   @BeforeEach void reload() {
      var world=mock(World.class);
      var spot=new Location(world,40,65,40);
      when(seat.getWorld()).thenReturn(world);
      when(seat.getUniqueId()).thenReturn(UUID.randomUUID());
      when(seat.isValid()).thenReturn(true);
      when(seat.getLocation()).thenReturn(spot);
      when(seat.getPersistentDataContainer()).thenReturn(data);
      when(data.get(Gear.key("vehicle"),STRING)).thenReturn(motor.encode());
      when(data.get(Gear.key("vehicle-owner"),STRING)).thenReturn(owner.toString());
      when(world.getEntitiesByClass(ArmorStand.class)).thenReturn(List.of(seat));
      try(var api=mockStatic(Bukkit.class)) {
         api.when(Bukkit::getWorlds).thenReturn(List.of(world));
         cars.load();
      }
      when(plugin.active(world)).thenReturn(true);
      when(plugin.getConfig()).thenReturn(new YamlConfiguration());
      when(player.getUniqueId()).thenReturn(owner);
      when(player.getWorld()).thenReturn(world);
      when(player.getLocation()).thenReturn(spot.clone().add(2,0,0));
      when(player.isOnline()).thenReturn(true);
      when(player.getInventory()).thenReturn(inventory);
   }

   private void hold(String id) {
      ItemStack item=mock(ItemStack.class);
      ItemMeta meta=mock(ItemMeta.class);
      PersistentDataContainer tags=mock(PersistentDataContainer.class);
      when(item.hasItemMeta()).thenReturn(true);
      when(item.getItemMeta()).thenReturn(meta);
      when(item.getAmount()).thenReturn(1);
      when(meta.getPersistentDataContainer()).thenReturn(tags);
      when(tags.getOrDefault(Gear.key("gear"),STRING,"")).thenReturn(id);
      when(tags.getOrDefault(Gear.key("gasoline"),LONG,0L)).thenReturn(5*Motor.LITRE);
      when(inventory.getItemInMainHand()).thenReturn(item);
      when(inventory.getItem(0)).thenReturn(item);
   }
   private void click() {
      var e=new PlayerInteractEntityEvent(player,seat,EquipmentSlot.HAND);
      cars.use(e);
      assertTrue(e.isCancelled());
   }
   @Test void driveThroughMountedTickLoop() throws Exception {
      var world=seat.getWorld();
      var mount=new Mount(seat.getLocation());
      mount.at.setZ(40.9);
      when(seat.getHandle()).thenReturn(mount);
      when(seat.getLocation()).thenAnswer(call->mount.at.clone());
      when(plugin.plots()).thenReturn(mock(nl.minetopia.plot.Plots.class));
      var border=mock(WorldBorder.class);
      when(border.isInside(any())).thenReturn(true);
      when(world.getWorldBorder()).thenReturn(border);
      when(world.isChunkLoaded(anyInt(),anyInt())).thenReturn(true);
      when(world.getMaxHeight()).thenReturn(320);
      var air=mock(org.bukkit.block.Block.class);
      var road=mock(org.bukkit.block.Block.class);
      var curb=mock(org.bukkit.block.Block.class);
      when(air.isPassable()).thenReturn(true);
      when(road.getBoundingBox()).thenReturn(new org.bukkit.util.BoundingBox(20,64,20,60,65,60));
      when(curb.getBoundingBox()).thenReturn(new org.bukkit.util.BoundingBox(20,65,41,60,66,60));
      when(world.getBlockAt(anyInt(),anyInt(),anyInt())).thenAnswer(call->{
         int y=call.getArgument(1),z=call.getArgument(2);
         return y==64?road:y==65&&z>=41?curb:air;
      });
      var cfg=new YamlConfiguration();
      try(var stream=getClass().getResourceAsStream("/config.yml")){
         cfg.load(new java.io.InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8));
      }
      when(plugin.getConfig()).thenReturn(cfg);
      when(inventory.getItemInMainHand()).thenReturn(null);
      when(seat.addPassenger(player)).thenReturn(true);
      click();verify(seat).addPassenger(player);
      when(player.getVehicle()).thenReturn(seat);
      when(player.isInsideVehicle()).thenReturn(true);
      var cuffs=mock(nl.minetopia.Cuffs.class);
      when(plugin.cuffs()).thenReturn(cuffs);
      try(var api=mockStatic(Bukkit.class)){
         api.when(()->Bukkit.getPlayer(owner)).thenReturn(player);
         for(int i=0;i<5;i++)cars.tick();
      }
      hold("gasoline");
      var fuel=mock(org.bukkit.event.player.PlayerInteractEvent.class);
      when(fuel.getPlayer()).thenReturn(player);
      when(fuel.getHand()).thenReturn(EquipmentSlot.HAND);
      when(fuel.getAction()).thenReturn(org.bukkit.event.block.Action.RIGHT_CLICK_AIR);
      cars.fuel(fuel);cars.fuel(fuel);
      verify(inventory,times(1)).setItem(0,(ItemStack)null);
      assertTrue(cars.dashboard(player).contains("5.00 L"));
      cars.shift(new org.bukkit.event.player.PlayerSwapHandItemsEvent(player,null,null));
      try(var api=mockStatic(Bukkit.class)){
         api.when(()->Bukkit.getPlayer(owner)).thenReturn(player);
         for(int i=0;i<13;i++)cars.tick();
      }
      assertTrue(mount.at.getZ()>41.8);
      // The occupied stand is a zero-height pivot, above the road inside the pickup.
      verify(seat).setMarker(true);
      var stance=Road.stance(mount.at,motor.model());
      assertEquals(stance.y()+Cars.cushion(motor.model()),mount.at.getY(),.0001);
      assertTrue(stance.at(motor.model().front)>=66-.0001);
      assertTrue(stance.at(-motor.model().rear)>=65-.0001);
      // Continue across the lip at z=45. The ground falls seven blocks.
      var low=mock(org.bukkit.block.Block.class);
      when(low.getBoundingBox()).thenReturn(new org.bukkit.util.BoundingBox(20,58,45,60,59,110));
      when(world.getBlockAt(anyInt(),anyInt(),anyInt())).thenAnswer(call->{
         int y=call.getArgument(1),z=call.getArgument(2);
         return z>=45?(y==58?low:air):y==64?road:y==65&&z>=41?curb:air;
      });
      when(plugin.getLogger()).thenReturn(java.util.logging.Logger.getAnonymousLogger());
      when(world.spawn(any(Location.class),eq(ItemDisplay.class),any(java.util.function.Consumer.class))).thenAnswer(call->{
         var display=mock(ItemDisplay.class);
         when(display.isValid()).thenReturn(true);when(display.getUniqueId()).thenReturn(UUID.randomUUID());
         when(display.getVehicle()).thenReturn(seat);return display;
      });
      when(world.spawn(any(Location.class),eq(Interaction.class),any(java.util.function.Consumer.class))).thenAnswer(call->{
         var hit=mock(Interaction.class);
         when(hit.isValid()).thenReturn(true);when(hit.getUniqueId()).thenReturn(UUID.randomUUID());return hit;
      });
      boolean inAir=false;
      try(var api=mockStatic(Bukkit.class)){
         api.when(()->Bukkit.getPlayer(owner)).thenReturn(player);
         for(int i=0;i<42;i++){
            cars.tick();
            if(mount.at.getY()<64 && mount.at.getY()>60)inAir=true;
         }
      }
      assertTrue(inAir);
      assertTrue(mount.at.getZ()>49);
      assertEquals(59+Cars.cushion(motor.model()),mount.at.getY(),.001);
      verify(seat,times(1)).eject(); // restore only
      var capture=org.mockito.ArgumentCaptor.forClass(String.class);
      verify(data,atLeast(2)).set(eq(Gear.key("vehicle")),eq(STRING),capture.capture());
      assertTrue(Motor.decode(capture.getValue()).fuel()<5*Motor.LITRE);
      verify(world).playSound(any(Location.class),eq("minetopia:engine.start"),any(SoundCategory.class),floatThat(v->v>0 && v<.09f),anyFloat());
      verify(world,atLeastOnce()).playSound(any(Location.class),eq("minetopia:engine.run"),any(SoundCategory.class),floatThat(v->v>0 && v<.1f),anyFloat());
   }
   @Test void roofAndWindowsClearTheDriverInEveryModel(){
      for(var m:Motor.Model.values()){
         double pivot=Cars.cushion(m),eye=1.62-.6+pivot;
         double sill=switch(m){case RAM->1.19;case COMPACT->.82;default->1.03;};
         double roof=switch(m){case RAM->1.72;case MUSTANG->1.60;case COMPACT->1.58;case CHARGER->1.55;case ROYAL->1.69;case GTO->1.59;case RIVIERA,SPRINT->3;case CORVETTE,FORMULA,ATLAS,SUMMIT,FALCON,RESCUE->2;};
         assertTrue(eye>sill+.07,m.id());
         assertTrue(1.91-.60+pivot+.065<roof,m.id());
         for(double angle:new double[]{0,.22,-.22}){
            var body=Cars.pose(m,0,45,pivot,0,angle);
            assertEquals(0,body.getTranslation().y+pivot,.0001);
            if(m.aircraft())continue;
            for(int part:new int[]{1,2}){
               var axle=Cars.pose(m,part,45,pivot,1,angle);
               double bottom=axle.getTranslation().y+pivot-m.radius*m.scaleY/2.4*Math.cos(angle);
               assertEquals((part==1?m.front:-m.rear)*Math.sin(angle),bottom,.0001);
            }
         }
      }
   }
   @Test void rollingAxlesTurnWithBodyWhileDriverStaysCentered(){
      for(var model:Motor.Model.values())for(int yaw:new int[]{0,48,90,180,-90}){
         var at=new Location(seat.getWorld(),20,40,20,yaw,0);
         var next=at.clone().add(Road.x(yaw)*model.radius,1,Road.z(yaw)*model.radius);
         assertEquals(1,Cars.wheelStep(model,at,next),1e-5);
         assertEquals(-1,Cars.wheelStep(model,next,at),1e-5);
         assertEquals(0,Cars.wheelStep(model,at,at),1e-5);
         for(int i=0;i<3;i++){
            var pose=Cars.pose(model,i,yaw,.205,1);
            if(model.aircraft() && i>0){assertEquals(i==1?2.49:1.55,pose.getTranslation().y+.205,1e-5);continue;}
            var pos=pose.getTranslation();
            var along=pos.x*Road.x(yaw)+pos.z*Road.z(yaw);
            assertEquals(i==0?0:i==1?model.front:-model.rear,along,1e-5);
            assertEquals(0,pos.x*Road.z(yaw)-pos.z*Road.x(yaw),1e-5);
            assertEquals(i==0?0:model.radius*model.scaleY/2.4,pos.y+.205,1e-5);
            assertEquals(i==0?0:1,pose.getRightRotation().angle(),1e-5);
         }
      }
   }
   @Test void eachMeshRidesTheDriversStandWithoutRepeatedMounts(){
      for(int i=0;i<3;i++){
         var d=mock(ItemDisplay.class);
         when(seat.addPassenger(d)).thenReturn(true);
         assertTrue(Cars.mount(seat,d));
         when(d.getVehicle()).thenReturn(seat);
         assertTrue(Cars.mount(seat,d));
         verify(seat,times(1)).addPassenger(d);
         verify(d,never()).teleport(any(Location.class));
      }
   }
   @Test void trunkSurvivesTransferAndRestart(@org.junit.jupiter.api.io.TempDir java.nio.file.Path temp)throws Exception{
      when(plugin.getDataFolder()).thenReturn(temp.toFile());
      var unsafe=mock(UnsafeValues.class);
      var factory=mock(ItemFactory.class);
      when(unsafe.getDataVersion()).thenReturn(3953);
      when(unsafe.getMaterial("APPLE",3953)).thenReturn(Material.APPLE);
      when(factory.equals(null,null)).thenReturn(true);
      try(var api=mockStatic(Bukkit.class)){
         api.when(Bukkit::getUnsafe).thenReturn(unsafe);
         api.when(Bukkit::getItemFactory).thenReturn(factory);
         for(var model:Motor.Model.values()){
            var m=new Motor(model,UUID.randomUUID(),0,0);
            var items=cars.trunks.read(m);
            assertEquals(switch(model){case COMPACT,RIVIERA,SPRINT->9;case CORVETTE->18;case MUSTANG->27;case RAM->54;case ATLAS->45;case SUMMIT->36;case CHARGER->27;case ROYAL->36;case GTO->18;case FORMULA->9;case FALCON->18;case RESCUE->27;},items.length);
            items[items.length-1]=new ItemStack(Material.APPLE,13);
            cars.trunks.save(m,items);
            var trunks=new Trunks(plugin);
            var saved=trunks.read(Motor.decode(m.encode()));
            assertEquals(13,saved[items.length-1].getAmount());
            assertEquals(Material.APPLE,saved[items.length-1].getType());
            assertNull(trunks.read(new Motor(model,UUID.randomUUID(),0,0))[items.length-1]);
         }
      }
   }
   @Test void corruptTrunkDoesNotReset(@org.junit.jupiter.api.io.TempDir java.nio.file.Path temp)throws Exception{
      when(plugin.getDataFolder()).thenReturn(temp.toFile());
      var path=cars.trunks.file(motor);
      java.nio.file.Files.createDirectories(path.getParent());
      java.nio.file.Files.writeString(path,"model: compact");
      assertThrows(java.io.IOException.class,()->cars.trunks.read(motor));
      assertEquals("model: compact",java.nio.file.Files.readString(path));
   }
   @Test void smokeFollowsEachRearOutletAsCarsTurn(){
      var w=seat.getWorld();
      for(var model:Motor.Model.values())for(int yaw:new int[]{0,90,180,270,43}){
         var at=new Location(w,10,65,10,yaw,0);
         var pipes=Cars.exhaust(at,model);
         assertEquals(model==Motor.Model.COMPACT||model.scooter()?1:2,pipes.size());
         for(var pos:pipes){
            double along=(pos.getX()-10)*Road.x(yaw)+(pos.getZ()-10)*Road.z(yaw);
            assertEquals(-model.length*.5-.08,along,1e-6);
            assertTrue(pos.getY()>65 && pos.getY()<65.4);
         }
      }
   }
   @Test void ownerRefuelsOnceEvenWithDuplicateClick() {
      hold("gasoline");
      click();
      click();
      verify(data).set(Gear.key("vehicle"),STRING,motor.fill(5*Motor.LITRE,plugin.getConfig()).state().encode());
      verify(inventory).setItem(0,null);
   }
   @Test void ownerFitsEngineAfterReload() {
      hold("v8");
      click();
      verify(data).set(Gear.key("vehicle"),STRING,motor.fit(Motor.Part.V8,true,plugin.getConfig()).encode());
      verify(inventory).setItem(0,null);
   }
   @Test void lockedCarRejectsStrangers() {
      when(player.getUniqueId()).thenReturn(UUID.randomUUID());
      hold("gasoline");
      click();
      verify(data,never()).set(eq(Gear.key("vehicle")),eq(STRING),anyString());
      verify(inventory,never()).setItem(anyInt(),any());
   }
   @Test void emptyTankAllowsSeatingWithoutEngineOrMovement() {
      var world=seat.getWorld();var mount=new Mount(seat.getLocation());
      when(seat.getHandle()).thenReturn(mount);when(seat.getLocation()).thenAnswer(call->mount.at.clone());
      when(plugin.plots()).thenReturn(mock(nl.minetopia.plot.Plots.class));
      var border=mock(WorldBorder.class);
      when(world.getWorldBorder()).thenReturn(border);when(border.isInside(any())).thenReturn(true);
      when(world.isChunkLoaded(anyInt(),anyInt())).thenReturn(true);when(world.getMaxHeight()).thenReturn(320);
      var air=mock(org.bukkit.block.Block.class);var ground=mock(org.bukkit.block.Block.class);
      when(air.isPassable()).thenReturn(true);
      when(ground.getBoundingBox()).thenReturn(new org.bukkit.util.BoundingBox(20,64,20,60,65,60));
      when(world.getBlockAt(anyInt(),anyInt(),anyInt())).thenAnswer(call->(int)call.getArgument(1)==64?ground:air);
      when(seat.addPassenger(player)).thenReturn(true);
      click();verify(seat).addPassenger(player);
      when(player.getVehicle()).thenReturn(seat);
      cars.shift(new org.bukkit.event.player.PlayerSwapHandItemsEvent(player,null,null));
      var initial=mount.at.clone();
      try(var api=mockStatic(Bukkit.class)){
         api.when(()->Bukkit.getPlayer(owner)).thenReturn(player);
         for(int i=0;i<15;i++)cars.tick();
      }
      verify(plugin).tell(eq(player),contains("Empty tank"));
      verify(seat,times(1)).eject();
      assertEquals(initial,mount.at);
      verify(world,never()).playSound(any(Location.class),anyString(),any(SoundCategory.class),anyFloat(),anyFloat());
   }
}
