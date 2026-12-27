package nl.minetopia;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import nl.minetopia.integration.WorldEditSelection;
import nl.minetopia.model.Bounds;
import nl.minetopia.model.City;
import nl.minetopia.model.Plot;
import nl.minetopia.model.Profile;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class Commands implements CommandExecutor, TabCompleter, org.bukkit.event.Listener {
   private final MinetopiaPlugin plugin;

   public Commands(MinetopiaPlugin plugin) {
      this.plugin = plugin;
   }

   private void staff(CommandSender s) {
      if (!s.hasPermission("minetopia.staff")) {
         throw new IllegalArgumentException("This command is for staff.");
      }
   }

   private Player player(CommandSender s) {
      if (s instanceof Player p) {
         return p;
      } else {
         throw new IllegalArgumentException("Run this command in game.");
      }
   }

   private Player cityPlayer(CommandSender s) {
      Player p = this.player(s);
      if (!this.plugin.active(p.getWorld())) {
         throw new IllegalArgumentException("This world is not registered as a city.");
      } else {
         return p;
      }
   }

   private void need(String[] a, int length, String usage) {
      if (a.length < length) {
         throw new IllegalArgumentException("Usage: " + usage);
      }
   }

   private String join(String[] a, int start) {
      return String.join(" ", Arrays.copyOfRange(a, start, a.length));
   }

   private String title(String text, int max) {
      if (!text.isBlank() && text.length() <= max && !text.contains("§") && !text.contains("&") && !text.chars().anyMatch(Character::isISOControl)) {
         return text;
      } else {
         throw new IllegalArgumentException("Use a plain title of 1–" + max + " characters.");
      }
   }

   public OfflinePlayer known(String name) {
      Player online = Bukkit.getPlayerExact(name);
      if (online != null) {
         return online;
      } else {
         for (OfflinePlayer p : Bukkit.getOfflinePlayers()) {
            if (name.equalsIgnoreCase(p.getName())) {
               return p;
            }
         }

         throw new IllegalArgumentException("That player must have joined the server before.");
      }
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      try {
         String e = command.getName();
         switch (e) {
            case "mthelp": help(sender,args.length==0?"1":args[0]);break;
            case "city":
               this.city(sender, args);
               break;
            case "plotwand": {
               this.staff(sender);
               Player p = this.cityPlayer(sender);
               if (!p.getInventory().addItem(new ItemStack[]{this.plugin.wand()}).isEmpty()) {
                  throw new IllegalArgumentException("Make space in your inventory first.");
               }

               this.plugin.tell(p, "&bLeft click &7corner one • &bRight click &7corner two.");
               break;
            }
            case "cctv":
               this.plugin.security().playback(this.player(sender),args);
               break;
            case "trade":
               this.plugin.trading().answer(this.player(sender),args);
               break;
            case "payment":
               this.plugin.payments().answer(this.player(sender), args);
               break;
            case "plottp":
               new PlotTravel(plugin).run(cityPlayer(sender),args);
               break;
            case "plotinfo":
               Player p = this.cityPlayer(sender);
               Plot plot = this.plugin.plots().standing(p);
               if (plot == null) {
                  throw new IllegalArgumentException("Stand inside a plot to inspect it.");
               }

               this.plugin.menus().plot(p, plot, 0, 0);
               break;
            case "plot":
               this.plot(sender, args);
               break;
            case "prefix":
               this.prefix(sender, args);
               break;
            case "minetopia":
               this.admin(sender, args);
         }
      } catch (IllegalArgumentException var9) {
         this.plugin.tell(sender, "&c" + var9.getMessage());
      } catch (RuntimeException var10) {
         this.plugin.report(sender, var10);
      }

      return true;
   }

   private void city(CommandSender sender, String[] a) {
      if(a.length==6 && a[0].equalsIgnoreCase("desk") && sender instanceof org.bukkit.command.ConsoleCommandSender){
         var w=Bukkit.getWorld(a[1]);
         if(w==null || !plugin.active(w))throw new IllegalArgumentException("Unknown city.");
         var loc=new org.bukkit.Location(w,Integer.parseInt(a[3])+.5,Integer.parseInt(a[4]),Integer.parseInt(a[5])+.5);
         sender.sendMessage(plugin.citizens().desk(loc,a[2])?"Placed "+a[2]+" desk.":"Desk already present.");
         return;
      }
      if(a.length==3 && a[0].equalsIgnoreCase("import") && sender instanceof org.bukkit.command.ConsoleCommandSender){
         if(!Set.of("check","apply").contains(a[2]))throw new IllegalArgumentException("Choose check or apply.");
         var world=Bukkit.getWorld(a[1]);
         if(world==null||!plugin.active(world))throw new IllegalArgumentException("Unknown city.");
         sender.sendMessage(nl.minetopia.plot.Districts.load(plugin,world,a[2].equals("apply")));return;
      }
      if (a.length != 0 && !a[0].equalsIgnoreCase("help")) {
         if (a[0].equalsIgnoreCase("list")) {
            for (City c : this.plugin.store().cities.values()) {
               this.plugin
                  .tell(
                     sender,
                     this.plugin.cityColor(c)
                        + c.name()
                        + " &7("
                        + c.worldName()
                        + ") • Mayor: &f"
                        + (c.mayor() == null ? "None" : this.plugin.playerName(c.mayor()))
                  );
            }
         } else {
            this.need(a, 2, "/city " + a[0] + " <world>");
            if (a[0].equalsIgnoreCase("register")) {
               Player p = this.cityPlayer(sender);
               City city = this.findCity(a[1]);
               Profile data = this.plugin.profile(p);
               UUID old = data.city;
               data.city = city.world();

               try {
                  this.plugin.store().saveProfile(data);
               } catch (RuntimeException var10) {
                  data.city = old;
                  throw var10;
               }

               this.plugin.refreshAll();
               this.plugin.tell(p, "&aYou are now a resident of " + this.plugin.cityColor(city) + city.name() + "&a.");
            } else {
               this.staff(sender);
               World world = Bukkit.getWorld(a[1]);
               if (world == null) {
                  throw new IllegalArgumentException("That world must be loaded first.");
               } else {
                  City old = this.plugin.store().cities.get(world.getUID());
                  String e = a[0].toLowerCase(Locale.ROOT);
                  City next = switch (e) {
                     case "add" -> {
                        this.need(a, 3, "/city add <world> <city name>");
                        if (old != null) {
                           throw new IllegalArgumentException("That world is already a city.");
                        }

                        yield new City(world.getUID(), world.getName(), this.title(this.join(a, 2), 32), "AQUA", null);
                     }
                     case "color" -> {
                        if (old == null) {
                           throw new IllegalArgumentException("Add this city first.");
                        }

                        this.need(a, 3, "/city color <world> <color>");

                        ChatColor color;
                        try {
                           color = ChatColor.valueOf(a[2].toUpperCase(Locale.ROOT));
                        } catch (Exception var11) {
                           throw new IllegalArgumentException("Choose a named color, such as AQUA, GOLD or DARK_GREEN.");
                        }

                        if (!color.isColor()) {
                           throw new IllegalArgumentException("Choose a color, not a text style.");
                        }

                        yield new City(old.world(), old.worldName(), old.name(), color.name(), old.mayor());
                     }
                     case "mayor" -> {
                        if (old == null) {
                           throw new IllegalArgumentException("Add this city first.");
                        }

                        this.need(a, 3, "/city mayor <world> <player>");
                        yield new City(old.world(), old.worldName(), old.name(), old.color(), this.known(a[2]).getUniqueId());
                     }
                     case "remove" -> {
                        if (old == null) {
                           throw new IllegalArgumentException("That world is not a city.");
                        }

                        this.need(a, 3, "/city remove <world> confirm");
                        if (!a[2].equalsIgnoreCase("confirm")) {
                           throw new IllegalArgumentException("Use confirm to disable this city. Its plots will be inactive until re-added.");
                        }

                        yield null;
                     }
                     default -> throw new IllegalArgumentException("Unknown city action. Use /city help.");
                  };

                  if (next == null) {
                     this.plugin.store().cities.remove(world.getUID());
                  } else {
                     this.plugin.store().cities.put(world.getUID(), next);
                  }

                  try {
                     this.plugin.store().saveWorlds();
                  } catch (RuntimeException var12) {
                     if (old == null) {
                        this.plugin.store().cities.remove(world.getUID());
                     } else {
                        this.plugin.store().cities.put(world.getUID(), old);
                     }

                     throw var12;
                  }

                  this.plugin.refreshAll();
                  this.plugin.citizens().refreshNames();
                  this.plugin.tell(sender, "&aCity updated.");
               }
            }
         }
      } else {
         this.plugin
            .tell(
               sender,
               "&f/city list &7• &f/city register <world>\n&7Staff: /city add <world> <city name>, color <world> <color>, mayor <world> <player>, remove <world> confirm"
            );
      }
   }

   private City findCity(String name) {
      return this.plugin
         .store()
         .cities
         .values()
         .stream()
         .filter(c -> c.worldName().equalsIgnoreCase(name))
         .findFirst()
         .orElseThrow(() -> new IllegalArgumentException("No city is linked to that world. Use /city list."));
   }

   private void plot(CommandSender sender, String[] a) {
      Player p = this.cityPlayer(sender);
      if (a.length != 0 && !a[0].equalsIgnoreCase("help")) {
         String var4 = a[0].toLowerCase(Locale.ROOT);
         switch (var4) {
            case "create":
               this.staff(p);
               this.need(a,2,"/plot create <id> [owner] [vert]");
               boolean vertical=a.length>2 && a[a.length-1].equalsIgnoreCase("vert");
               if(a.length>(vertical?4:3))throw new IllegalArgumentException("Use /plot create <id> [owner] [vert].");
               Bounds bounds = this.plugin.plots().selection(p);
               if(vertical)bounds=bounds.vertical(p.getWorld().getMinHeight(),p.getWorld().getMaxHeight());
               UUID owner=a.length>(vertical?3:2) && !a[2].equalsIgnoreCase("empty")?this.known(a[2]).getUniqueId():null;
               this.plugin.plots().create(a[1].toLowerCase(Locale.ROOT),bounds,owner);
               this.plugin.refreshAll();
               this.plugin.tell(p, "&aCreated property &f" + a[1] + "&a.");
               break;
            case "import":
               this.staff(p);
               WorldEditSelection.importSelection(this.plugin, p);
               break;
            case "delete":
               this.staff(p);
               this.need(a, 3, "/plot delete <id> confirm");
               if (!a[2].equalsIgnoreCase("confirm")) {
                  throw new IllegalArgumentException("Append confirm to delete a plot.");
               }

               Plot plot = this.byId(a[1]);
               this.plugin.store().plots.remove(plot.id);

               try {
                  this.plugin.store().saveWorlds();
               } catch (RuntimeException var12) {
                  this.plugin.store().plots.put(plot.id, plot);
                  throw var12;
               }

               this.plugin.plots().rebuild();
               this.plugin.refreshAll();
               this.plugin.tell(p, "&aPlot removed.");
               break;
            case "expand":
               this.staff(p);
               this.need(a, 3, "/plot expand <id> vert");
               if (!a[2].equalsIgnoreCase("vert")) {
                  throw new IllegalArgumentException("Use /plot expand <id> vert.");
               }

               Plot old = this.byId(a[1]);
               World world = Bukkit.getWorld(old.bounds.world());
               if (world == null) {
                  throw new IllegalArgumentException("Load the plot's world first.");
               }

               Bounds expanded = old.bounds.vertical(world.getMinHeight(), world.getMaxHeight());

               for (Plot other : this.plugin.store().plots.values()) {
                  if (other != old && other.bounds.overlaps(expanded)) {
                     throw new IllegalArgumentException("Expansion overlaps " + other.id + ".");
                  }
               }

               Plot replacement = new Plot(old.id, expanded);
               replacement.civic=old.civic;replacement.marker=old.marker;
               replacement.owners.addAll(old.owners);
               replacement.members.addAll(old.members);
               this.plugin.store().plots.put(old.id, replacement);

               try {
                  this.plugin.store().saveWorlds();
               } catch (RuntimeException var11) {
                  this.plugin.store().plots.put(old.id, old);
                  throw var11;
               }

               this.plugin.plots().rebuild();
               this.plugin.tell(p, "&aPlot expanded to full build height.");
               break;
            case "member":
            case "owner":
               this.access(p, a);
               break;
            default:
               throw new IllegalArgumentException("Unknown plot action. Use /plot help.");
         }
      } else {
         this.plugin
            .tell(
               p,
               "&f/plottp &7• &f/plotinfo &7• &f/plot member add|remove <player> &7• &f/plot owner add|remove <player>\n&7Staff: /plotwand, /plot create <id> [owner] [vert], /plot import, /plot delete <id> confirm, /plot expand <id> vert\n&7Staff may append a plot id when changing owners or members."
            );
      }
   }

   private Plot byId(String id) {
      Plot plot = this.plugin.store().plots.get(id.toLowerCase(Locale.ROOT));
      if (plot == null) {
         throw new IllegalArgumentException("Unknown plot.");
      } else {
         return plot;
      }
   }

   public void access(Player player, String[] a) {
      this.need(a, 3, "/plot owner|member add|remove <player> [plot-id]");
      boolean staff = player.hasPermission("minetopia.staff");
      Plot plot = a.length > 3 && staff ? this.byId(a[3]) : this.plugin.plots().standing(player);
      if (plot == null) {
         throw new IllegalArgumentException("Stand inside the property first.");
      } else if (staff || plot.owners.contains(player.getUniqueId()) && a.length <= 3) {
         boolean owners = a[0].equalsIgnoreCase("owner");
         Set<UUID> set = owners ? plot.owners : plot.members;
         UUID target = this.known(a[2]).getUniqueId();
         boolean add = a[1].equalsIgnoreCase("add");
         if (!add && !a[1].equalsIgnoreCase("remove")) {
            throw new IllegalArgumentException("Choose add or remove.");
         } else {
            Set<UUID> oldOwners = new LinkedHashSet<>(plot.owners);
            Set<UUID> oldMembers = new LinkedHashSet<>(plot.members);
            if (add) {
               if (set.contains(target)) {
                  throw new IllegalArgumentException("That player already has this role.");
               }

               if (!owners && plot.owners.contains(target)) {
                  throw new IllegalArgumentException("That player is already an owner.");
               }

               if (set.size() >= this.plugin.getConfig().getInt(owners ? "plots.maximum-owners" : "plots.maximum-members")) {
                  throw new IllegalArgumentException("This property has reached its role limit.");
               }

               set.add(target);
               if (owners) {
                  plot.members.remove(target);
               }
            } else {
               if (!set.contains(target)) {
                  throw new IllegalArgumentException("That player does not have this role.");
               }

               set.remove(target);
            }

            try {
               this.plugin.store().saveWorlds();
            } catch (RuntimeException var12) {
               plot.owners.clear();
               plot.owners.addAll(oldOwners);
               plot.members.clear();
               plot.members.addAll(oldMembers);
               throw var12;
            }

            this.plugin.plots().refreshOwnership();
            this.plugin.refreshAll();
            this.plugin.tell(player, "&aProperty access updated.");
         }
      } else {
         throw new IllegalArgumentException("Only an owner standing inside this property can change its house keys.");
      }
   }

   private void prefix(CommandSender sender, String[] a) {
      if (a.length == 0) {
         Player p = this.cityPlayer(sender);
         this.plugin.menus().prefixes(p, 0);
      } else {
         this.staff(sender);
         this.need(a, 3, "/prefix grant|revoke <player> <title>");
         OfflinePlayer target = this.known(a[1]);
         Profile data = this.plugin.store().profile(target.getUniqueId(), target.getName());
         String prefix = this.title(this.join(a, 2), 40);
         Set<String> old = new LinkedHashSet<>(data.prefixes);
         String selected = data.selectedPrefix;
         if (a[0].equalsIgnoreCase("grant")) {
            if (data.prefixes.size() >= 112) {
               throw new IllegalArgumentException("This player has reached the title limit.");
            }

            data.prefixes.add(prefix);
         } else {
            if (!a[0].equalsIgnoreCase("revoke")) {
               throw new IllegalArgumentException("Use grant or revoke.");
            }

            data.prefixes.remove(prefix);
            if (data.selectedPrefix.equals(prefix)) {
               data.selectedPrefix = "";
            }
         }

         try {
            this.plugin.store().saveProfile(data);
         } catch (RuntimeException var9) {
            data.prefixes.clear();
            data.prefixes.addAll(old);
            data.selectedPrefix = selected;
            throw var9;
         }

         this.plugin.refreshAll();
         this.plugin.tell(sender, "&aTitles updated for " + target.getName() + ".");
      }
   }

   public void manage(Player p, String group, String... args) {
      staff(p);
      switch (group) {
         case "city" -> city(p, args);
         case "plot" -> plot(p, args);
         case "prefix" -> prefix(p, args);
         case "mt" -> admin(p, args);
         default -> throw new IllegalArgumentException("Invalid action.");
      }
   }

   private void admin(CommandSender sender, String[] a) {
      if(a.length==1 && a[0].equalsIgnoreCase("about")){plugin.releases().about(sender);return;}
      if(a.length==1 && a[0].equalsIgnoreCase("update")){
         staff(sender);plugin.releases().check(sender);return;
      }
      if(a.length==0 && !sender.hasPermission("minetopia.staff")){plugin.releases().about(sender);return;}
      if ((a.length == 0 && sender instanceof Player && sender.hasPermission("minetopia.staff"))
         || (a.length == 1 && Set.of("config", "admin", "menu").contains(a[0].toLowerCase(Locale.ROOT)))) {
         staff(sender);
         plugin.staffMenu().home(player(sender));
         return;
      }
      if (a.length != 0 && !a[0].equalsIgnoreCase("help")) {
         this.staff(sender);
         if(a.length==2 && a[0].equalsIgnoreCase("balance")){
            OfflinePlayer who=this.known(a[1]);
            var account=plugin.store().profile(who.getUniqueId(),who.getName());
            plugin.tell(sender,"&f"+account.name+" &7• "+(account.exact==null?"Minetopia":"Essentials")+" &f"+nl.minetopia.ui.Style.balance(account));
            return;
         }
         this.need(a, 3, "/mt mint|balance|fitness <player> <value>");
         OfflinePlayer target = this.known(a[1]);
         String var4 = a[0].toLowerCase(Locale.ROOT);
         switch (var4) {
            case "mint":
               this.need(a, 4, "/mt mint <player> <material> <1–64>");
               Player p = target.getPlayer();
               if (p == null) {
                  throw new IllegalArgumentException("That player must be online.");
               }

               this.cityPlayer(p);
               Material material = Material.matchMaterial(a[2].toUpperCase(Locale.ROOT));
               int count = Integer.parseInt(a[3]);
               if (count < 1 || count > 64 || !this.plugin.cash().values().containsKey(material)) {
                  throw new IllegalArgumentException("Choose a configured material and 1–64 blocks.");
               }

               this.plugin.bank().mint(p,material,count);
               this.plugin.getLogger().info("MINT by " + sender.getName() + " to " + target.getUniqueId() + " " + material + " x" + count);
               this.plugin.tell(sender, "&aCash issued.");
               break;
            case "balance":
            case "fitness":
               if (this.plugin.bank().pending(target.getUniqueId())) {
                  throw new IllegalArgumentException("This account has a pending cash exchange. Reconnect to recover it first.");
               }

               Profile profile = this.plugin.store().profile(target.getUniqueId(), target.getName());
               long oldBalance = profile.balance;
               double oldFitness = profile.fitness;
               if (a[0].equalsIgnoreCase("balance")) {
                  long value = Long.parseLong(a[2]);
                  if (value < 0L || value > this.plugin.maximumBalance()) {
                     throw new IllegalArgumentException("Balance is outside the configured limit.");
                  }

                  profile.balance = value;
               } else {
                  double value = Double.parseDouble(a[2]);
                  if (!Double.isFinite(value) || value < 0.0 || value > plugin.maximumFitness()) {
                     throw new IllegalArgumentException("Fitness must be 0–"+(int)plugin.maximumFitness()+".");
                  }

                  profile.fitness = value;
               }

               try {
                  if(a[0].equalsIgnoreCase("balance"))this.plugin.store().saveWithBalance(profile,oldBalance,true);
                  else this.plugin.store().saveProfile(profile);
               } catch (RuntimeException var13) {
                  profile.balance = oldBalance;
                  profile.fitness = oldFitness;
                  throw var13;
               }

               this.plugin.refreshAll();
               this.plugin.getLogger().info("ADMIN " + sender.getName() + " " + a[0] + " " + target.getUniqueId() + " " + a[2]);
               this.plugin.tell(sender, "&aPlayer updated.");
               break;
            default:
               throw new IllegalArgumentException("Unknown action. Use /mt help.");
         }
      } else {
         help(sender,a.length>1?a[1]:"1");
      }
   }

   // Other servers may already own the vanilla /help label. Preserve topic lookups.
   @org.bukkit.event.EventHandler(ignoreCancelled=true)
   public void playerHelp(org.bukkit.event.player.PlayerCommandPreprocessEvent e){
      var cmd=e.getMessage().strip();
      if(!cmd.matches("(?i)/help( [1-3])?"))return;
      e.setCancelled(true);help(e.getPlayer(),cmd.length()==5?"1":cmd.substring(6));
   }

   private void help(CommandSender sender,String page){
      if(!page.matches("[1-4]"))throw new IllegalArgumentException("Use /mthelp 1 through 4.");
      var entries=switch(page){
         case "1"->List.of("city list|Cities and mayors","city register <world>|Choose your home",
            "prefix|Select a title","plottp list|Browse properties","plottp free|Find a vacant plot",
            "plottp info <id>|Inspect keys","plottp <id>|Travel","plotinfo|Review or buy this plot");
         case "2"->List.of("payment confirm <player>|Approve a request","payment decline <player>|Refuse a request",
            "trade accept <player>|Start trading","trade decline <player>|Refuse a trade","trade cancel|Cancel your trade",
            "plot member add <player>|Give a key","plot member remove <player>|Take back a key",
            "plot owner add <player>|Add a co-owner","plot owner remove <player>|Remove a co-owner");
         case "4"->List.of("prefixcolor|Title color","levelcolor|Level color","namecolor|Name color","chatcolor|Message color");
         default->List.of("permit|Permit desk","permit check|Inspect a permit","permit sign|Sign your draft",
            "cctv play|Resume footage","cctv pause|Pause footage","cctv back|Rewind","cctv forward|Skip ahead",
            "cctv restart|Replay from start","cctv exit|Return to the computer");
      };
      sender.sendMessage("§b§lMINETOPIA   §f"+List.of("City & travel","Payments, trade & keys","Permits & replay","Colors").get(Integer.parseInt(page)-1)+"  §7"+page+"/4");
      for(var entry:entries){
         int split=entry.indexOf('|');
         String command="/"+entry.substring(0,split),label=entry.substring(split+1);
         boolean fill=command.contains("<") || command.equals("/permit sign") || command.equals("/trade cancel");
         link(sender,"§b"+command+"  §f"+label,fill?command.split("<")[0]:command,fill);
      }
      if(page.equals("3") && sender instanceof Player p && plugin.active(p.getWorld())){
         var forms=plugin.permits().templates(p);
         if(!forms.isEmpty())link(sender,"§b/permit §f"+String.join(" · ",forms),"/permit ",true);
      }
      for(int i=1;i<=4;i++)if(i!=Integer.parseInt(page))
         link(sender,"§e› "+List.of("City & travel","Payments, trade & keys","Permits & replay","Colors").get(i-1),"/mthelp "+i,false);
   }
   private static void link(CommandSender sender,String label,String command,boolean fill){
      if(!(sender instanceof Player p)){sender.sendMessage(label);return;}
      var text=new net.md_5.bungee.api.chat.TextComponent(net.md_5.bungee.api.chat.TextComponent.fromLegacyText(label));
      text.setClickEvent(new net.md_5.bungee.api.chat.ClickEvent(fill?
         net.md_5.bungee.api.chat.ClickEvent.Action.SUGGEST_COMMAND:
         net.md_5.bungee.api.chat.ClickEvent.Action.RUN_COMMAND,command));
      p.spigot().sendMessage(text);
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] a) {
      List<String> options = new ArrayList<>();
      boolean staff = sender.hasPermission("minetopia.staff");
      String name = command.getName();
      if(name.equals("mthelp"))return a.length==1?List.of("1","2","3","4"):List.of();
      if(name.equals("plottp")){
         if(a.length==1)options.addAll(List.of("list","free","info","go"));
         if(a.length==1 || a.length==2 && (a[0].equalsIgnoreCase("info") || a[0].equalsIgnoreCase("go")))
            options.addAll(plugin.store().plots.keySet());
      } else if (a.length == 1) {
         options.addAll(switch (name) {
            case "city" -> staff ? List.of("add", "color", "mayor", "remove", "register", "list", "help") : List.of("register", "list", "help");
            case "plot" -> staff ? List.of("create", "import", "expand", "delete", "owner", "member", "help") : List.of("owner", "member", "help");
            case "prefix" -> staff ? List.of("grant", "revoke") : List.of();
            case "cctv" -> List.of("pause","play","back","forward","restart","exit");
            case "trade" -> List.of("accept","decline","cancel");
            case "payment" -> List.of("confirm", "decline");
            case "minetopia" -> staff ? List.of("config", "mint", "balance", "fitness", "help", "about", "update") : List.of("help","about");
            default -> List.of();
         });
      } else if(name.equals("trade") && a.length==2 && sender instanceof Player p){
         options.addAll(plugin.trading().awaiting(p));
      } else if(name.equals("payment") && a.length==2 && sender instanceof Player p){
         options.addAll(plugin.payments().awaiting(p));
      } else if (name.equals("city") && a.length == 2) {
         Bukkit.getWorlds().forEach(w -> options.add(w.getName()));
      } else if (name.equals("city") && a.length == 3 && a[0].equalsIgnoreCase("color")) {
         Arrays.stream(ChatColor.values()).filter(ChatColor::isColor).forEach(c -> options.add(c.name()));
      } else if (name.equals("plot") && a.length == 2 && Set.of("owner", "member").contains(a[0])) {
         options.addAll(List.of("add", "remove"));
      } else if (!name.equals("plot")
         || (a.length != 2 || !Set.of("delete", "expand").contains(a[0])) && (a.length != 4 || !Set.of("owner", "member").contains(a[0]))) {
         if (name.equals("minetopia") && a.length == 3 && a[0].equalsIgnoreCase("mint")) {
            this.plugin.cash().values().keySet().forEach(m -> options.add(m.name()));
         } else if (a.length == 2 && Set.of("prefix", "minetopia").contains(name)
            || a.length == 3 && (name.equals("plot") || name.equals("city") && a[0].equalsIgnoreCase("mayor"))) {
            Bukkit.getOnlinePlayers().forEach(p -> options.add(p.getName()));
         }
      } else {
         options.addAll(this.plugin.store().plots.keySet());
      }

      if(staff && name.equals("plot") && a.length>=3 && a[0].equalsIgnoreCase("create")){
         if(a.length==3)options.add("empty");
         if(a.length<=4)options.add("vert");
      }
      String current = a[a.length - 1].toLowerCase(Locale.ROOT);
      return options.stream().filter(s -> s.toLowerCase(Locale.ROOT).startsWith(current)).sorted().toList();
   }
}
