package nl.minetopia.ui;
import java.util.UUID;
import java.util.logging.Logger;
import nl.minetopia.*;
import nl.minetopia.bank.Bank;
import nl.minetopia.model.Profile;
import nl.minetopia.storage.Store;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.junit.jupiter.api.*;
import org.mockito.MockedStatic;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class PaymentsTest {
   MinetopiaPlugin plugin;
   Player seller, buyer;
   UUID merchantId=UUID.randomUUID(), id=UUID.randomUUID();
   Profile from=new Profile(id,"Customer",40), to=new Profile(merchantId,"Seller",40);
   World w;
   Location terminal;
   Block block;
   PlayerInventory inventory;
   Store store;
   MockedStatic<Bukkit> server;
   Payments payments;
   nl.minetopia.model.Plot shop=new nl.minetopia.model.Plot("shop",null);
   @BeforeEach void setup() {
      server=mockStatic(Bukkit.class);
      plugin=mock(MinetopiaPlugin.class);
      seller=mock(Player.class); buyer=mock(Player.class);
      inventory=mock(PlayerInventory.class);
      w=mock(World.class);
      block=mock(Block.class);
      terminal=new Location(w,0,0,0);
      when(w.getBlockAt(any(Location.class))).thenReturn(block);
      when(block.getType()).thenReturn(Material.PURPUR_STAIRS);
      when(plugin.active(w)).thenReturn(true);
      when(plugin.getConfig()).thenReturn(new YamlConfiguration());
      when(plugin.maximumBalance()).thenReturn(1000L);
      when(plugin.bank()).thenReturn(mock(Bank.class));
      when(plugin.getLogger()).thenReturn(Logger.getAnonymousLogger());
      store=mock(Store.class);
      when(plugin.store()).thenReturn(store);
      when(plugin.profile(buyer)).thenReturn(from);
      when(plugin.profile(seller)).thenReturn(to);
      when(seller.getUniqueId()).thenReturn(merchantId);
      when(buyer.getUniqueId()).thenReturn(id);
      when(seller.getName()).thenReturn("Seller");
      when(buyer.getName()).thenReturn("Customer");
      when(seller.isOnline()).thenReturn(true);
      when(buyer.isOnline()).thenReturn(true);
      when(seller.getWorld()).thenReturn(w);
      when(buyer.getWorld()).thenReturn(w);
      when(seller.getLocation()).thenReturn(new Location(w,1,1,1));
      when(buyer.getLocation()).thenReturn(new Location(w,10.5,.5,.5));
      when(buyer.spigot()).thenReturn(mock(Player.Spigot.class));
      when(seller.canSee(buyer)).thenReturn(true);
      when(buyer.getInventory()).thenReturn(inventory);
      when(inventory.contains(Material.LIME_DYE)).thenReturn(true);
      when(inventory.getItemInOffHand()).thenReturn(new ItemStack(Material.AIR));
      server.when(()->Bukkit.getPlayer(id)).thenReturn(buyer);
      server.when(()->Bukkit.getPlayer(merchantId)).thenReturn(seller);
      var plots=mock(nl.minetopia.plot.Plots.class);
      when(plugin.plots()).thenReturn(plots);
      when(plots.at(terminal)).thenReturn(shop);
      shop.owners.add(merchantId);
      payments=new Payments(plugin);
   }
   @AfterEach void close(){ server.close(); }
   void send(){ payments.request(seller,terminal,id,47); }
   void confirm(){ payments.answer(buyer,new String[]{"confirm","sELLeR"}); }

   @Test void explicitConsentAndSingleCharge() {
      send();
      verifyNoInteractions(store);
      assertThrows(IllegalArgumentException.class,this::send);
      assertThrows(IllegalArgumentException.class,()->payments.answer(buyer,new String[]{"confirm","invalid-id"}));
      assertThrows(IllegalArgumentException.class,()->payments.answer(seller,new String[]{"confirm","sELLeR"}));
      confirm();
      assertThrows(IllegalArgumentException.class,this::confirm);
      verify(store,times(1)).transfer(from,to,47,1000);
   }
   @Test void nameCompletionAndStaleClickGuard(){
      send();
      assertEquals(java.util.List.of("Seller"),payments.awaiting(buyer));
      assertThrows(IllegalArgumentException.class,()->payments.answer(buyer,new String[]{"confirm"}));
      assertThrows(IllegalArgumentException.class,()->payments.answer(buyer,new String[]{"confirm","Sell"}));
      assertThrows(IllegalArgumentException.class,()->payments.answer(buyer,new String[]{"confirm","Seller","old"}));
      verifyNoInteractions(store);
      confirm();
      assertTrue(payments.awaiting(buyer).isEmpty());
   }
   @Test void decline() {
      send();
      payments.answer(buyer,new String[]{"decline","Seller"});
      assertThrows(IllegalArgumentException.class,this::confirm);
      verifyNoInteractions(store);
   }
   @Test void requiresValidTerminal() {
      send();

      when(block.getType()).thenReturn(Material.STONE);
      confirm();
      verifyNoInteractions(store);
   }
   @Test void ordinaryCustomerCanPayMemberWithoutKeyOrPass(){
      shop.owners.clear();shop.members.add(merchantId);
      when(inventory.contains(Material.LIME_DYE)).thenReturn(false);
      send();confirm();verify(store).transfer(from,to,47,1000);
   }
   @Test void revokingShopAccessCancelsPendingCharge(){
      send();shop.owners.clear();confirm();verifyNoInteractions(store);
   }
   @Test void noPublicOrStaffOverrideForCollectingPayments(){
      shop.owners.clear();when(seller.isOp()).thenReturn(true);
      assertThrows(IllegalArgumentException.class,this::send);
      when(plugin.plots().at(terminal)).thenReturn(null);
      assertThrows(IllegalArgumentException.class,this::send);
      verifyNoInteractions(store);
   }
   @Test void rechecksRadius() {
      send();
      when(buyer.getLocation()).thenReturn(new Location(w,10.51,.5,.5));
      confirm();
      verifyNoInteractions(store);
      assertFalse(payments.nearby(seller,buyer,terminal));
      assertFalse(payments.nearby(seller,seller,terminal));
   }
   @Test void bankPassChecksOnlyOwnBalanceOnPunch() {
      var pass=mock(ItemStack.class);
      when(pass.getType()).thenReturn(Material.LIME_DYE);
      when(inventory.getItemInMainHand()).thenReturn(pass);
      var click=mock(org.bukkit.event.player.PlayerInteractEvent.class);
      when(click.getHand()).thenReturn(EquipmentSlot.HAND);
      when(click.getAction()).thenReturn(org.bukkit.event.block.Action.LEFT_CLICK_AIR);
      when(click.getPlayer()).thenReturn(buyer);
      from.balance=375;
      payments.punch(click);
      verify(plugin).tell(eq(buyer),contains("$375"));
      verify(click).setCancelled(true);
      verifyNoInteractions(store);
   }
   @Test void disconnectClearsRequest() {
      send();
      var quit=mock(org.bukkit.event.player.PlayerQuitEvent.class);
      when(quit.getPlayer()).thenReturn(seller);
      payments.quit(quit);
      assertThrows(IllegalArgumentException.class,this::confirm);
      verifyNoInteractions(store);
   }
}
