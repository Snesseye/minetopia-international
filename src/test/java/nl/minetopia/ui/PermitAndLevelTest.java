package nl.minetopia.ui;

import java.time.*;
import java.util.*;
import nl.minetopia.*;
import nl.minetopia.model.*;
import nl.minetopia.storage.Store;
import org.bukkit.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerEditBookEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.*;
import org.bukkit.persistence.*;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.bukkit.persistence.PersistentDataType.STRING;

class PermitAndLevelTest {
   private final Progression.Plan plan=new Progression.Plan(100,6,100,50);
   @Test void costAndAffordableLevels(){
      assertEquals(0,plan.price(5));assertEquals(100,plan.price(6));
      assertEquals(150,plan.price(7));assertEquals(4800,plan.price(100));
      assertEquals(0,plan.count(5,250,99,0,0));
      assertEquals(2,plan.count(5,250,250,0,0));
      assertEquals(4,plan.count(1,250,0,0,0));
      assertEquals(0,plan.count(100,250,100000000,12,12));
      assertEquals(0,plan.count(1,40,0,0,0));
      assertEquals(" &a(+2)",Hud.upgrades(2));assertEquals("",Hud.upgrades(0));
      assertThrows(IllegalArgumentException.class,()->new Progression.Plan(100,6,-1,50));
   }
   @Test void spendingCanLowerEligibility(){
      var fixed=new Progression.Plan(100,2,500,1);
      assertTrue(Progression.level(40,1200,0,0)>13);
      assertEquals(1,fixed.count(12,40,1200,0,0));
   }
   @Test void singleSaveOrRollback(){
      var p=new Profile(UUID.randomUUID(),"Alex",80);
      p.level=5;p.balance=300;
      Citizens.purchase(p,8,100,()->{assertEquals(6,p.level);assertEquals(200,p.balance);});
      assertThrows(IllegalStateException.class,()->Citizens.purchase(p,8,150,()->{throw new IllegalStateException();}));
      assertEquals(6,p.level);assertEquals(200,p.balance);
      assertThrows(IllegalArgumentException.class,()->Citizens.purchase(p,8,201,()->fail()));
      assertThrows(IllegalArgumentException.class,()->Citizens.purchase(p,6,0,()->fail()));
      assertEquals(6,p.level);assertEquals(200,p.balance);
   }
   private List<String> completed(Permits.Form form){
      var pages=new ArrayList<>(form.template());
      String[] answers={"Ramferius","Central district","Daytime only","30"};
      for(int i=0;i<4;i++)pages.set(i,pages.get(i)+answers[i]);
      return pages;
   }
   @Test void allSixBooksIncludeHolderIssuerAndInclusiveExpiry(){
      assertEquals(6,Permits.Form.values().length);
      for(var f:Permits.Form.values()){
         var fields=Permits.parse(completed(f));
         var pages=Permits.pages(f,fields,"Graydale","Alex","00000001",LocalDate.of(2026,12,27));
         assertEquals(3,pages.size());
         String text=String.join("",pages);
         for(String expected:List.of("Ramferius","Central district","Daytime only","Alex","25-01-2027",f.title,f.office(),"00000001"))
            assertTrue(text.contains(expected),expected);
         assertThrows(IllegalArgumentException.class,()->Permits.parse(f.template()));
      }
      var invalid=completed(Permits.Form.BUSINESS);
      invalid.set(3,"> 366");assertThrows(IllegalArgumentException.class,()->Permits.parse(invalid));
      invalid.set(3,"> 15");invalid.set(1,"> §aFraud");assertThrows(IllegalArgumentException.class,()->Permits.parse(invalid));
   }
   @Test void tabListWorksWithoutSidebarAndRestoresOnDeparture(@TempDir java.nio.file.Path dir){
      var plugin=mock(MinetopiaPlugin.class);
      var p=mock(Player.class);var wid=UUID.randomUUID();var id=UUID.randomUUID();var w=mock(World.class);
      when(p.getName()).thenReturn("Alex");when(p.getUniqueId()).thenReturn(id);when(p.getWorld()).thenReturn(w);
      when(w.getUID()).thenReturn(wid);when(plugin.active(w)).thenReturn(true);
      var cfg=new YamlConfiguration();cfg.set("scoreboard.enabled",false);cfg.set("scoreboard.tablist-title","City Central");
      when(plugin.getConfig()).thenReturn(cfg);
      var profile=new Profile(id,"Alex",40);profile.selectedPrefix="Inspector";
      when(plugin.profile(p)).thenReturn(profile);when(plugin.level(profile)).thenReturn(7);
      var city=new City(wid,"world","Graydale","BLUE",null);when(plugin.cityColor(city)).thenReturn("§9");
      when(p.getPlayerListName()).thenReturn("Original");when(p.getPlayerListHeader()).thenReturn("Lobby");
      try(var store=new Store(dir,40,msg->fail(msg));var bukkit=mockStatic(Bukkit.class)){
         when(plugin.store()).thenReturn(store);store.cities.put(wid,city);
         bukkit.when(Bukkit::getOnlinePlayers).thenReturn(List.of(p));
         var hud=new Hud(plugin);
         hud.update(p);
         var h=org.mockito.ArgumentCaptor.forClass(String.class);
         var f=org.mockito.ArgumentCaptor.forClass(String.class);
         var entry=org.mockito.ArgumentCaptor.forClass(String.class);
         verify(p).setPlayerListHeaderFooter(h.capture(),f.capture());verify(p).setPlayerListName(entry.capture());
         assertTrue(h.getValue().contains("Graydale")&&h.getValue().contains("City Central"));
         assertTrue(f.getValue().contains("play.example.net"));assertTrue(entry.getValue().contains("Inspector"));
         when(p.getPlayerListHeader()).thenReturn(h.getValue());when(p.getPlayerListFooter()).thenReturn(f.getValue());
         when(p.getPlayerListName()).thenReturn(entry.getValue());
         hud.restore(p);
         verify(p).setPlayerListHeaderFooter("Lobby",null);verify(p).setPlayerListName("Original");
      }
   }
   @Test void rolesAreSeparate(){
      var p=mock(Player.class);when(p.hasPermission("minetopia.police")).thenReturn(true);
      assertTrue(Permits.Form.PARKING.allows(p));assertFalse(Permits.Form.DRIVING.allows(p));
      when(p.hasPermission("minetopia.permit.licensing")).thenReturn(true);
      assertTrue(Permits.Form.BUSINESS.allows(p));assertFalse(Permits.Form.EVENT.allows(p));
      assertNotEquals(Permits.officeKey(UUID.randomUUID(),"city"),Permits.officeKey(UUID.randomUUID(),"city"));
   }
   @Test void signingChecksOfficeAgainAndReplacesTheSameBook(@TempDir java.nio.file.Path dir){
      var plugin=mock(MinetopiaPlugin.class);
      var p=mock(Player.class);var id=UUID.randomUUID();var city=UUID.randomUUID();
      var w=mock(World.class);when(w.getUID()).thenReturn(city);
      when(p.getName()).thenReturn("Alex");when(p.getWorld()).thenReturn(w);when(plugin.active(w)).thenReturn(true);
      when(p.isOnline()).thenReturn(true);when(p.getUniqueId()).thenReturn(id);
      var cfg=new YamlConfiguration();when(plugin.getConfig()).thenReturn(cfg);
      when(plugin.cuffs()).thenReturn(mock(Cuffs.class));
      var profile=new Profile(id,"Alex",40);when(plugin.profile(p)).thenReturn(profile);
      var inv=mock(PlayerInventory.class);when(p.getInventory()).thenReturn(inv);
      var draft=mock(ItemStack.class);var dm=mock(WritableBookMeta.class);var tags=mock(PersistentDataContainer.class);
      when(inv.getItem(2)).thenReturn(draft);when(draft.hasItemMeta()).thenReturn(true);
      when(draft.getType()).thenReturn(Material.WRITABLE_BOOK);when(draft.getItemMeta()).thenReturn(dm);
      when(dm.getPersistentDataContainer()).thenReturn(tags);
      String key=UUID.randomUUID()+"|"+id+"|"+city+"|DRIVING";
      when(tags.get(Gear.key("permit-form"),STRING)).thenReturn(key);
      var edit=mock(PlayerEditBookEvent.class);when(edit.getSlot()).thenReturn(2);
      when(edit.getPlayer()).thenReturn(p);when(edit.isSigning()).thenReturn(true);
      var incoming=mock(BookMeta.class);when(edit.getNewBookMeta()).thenReturn(incoming);
      when(incoming.getTitle()).thenReturn("City permit");when(incoming.getPages()).thenReturn(completed(Permits.Form.DRIVING));
      var meta=mock(BookMeta.class);var issued=mock(PersistentDataContainer.class);
      when(meta.getPersistentDataContainer()).thenReturn(issued);
      var jobs=new ArrayList<Runnable>();var scheduler=mock(BukkitScheduler.class);
      doAnswer(call->{jobs.add(call.getArgument(1));return null;}).when(scheduler).runTask(eq(plugin),any(Runnable.class));
      var desk=new Permits(plugin);
      try(var store=new Store(dir,40,msg->fail(msg));var bukkit=mockStatic(Bukkit.class);
          var books=mockConstruction(ItemStack.class,(item,context)->{
             assertEquals(Material.WRITTEN_BOOK,context.arguments().getFirst());
             when(item.getItemMeta()).thenReturn(meta);
          })){
         when(plugin.store()).thenReturn(store);store.cities.put(city,new City(city,"World","Graydale","AQUA",null));
         bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
         desk.edit(edit);assertTrue(jobs.isEmpty());
         String office=Permits.officeKey(city,"licensing");profile.permitOffices.add(office);
         desk.edit(edit);profile.permitOffices.clear();jobs.removeFirst().run();assertTrue(books.constructed().isEmpty());
         profile.permitOffices.add(office);desk.edit(edit);
         when(inv.getItem(2)).thenReturn(null);jobs.removeFirst().run();assertTrue(books.constructed().isEmpty());
         when(inv.getItem(2)).thenReturn(draft);desk.edit(edit);jobs.removeFirst().run();
         verify(meta).setAuthor("Alex");verify(meta).setGeneration(BookMeta.Generation.ORIGINAL);
         verify(issued).set(eq(Gear.key("permit-issued")),eq(STRING),startsWith(key+"|Ramferius|"));
         verify(inv).setItem(2,books.constructed().getFirst());
      }
   }
}
