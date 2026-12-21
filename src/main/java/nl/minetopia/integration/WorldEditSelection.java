package nl.minetopia.integration;

import nl.minetopia.MinetopiaPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

public final class WorldEditSelection {
   private WorldEditSelection() {
   }

   public static void importSelection(MinetopiaPlugin plugin, Player player) {
      if (!Bukkit.getPluginManager().isPluginEnabled("WorldEdit") && !Bukkit.getPluginManager().isPluginEnabled("FastAsyncWorldEdit")) {
         throw new IllegalArgumentException("Install WorldEdit or FAWE to import a selection, or use /plotwand.");
      } else {
         try {
            Class<?> adapter = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter");
            Object actor = adapter.getMethod("adapt", Player.class).invoke(null, player);
            Class<?> we = Class.forName("com.sk89q.worldedit.WorldEdit");
            Object instance = we.getMethod("getInstance").invoke(null);
            Object manager = we.getMethod("getSessionManager").invoke(instance);
            Object session = manager.getClass().getMethod("get", Class.forName("com.sk89q.worldedit.session.SessionOwner")).invoke(manager, actor);
            Object world = session.getClass().getMethod("getSelectionWorld").invoke(session);
            if (world == null) {
               throw new IllegalArgumentException("Complete a WorldEdit selection first.");
            } else {
               Object region = session.getClass().getMethod("getSelection", Class.forName("com.sk89q.worldedit.world.World")).invoke(session, world);
               if (!Class.forName("com.sk89q.worldedit.regions.CuboidRegion").isInstance(region)) {
                  throw new IllegalArgumentException("Use a cuboid WorldEdit selection.");
               } else {
                  World bukkitWorld = (World)adapter.getMethod("adapt", Class.forName("com.sk89q.worldedit.world.World")).invoke(null, world);
                  if (!player.getWorld().equals(bukkitWorld)) {
                     throw new IllegalArgumentException("The selection must be in your current city.");
                  } else {
                     for (int i = 0; i < 2; i++) {
                        Object vector = region.getClass().getMethod(i == 0 ? "getMinimumPoint" : "getMaximumPoint").invoke(region);
                        int x = (Integer)vector.getClass().getMethod("getBlockX").invoke(vector);
                        int y = (Integer)vector.getClass().getMethod("getBlockY").invoke(vector);
                        int z = (Integer)vector.getClass().getMethod("getBlockZ").invoke(vector);
                        plugin.plots().select(player, new Location(bukkitWorld, x, y, z), i);
                     }

                     plugin.tell(player, "&aSelection imported. Use /plot create <id> <owner> [vert].");
                  }
               }
            }
         } catch (LinkageError | ReflectiveOperationException var16) {
            throw new IllegalArgumentException(
               "Could not import that selection. Check your WorldEdit/FAWE version and both corners; /plotwand works independently.", var16
            );
         }
      }
   }
}
