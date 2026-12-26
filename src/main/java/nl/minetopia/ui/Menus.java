package nl.minetopia.ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.function.Consumer;
import nl.minetopia.MinetopiaPlugin;
import nl.minetopia.model.City;
import nl.minetopia.model.Plot;
import nl.minetopia.model.Profile;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.IllegalPluginAccessException;
import org.bukkit.profile.PlayerProfile;

public final class Menus implements Listener {
   private final MinetopiaPlugin plugin;
   private final Map<UUID, Long> clicks = new HashMap<>();
   private final Set<UUID> pendingSkins = new HashSet<>();
   private final Map<UUID, PlayerProfile> skins = new LinkedHashMap<UUID, PlayerProfile>(256, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Entry<UUID, PlayerProfile> var1) {
         return this.size() > 256;
      }
   };

   public Menus(MinetopiaPlugin var1) {
      this.plugin = var1;
   }

   Menus.Screen screen(Player var1, int var2, String var3, Location var4) {
      Menus.Screen var5 = new Menus.Screen(var1, var4);
      var5.theme=MenuArt.theme(var3);
      var5.inventory = Bukkit.createInventory(var5, var2, MenuArt.title(var3,var2));
      ItemStack var6 = Style.item(Material.GRAY_STAINED_GLASS_PANE, " ");

      for (int var7 = 0; var7 < var2; var7++) {
         var5.inventory.setItem(var7, var6);
      }

      return var5;
   }

   Material pane(Player var1) {
      City var2 = this.plugin.store().cities.get(var1.getWorld().getUID());
      String var3 = var2 == null ? "AQUA" : var2.color();

      return switch (var3) {
         case "RED", "DARK_RED" -> Material.RED_STAINED_GLASS_PANE;
         case "GREEN", "DARK_GREEN" -> Material.LIME_STAINED_GLASS_PANE;
         case "YELLOW", "GOLD" -> Material.YELLOW_STAINED_GLASS_PANE;
         case "BLUE", "DARK_BLUE" -> Material.BLUE_STAINED_GLASS_PANE;
         case "LIGHT_PURPLE", "DARK_PURPLE" -> Material.PURPLE_STAINED_GLASS_PANE;
         case "WHITE", "GRAY" -> Material.WHITE_STAINED_GLASS_PANE;
         case "BLACK", "DARK_GRAY" -> Material.BLACK_STAINED_GLASS_PANE;
         default -> Material.CYAN_STAINED_GLASS_PANE;
      };
   }

   String accent(Player var1) {
      return this.plugin.cityColor(this.plugin.store().cities.get(var1.getWorld().getUID()));
   }

   void button(Menus.Screen var1, int var2, ItemStack var3, Consumer<ClickType> var4) {
      var1.inventory.setItem(var2, var3);
      var1.actions.put(var2, var4);
   }

   void show(Player var1, Menus.Screen var2) {
      MenuArt.decorate(var2);
      var1.openInventory(var2.inventory);
      var1.playSound(var1.getLocation(), Sound.UI_BUTTON_CLICK, 0.3F, 1.3F);
   }

   public boolean validAtm(Player var1, Location var2) {
      return var2 != null
         && var1.getWorld().equals(var2.getWorld())
         && var1.getLocation().distanceSquared(var2) <= 36.0
         && var2.getBlock().getType() == Material.RED_SANDSTONE_STAIRS
         && this.plugin.active(var1.getWorld());
   }

   public void bank(Player var1, Location var2) {
      if (!this.validAtm(var1, var2)) {
         throw new IllegalArgumentException("Stand near an accessible city ATM.");
      } else {
         Profile var3 = this.plugin.profile(var1);
         String var4 = this.accent(var1);
         Menus.Screen var5 = this.screen(var1, 45, "&8BANK &8/ " + var4 + "Your account", var2);

         for (int var9 : new int[]{0, 1, 7, 8, 36, 37, 43, 44}) {
            var5.inventory.setItem(var9, Style.item(this.pane(var1), " "));
         }

         var5.inventory.setItem(4, Style.item(Material.CLOCK, var4 + "&lCITY TREASURY", "&7A place for your next chapter."));
         ItemStack var10 = this.head(var1.getUniqueId(), "&f" + var1.getName(), "&7Personal current account", "&8" + var3.account());
         var5.inventory.setItem(20, var10);
         this.button(
            var5,
            22,
            Style.item(
               Material.ENDER_CHEST,
               "&a&l" + Style.money(var3.balance),
               "&7Available bank balance",
               "",
               "&fClick to deposit or withdraw",
               "&8Your cash, always within reach."
            ),
            var3x -> this.cash(var1, var2)
         );
         var5.inventory
            .setItem(
               24,
               Style.item(
                  Material.MAP,
                  "&bAccount details",
                  "&7Holder: &f" + var1.getName(),
                  "&7Account: &f" + var3.account(),
                  "&7Currency: &fDollars",
                  "&7Status: &aActive"
               )
            );
         this.button(var5, 38, plugin.payments().pass(), click -> {
            if (var1.getInventory().contains(Material.LIME_DYE)) throw new IllegalArgumentException("You already carry a bank pass.");
            if (!var1.getInventory().addItem(plugin.payments().pass()).isEmpty()) throw new IllegalArgumentException("Make space in your inventory.");
            this.plugin.tell(var1, "&aBank pass issued. &7Punch to see your balance.");
         });
         this.button(var5, 40, Style.item(Material.BARRIER, "&cClose"), var1x -> var1.closeInventory());
         this.show(var1, var5);
      }
   }

   public void cash(Player var1, Location var2) {
      if (!this.validAtm(var1, var2)) {
         throw new IllegalArgumentException("You moved away from the ATM.");
      } else {
         Menus.Screen var3 = this.screen(var1, 45, "&8BANK &8/ " + this.accent(var1) + "Cash exchange", var2);
         var3.inventory
            .setItem(
               4,
               Style.item(
                  Material.PAPER,
                  "&a&l" + Style.money(this.plugin.profile(var1).balance),
                  "&7Available balance",
                  "",
                  "&aLeft click &7→ deposit one",
                  "&cRight click &7→ withdraw one",
                  "&eHold shift &7→ exchange 64"
               )
            );
         int var4 = 19;

         for (Entry var6 : this.plugin.cash().values().entrySet()) {
            Material var7 = (Material)var6.getKey();
            long var8 = (Long)var6.getValue();
            this.button(
               var3,
               var4++,
               Style.item(
                  var7,
                  "&f&l" + Style.money(var8),
                  "&7Official treasury cash",
                  "",
                  "&aLeft click: &fdeposit " + Style.money(var8),
                  "&cRight click: &fwithdraw " + Style.money(var8),
                  "&eShift: &f64 blocks • " + Style.money(var8 * 64L)
               ),
               var4x -> {
                  boolean var5 = var4x == ClickType.LEFT || var4x == ClickType.SHIFT_LEFT;
                  this.plugin.bank().exchange(var1, var7, var4x.isShiftClick() ? 64 : 1, var5);
                  this.cash(var1, var2);
               }
            );
         }

         this.button(var3, 36, Style.item(Material.ARROW, "&fBack to account"), var3x -> this.bank(var1, var2));
         var3.inventory
            .setItem(
               40,
               Style.item(Material.SUNFLOWER, "&eCash is physical", "&7Only marked treasury blocks are currency.", "&7Keep them safe just like a real wallet.")
            );
         this.show(var1, var3);
      }
   }

   ItemStack head(UUID var1, String var2, String... var3) {
      ItemStack var4 = Style.item(Material.PLAYER_HEAD, var2, var3);
      SkullMeta var5 = (SkullMeta)var4.getItemMeta();
      Player var6 = Bukkit.getPlayer(var1);
      if (var6 != null) {
         var5.setOwningPlayer(var6);
         this.skins.put(var1, var6.getPlayerProfile());
      } else if (this.skins.containsKey(var1)) {
         var5.setOwnerProfile(this.skins.get(var1));
      }

      var4.setItemMeta(var5);
      return var4;
   }

   public void plot(Player var1, Plot var2, int var3, int var4) {
      if(var2.vacant()){listing(var1,var2,false);return;}
      Menus.Screen var5 = this.screen(var1, 18, "&8PROPERTY &8/ " + this.accent(var1) + var2.id, null);
      var5.inventory
         .setItem(
            0, Style.item(Material.PAPER, "&6&lOwners", "&7" + var2.owners.size() + " property owners", "&7Owners can manage house keys.", "&8" + var2.id)
         );
      var5.inventory
         .setItem(
            9,
            Style.item(
               Material.PAPER,
               "&b&lMembers",
               "&7" + var2.members.size() + " key holders",
               "&7Members can use this property.",
               "&8Use /plot member add <player>"
            )
         );
      this.heads(var5, var2.owners, 1, var3, "&6Owner");
      this.heads(var5, var2.members, 10, var4, "&bMember");
      if (var2.owners.size() > 7) {
         this.button(
            var5,
            8,
            Style.item(Material.ARROW, "&6Next owners", "&7Page " + (var3 + 1) + " / " + (var2.owners.size() + 6) / 7),
            var5x -> this.plot(var1, var2, (var3 + 1) % ((var2.owners.size() + 6) / 7), var4)
         );
      }

      if (var2.members.size() > 7) {
         this.button(
            var5,
            17,
            Style.item(Material.ARROW, "&bNext members", "&7Page " + (var4 + 1) + " / " + (var2.members.size() + 6) / 7),
            var5x -> this.plot(var1, var2, var3, (var4 + 1) % ((var2.members.size() + 6) / 7))
         );
      }

      this.show(var1, var5);
   }

   private void listing(Player player,Plot plot,boolean confirm) {
      if(plugin.plots().standing(player)!=plot || !plot.vacant())throw new IllegalArgumentException("Stand on a vacant plot.");
      var quote=nl.minetopia.plot.Market.quote(plugin,plot);
      var s=screen(player,36,confirm?"&8Confirm property purchase":"&8Property  /  &3For sale",null);
      var inv=s.inventory;
      String cost=Style.money(quote.price());
      for(int slot:new int[]{0,1,7,8,27,28,34,35})inv.setItem(slot,Style.item(pane(player)," "));
      inv.setItem(4,Style.item(Material.GRASS_BLOCK,accent(player)+"&l"+plot.id,"&7No owners or members",
         "&7Land  &f"+quote.area()+" m²","&7Region  &f"+quote.blocks()+" blocks"));
      inv.setItem(11,Style.item(Material.MAP,"&bLocal market","&7Available  &f"+quote.listed()+" / "+quote.total(),
         "&7Prices reflect city supply, plot size","&7and wealth per player."));
      inv.setItem(15,Style.item(Material.GOLD_INGOT,"&bYour bank account","&7Available  &f"+Style.money(plugin.profile(player).balance),
         "&7Purchase price  &f"+cost));
      button(s,22,Style.item(confirm?Material.LIME_CONCRETE:Material.EMERALD,(confirm?"&aConfirm purchase  ":"&aBuy plot  ")+"&f"+cost,
         confirm?"&7Pay from your bank and become the owner.":"&7Review the price before paying."),click->{
         if(plugin.plots().standing(player)!=plot || !plot.vacant() || plugin.store().plots.get(plot.id)!=plot){
            player.closeInventory();throw new IllegalArgumentException("Property unavailable. Check your location.");
         }
         if(nl.minetopia.plot.Market.quote(plugin,plot).price()!=quote.price()){
            listing(player,plot,false);plugin.tell(player,"&eThe market price changed. Review the new price.");return;
         }
         if(!confirm){listing(player,plot,true);return;}
         if(player.isDead() || player.getGameMode()==org.bukkit.GameMode.SPECTATOR || plugin.bank().pending(player.getUniqueId()))
            throw new IllegalArgumentException("Your account is currently unavailable.");
         try{plugin.store().purchase(plot,plugin.profile(player),quote.price());}
         finally{plugin.plots().refreshOwnership();}
         player.closeInventory();
         plugin.refreshAll();
         plugin.tell(player,"&aYou own &f"+plot.id+"&a. Paid &f"+cost+"&a from your bank.");
         plugin.getLogger().info("SALE "+plot.id+" to "+player.getUniqueId()+" for "+quote.price());
      });
      button(s,31,Style.item(Material.BARRIER,"&cCancel"),click->player.closeInventory());
      s.live=()->{if(!plot.vacant() || plugin.plots().standing(player)!=plot)player.closeInventory();};
      show(player,s);
   }

   private void heads(Menus.Screen var1, Set<UUID> var2, int var3, int var4, String var5) {
      ArrayList var6 = new ArrayList(var2);

      for (int var7 = 0; var7 < 7 && var4 * 7 + var7 < var6.size(); var7++) {
         UUID var8 = (UUID)var6.get(var4 * 7 + var7);
         int var9 = var3 + var7;
         var1.inventory.setItem(var9, this.head(var8, "&f" + this.plugin.playerName(var8), var5, "&7Has a house key"));
         this.loadSkin(var1, var9, var8);
      }

      if (var6.isEmpty()) {
         var1.inventory.setItem(var3, Style.item(Material.LIGHT_GRAY_DYE, "&7No members yet", "&8The owner can issue house keys."));
      }
   }

   private void loadSkin(Menus.Screen var1, int var2, UUID var3) {
      if (!this.skins.containsKey(var3) && this.pendingSkins.size() < 16 && this.pendingSkins.add(var3)) {
         Bukkit.createPlayerProfile(var3).update().whenComplete((var4, var5) -> {
            if (this.plugin.isEnabled()) {
               try {
                  Bukkit.getScheduler().runTask(this.plugin, () -> {
                     this.pendingSkins.remove(var3);
                     if (var5 == null && var4 != null && var4.isComplete()) {
                        this.skins.put(var3, var4);
                        Player var7x = Bukkit.getPlayer(var1.viewer);
                        if (var7x != null && var7x.getOpenInventory().getTopInventory().getHolder() == var1) {
                           ItemStack var8 = var1.inventory.getItem(var2);
                           ItemMeta var6;
                           if (var8 != null && (var6 = var8.getItemMeta()) instanceof SkullMeta) {
                              SkullMeta var9 = (SkullMeta)var6;
                              var9.setOwnerProfile(var4);
                              var8.setItemMeta(var9);
                              var1.inventory.setItem(var2, var8);
                           }
                        }
                     }
                  });
               } catch (IllegalPluginAccessException var7) {
               }
            }
         });
      }
   }

   public void prefixes(Player var1, int var2) {
      Profile var3 = this.plugin.profile(var1);
      ArrayList var4 = new ArrayList<>(var3.prefixes);
      Menus.Screen var5 = this.screen(var1, 54, "&8IDENTITY &8/ " + this.accent(var1) + "Your titles", null);
      var5.inventory
         .setItem(
            4,
            Style.item(
               Material.BOOK,
               "&b&lMAKE A NAME FOR YOURSELF",
               "&7Choose the title shown in city chat.",
               "&7Selected: &f" + (var3.selectedPrefix.isBlank() ? "None" : var3.selectedPrefix)
            )
         );
      int[] var6 = new int[]{10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43};

      for (int var7 = 0; var7 < var6.length && var2 * 28 + var7 < var4.size(); var7++) {
         String var8 = (String)var4.get(var2 * 28 + var7);
         boolean var9 = var8.equals(var3.selectedPrefix);
         this.button(
            var5,
            var6[var7],
            Style.item(
               Material.NAME_TAG,
               (var9 ? "&a&l" : "&f") + var8,
               "",
               var9 ? "&aCurrently wearing" : "&eClick to wear this title",
               "&7Visible in city chat."
            ),
            var4x -> {
               Profile var5x = this.plugin.profile(var1);
               if (!var5x.prefixes.contains(var8)) {
                  throw new IllegalArgumentException("You no longer have this title.");
               } else {
                  String var6x = var5x.selectedPrefix;
                  var5x.selectedPrefix = var8;

                  try {
                     this.plugin.store().saveProfile(var5x);
                  } catch (RuntimeException var8x) {
                     var5x.selectedPrefix = var6x;
                     throw var8x;
                  }

                  this.plugin.refresh(var1);
                  this.prefixes(var1, var2);
               }
            }
         );
      }

      if (var4.isEmpty()) {
         var5.inventory
            .setItem(
               22,
               Style.item(
                  Material.NAME_TAG, "&7Your first title awaits", "&7Staff can award a title for your business", "&7or profession. Everyone starts somewhere."
               )
            );
      }

      if (var2 > 0) {
         this.button(var5, 45, Style.item(Material.ARROW, "&fPrevious"), var3x -> this.prefixes(var1, var2 - 1));
      }

      if ((var2 + 1) * 28 < var4.size()) {
         this.button(var5, 53, Style.item(Material.ARROW, "&fNext"), var3x -> this.prefixes(var1, var2 + 1));
      }

      this.button(var5, 49, Style.item(Material.MILK_BUCKET, "&fUse no title"), var4x -> {
         String var5x = var3.selectedPrefix;
         var3.selectedPrefix = "";

         try {
            this.plugin.store().saveProfile(var3);
         } catch (RuntimeException var7x) {
            var3.selectedPrefix = var5x;
            throw var7x;
         }

         this.plugin.refresh(var1);
         this.prefixes(var1, var2);
      });
      this.show(var1, var5);
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void click(InventoryClickEvent var1) {
      if (var1.getView().getTopInventory().getHolder() instanceof Menus.Screen var4) {
         var1.setCancelled(true);
         HumanEntity var5 = var1.getWhoClicked();
         Player var2;
         if (var5 instanceof Player && var4.viewer.equals((var2 = (Player)var5).getUniqueId())) {
            if ((var4.staff ? var4.allowed(var2) : this.plugin.active(var2.getWorld())) && (var4.atm == null || this.validAtm(var2, var4.atm))) {
               if (var1.getRawSlot() >= 0 && var1.getRawSlot() < var4.inventory.getSize()) {
                  if (Set.of(ClickType.LEFT, ClickType.RIGHT, ClickType.SHIFT_LEFT, ClickType.SHIFT_RIGHT).contains(var1.getClick())) {
                     long var6 = System.nanoTime();
                     if (!clicks.containsKey(var2.getUniqueId()) || var6 - clicks.get(var2.getUniqueId()) >= 150000000L) {
                        this.clicks.put(var2.getUniqueId(), var6);
                        Consumer<ClickType> var8 = var4.actions.get(var1.getRawSlot());
                        if (var8 != null) {
                           Bukkit.getScheduler().runTask(this.plugin, () -> {
                              if (var2.isOnline() && var2.getOpenInventory().getTopInventory().getHolder() == var4 && (var4.staff ? var4.allowed(var2) : this.plugin.active(var2.getWorld()))) {
                                 if (var4.atm != null && !this.validAtm(var2, var4.atm)) {
                                    var2.closeInventory();
                                 } else {
                                    try {
                                       var8.accept(var1.getClick());
                                    } catch (IllegalArgumentException var6x) {
                                       this.plugin.tell(var2, "&c" + var6x.getMessage());
                                    } catch (RuntimeException var7) {
                                       this.plugin.report(var2, var7);
                                    }
                                 }
                              }
                           });
                        }
                     }
                  }
               }
            } else {
               var2.closeInventory();
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void drag(InventoryDragEvent var1) {
      if (var1.getView().getTopInventory().getHolder() instanceof Menus.Screen) {
         var1.setCancelled(true);
      }
   }

   @EventHandler
   public void quit(PlayerQuitEvent var1) {
      this.clicks.remove(var1.getPlayer().getUniqueId());
   }

   public static final class Screen implements InventoryHolder {
      final UUID viewer;
      final Location atm;
      final Map<Integer, Consumer<ClickType>> actions = new HashMap<>();
      private Inventory inventory;
      int theme;
      boolean staff;
      Runnable live;

      public boolean allowed(Player player) {
         return staff && viewer.equals(player.getUniqueId()) && player.hasPermission("minetopia.staff");
      }

      Screen(Player var1, Location var2) {
         this.viewer = var1.getUniqueId();
         this.atm = var2 == null ? null : var2.clone();
      }

      public Inventory getInventory() {
         return this.inventory;
      }
   }
}
