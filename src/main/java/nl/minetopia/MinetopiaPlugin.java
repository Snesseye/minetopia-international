package nl.minetopia;
import nl.minetopia.ui.LuckyBags;

import nl.minetopia.ui.Rewards;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import nl.minetopia.bank.Bank;
import nl.minetopia.bank.Cash;
import nl.minetopia.integration.VaultBridge;
import nl.minetopia.model.City;
import nl.minetopia.model.Profile;
import nl.minetopia.model.Progression;
import nl.minetopia.plot.Plots;
import nl.minetopia.plot.Protection;
import nl.minetopia.storage.Store;
import nl.minetopia.ui.Hud;
import nl.minetopia.ui.CityClock;
import nl.minetopia.ui.Payments;
import nl.minetopia.ui.StaffMenu;
import nl.minetopia.plot.Regrowth;
import org.bukkit.scheduler.BukkitTask;
import nl.minetopia.ui.Menus;
import nl.minetopia.ui.Style;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.Event.Result;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class MinetopiaPlugin extends JavaPlugin implements Listener {
   private final Map<UUID, MinetopiaPlugin.ChatState> chat = new ConcurrentHashMap<>();
   private nl.minetopia.ui.Cars cars;
   public nl.minetopia.ui.Cars cars() { return cars; }
   private nl.minetopia.ui.Trading trading;
   public nl.minetopia.ui.Trading trading(){return trading;}
   private nl.minetopia.ui.Vending vending;
   private nl.minetopia.ui.Security security;
   public nl.minetopia.ui.Security security(){return security;}
   private nl.minetopia.boards.Boards boards;
   public nl.minetopia.boards.Boards boards(){return boards;}
   private Cuffs cuffs;
   public Cuffs cuffs(){return cuffs;}
   private nl.minetopia.ui.CityGuides guides;
   private Guns guns;
   private LuckyBags bags;
   private Luggage luggage;
   private nl.minetopia.ui.Citizens citizens;
   public Guns guns() { return guns; }
   public Luggage luggage() { return luggage; }
   public nl.minetopia.ui.Citizens citizens() { return citizens; }
   private Payments payments;
   private StaffMenu staffMenu;
   private Regrowth regrowth;
   private BukkitTask refreshTask, saveTask;
   public Payments payments() { return payments; }
   private nl.minetopia.ui.Permits permits;
   public nl.minetopia.ui.Permits permits(){return permits;}
   private Releases releases;
   Releases releases(){return releases;}
   public StaffMenu staffMenu() { return staffMenu; }
   private volatile boolean chatEnabled;
   private volatile double chatRadius;
   private Store store;
   private Plots plots;
   private Cash cash;
   private Bank bank;
   private Menus menus;
   private Fitness fitness;
   private Hud hud;
   private NamespacedKey wandKey;

   public void onEnable() {
      this.saveDefaultConfig();

      try {
         // Expand the original four-note default once. Preserve custom and edited currency tables.
         if(!getConfig().contains("lucky-bags",true)) Cash.upgradeNotes(getConfig());
         if (getConfig().contains("bank.denominations",true))
            getConfig().getDefaults().createSection("bank.denominations");
         if(!getConfig().contains("lucky-bags.glow-percent",true)) Cash.addThousand(getConfig());
         fillDefaults(getConfig());
         this.validateConfig();
         upgradeConfig();
         this.chatEnabled = this.getConfig().getBoolean("chat.enabled");
         this.chatRadius = this.getConfig().getDouble("chat.radius");
         this.store = new Store(this.getDataFolder().toPath(), this.getConfig().getDouble("fitness.start", 40.0), this.getLogger()::severe);
         var essentials=getServer().getPluginManager().getPlugin("Essentials");
         if(essentials!=null){
            if(!essentials.isEnabled())throw new IllegalStateException("Essentials is installed but unavailable.");
            store.accounts=nl.minetopia.integration.Accounts.essentials(essentials);
            getLogger().info("Using Essentials economy for bank balances and transactions.");
         }else getLogger().info("Using Minetopia local accounts.");
         this.store.load();
         this.wandKey = new NamespacedKey(this, "plot-wand");
         this.plots = new Plots(this);
         this.cash = new Cash(this);
         this.bank = new Bank(this);
         this.menus = new Menus(this);
         this.fitness = new Fitness(this);
         this.hud = new Hud(this);
         Commands commands = new Commands(this);
         payments = new Payments(this);
         cuffs=new Cuffs(this);
         guns = new Guns(this);
         bags = new LuckyBags(this);
         boards=new nl.minetopia.boards.Boards(this);
         cars = new nl.minetopia.ui.Cars(this);
         trading = new nl.minetopia.ui.Trading(this);
         vending = new nl.minetopia.ui.Vending(this);
         security = new nl.minetopia.ui.Security(this);
         luggage = new Luggage(this);
         citizens = new nl.minetopia.ui.Citizens(this);
         regrowth = new Regrowth(this);
         staffMenu = new StaffMenu(this,commands);

         for (String name : List.of("mthelp", "city", "plot", "plotwand", "plottp", "cctv", "trade", "plotinfo", "prefix", "minetopia", "payment")) {
            Objects.requireNonNull(this.getCommand(name)).setExecutor(commands);
            this.getCommand(name).setTabCompleter(commands);
         }

         releases=new Releases(this);
         var rewards=new Rewards(this);
         for(String key:Rewards.CHANNELS){
            var cmd=Objects.requireNonNull(getCommand(key+"color"));
            cmd.setExecutor(rewards);cmd.setTabCompleter(rewards);
         }
         var guideCommand=Objects.requireNonNull(getCommand("cityguide"));
         guides=new nl.minetopia.ui.CityGuides(this);
         Bukkit.getScheduler().runTaskTimer(this, () -> safeTick(guides::tick), 8L, 20L);
         guideCommand.setExecutor(guides);guideCommand.setTabCompleter(guides);
         permits=new nl.minetopia.ui.Permits(this);
         var desk=Objects.requireNonNull(getCommand("permit"));
         desk.setExecutor(permits);desk.setTabCompleter(permits);
         var teleporters=new Teleporters(this);
         var station=Objects.requireNonNull(getCommand("teleporter"));
         station.setExecutor(teleporters);station.setTabCompleter(teleporters);
         var pack=new CityPack(this);
         for (Listener listener : List.of(pack,releases,new StreetItems(this),rewards,commands,guides,cuffs,permits,bags,teleporters, this, new Protection(this), this.menus, this.fitness, payments, staffMenu, regrowth, guns, luggage, citizens, cars, cars.trunks, boards, security, vending, trading, new nl.minetopia.ui.Wardrobe())) {
            this.getServer().getPluginManager().registerEvents(listener, this);
         }

         for(Player online:Bukkit.getOnlinePlayers())pack.offer(online);
         boards.load();
         Bukkit.getScheduler().runTaskTimer(this, () -> safeTick(trading::tick), 5L, 5L);
         vending.load();
         Bukkit.getScheduler().runTaskTimer(this, () -> safeTick(bags::effects), 10L, 2L);
         Bukkit.getScheduler().runTaskTimer(this, () -> safeTick(bags::tick), 8L, 10L);
         Bukkit.getScheduler().runTaskTimer(this, () -> safeTick(vending::tick), 5L, 20L);
         security.load();
         for(Player online:Bukkit.getOnlinePlayers())security.recover(online);
         Bukkit.getScheduler().runTaskTimer(this, () -> safeTick(security::tick), 4L, 1L);
         cars.load();
         Bukkit.getScheduler().runTaskTimer(this, () -> {safeTick(cars::tick); safeTick(guns::tick);safeTick(cuffs::tick);}, 1L, 1L);
         citizens.refreshNames();
         Bukkit.getScheduler().runTaskTimer(this, () -> safeTick(citizens::look), 2L, 4L);
         regrowth.resume();
         schedule();
         Bukkit.getScheduler().runTaskTimer(this, () -> safeTick(fitness::sample), 10L, 10L);
         Bukkit.getScheduler().runTaskTimer(this, () -> {safeTick(payments::tick); safeTick(luggage::tick);}, 5L, 10L);
         Bukkit.getScheduler().runTaskTimer(this, () -> {
            safeTick(() -> CityClock.update(this));
            safeTick(fitness::hydrate);
         }, 1L, 20L);
         if (store.accounts==null && this.getServer().getPluginManager().isPluginEnabled("Vault") && this.getConfig().getBoolean("bank.register-vault-provider")) {
            try {
               VaultBridge.register(this);
            } catch (RuntimeException | LinkageError var6) {
               this.getLogger().warning("Vault bridge unavailable: " + var6.getMessage());
            }
         }

         for (Player p : Bukkit.getOnlinePlayers()) {
            this.profile(p);
            this.bank.recover(p);
         }

         Bukkit.getScheduler().runTaskTimer(this,()->{
            if(getConfig().getBoolean("updates.check",true))releases.check(null);
         },160L,20L*3600*6);
         this.getLogger()
            .info("Minetopia ready. " + this.store.cities.size() + " cities, " + this.store.plots.size() + " properties. Use /city add <world> <name>.");
      } catch (Exception var7) {
         this.getLogger().log(Level.SEVERE, "Minetopia could not start safely. Existing data was not reset.", (Throwable)var7);
         this.getServer().getPluginManager().disablePlugin(this);
      }
   }

   // Bukkit getters with an explicit fallback bypass the attached YAML defaults.
   // Materialize missing settings before validation, leaving custom notes untouched.
   public static void fillDefaults(org.bukkit.configuration.file.FileConfiguration cfg){
      var defaults=cfg.getDefaults();
      for(String key:defaults.getKeys(true)){
         if(defaults.isConfigurationSection(key) || key.startsWith("bank.denominations.") || cfg.contains(key,true))continue;
         cfg.set(key,defaults.get(key));
      }
      cfg.options().copyDefaults(true);
   }

   private void upgradeConfig() throws Exception {
      var file = getDataFolder().toPath().resolve("config.yml");
      var raw = new org.bukkit.configuration.file.YamlConfiguration();
      raw.load(file.toFile()); // A parse error must never cause the existing file to be replaced.
      boolean missing = getConfig().getDefaults().getKeys(true).stream()
         .anyMatch(key -> !raw.contains(key) && !key.startsWith("bank.denominations."));
      if (!missing && !raw.contains("boards.max-tiles")) return;
      getConfig().set("boards.max-tiles",null);
      var backup=file.resolveSibling("config.before-1.9.5.yml");
      if (!java.nio.file.Files.exists(backup)) java.nio.file.Files.copy(file,backup);
      nl.minetopia.storage.AtomicFiles.write(file,getConfig().saveToString());
      getLogger().info("Updated config.yml. Original saved as config.before-1.9.5.yml.");
   }

   private void schedule() {
      if (refreshTask != null) refreshTask.cancel();
      if (saveTask != null) saveTask.cancel();
      refreshTask = Bukkit.getScheduler().runTaskTimer(this, () -> safeTick(this::refreshAll), 1L,
         Math.max(10L, getConfig().getLong("scoreboard.refresh-ticks",20)));
      long interval = Math.max(10L, getConfig().getLong("storage.autosave-seconds",60))*20;
      saveTask = Bukkit.getScheduler().runTaskTimer(this, store::flushAsync, interval, interval);
   }

   public void changeSetting(String path, Object value) {
      var cfg = getConfig();
      Object old = cfg.get(path);
      cfg.set(path, value);
      Cash updated;
      try {
         validateConfig();
         for (var plot : store.plots.values()) plots.validateSize(plot.bounds);
         updated = new Cash(this);
         nl.minetopia.storage.AtomicFiles.write(getDataFolder().toPath().resolve("config.yml"),cfg.saveToString());
      } catch (Exception ex) {
         cfg.set(path, old);
         if (ex instanceof IllegalArgumentException bad) throw bad;
         throw new IllegalStateException("Could not save setting.",ex);
      }
      cash = updated;
      store.start = cfg.getDouble("fitness.start");
      chatEnabled = cfg.getBoolean("chat.enabled");
      chatRadius = cfg.getDouble("chat.radius");
      schedule();
      if (path.startsWith("services.")) citizens.refreshNames();
      refreshAll();
   }

   private void validateConfig() {
      var cfg = getConfig();
      Guns.validate(cfg);
      LuckyBags.validate(cfg);
      Progression.Plan.from(cfg);
      String tabTitle=cfg.getString("scoreboard.tablist-title","Minetopia International");
      if(tabTitle.isBlank() || tabTitle.length()>48 || tabTitle.chars().anyMatch(Character::isISOControl))
         throw new IllegalArgumentException("Choose a tab list title of 1–48 characters.");
      nl.minetopia.ui.Security.validate(cfg);
      nl.minetopia.ui.Vending.validate(cfg);
      nl.minetopia.ui.Trading.validate(cfg);
      long first=cfg.getLong("fitness.jump-one-percent"),second=cfg.getLong("fitness.jump-two-percent");
      if(first<1 || second<=first || second>100)throw new IllegalArgumentException("Use rising jump thresholds from 1 to 100 percent.");
      if(cfg.getLong("plots.minimum-price")<1 || cfg.getLong("plots.maximum-price")<cfg.getLong("plots.minimum-price")
         || cfg.getLong("plots.maximum-price")>1000000000000L || cfg.getLong("plots.opening-cash")<0 ||
         cfg.getLong("plots.standard-share-percent")<1 || cfg.getLong("plots.standard-share-percent")>500)
         throw new IllegalArgumentException("Use positive plot prices in order and a standard share from 1 to 500 percent.");
      double distance=cfg.getDouble("police.follow-distance");
      if(!Double.isFinite(distance)|| distance<1 || distance>3 || cfg.getLong("police.maximum-seconds")<0 || cfg.getLong("police.maximum-seconds")>86400)
         throw new IllegalArgumentException("Follow distance must be 1–3 blocks and duration 0–86400 seconds.");
      if(cfg.getInt("boards.max-download-mb")<1 || cfg.getInt("boards.max-download-mb")>16)
         throw new IllegalArgumentException("Use 1–16 MB per board download.");
      nl.minetopia.model.Motor.validate(cfg);
      for (String id : List.of("pistol","carbine","smg","marksman","ammo","kit","pass","wand","cuffs")) {
         String name=cfg.getString("items."+id,"");
         if (name.isBlank() || name.length()>36 || name.contains("§") || name.contains("&")) throw new IllegalArgumentException("Use an item name of 1–36 plain characters.");
      }
      if(cfg.getInt("services.npc-look-distance")<1 || cfg.getInt("services.npc-look-distance")>48)throw new IllegalArgumentException("Use a gaze range from 1 to 48 blocks.");
      if (cfg.getInt("services.maximum-level") < 1 || cfg.getInt("services.maximum-level") > 100
          || cfg.getInt("services.npc-distance") < 1 || cfg.getInt("services.npc-distance") > 32)
         throw new IllegalArgumentException("Use level 1–100 and an NPC distance of 1–32 blocks.");
      for (String id : List.of("suitcase","mayor","level")) {
         String name = cfg.getString("services."+id+"-name","");
         if (name.isBlank() || name.length()>30 || name.contains("§") || name.contains("&")) throw new IllegalArgumentException("Enter a plain name of 1–30 characters.");
      }
      CityClock.zone(cfg.getString("clock.timezone","SYSTEM"));
      if (!cfg.getString("scoreboard.footer","play.example.net").matches("[a-zA-Z0-9._:-]{1,48}"))
         throw new IllegalArgumentException("Use a server address of up to 48 characters.");
      for (String path : List.of("payments.radius","payments.expiry-seconds","payments.request-cooldown-seconds",
         "protection.ore-respawn-seconds","protection.ore-xp","protection.regrowth-seconds","hydration.cooldown-seconds","hydration.grace-seconds",
         "plots.maximum-owners","plots.maximum-members","plots.maximum-indexed-chunks",
         "scoreboard.refresh-ticks","storage.autosave-seconds","fitness.fruit-cooldown-seconds")) {
         long min = path.equals("fitness.fruit-cooldown-seconds") ? 0 : (path.equals("scoreboard.refresh-ticks") || path.startsWith("storage.") ? 10 : 1);
         long max = path.equals("payments.radius") ? 128 : path.equals("protection.ore-xp") ? 1000 : 10000000;
         if (cfg.getLong(path) < min || cfg.getLong(path)>max) throw new IllegalArgumentException(path + " must be " + min + "–" + max);
      }

      for (String path : List.of(
         "hydration.drink-points", "hydration.loss-per-minute", "chat.radius",
         "fitness.start",
         "fitness.maximum",
         "fitness.minimum-speed",
         "fitness.maximum-speed",
         "fitness.points-per-meter",
         "fitness.sprint-multiplier",
         "fitness.ladder-multiplier",
         "fitness.jump-points",
         "fitness.fruit-points"
      )) {
         if (!Double.isFinite(this.getConfig().getDouble(path)) || this.getConfig().getDouble(path) < 0.0) {
            throw new IllegalArgumentException("Invalid config: " + path);
         }
      }

      if (maximumFitness() < 41 || maximumFitness() > 10000 || maximumFitness() != Math.rint(maximumFitness())
         || this.getConfig().getDouble("fitness.start") > maximumFitness()
         || this.getConfig().getDouble("fitness.minimum-speed") > 0.2
         || this.getConfig().getDouble("fitness.maximum-speed") < 0.2
         || this.getConfig().getDouble("fitness.maximum-speed") > 1.0) {
         throw new IllegalArgumentException("Choose a whole maximum of 41–10000, a start within the limit and speeds spanning 0.2 within 0–1.");
      } else if (this.maximumBalance() < 1L || this.maximumBalance() > 1000000000000L) {
         throw new IllegalArgumentException("Maximum balance must be 1–1,000,000,000,000.");
      }
   }

   private void safeTick(Runnable task) {
      try {
         task.run();
      } catch (RuntimeException var3) {
         this.getLogger().log(Level.SEVERE, "A Minetopia update failed", (Throwable)var3);
      }
   }

   public void onDisable() {
      Bukkit.getServicesManager().unregisterAll(this);
      if(cuffs!=null)safeTick(cuffs::shutdown);
      if(trading!=null)safeTick(trading::shutdown);
      if(bags!=null)safeTick(bags::shutdown);
      if(vending!=null)safeTick(vending::shutdown);
      if(security!=null)safeTick(security::shutdown);
      if(boards!=null)safeTick(boards::shutdown);
      if (cars != null) safeTick(cars::shutdown);
      if (guides != null) safeTick(guides::shutdown);
      if (guns != null) safeTick(guns::shutdown);
      if(citizens!=null)safeTick(citizens::shutdown);
      if (regrowth != null) safeTick(regrowth::shutdown);

      for (Player p : Bukkit.getOnlinePlayers()) {
         if (p.getOpenInventory().getTopInventory().getHolder() instanceof Menus.Screen || p.getOpenInventory().getTopInventory().getHolder() instanceof Luggage.View) {
            p.closeInventory();
         }

         if (this.fitness != null) {
            this.fitness.restore(p);
         }

         if (this.hud != null) {
            this.hud.restore(p);
         }
      }

      if (this.store != null) {
         try {
            this.store.close();
         } catch (RuntimeException var3) {
            this.getLogger().log(Level.SEVERE, "Final save failed. Check storage before restarting.", (Throwable)var3);
         }
      }

      this.chat.clear();
   }

   public Store store() {
      return this.store;
   }

   public Plots plots() {
      return this.plots;
   }

   public Cash cash() {
      return this.cash;
   }

   public Bank bank() {
      return this.bank;
   }

   public Menus menus() {
      return this.menus;
   }

   public long maximumBalance() {
      return this.getConfig().getLong("bank.maximum-balance", 1000000000000L);
   }

   public boolean active(World world) {
      return world != null && this.store != null && this.store.cities.containsKey(world.getUID());
   }

   public Profile profile(Player player) {
      return this.store.profile(player.getUniqueId(), player.getName());
   }

   public double maximumFitness() { return getConfig().getDouble("fitness.maximum",250); }

   public int level(Profile p) {
      if (p.level < 1) {
         p.level = 1;
         p.dirty = true;
      }
      return p.level;
   }

   public int upgrades(Profile p){
      return Progression.Plan.from(getConfig()).count(level(p),40+(p.fitness-40)*210/(maximumFitness()-40),
         p.balance,p.prefixes.size(),plots.owned(p.id));
   }

   public int availableLevel(Profile p) {
      return Math.min(getConfig().getInt("services.maximum-level",100), Progression.level(40 + (p.fitness - 40) * 210 / (maximumFitness() - 40), p.balance, p.prefixes.size(), this.plots.owned(p.id)));
   }

   public String cityColor(City c) {
      return c == null ? ChatColor.WHITE.toString() : ChatColor.valueOf(c.color()).toString();
   }

   public String playerName(UUID id) {
      Profile cached = this.store.profiles.get(id);
      if (cached != null) {
         return cached.name;
      } else {
         String name = Bukkit.getOfflinePlayer(id).getName();
         return name == null ? id.toString().substring(0, 8) : name;
      }
   }

   public void tell(CommandSender sender, String message) {
      String formatted=Style.color("&b&lM &8› &r" + message);
      if(sender instanceof Player player && message.contains("/") && PlotTravel.clickable(player,formatted))return;
      sender.sendMessage(formatted);
   }

   public void report(CommandSender sender, RuntimeException e) {
      this.getLogger().log(Level.SEVERE, "Minetopia operation failed", (Throwable)e);
      this.tell(sender, "&cThe operation could not be saved or completed. Please contact staff; see the server log.");
   }

   public void refreshAll() {
      for (Player p : Bukkit.getOnlinePlayers()) {
         this.refresh(p);
      }
   }

   public void refresh(Player p) {
      if (!this.active(p.getWorld())) {
         this.chat.remove(p.getUniqueId());
         this.fitness.restore(p);
         this.hud.restore(p);
         if (p.getOpenInventory().getTopInventory().getHolder() instanceof Menus.Screen screen && !screen.allowed(p)) {
            p.closeInventory();
         }
      } else {
         Profile profile = this.profile(p);
         this.fitness.apply(p);
         this.hud.update(p);
         City home = this.store.cities.get(profile.city);
         Location l = p.getLocation();
         String prefix = profile.selectedPrefix.isBlank() ? "Citizen" : profile.selectedPrefix;
         String format = Style.color("&8("+Rewards.color(profile,"level","&e")+"Level "+this.level(profile)
            +"&8) ("+Rewards.color(profile,"prefix","&f")+prefix+"&8) "+Rewards.color(profile,"name",this.cityColor(home))
            +p.getName()+"&f: "+Rewards.color(profile,"chat","&f"))
               .replace("%", "%%")
            + "%2$s";
         this.chat.put(p.getUniqueId(), new MinetopiaPlugin.ChatState(p.getWorld().getUID(), l.getX(), l.getY(), l.getZ(), format));
      }
   }

   public ItemStack wand() {
      ItemStack item = Style.item(
         Material.BLAZE_ROD, "&b&l"+getConfig().getString("items.wand","City planner"), "&7Left click: &fcorner one", "&7Right click: &fcorner two", "&8/plot create <id> [owner] [vert]"
      );
      ItemMeta meta = item.getItemMeta();
      meta.getPersistentDataContainer().set(this.wandKey, PersistentDataType.BYTE, (byte)1);
      item.setItemMeta(meta);
      return Gear.model(item,"wand");
   }

   public boolean isWand(ItemStack item) {
      return item != null && item.hasItemMeta() && item.getItemMeta().getPersistentDataContainer().has(this.wandKey, PersistentDataType.BYTE);
   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void wand(PlayerInteractEvent e) {
      if (e.getHand() == EquipmentSlot.HAND && this.isWand(e.getItem()) && this.active(e.getPlayer().getWorld())) {
         e.setCancelled(true);
         if (e.getPlayer().hasPermission("minetopia.staff") && e.getClickedBlock() != null) {
            if (e.getAction() == Action.LEFT_CLICK_BLOCK || e.getAction() == Action.RIGHT_CLICK_BLOCK) {
               this.plots.select(e.getPlayer(), e.getClickedBlock().getLocation(), e.getAction() == Action.LEFT_CLICK_BLOCK ? 0 : 1);
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGHEST,
      ignoreCancelled = true
   )
   public void atm(PlayerInteractEvent e) {
      if (e.getHand() == EquipmentSlot.HAND
         && e.getAction() == Action.RIGHT_CLICK_BLOCK
         && e.getClickedBlock() != null
         && e.getClickedBlock().getType() == Material.RED_SANDSTONE_STAIRS
         && this.active(e.getPlayer().getWorld())
         && !this.isWand(e.getItem())
         && e.useInteractedBlock() != Result.DENY) {
         e.setCancelled(true);

         try {
            this.menus.bank(e.getPlayer(), e.getClickedBlock().getLocation());
         } catch (IllegalArgumentException var3) {
            this.tell(e.getPlayer(), "&c" + var3.getMessage());
         } catch (RuntimeException var4) {
            this.report(e.getPlayer(), var4);
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGHEST,
      ignoreCancelled = true
   )
   public void chat(AsyncPlayerChatEvent e) {
      if (this.chatEnabled) {
         MinetopiaPlugin.ChatState sender = this.chat.get(e.getPlayer().getUniqueId());
         if (sender != null) {
            e.setFormat(sender.format);
            double radius = this.chatRadius;
            e.getRecipients()
               .removeIf(
                  p -> {
                     MinetopiaPlugin.ChatState other = this.chat.get(p.getUniqueId());
                     return other != null && sender.world.equals(other.world)
                        ? radius > 0.0
                           && Math.pow(sender.x - other.x, 2.0) + Math.pow(sender.y - other.y, 2.0) + Math.pow(sender.z - other.z, 2.0) > radius * radius
                        : true;
                  }
               );
         }
      }
   }

   @EventHandler
   public void join(PlayerJoinEvent e) {
      try {
         security.recover(e.getPlayer());
         this.profile(e.getPlayer());
         this.bank.recover(e.getPlayer());
         this.cash.refreshNotes(e.getPlayer().getInventory());
         trading.recover(e.getPlayer());
         this.refresh(e.getPlayer());
      } catch (RuntimeException var3) {
         this.report(e.getPlayer(), var3);
         e.getPlayer().kickPlayer("Your Minetopia account could not be loaded. Please contact staff.");
      }
   }

   @EventHandler
   public void world(PlayerChangedWorldEvent e) {
      this.refresh(e.getPlayer());
   }

   @EventHandler
   public void respawn(PlayerRespawnEvent e) {
      Bukkit.getScheduler().runTask(this, () -> this.refresh(e.getPlayer()));
   }

   @EventHandler
   public void quit(PlayerQuitEvent e) {
      UUID id = e.getPlayer().getUniqueId();
      this.chat.remove(id);
      this.plots.forget(id);
      this.hud.removePlayer(e.getPlayer());
      Profile p = this.store.profiles.get(id);
      if (p != null) {
         try {
            this.store.unload(p);
         } catch (RuntimeException var5) {
            this.getLogger().log(Level.SEVERE, "Logout save failed for " + id, (Throwable)var5);
         }
      }
   }

   private record ChatState(UUID world, double x, double y, double z, String format) {
   }
}
