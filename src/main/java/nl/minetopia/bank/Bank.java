package nl.minetopia.bank;

import java.util.UUID;
import nl.minetopia.MinetopiaPlugin;
import nl.minetopia.model.Profile;
import nl.minetopia.model.Progression;
import nl.minetopia.ui.Style;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class Bank {
   private final MinetopiaPlugin plugin;
   private final CashJournal journal;

   public Bank(MinetopiaPlugin plugin) {
      this.plugin = plugin;
      this.journal = new CashJournal(plugin);
   }

   public boolean pending(UUID id) {
      return this.journal.pending(id) || plugin.store().transferPending(id);
   }

   public void recover(Player p) {
      this.journal.recover(p);
   }

   public void mint(Player player,Material material,int count) {
      if(pending(player.getUniqueId()))throw new IllegalArgumentException("Account awaiting recovery.");
      var profile=plugin.profile(player);
      var after=plugin.cash().plan(player.getInventory().getStorageContents(),material,count,false);
      long net=Math.addExact(profile.netCashIssued,Math.multiplyExact(plugin.cash().values().get(material),count));
      journal.begin(player,profile.balance,net,after);
      try{
         profile.netCashIssued=net;
         plugin.store().saveProfile(profile);
         player.getInventory().setStorageContents(after);
         player.saveData();
         journal.complete(player.getUniqueId());
      }catch(RuntimeException ex){player.kickPlayer("Cash issue pending. Reconnect to recover it.");throw ex;}
   }

   public void purchaseFood(Player player,ItemStack meal,long cost) {
      if(pending(player.getUniqueId()))throw new IllegalArgumentException("Account awaiting recovery.");
      if(player.getGameMode()!=GameMode.SURVIVAL && player.getGameMode()!=GameMode.ADVENTURE)
         throw new IllegalArgumentException("Use survival or adventure mode to order food.");
      var profile=plugin.profile(player);
      long next=Progression.debit(profile.balance,cost);
      var after=Cash.copy(player.getInventory().getStorageContents());
      if(!nl.minetopia.Luggage.transfer(new ItemStack[]{meal},after,0,1))
         throw new IllegalArgumentException("Make room in your inventory first.");
      journal.begin(player,next,profile.netCashIssued,after);
      try{
         profile.balance=next;
         plugin.store().saveProfile(profile);
         player.getInventory().setStorageContents(after);
         player.saveData();
         journal.complete(player.getUniqueId());
      }catch(RuntimeException ex){player.kickPlayer("Order pending. Reconnect to recover your purchase.");throw ex;}
   }

   public void exchange(Player player, Material material, int count, boolean deposit) {
      if (pending(player.getUniqueId())) throw new IllegalArgumentException("Account awaiting recovery.");
      if (!this.plugin.active(player.getWorld())) {
         throw new IllegalArgumentException("Banking is only available in a city.");
      } else if (player.getGameMode() != GameMode.SURVIVAL && player.getGameMode() != GameMode.ADVENTURE) {
         throw new IllegalArgumentException("Use survival or adventure mode to exchange cash.");
      } else {
         Long unit = this.plugin.cash().values().get(material);
         if (unit != null && count >= 1 && count <= 64) {
            long amount = Math.multiplyExact(unit, count);
            Profile profile = this.plugin.profile(player);
            long oldBalance = profile.balance;
            long newBalance = deposit ? Progression.credit(oldBalance, amount, this.plugin.maximumBalance()) : Progression.debit(oldBalance, amount);
            ItemStack[] before = Cash.copy(player.getInventory().getStorageContents());
            ItemStack[] after = this.plugin.cash().plan(before, material, count, deposit);
            long net=Math.addExact(profile.netCashIssued,deposit?-amount:amount);
            this.journal.begin(player, newBalance,net, after);

            try {
               profile.balance = newBalance;
               profile.netCashIssued=net;
               this.plugin.store().saveProfile(profile);
               player.getInventory().setStorageContents(after);
               player.saveData();
               this.journal.complete(player.getUniqueId());
            } catch (RuntimeException var16) {
               player.kickPlayer("Your cash exchange needs recovery. Please reconnect; contact staff if it persists.");
               throw var16;
            }

            this.plugin.getLogger().info("BANK " + player.getUniqueId() + " " + (deposit ? "deposit" : "withdraw") + " " + amount + " balance=" + newBalance);
            this.plugin.tell(player, "&a" + (deposit ? "Deposited " : "Withdrew ") + Style.money(amount) + "&7. Balance: &f" + Style.money(newBalance));
            this.plugin.refresh(player);
         } else {
            throw new IllegalArgumentException("Invalid cash exchange.");
         }
      }
   }
}
