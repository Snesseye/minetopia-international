package nl.minetopia.integration;

import java.util.List;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import net.milkbowl.vault.economy.EconomyResponse.ResponseType;
import nl.minetopia.MinetopiaPlugin;
import nl.minetopia.model.Profile;
import nl.minetopia.model.Progression;
import nl.minetopia.ui.Style;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.ServicePriority;

public final class VaultBridge implements Economy {
   private final MinetopiaPlugin plugin;

   VaultBridge(MinetopiaPlugin plugin) {
      this.plugin = plugin;
   }

   public static void register(MinetopiaPlugin plugin) {
      if (Bukkit.getServicesManager().getRegistration(Economy.class) != null) {
         plugin.getLogger().info("Vault already has an economy. Minetopia keeps its independent bank; no balances are imported.");
      } else {
         Bukkit.getServicesManager().register(Economy.class, new VaultBridge(plugin), plugin, ServicePriority.Normal);
         plugin.getLogger().info("Minetopia bank registered as a Vault economy (whole dollars).");
      }
   }

   private OfflinePlayer known(String name) {
      if (name == null) {
         return null;
      } else {
         Player online = Bukkit.getPlayerExact(name);
         if (online != null) {
            return online;
         } else {
            for (OfflinePlayer p : Bukkit.getOfflinePlayers()) {
               if (name.equalsIgnoreCase(p.getName())) {
                  return p;
               }
            }

            return null;
         }
      }
   }

   private Profile profile(OfflinePlayer p) {
      if (!Bukkit.isPrimaryThread()) {
         throw new IllegalStateException("Use the Vault economy on the server thread.");
      } else if (p == null) {
         throw new IllegalArgumentException("Unknown account.");
      } else if (this.plugin.bank().pending(p.getUniqueId())) {
         throw new IllegalStateException("A cash exchange is pending recovery.");
      } else {
         return this.plugin.store().profile(p.getUniqueId(), p.getName());
      }
   }

   private boolean amount(double amount) {
      return Double.isFinite(amount) && amount >= 0.0 && amount <= this.plugin.maximumBalance() && amount == Math.rint(amount);
   }

   private EconomyResponse exchange(OfflinePlayer p, double amount, boolean deposit) {
      if (!Bukkit.isPrimaryThread()) {
         return new EconomyResponse(0.0, 0.0, ResponseType.FAILURE, "Use the server thread.");
      } else if (!this.amount(amount)) {
         return new EconomyResponse(0.0, 0.0, ResponseType.FAILURE, "Only nonnegative whole dollars are supported.");
      } else {
         Profile data;
         try {
            data = this.profile(p);
         } catch (RuntimeException var10) {
            return new EconomyResponse(0.0, 0.0, ResponseType.FAILURE, var10.getMessage());
         }

         long before = data.balance;

         try {
            if (amount == 0.0) {
               return new EconomyResponse(0.0, before, ResponseType.SUCCESS, null);
            } else {
               data.balance = deposit ? Progression.credit(before, (long)amount, this.plugin.maximumBalance()) : Progression.debit(before, (long)amount);
               this.plugin.store().saveProfile(data);
               return new EconomyResponse(amount, data.balance, ResponseType.SUCCESS, null);
            }
         } catch (RuntimeException var9) {
            data.balance = before;
            return new EconomyResponse(0.0, before, ResponseType.FAILURE, var9.getMessage());
         }
      }
   }

   private EconomyResponse unsupported() {
      return new EconomyResponse(0.0, 0.0, ResponseType.NOT_IMPLEMENTED, "Use personal accounts; shared Vault banks are not supported.");
   }

   public boolean isEnabled() {
      return this.plugin.isEnabled();
   }

   public String getName() {
      return "Minetopia";
   }

   public boolean hasBankSupport() {
      return false;
   }

   public int fractionalDigits() {
      return 0;
   }

   public String format(double amount) {
      return Style.money((long)amount);
   }

   public String currencyNamePlural() {
      return "Dollars";
   }

