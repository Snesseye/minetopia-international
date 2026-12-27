package nl.minetopia.bank;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import nl.minetopia.MinetopiaPlugin;
import nl.minetopia.model.Profile;
import nl.minetopia.storage.AtomicFiles;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class CashJournal {
   private final MinetopiaPlugin plugin;
   private final Path directory;

   public CashJournal(MinetopiaPlugin plugin) {
      this.plugin = plugin;
      this.directory = plugin.getDataFolder().toPath().resolve("transactions");
   }

   private Path path(UUID id) {
      return this.directory.resolve(id + ".yml");
   }

   public boolean pending(UUID id) {
      return Files.exists(this.path(id));
   }

   public void begin(Player p, long balance, long cash, ItemStack[] contents) {
      if (this.pending(p.getUniqueId())) {
         throw new IllegalStateException("This account has a pending cash exchange; reconnect to recover it.");
      } else {
         YamlConfiguration y = new YamlConfiguration();
         plugin.store().prepare(y,"bank",plugin.store().profiles.get(p.getUniqueId()),balance);
         y.set("balance", balance);
         y.set("net-cash-issued",cash);
         y.set("size", contents.length);

         for (int i = 0; i < contents.length; i++) {
            if (contents[i] != null) {
               y.set("inventory." + i, contents[i]);
            }
         }

         try {
            AtomicFiles.write(this.path(p.getUniqueId()), y.saveToString());
         } catch (Exception var7) {
            throw new IllegalStateException("Could not prepare cash exchange. Nothing was changed.", var7);
         }
         try{plugin.store().apply(y,"bank",p.getUniqueId());}
         catch(nl.minetopia.integration.Accounts.Refused ex){complete(p.getUniqueId());throw ex;}
         catch(RuntimeException failure){
            p.kickPlayer("Cash exchange pending. Contact staff before changing your balance.");
            throw failure;
         }
      }
   }

   public void complete(UUID id) {
      try {
         Files.delete(this.path(id));
      } catch (Exception var3) {
         throw new IllegalStateException("Cash exchange is awaiting recovery.", var3);
      }
   }

   public void recover(Player player) {
      if (this.pending(player.getUniqueId())) {
         try {
            YamlConfiguration y = new YamlConfiguration();
            y.load(this.path(player.getUniqueId()).toFile());
            int size = y.getInt("size");
            long balance = y.getLong("balance", -1L);
            if (size == player.getInventory().getStorageContents().length && balance >= 0L && (y.contains("bank-before") || balance <= this.plugin.maximumBalance())) {
               ItemStack[] after = new ItemStack[size];

               for (int i = 0; i < size; i++) {
                  after[i] = y.getItemStack("inventory." + i);
               }

               Profile profile = this.plugin.store().profile(player.getUniqueId(), player.getName());
               profile.netCashIssued=y.getLong("net-cash-issued",profile.netCashIssued);
               plugin.store().apply(y,"bank",profile.id);
               profile.balance = balance;
               plugin.store().refreshBalance(profile);
               this.plugin.store().saveProfile(profile);
               player.getInventory().setStorageContents(after);
               player.saveData();
               this.complete(player.getUniqueId());
               this.plugin.getLogger().info("Recovered pending cash exchange for " + player.getUniqueId());
               this.plugin.tell(player, "&aYour pending cash exchange has been recovered.");
            } else {
               throw new IllegalStateException("Invalid transaction journal");
            }
         } catch (Exception var8) {
            throw new IllegalStateException("Pending cash exchange could not be recovered; account locked until storage is repaired.", var8);
         }
      }
   }
}
