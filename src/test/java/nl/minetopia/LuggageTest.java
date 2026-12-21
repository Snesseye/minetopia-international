package nl.minetopia;
import java.util.concurrent.atomic.AtomicInteger;
import org.bukkit.Material;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.*;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class LuggageTest {
   ItemStack stack(int count) {
      var item=mock(ItemStack.class);
      var n=new AtomicInteger(count);
      when(item.getType()).thenReturn(Material.APPLE);
      when(item.getAmount()).thenAnswer(c->n.get());
      doAnswer(c->{ n.set(c.getArgument(0));return null; }).when(item).setAmount(anyInt());
      when(item.getMaxStackSize()).thenReturn(64);
      when(item.clone()).thenAnswer(c->stack(n.get()));
      when(item.isSimilar(any(ItemStack.class))).thenReturn(true);
      return item;
   }
   @Test void movesItemsWithoutDuplication() {
      var player=new ItemStack[]{stack(17),null};
      var suitcase=new ItemStack[]{stack(60),null};
      assertTrue(Luggage.transfer(player,suitcase,0,17));
      assertNull(player[0]);
      assertEquals(64,suitcase[0].getAmount());
      assertEquals(13,suitcase[1].getAmount());
      assertTrue(Luggage.transfer(suitcase,player,1,1));
      assertEquals(12,suitcase[1].getAmount());
      assertEquals(1,player[0].getAmount());
   }
   @Test void fullCaseAndPartialCapacity() {
      var player=new ItemStack[]{stack(9)};
      var suitcase=new ItemStack[]{stack(63)};
      assertTrue(Luggage.transfer(player,suitcase,0,9));
      assertEquals(8,player[0].getAmount());
      assertFalse(Luggage.transfer(player,suitcase,0,8));
      assertEquals(8,player[0].getAmount());
      assertEquals(64,suitcase[0].getAmount());
   }
   @Test void openViewRequiresPhysicalCaseAndSameViewer() {
      var plugin=mock(MinetopiaPlugin.class);
      var service=new Luggage(plugin);
      var world=mock(org.bukkit.World.class);
      var p=mock(org.bukkit.entity.Player.class);
      var inv=mock(PlayerInventory.class);
      var item=mock(ItemStack.class);
      var meta=mock(ItemMeta.class);
      var tags=mock(PersistentDataContainer.class);
      when(p.getUniqueId()).thenReturn(java.util.UUID.randomUUID());
      when(p.getWorld()).thenReturn(world);
      when(p.getInventory()).thenReturn(inv);
      when(inv.getItem(0)).thenReturn(item);
      when(plugin.active(world)).thenReturn(true);
      when(plugin.getConfig()).thenReturn(new org.bukkit.configuration.file.YamlConfiguration());
      when(item.getType()).thenReturn(Material.BROWN_SHULKER_BOX);
      when(item.getAmount()).thenReturn(1);
      when(item.hasItemMeta()).thenReturn(true);
      when(item.getItemMeta()).thenReturn(meta);
      when(meta.getPersistentDataContainer()).thenReturn(tags);
      when(tags.getOrDefault(Gear.key("gear"),PersistentDataType.STRING,"")).thenReturn("suitcase");
      when(tags.getOrDefault(Gear.key("serial"),PersistentDataType.STRING,"")).thenReturn("first");
      try(var b=mockStatic(org.bukkit.Bukkit.class)) {
         var view=new Luggage.View(p,0,"first",null,"Suitcase");
         assertTrue(service.usable(p,view));
         when(inv.getItem(0)).thenReturn(null);
         assertFalse(service.usable(p,view));
         when(inv.getItem(0)).thenReturn(item);
         when(tags.getOrDefault(Gear.key("serial"),PersistentDataType.STRING,"")).thenReturn("second");
         assertFalse(service.usable(p,view));
         assertFalse(service.usable(mock(org.bukkit.entity.Player.class),view));
      }
   }

   @Test void trashOnlyDeletesExplicitDeposits() {
      var plugin=mock(MinetopiaPlugin.class);
      var service=new Luggage(plugin);
      var w=mock(org.bukkit.World.class);
      var p=mock(org.bukkit.entity.Player.class);
      var loc=new org.bukkit.Location(w,0,10,0);
      var block=mock(org.bukkit.block.Block.class);
      var inv=mock(Inventory.class);
      var view=mock(InventoryView.class);
      var event=mock(org.bukkit.event.inventory.InventoryClickEvent.class);
      when(w.getBlockAt(any(org.bukkit.Location.class))).thenReturn(block);
      when(block.getType()).thenReturn(Material.DROPPER);
      when(p.getUniqueId()).thenReturn(java.util.UUID.randomUUID());
      when(p.getWorld()).thenReturn(w);
      when(p.getLocation()).thenReturn(loc);
      when(plugin.active(w)).thenReturn(true);
      when(plugin.getConfig()).thenReturn(new org.bukkit.configuration.file.YamlConfiguration());
      when(view.getTopInventory()).thenReturn(inv);
      when(inv.getSize()).thenReturn(27);
      when(event.getView()).thenReturn(view);
      when(event.getWhoClicked()).thenReturn(p);
      when(event.getClick()).thenReturn(org.bukkit.event.inventory.ClickType.LEFT);
      when(event.getRawSlot()).thenReturn(31);
      try(var b=mockStatic(org.bukkit.Bukkit.class)) {
         b.when(()->org.bukkit.Bukkit.createInventory(any(InventoryHolder.class),eq(27),anyString())).thenReturn(inv);
         var trash=new Luggage.View(p,-1,"",loc,"Trash");
         when(inv.getHolder()).thenReturn(trash);
         service.click(event);
         verify(event,never()).setCurrentItem(null);
         when(event.isShiftClick()).thenReturn(true);
         service.click(event);
         verify(event).setCurrentItem(null);
         when(event.getRawSlot()).thenReturn(7);
         ItemStack apple=stack(1);
         when(event.getCursor()).thenReturn(apple);
         service.click(event);
         verify(view).setCursor(null);
         var cash=mock(nl.minetopia.bank.Cash.class);
         var profile=new nl.minetopia.model.Profile(p.getUniqueId(),"Alex",40);
         when(plugin.profile(p)).thenReturn(profile);
         when(plugin.cash()).thenReturn(cash);
         var notes=stack(2);
         when(notes.hasItemMeta()).thenReturn(true);
         when(notes.getType()).thenReturn(Material.IRON_BLOCK);
         when(cash.values()).thenReturn(java.util.Map.of(Material.IRON_BLOCK,100L));
         when(cash.matches(notes,Material.IRON_BLOCK)).thenReturn(true);
         when(event.getCursor()).thenReturn(notes);
         service.click(event);
         assertEquals(-200,profile.netCashIssued);
         assertEquals(0,profile.balance);
      }
   }
   @Test void ordinaryShulkerIsNotACase() {
      var item=mock(ItemStack.class);
      when(item.getType()).thenReturn(Material.BROWN_SHULKER_BOX);
      when(item.getAmount()).thenReturn(1);
      assertFalse(Luggage.caseItem(item));
      var meta=mock(ItemMeta.class);
      var tags=mock(PersistentDataContainer.class);
      when(item.hasItemMeta()).thenReturn(true);
      when(item.getItemMeta()).thenReturn(meta);
      when(meta.getPersistentDataContainer()).thenReturn(tags);
      when(tags.getOrDefault(Gear.key("gear"),PersistentDataType.STRING,"")).thenReturn("suitcase");
      assertTrue(Luggage.caseItem(item));
   }
}
