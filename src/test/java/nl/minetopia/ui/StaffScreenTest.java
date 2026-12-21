package nl.minetopia.ui;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import nl.minetopia.*;
import org.bukkit.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StaffScreenTest {
   @Test void staffCanConfigureUnregisteredWorldAndLoseAccessImmediately() throws Exception {
      var plugin=mock(MinetopiaPlugin.class);
      var player=mock(Player.class);
      var world=mock(World.class);
      when(player.getWorld()).thenReturn(world);
      when(player.getUniqueId()).thenReturn(UUID.randomUUID());
      when(plugin.menus()).thenReturn(new Menus(plugin));
      var store = new nl.minetopia.storage.Store(java.nio.file.Path.of("."),40,message -> fail(message));
      when(plugin.store()).thenReturn(store);
      var cfg = new YamlConfiguration();
      var defaults=new YamlConfiguration();
      try(var stream=getClass().getResourceAsStream("/config.yml")) {
         defaults.load(new java.io.InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8));
      }
      cfg.setDefaults(defaults);
      when(plugin.getConfig()).thenReturn(cfg);
      var panel=new StaffMenu(plugin,new Commands(plugin));
      assertThrows(IllegalArgumentException.class,()->panel.home(player));
      when(player.hasPermission("minetopia.staff")).thenReturn(true);
      var screen=new AtomicReference<Menus.Screen>();
      try(var bukkit=mockStatic(Bukkit.class); var style=mockStatic(Style.class)) {
         bukkit.when(()->Bukkit.createInventory(any(InventoryHolder.class),anyInt(),nullable(String.class))).thenAnswer(call -> {
            screen.set(call.getArgument(0));
            return mock(Inventory.class);
         });
         panel.home(player);
         assertTrue(screen.get().allowed(player));
         assertFalse(plugin.active(world));
         screen.get().actions.get(31).accept(ClickType.LEFT);
         screen.get().actions.get(12).accept(ClickType.LEFT);
         screen.get().actions.get(11).accept(ClickType.LEFT);
         verify(plugin).changeSetting("clock.sync-world-time",false);
         when(player.hasPermission("minetopia.staff")).thenReturn(false);
         assertFalse(screen.get().allowed(player));
      } finally {store.close();}
   }
}
