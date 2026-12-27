package nl.minetopia.bank;

import java.util.Map;
import nl.minetopia.Gear;
import nl.minetopia.ui.Style;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CashTest {
   @Test void originIsPrintedButOnlyValueAndMaterialCanAuthorizeDeposit(){
      var key=new NamespacedKey("minetopia","cash-value");
      var material=Material.REDSTONE_BLOCK;
      var cash=new Cash(key,Map.of(material,1000L));
      var meta=mock(ItemMeta.class);
      var tag=mock(PersistentDataContainer.class);
      var note=mock(ItemStack.class);
      when(note.getType()).thenReturn(material);
      when(note.hasItemMeta()).thenReturn(true);
      when(note.clone()).thenReturn(note);
      when(note.getItemMeta()).thenReturn(meta);
      when(meta.getPersistentDataContainer()).thenReturn(tag);
      when(note.getMaxStackSize()).thenReturn(64);
      when(note.getAmount()).thenReturn(32);
      try(var style=mockStatic(Style.class);var gear=mockStatic(Gear.class)){
         style.when(()->Style.money(1000L)).thenReturn("$1,000");
         style.when(()->Style.item(material,"&a&l$1,000","&fCertified Minetopia money",
            "&7Issued by &fGraydale City Bank","&7Accepted at every city ATM")).thenReturn(note);
         gear.when(()->Gear.model(note,"note_1000")).thenReturn(note);
         var issued=cash.plan(new ItemStack[1],material,32,false,"Graydale");
         verify(tag).set(key,PersistentDataType.LONG,1000L);
         verify(note).setAmount(32);
         assertThrows(IllegalArgumentException.class,()->cash.plan(issued,material,32,true,"Valley"));
         when(tag.has(key,PersistentDataType.LONG)).thenReturn(true);
         when(tag.get(key,PersistentDataType.LONG)).thenReturn(500L);
         assertFalse(cash.matches(note,material));
         when(tag.get(key,PersistentDataType.LONG)).thenReturn(1000L);
         assertNull(cash.plan(issued,material,32,true,"Valley")[0]);
         verify(meta,never()).getLore();
      }
   }
}
