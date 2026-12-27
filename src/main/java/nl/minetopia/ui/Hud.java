package nl.minetopia.ui;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import nl.minetopia.MinetopiaPlugin;
import nl.minetopia.model.City;
import nl.minetopia.model.Profile;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

public final class Hud {
   private final Map<UUID, Hud.Board> boards = new HashMap<>();
   private final MinetopiaPlugin plugin;
   private final Climate climate=new Climate();

   public Hud(MinetopiaPlugin plugin) {
      this.plugin = plugin;
   }

   // Paper provides a blank number format. Keep the standard Spigot API as the baseline.
   private static void hideScores(Objective objective) {
      try {
         Class<?> format = Class.forName("io.papermc.paper.scoreboard.numbers.NumberFormat");
         Objective.class.getMethod("numberFormat",format).invoke(objective,format.getMethod("blank").invoke(null));
      } catch (ReflectiveOperationException | LinkageError unsupported) {
         // Spigot renders its own row numbers.
      }
   }

   record ListText(String header,String footer,String entry){
      static ListText current(Player p){
         return new ListText(p.getPlayerListHeader(),p.getPlayerListFooter(),p.getPlayerListName());
      }
      void apply(Player p){
         if(!Objects.equals(p.getPlayerListHeader(),header)||!Objects.equals(p.getPlayerListFooter(),footer))
            p.setPlayerListHeaderFooter(header,footer);
         if(!Objects.equals(p.getPlayerListName(),entry))p.setPlayerListName(entry);
      }
   }
   private final Map<UUID,ListText> before=new HashMap<>(),sent=new HashMap<>();
   private void resetTab(Player p){
      var old=before.remove(p.getUniqueId());var last=sent.remove(p.getUniqueId());
      if(old==null || last==null)return;
      var live=ListText.current(p);
      new ListText(Objects.equals(live.header,last.header)?old.header:live.header,
         Objects.equals(live.footer,last.footer)?old.footer:live.footer,
         Objects.equals(live.entry,last.entry)?old.entry:live.entry).apply(p);
   }
   static String upgrades(int n){return n>0?" &a(+"+n+")":"";}
   private void tab(Player p){
      var cfg=plugin.getConfig();
      if(!cfg.getBoolean("scoreboard.tablist-enabled",true) || !plugin.active(p.getWorld())){resetTab(p);return;}
      var city=plugin.store().cities.get(p.getWorld().getUID());
      var profile=plugin.profile(p);
      var color=plugin.cityColor(city);
      boolean icons=cfg.getBoolean("scoreboard.pack-icons",true);
      String role=cfg.getBoolean("scoreboard.tablist-show-titles",true) && !profile.selectedPrefix.isBlank()
         ?" &8· "+Rewards.color(profile,"prefix","&7")+profile.selectedPrefix:"";
      long online=Bukkit.getOnlinePlayers().stream().filter(other->other==p||p.canSee(other)).count();
      var list=new ListText(
         Style.color("\n  "+color+"&l"+cfg.getString("scoreboard.tablist-title","Minetopia International")+"  \n  "+
            icon(icons,4,"⌂",color)+" &f"+city.name()+"   &8│   "+color+"Online &f"+online+" &7/ "+Bukkit.getMaxPlayers()+"  \n"),
         Style.color("\n  "+color+"Ping &f"+p.getPing()+" ms   &8│   "+icon(icons,6,"◆",color)+" &f"+cfg.getString("scoreboard.footer","play.example.net")+"  \n"),
         Style.color("&8["+Rewards.color(profile,"level","&f")+plugin.level(profile)+"&8] "+Rewards.color(profile,"name",color)+p.getName()+role));
      var id=p.getUniqueId();
      before.computeIfAbsent(id,key->ListText.current(p));
      if(!list.equals(sent.get(id))){list.apply(p);sent.put(id,list);}
   }

