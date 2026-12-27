package nl.minetopia.plot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import nl.minetopia.MinetopiaPlugin;
import nl.minetopia.model.Bounds;
import nl.minetopia.model.Plot;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;

public final class Plots {
   private final Map<Plots.Chunk, List<Plot>> index = new HashMap<>();
   private final Map<UUID, Integer> ownership = new HashMap<>();
   private final Map<UUID, Location[]> selections = new HashMap<>();
   private final MinetopiaPlugin plugin;

   public Plots(MinetopiaPlugin var1) {
      this.plugin = var1;
      this.rebuild();
   }

   public void rebuild() {
      this.index.clear();
      this.refreshOwnership();

      for (Plot var2 : this.plugin.store().plots.values()) {
         this.validateSize(var2.bounds);

         for (int var3 = var2.bounds.minX() >> 4; var3 <= var2.bounds.maxX() >> 4; var3++) {
            for (int var4 = var2.bounds.minZ() >> 4; var4 <= var2.bounds.maxZ() >> 4; var4++) {
               List<Plot> var5 = this.index.computeIfAbsent(new Plots.Chunk(var2.bounds.world(), var3, var4), var0 -> new ArrayList<>());

               for (Plot var7 : var5) {
                  if (var7.bounds.overlaps(var2.bounds)) {
                     throw new IllegalStateException("Overlapping plots: " + var7.id + " and " + var2.id);
                  }
               }

               var5.add(var2);
            }
         }
      }
   }

   public void validateSize(Bounds var1) {
      if (var1.chunks() > this.plugin.getConfig().getLong("plots.maximum-indexed-chunks", 4096L)) {
         throw new IllegalArgumentException("This plot covers too many chunks. Select a smaller region.");
      }
   }

   public Plot at(Location var1) {
      if (var1.getWorld() != null && this.plugin.active(var1.getWorld())) {
         for (Plot var3 : this.index.getOrDefault(new Plots.Chunk(var1.getWorld().getUID(), var1.getBlockX() >> 4, var1.getBlockZ() >> 4), List.of())) {
            if (var3.bounds.contains(var1.getWorld().getUID(), var1.getBlockX(), var1.getBlockY(), var1.getBlockZ())) {
               return var3;
            }
         }

         return null;
      } else {
         return null;
      }
   }

   public Plot standing(Player player) {
      Location feet=player.getLocation();
      Plot plot=at(feet);
      return plot!=null?plot:at(feet.clone().subtract(0,.15,0));
   }

   public static boolean bypasses(Player player) {
      return player.isOp() || player.hasPermission("minetopia.staff") || player.hasPermission("minetopia.bypass");
   }

   public boolean allowed(Player var1, Location var2) {
      if (var2.getWorld() == null || !this.plugin.active(var2.getWorld())) {
         return true;
      } else if (bypasses(var1)) {
         return true;
      } else {
         Plot var3 = this.at(var2);
         return var3 != null && var3.allows(var1.getUniqueId());
      }
   }

   public boolean boundary(Location var1, Location var2) {
      return this.at(var1) != this.at(var2);
   }

   public void select(Player var1, Location var2, int var3) {
      Location[] var4 = this.selections.computeIfAbsent(var1.getUniqueId(), var0 -> new Location[2]);
      if (var4[1 - var3] != null && !var4[1 - var3].getWorld().equals(var2.getWorld())) {
         var4[1 - var3] = null;
      }

      var4[var3] = var2.clone();
      this.plugin.tell(var1, "&bCorner " + (var3 + 1) + " &7→ &f" + var2.getBlockX() + ", " + var2.getBlockY() + ", " + var2.getBlockZ());
      var1.spawnParticle(Particle.END_ROD, var2.clone().add(0.5, 0.8, 0.5), 12, 0.2, 0.3, 0.2, 0.01);
   }

   public Bounds selection(Player var1) {
      Location[] var2 = this.selections.get(var1.getUniqueId());
      if (var2 != null && var2[0] != null && var2[1] != null) {
         if (var2[0].getWorld().equals(var1.getWorld()) && var2[1].getWorld().equals(var1.getWorld())) {
            return Bounds.between(
               var1.getWorld().getUID(),
               var2[0].getBlockX(),
               var2[0].getBlockY(),
               var2[0].getBlockZ(),
               var2[1].getBlockX(),
               var2[1].getBlockY(),
               var2[1].getBlockZ()
            );
         } else {
            throw new IllegalArgumentException("Your selection must be in this city world.");
         }
      } else {
         throw new IllegalArgumentException("Select both corners with /plotwand first.");
      }
   }

   public void create(String var1, Bounds var2, UUID var3) {
      if (!var1.matches("[a-z0-9_-]{1,32}")) {
         throw new IllegalArgumentException("Use 1–32 lowercase letters, digits, underscores or hyphens.");
      } else if (this.plugin.store().plots.containsKey(var1)) {
         throw new IllegalArgumentException("That plot name is already in use.");
      } else {
         this.validateSize(var2);

         for (Plot var5 : this.plugin.store().plots.values()) {
            if (var5.bounds.overlaps(var2)) {
               throw new IllegalArgumentException("Selection overlaps " + var5.id + ".");
            }
         }

         Plot var7 = new Plot(var1, var2);
         if(var3!=null)var7.owners.add(var3);
         this.plugin.store().plots.put(var1, var7);

         try {
            this.plugin.store().saveWorlds();
            this.rebuild();
         } catch (RuntimeException var6) {
            this.plugin.store().plots.remove(var1);
            this.rebuild();
            throw var6;
         }
      }
   }

   public void refreshOwnership() {
      this.ownership.clear();

      for (Plot var2 : this.plugin.store().plots.values()) {
         for (UUID var4 : var2.owners) {
            this.ownership.merge(var4, 1, Integer::sum);
         }
      }
   }

   public int owned(UUID var1) {
      return this.ownership.getOrDefault(var1, 0);
   }

   public void forget(UUID var1) {
      this.selections.remove(var1);
   }

   private record Chunk(UUID world, int x, int z) {
   }
}
