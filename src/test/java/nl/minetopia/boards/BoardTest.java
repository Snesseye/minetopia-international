package nl.minetopia.boards;

import java.util.*;
import java.net.*;
import java.io.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import org.bukkit.block.BlockFace;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static nl.minetopia.boards.Wall.*;

import static org.mockito.Mockito.*;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.map.MapView;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapCanvas;
import java.nio.file.Files;
import nl.minetopia.MinetopiaPlugin;
class BoardTest {
   @Test void failedReplacementKeepsOriginalBoardOnDiskAndRebindsItsPixels(@org.junit.jupiter.api.io.TempDir java.nio.file.Path temp)throws Exception{
      var plugin=mock(MinetopiaPlugin.class);
      when(plugin.getDataFolder()).thenReturn(temp.toFile());
      var service=new Boards(plugin);
      var p=mock(Player.class);
      var w=mock(World.class);when(p.getWorld()).thenReturn(w);
      var wall=new Wall(world,BlockFace.NORTH,5,60,8,1,1);
      var old=new Board(UUID.randomUUID(),wall,new int[]{73},new byte[1][16384]);
      old.pixels()[0][0]=42;
      var file=Files.createDirectories(temp.resolve("boards")).resolve(old.id()+".mtboard");
      Files.writeString(file,old.encode());
      var map=mock(MapView.class);
      when(map.getId()).thenReturn(73);
      var tile=new java.util.concurrent.atomic.AtomicReference<MapRenderer>();
      doAnswer(call->{tile.set(call.getArgument(0));return null;}).when(map).addRenderer(any());
      when(w.getNearbyEntities(any(org.bukkit.Location.class),anyDouble(),anyDouble(),anyDouble(),any())).thenThrow(new IllegalArgumentException("Frame unavailable"));
      try(var api=mockStatic(Bukkit.class)){
         api.when(()->Bukkit.getMap(73)).thenReturn(map);
         assertThrows(IllegalArgumentException.class,()->service.publish(p,wall,old,new byte[1][16384]));
         assertArrayEquals(old.pixels()[0],Board.decode(Files.readString(file)).pixels()[0]);
         var canvas=mock(MapCanvas.class);
         tile.get().render(map,canvas,p);
         verify(canvas).setPixel(0,0,(byte)42);
         service.shutdown();
      }
   }
   UUID world=UUID.randomUUID();
   @Test void wallImageIsUprightAndReadableOnFourSides(){
      for(var f:List.of(BlockFace.NORTH,BlockFace.SOUTH,BlockFace.EAST,BlockFace.WEST)){
         Corner left=new Corner(world,f,10,30,0);
         Corner right=new Corner(world,f,10+2*f.getModZ(),29,-2*f.getModX());
         var wall=Wall.between(left,right);
         assertEquals(wall,Wall.between(right,left));
         assertEquals(3,wall.width());assertEquals(2,wall.height());
         assertEquals(left,wall.tile(0));assertEquals(right,wall.tile(5));
         assertEquals(29,wall.tile(3).y());assertEquals(30,wall.tile(2).y());
         assertTrue(wall.contains(right.x(),right.y(),right.z()));
         assertFalse(wall.contains(right.x(),28,right.z()));
      }
   }
   @Test void requireOneFlatSurface(){
      var a=new Corner(world,BlockFace.SOUTH,1,1,1);
      assertThrows(IllegalArgumentException.class,()->Wall.between(a,new Corner(world,BlockFace.NORTH,1,1,1)));
      assertThrows(IllegalArgumentException.class,()->Wall.between(a,new Corner(world,BlockFace.SOUTH,2,2,2)));
      assertEquals(1,Wall.between(a,a).size());
   }
   @Test void fitCentresWithoutCroppingAndTilesInOrder() throws Exception {
      var in=new BufferedImage(4,4,BufferedImage.TYPE_INT_RGB);
      for(int y=0;y<4;y++)for(int x=0;x<4;x++)in.setRGB(x,y,x<2?0xff1111:0x11ff11);
      var out=new ByteArrayOutputStream();
      ImageIO.write(in,"png",out);
      var wall=new Wall(world,BlockFace.NORTH,0,50,0,2,1);
      var tiles=Poster.render(out.toByteArray(),wall);
      assertEquals(2,tiles.length);
      assertNotEquals(tiles[0][85],tiles[1][32]);
      assertEquals(tiles[0][10],tiles[1][110]);
      assertNotEquals(tiles[0][63],tiles[0][64]);
      assertNotEquals(tiles[1][63],tiles[1][64]);
      assertThrows(IOException.class,()->Poster.render(new byte[]{1,2},wall));
   }
   @Test void wideWebpBoardHasNoConfiguredFrameOrSideLimit() throws Exception {
      var a=new Corner(world,BlockFace.SOUTH,-64,70,2);
      var b=new Corner(world,BlockFace.SOUTH,64,69,2);
      var wall=Wall.between(a,b);
      assertEquals(258,wall.size());
      byte[] red=Base64.getDecoder().decode("UklGRjwAAABXRUJQVlA4IDAAAADQAQCdASoQAAgAAgA0JaACdLoB+AADsAD+8Oj3/yC5YXXI1/8gP+QH/ID/+PIAAAA=");
      var pixels=Poster.render(red,wall);
      assertEquals(wall.size(),pixels.length);
      assertNotEquals(pixels[0][64],pixels[64][64]);
      assertEquals(pixels[64][64],pixels[193][64]);
      var board=new Board(UUID.randomUUID(),wall,new int[wall.size()],pixels);
      var stored=Board.decode(board.encode());
      assertEquals(wall,stored.wall());
      assertArrayEquals(pixels[193],stored.pixels()[193]);
   }
   @Test void multiTickBoardReplacementWaitsForEveryTile(@org.junit.jupiter.api.io.TempDir java.nio.file.Path temp)throws Exception{
      var plugin=mock(MinetopiaPlugin.class);
      when(plugin.getDataFolder()).thenReturn(temp.toFile());
      var service=new Boards(plugin);
      var p=mock(Player.class);var w=mock(World.class);
      when(p.getWorld()).thenReturn(w);
      when(p.isOnline()).thenReturn(true);
      when(p.hasPermission("minetopia.staff")).thenReturn(true);
      when(plugin.active(w)).thenReturn(true);
      when(w.isChunkLoaded(anyInt(),anyInt())).thenReturn(true);
      var wall=new Wall(world,BlockFace.NORTH,5,60,8,66,2);
      var old=new Board(UUID.randomUUID(),wall,new int[wall.size()],new byte[wall.size()][16384]);
      var file=Files.createDirectories(temp.resolve("boards")).resolve(old.id()+".mtboard");
      var map=mock(MapView.class);
      var frame=mock(org.bukkit.entity.ItemFrame.class);
      var data=mock(org.bukkit.persistence.PersistentDataContainer.class);
      when(frame.getPersistentDataContainer()).thenReturn(data);
      when(data.get(nl.minetopia.Gear.key("poster"),org.bukkit.persistence.PersistentDataType.STRING)).thenReturn(old.id().toString());
      var stack=mock(org.bukkit.inventory.ItemStack.class);
      var meta=mock(org.bukkit.inventory.meta.MapMeta.class);
      when(frame.getItem()).thenReturn(stack);when(stack.getItemMeta()).thenReturn(meta);
      when(meta.hasMapView()).thenReturn(true);when(meta.getMapView()).thenReturn(map);
      when(frame.getRotation()).thenReturn(org.bukkit.Rotation.NONE);
      when(w.getNearbyEntities(any(org.bukkit.Location.class),anyDouble(),anyDouble(),anyDouble(),any())).thenReturn(List.of(frame));
      var scheduler=mock(org.bukkit.scheduler.BukkitScheduler.class);
      var calls=new java.util.concurrent.LinkedBlockingQueue<Runnable>();
      doAnswer(call->{calls.add(call.getArgument(1));return null;}).when(scheduler).runTask(eq(plugin),any(Runnable.class));
      try(var api=mockStatic(Bukkit.class)){
         api.when(()->Bukkit.getMap(0)).thenReturn(map);
         api.when(Bukkit::getScheduler).thenReturn(scheduler);
         service.publish(p,wall,old,new byte[wall.size()][16384]);
         verify(map,times(12)).addRenderer(any());
         assertFalse(Files.exists(file));
         for(int i=1;i<11;i++)calls.remove().run();
         verify(map,times(wall.size())).addRenderer(any());
         var commit=calls.poll(3,java.util.concurrent.TimeUnit.SECONDS);
         assertNotNull(commit);
         commit.run();
         assertEquals(wall,Board.decode(Files.readString(file)).wall());
         service.shutdown();
      }
   }
   @Test void cacheSurvivesRestartWithoutURL()throws Exception{
      var w=new Wall(world,BlockFace.EAST,20,90,-18,2,1);
      var pixels=new byte[2][16384];
      new Random(14).nextBytes(pixels[1]);
      var b=new Board(UUID.randomUUID(),w,new int[]{100,202},pixels);
      var saved=Board.decode(b.encode());
      assertEquals(w,saved.wall());assertEquals(b.id(),saved.id());
      assertArrayEquals(b.maps(),saved.maps());
      assertArrayEquals(pixels[1],saved.pixels()[1]);
      assertThrows(IOException.class,()->Board.decode(b.encode().substring(0,40)));
   }
   @Test void publicImagePolicy() throws Exception {
      for(String uri:List.of("http://example.org/a","https://user@example.com/test","file:///tmp/photo","https://localhost/a","https://example.com:8888/a","https://127.0.0.1/x"))
         assertThrows(IllegalArgumentException.class,()->Poster.url(uri));
      assertEquals("example.org",Poster.url("https://example.org/image.jpg?size=6").getHost());
      for(String address:List.of("127.0.0.1","::1","fc00::1","169.254.169.254","10.3.4.5","172.16.0.1","192.168.0.7","100.64.10.1","224.0.0.1"))
         assertFalse(Poster.external(InetAddress.getByName(address)));
      assertTrue(Poster.external(InetAddress.getByName("1.1.1.1")));
   }
}