   public String currencyNameSingular() {
      return "Dollar";
   }

   public boolean hasAccount(OfflinePlayer p) {
      return p != null && (p.isOnline() || p.hasPlayedBefore());
   }

   public double getBalance(OfflinePlayer p) {
      return this.profile(p).balance;
   }

   public boolean has(OfflinePlayer p, double amount) {
      return this.amount(amount) && this.getBalance(p) >= amount;
   }

   public EconomyResponse withdrawPlayer(OfflinePlayer p, double amount) {
      return this.exchange(p, amount, false);
   }

   public EconomyResponse depositPlayer(OfflinePlayer p, double amount) {
      return this.exchange(p, amount, true);
   }

   public boolean createPlayerAccount(OfflinePlayer p) {
      try {
         this.plugin.store().saveProfile(this.profile(p));
         return true;
      } catch (RuntimeException var3) {
         return false;
      }
   }

   public boolean hasAccount(String name) {
      return this.hasAccount(this.known(name));
   }

   public boolean hasAccount(String name, String world) {
      return this.hasAccount(this.known(name));
   }

   public boolean hasAccount(OfflinePlayer p, String world) {
      return this.hasAccount(p);
   }

   public double getBalance(String name) {
      return this.getBalance(this.known(name));
   }

   public double getBalance(String name, String world) {
      return this.getBalance(this.known(name));
   }

   public double getBalance(OfflinePlayer p, String world) {
      return this.getBalance(p);
   }

   public boolean has(String name, double amount) {
      return this.has(this.known(name), amount);
   }

   public boolean has(String name, String world, double amount) {
      return this.has(this.known(name), amount);
   }

   public boolean has(OfflinePlayer p, String world, double amount) {
      return this.has(p, amount);
   }

   public EconomyResponse withdrawPlayer(String name, double amount) {
      return this.withdrawPlayer(this.known(name), amount);
   }

   public EconomyResponse withdrawPlayer(String name, String world, double amount) {
      return this.withdrawPlayer(this.known(name), amount);
   }

   public EconomyResponse withdrawPlayer(OfflinePlayer p, String world, double amount) {
      return this.withdrawPlayer(p, amount);
   }

   public EconomyResponse depositPlayer(String name, double amount) {
      return this.depositPlayer(this.known(name), amount);
   }

   public EconomyResponse depositPlayer(String name, String world, double amount) {
      return this.depositPlayer(this.known(name), amount);
   }

   public EconomyResponse depositPlayer(OfflinePlayer p, String world, double amount) {
      return this.depositPlayer(p, amount);
   }

   public boolean createPlayerAccount(String name) {
      return this.createPlayerAccount(this.known(name));
   }

   public boolean createPlayerAccount(String name, String world) {
      return this.createPlayerAccount(this.known(name));
   }

   public boolean createPlayerAccount(OfflinePlayer p, String world) {
      return this.createPlayerAccount(p);
   }

   public EconomyResponse createBank(String name, String player) {
      return this.unsupported();
   }

   public EconomyResponse createBank(String name, OfflinePlayer player) {
      return this.unsupported();
   }

   public EconomyResponse deleteBank(String name) {
      return this.unsupported();
   }

   public EconomyResponse bankBalance(String name) {
      return this.unsupported();
   }

   public EconomyResponse bankHas(String name, double amount) {
      return this.unsupported();
   }

   public EconomyResponse bankWithdraw(String name, double amount) {
      return this.unsupported();
   }

   public EconomyResponse bankDeposit(String name, double amount) {
      return this.unsupported();
   }

   public EconomyResponse isBankOwner(String name, String player) {
      return this.unsupported();
   }

   public EconomyResponse isBankOwner(String name, OfflinePlayer player) {
      return this.unsupported();
   }

   public EconomyResponse isBankMember(String name, String player) {
      return this.unsupported();
   }

   public EconomyResponse isBankMember(String name, OfflinePlayer player) {
      return this.unsupported();
   }

   public List<String> getBanks() {
      return List.of();
   }
}