   public void update(Player p) {
      tab(p);
      if (this.plugin.active(p.getWorld()) && this.plugin.getConfig().getBoolean("scoreboard.enabled")) {
         Hud.Board state = this.boards.get(p.getUniqueId());
         if (state == null) {
            if (!this.plugin.getConfig().getBoolean("scoreboard.take-over-existing") && p.getScoreboard().getObjective(DisplaySlot.SIDEBAR) != null) {
               return;
            }

            Scoreboard board = Objects.requireNonNull(Bukkit.getScoreboardManager()).getNewScoreboard();
            Objective objective = board.registerNewObjective("minetopia", Criteria.DUMMY, Style.color("&bMinetopia"));
            hideScores(objective);
            objective.setDisplaySlot(DisplaySlot.SIDEBAR);
            state = new Hud.Board(p.getScoreboard(), board, objective);
            this.boards.put(p.getUniqueId(), state);
            p.setScoreboard(board);

            for (int i = 0; i < 10; i++) {
               String entry = ChatColor.values()[i].toString() + ChatColor.RESET;
               Team line = board.registerNewTeam("line" + i);
               line.addEntry(entry);
               objective.getScore(entry).setScore(10 - i);
            }
         }

         if (p.getScoreboard() != state.board) {
            if (!this.plugin.getConfig().getBoolean("scoreboard.take-over-existing")) {
               this.boards.remove(p.getUniqueId());
               return;
            }

            p.setScoreboard(state.board);
         }

         City city = this.plugin.store().cities.get(p.getWorld().getUID());
         Profile profile = this.plugin.profile(p);
         String title = Style.color(this.plugin.cityColor(city) + "&l" + city.name());
         if (!state.objective.getDisplayName().equals(title)) {
            state.objective.setDisplayName(title);
         }

         City home = this.plugin.store().cities.get(profile.city);
         String c = plugin.cityColor(city);
         long degrees = climate.degrees(p,plugin.getConfig().getBoolean("scoreboard.local-temperature",true));
         boolean art=plugin.getConfig().getBoolean("scoreboard.pack-icons",true);
         String[] lines = {
            " ",
            icon(art,0,"✦",c) + " Level  " + Rewards.color(profile,"level","&f") + plugin.level(profile) + "&f/" + plugin.getConfig().getInt("services.maximum-level",100) + upgrades(plugin.upgrades(profile)),
            icon(art,1,"❤",c) + " Condition  &f" + String.format(Locale.ROOT, "%.1f", profile.condition(plugin.maximumFitness(),System.currentTimeMillis())) + "/" + (int)plugin.maximumFitness()+Rewards.timer(profile,System.currentTimeMillis()),
            icon(art,2,"☀",c) + " Temperature  &f" + degrees + "°C",
            "  ",
            icon(art,3,"♦",c) + " Bank  &f" + Style.balance(profile),
            icon(art,4,"⌂",c) + " Home  &f" + (home == null ? "Unregistered" : home.name()),
            icon(art,5,"▣",c) + " Properties  &f" + plugin.plots().owned(p.getUniqueId()),
            "   ",
            icon(art,6,"◆",c) + " &f" + plugin.getConfig().getString("scoreboard.footer", "play.example.net")
         };

         for (int i = 0; i < lines.length; i++) {
            Team line = state.board.getTeam("line" + i);
            String value = Style.color(lines[i]);
            if (!line.getPrefix().equals(value)) {
               line.setPrefix(value);
            }
         }

         for (Player other : Bukkit.getOnlinePlayers()) {
            String teamName = "p" + other.getUniqueId().toString().replace("-", "").substring(0, 15);
            Team team = state.board.getTeam(teamName);
            if (team == null) {
               team = state.board.registerNewTeam(teamName);
            }

            if (!team.hasEntry(other.getName())) {
               team.addEntry(other.getName());
            }

            Profile otherData = this.plugin.store().profiles.get(other.getUniqueId());
            if(otherData==null)continue;
            City registration = this.plugin.store().cities.get(otherData.city);
            ChatColor color = registration == null ? ChatColor.WHITE : ChatColor.valueOf(registration.color());
            if (team.getColor() != color) {
               team.setColor(color);
            }
         }
      } else {
         restoreSidebar(p);
      }
   }

   static String icon(boolean art,int index,String fallback,String color) {
      return (art?"&f"+(char)(0xE580+index)+color:color+fallback);
   }

   public void removePlayer(Player player) {
      this.restore(player);
      String name = "p" + player.getUniqueId().toString().replace("-", "").substring(0, 15);

      for (Hud.Board b : this.boards.values()) {
         Team t = b.board.getTeam(name);
         if (t != null) {
            t.unregister();
         }
      }
   }

   public void restore(Player p) {
      resetTab(p);
      restoreSidebar(p);
   }
   private void restoreSidebar(Player p) {
      climate.forget(p);
      Hud.Board b = this.boards.remove(p.getUniqueId());
      if (b != null && p.getScoreboard() == b.board) {
         p.setScoreboard(b.previous);
      }
   }

   private record Board(Scoreboard previous, Scoreboard board, Objective objective) {
   }
}
