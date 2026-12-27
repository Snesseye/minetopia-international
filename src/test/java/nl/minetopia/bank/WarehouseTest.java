package nl.minetopia.bank;

import java.util.concurrent.atomic.AtomicInteger;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class WarehouseTest {
   private ItemStack apples(int count) {
      var item=mock(ItemStack.class);
      var n=new AtomicInteger(count);
      when(item.getType()).thenReturn(Material.APPLE);
      when(item.getAmount()).thenAnswer(c->n.get());
      doAnswer(c->{n.set(c.getArgument(0));return null;}).when(item).setAmount(anyInt());
      when(item.getMaxStackSize()).thenReturn(64);
      when(item.clone()).thenAnswer(c->apples(n.get()));
      when(item.isSimilar(any(ItemStack.class))).thenReturn(true);
      return item;
   }
   @Test void orderMustFitBeforeCommit(){
      var order=apples(64);
      var inventory=new ItemStack[]{apples(31),apples(34)};
      assertThrows(IllegalArgumentException.class,()->Bank.planOrder(inventory,order));
      assertEquals(31,inventory[0].getAmount());
      assertEquals(34,inventory[1].getAmount());
      inventory[1]=apples(33);
      var result=Bank.planOrder(inventory,order);
      assertEquals(64,result[0].getAmount());
      assertEquals(64,result[1].getAmount());
      assertEquals(64,order.getAmount());
      assertEquals(31,inventory[0].getAmount());
   }
}
