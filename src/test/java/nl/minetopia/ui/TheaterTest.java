package nl.minetopia.ui;

import java.nio.file.*;
import java.util.*;
import java.time.*;
import java.util.concurrent.atomic.*;
import nl.minetopia.*;
import org.bukkit.*;
import org.bukkit.block.BlockFace;
import org.bukkit.boss.*;
import org.bukkit.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.persistence.*;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TheaterTest {
   private final UUID person=UUID.randomUUID();
   private Scene.Actor actor(double x,float yaw){
      return new Scene.Actor(person,"Alex",x,-2.25,4.2,yaw,5,.3f,0xabcdef,0xb00814,0xffffff);
   }
   @Test void sceneAndMotionSurviveRestartAlongsideOldMonitorClip(@TempDir Path temp)throws Exception{
      var id=UUID.randomUUID();
      var scene=new Scene(195,30,18123,true,Map.of(Scene.key(-2,-4,6),"minecraft:oak_stairs[facing=north]",Scene.key(1,2,-1),"minecraft:air"));
      var recorder=new Footage.Recorder();
      var frame=new Lens.Frame(new byte[16384],List.of("Alex"));
      recorder.sample(id,4000,frame,10);
      var old=recorder.finish(id);
      recorder.sample(id,8000,frame,10,scene,List.of(actor(0,179)));
      var snapshot=recorder.snapshot(id);
      recorder.sample(id,8200,frame,10,null,List.of(actor(1,-179)));
      assertEquals(1,snapshot.motion().size());
      try(var archive=new Footage(temp,s->fail(s))){
         archive.save(old,12);archive.save(recorder.finish(id),12);
      }
      try(var disk=new Footage(temp,s->fail(s))){
         var entries=disk.list(id);assertEquals(2,entries.size());
         assertTrue(entries.getFirst().spatial());assertFalse(entries.getLast().spatial());
         var replay=disk.read(entries.getFirst());
         assertEquals(scene,replay.scene());
         assertEquals(List.of(List.of(actor(0,179)),List.of(actor(1,-179))),replay.motion());
         assertNull(disk.read(entries.getLast()).scene());
         assertArrayEquals(old.frames().getFirst(),disk.read(entries.getLast()).frames().getFirst());
      }
   }
   @Test void signedOffsetsAndCameraAngles(){
      for(int i=-26;i<=26;i++){
         int k=Scene.key(i,-i,i/2);
         assertEquals(i,Scene.dx(k));assertEquals(-i,Scene.dy(k));assertEquals(i/2,Scene.dz(k));
      }
      var d=new Security.Device(UUID.randomUUID(),person,UUID.randomUUID(),-8,63,10,BlockFace.NORTH,true);
      d.pan=45;d.tilt=30;
      var eye=Scene.eye(d,null,180,0);
      assertEquals(10.14,eye.getZ(),.00001);assertEquals(63.5,eye.getY());
      assertEquals(180,eye.getYaw());assertEquals(0,eye.getPitch());
   }
   @Test void interpolationWrapsAtNorthAndSkipsTeleports(){
      var a=actor(0,179);
      var half=a.blend(actor(1,-179),.5);
      assertEquals(.5,half.x());assertEquals(180,half.yaw());
      assertSame(a,a.blend(actor(7,-179),.5));assertSame(a,a.blend(null,.5));
      assertThrows(IllegalArgumentException.class,()->actor(40,0));
   }
   @Test void controlsStayWithinTheRecording(){
      var c=new Theater.Cursor(75);
      c.control("forward");assertEquals(25,c.frame());
      c.advance();assertEquals(.25,c.fraction());
      c.control("pause");c.advance();assertEquals(101,c.tick);
      c.control("back");c.control("back");assertEquals(0,c.tick);
      for(int i=0;i<5;i++)c.control("forward");
      assertEquals(74,c.frame());c.control("play");assertEquals(0,c.tick);
      for(int i=0;i<300;i++)c.advance();
      assertTrue(c.paused);assertEquals(74,c.frame());
      c.control("restart");assertFalse(c.paused);assertEquals(0,c.tick);
   }
   @Test void returnTicketKeepsLocationAndFlight(){
      var r=new Theater.Return(person,-142.78,62.125,-.345,-32.4f,45.9f,GameMode.CREATIVE,true,true,0);
      assertEquals(r,Theater.Return.decode(r.encode()));
   }
   @Test void remoteFeedIsLockedAndReturnsOnSneakOrRestart(){session(false);}
   @Test void recordedBlocksAndMovingActorsArePrivateToOneViewer(){session(true);}
   private void session(boolean playback){
      var plugin=mock(MinetopiaPlugin.class);
      when(plugin.getName()).thenReturn("Minetopia");
      when(plugin.cuffs()).thenReturn(mock(Cuffs.class));
      var w=mock(World.class);var worldId=UUID.randomUUID();when(w.getUID()).thenReturn(worldId);
      var pc=new Security.Device(UUID.randomUUID(),person,worldId,0,64,0,BlockFace.EAST,false);
      var cam=new Security.Device(UUID.randomUUID(),person,worldId,99,68,122,BlockFace.NORTH,true);
      var home=new Location(w,1.3,64,.55,32,14);
      var location=new AtomicReference<>(home);
      var mode=new AtomicReference<>(GameMode.ADVENTURE);
      var p=mock(Player.class);when(p.getUniqueId()).thenReturn(person);
      when(p.isOnline()).thenReturn(true);when(p.getWorld()).thenReturn(w);
      when(p.getGameMode()).thenAnswer(call->mode.get());
      doAnswer(call->{mode.set(call.getArgument(0));return null;}).when(p).setGameMode(any());
      when(p.getLocation()).thenAnswer(call->location.get().clone());
      when(p.teleport(any(Location.class),any())).thenAnswer(call->{location.set(call.getArgument(0));return true;});
      var data=mock(PersistentDataContainer.class);when(p.getPersistentDataContainer()).thenReturn(data);
      var ticket=new AtomicReference<String>();
      doAnswer(call->{ticket.set(call.getArgument(2));return null;}).when(data).set(any(),eq(PersistentDataType.STRING),anyString());
      when(data.get(any(),eq(PersistentDataType.STRING))).thenAnswer(call->ticket.get());
      doAnswer(call->{ticket.set(null);return null;}).when(data).remove(any());
      var mount=mock(ItemDisplay.class);when(mount.isValid()).thenReturn(true);
      when(w.spawn(any(Location.class),eq(ItemDisplay.class),any())).thenReturn(mount);
      when(p.spigot()).thenReturn(mock(Player.Spigot.class));
      var target=new AtomicReference<Entity>();
      doAnswer(call->{target.set(call.getArgument(0));return null;}).when(p).setSpectatorTarget(nullable(Entity.class));
      when(p.getSpectatorTarget()).thenAnswer(call->target.get());
      var manager=mock(PluginManager.class);var bar=mock(BossBar.class);
      var bystander=mock(Player.class);when(bystander.isVisibleByDefault()).thenReturn(true);
      when(p.canSee((Entity)bystander)).thenReturn(true);
      when(w.getNearbyEntities(any(Location.class),anyDouble(),anyDouble(),anyDouble())).thenReturn(List.of(bystander));
      var saved=mock(org.bukkit.block.data.BlockData.class);var real=mock(org.bukkit.block.data.BlockData.class);
      var block=mock(org.bukkit.block.Block.class);
      var pos=new Location(w,99,66,119);
      when(w.isChunkLoaded(anyInt(),anyInt())).thenReturn(true);
      when(w.getMaxHeight()).thenReturn(320);when(w.getMinHeight()).thenReturn(-64);
      when(w.getBlockAt(99,66,119)).thenReturn(block);when(w.getBlockAt(pos)).thenReturn(block);
      when(block.getType()).thenReturn(Material.STONE);when(block.getLocation()).thenReturn(pos);when(block.getBlockData()).thenReturn(real);
      var scene=new Scene(180,15,14000,true,Map.of(Scene.key(0,-2,-3),"minecraft:dirt"));
      var rec=new Footage.Recorder();
      for(int i=0;i<3;i++)rec.sample(cam.id,3000+i*200,new Lens.Frame(new byte[16384],List.of("Alex")),10,scene,List.of(actor(i,45)));
      var body=mock(ArmorStand.class);when(body.getEquipment()).thenReturn(mock(org.bukkit.inventory.EntityEquipment.class));
      when(body.teleport(any(Location.class))).thenReturn(true);
      when(w.spawn(any(Location.class),eq(ArmorStand.class),any())).thenAnswer(call->{
         call.<java.util.function.Consumer<ArmorStand>>getArgument(2).accept(body);return body;
      });
      var skull=mock(org.bukkit.inventory.meta.SkullMeta.class);var armor=mock(org.bukkit.inventory.meta.LeatherArmorMeta.class);
      try(var bukkit=mockStatic(Bukkit.class);
          var items=mockConstruction(org.bukkit.inventory.ItemStack.class,(item,context)->{
             when(item.getItemMeta()).thenReturn(context.arguments().getFirst()==Material.PLAYER_HEAD?skull:armor);
          })){
         bukkit.when(()->Bukkit.createBlockData("minecraft:dirt")).thenReturn(saved);
         bukkit.when(Bukkit::getPluginManager).thenReturn(manager);
         bukkit.when(()->Bukkit.getWorld(worldId)).thenReturn(w);
         bukkit.when(()->Bukkit.createBossBar(anyString(),any(BarColor.class),any(BarStyle.class))).thenReturn(bar);
         var theater=new Theater(plugin);
         theater.start(p,pc,cam,playback?rec.finish(cam.id):null,ZoneOffset.UTC);
         assertTrue(theater.viewing(p));assertEquals(GameMode.SPECTATOR,mode.get());
         assertNotNull(ticket.get());assertEquals(99,location.get().getBlockX());
         for(int i=0;i<12;i++)theater.tick(d->true);
         verify(p).showEntity(plugin,mount);verify(p).setSpectatorTarget(mount);
         var event=new PlayerTeleportEvent(p,location.get(),home,PlayerTeleportEvent.TeleportCause.SPECTATE);
         theater.teleport(event);assertTrue(event.isCancelled());
         if(playback){
            verify(body).setVisibleByDefault(false);
            verify(p).showEntity(plugin,body);
            verify(body,times(2)).teleport(any(Location.class));
            verify(p).hidePlayer(plugin,bystander);
            verify(p).sendBlockChange(pos,saved);
            verify(bystander,never()).showEntity(any(),any());
            verify(bystander,never()).sendBlockChange(any(),any(org.bukkit.block.data.BlockData.class));
            verify(block,never()).setBlockData(any());
         }
         var persisted=ticket.get();
         theater.sneak(new PlayerToggleSneakEvent(p,true));
         assertFalse(theater.viewing(p));assertEquals(home,location.get());assertNull(ticket.get());
         assertEquals(GameMode.ADVENTURE,mode.get());verify(mount).remove();
         if(playback){
            verify(p).sendBlockChange(pos,real);verify(p).showPlayer(plugin,bystander);verify(body).remove();
         }
         ticket.set(persisted);location.set(cam.center(w));mode.set(GameMode.SPECTATOR);
         new Theater(plugin).recover(p);
         assertEquals(GameMode.ADVENTURE,mode.get());assertEquals(home,location.get());assertNull(ticket.get());
         verify(p,times(2)).saveData();
      }
   }
}
