package nl.minetopia.ui;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import nl.minetopia.MinetopiaPlugin;
import nl.minetopia.model.City;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;

public final class CityClock {
   private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd-MM-uuuu", Locale.ROOT);
   private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);

   public static ZoneId zone(String id) {
      try {
         return "SYSTEM".equalsIgnoreCase(id) ? ZoneId.systemDefault() : ZoneId.of(id);
      } catch (DateTimeException ex) {
         throw new IllegalArgumentException("Use SYSTEM or a timezone such as Europe/Amsterdam.");
      }
   }

   static String display(ZonedDateTime now, String c) {
      return Style.color(c + "Date: &f" + DATE.format(now) + "     " + c + "Time: &f" + TIME.format(now));
   }

   static long ticks(LocalTime time) {
      return (time.toSecondOfDay() * 1000L / 3600 + 18000) % 24000;
   }

   public static void update(MinetopiaPlugin plugin) {
      var config = plugin.getConfig();
      ZonedDateTime now = ZonedDateTime.now(zone(config.getString("clock.timezone", "SYSTEM")));
      for (City city : plugin.store().cities.values()) {
         World world = Bukkit.getWorld(city.world());
         if (world == null) continue;
         if (config.getBoolean("clock.sync-world-time", true)) {
            // Use the nearest day. setTime would skip a full day on each backwards correction.
            long delta = Math.floorMod(ticks(now.toLocalTime()) - world.getTime() + 12000, 24000) - 12000;
            if (delta != 0) world.setFullTime(world.getFullTime() + delta);
         }
         if (config.getBoolean("clock.actionbar", true)) {
            String bar=display(now,plugin.cityColor(city));
            for (Player p : world.getPlayers()) if(!plugin.security().viewing(p))p.spigot().sendMessage(ChatMessageType.ACTION_BAR,
               TextComponent.fromLegacyText(bar+plugin.cars().dashboard(p)));
         }
      }
   }
}
