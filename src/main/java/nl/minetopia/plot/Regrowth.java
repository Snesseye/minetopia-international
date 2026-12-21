package nl.minetopia.plot;

import java.util.*;
import java.nio.file.*;
import nl.minetopia.storage.AtomicFiles;
import org.bukkit.event.world.WorldLoadEvent;
import nl.minetopia.MinetopiaPlugin;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.StructureGrowEvent;

/** Remember both halves of a plant as a unit. A successful placement invalidates the whole job. */
public final class Regrowth implements Listener {
   private final MinetopiaPlugin plugin;
   private final Map<Location,Job> pending = new HashMap<>();
   private final Set<Job> unloaded = new HashSet<>();
   private record Job(Map<Location,BlockData> blocks,long due) {}
   private final List<String> waiting = new ArrayList<>();

   public Regrowth(MinetopiaPlugin plugin) { this.plugin = plugin; }

   static boolean plant(Material m) {
      return m == Material.SHORT_GRASS || m == Material.TALL_GRASS || m.name().endsWith("_LEAVES");
   }

   static boolean publicPlant(MinetopiaPlugin plugin, Player p, Block b) {
      if (!plant(b.getType()) || !plugin.active(b.getWorld()) || p.hasPermission("minetopia.bypass") || plugin.staffMenu().building(p)
         || plugin.plots().at(b.getLocation()) != null) return false;
      if (b.getType() == Material.TALL_GRASS && b.getBlockData() instanceof Bisected data) {
         return plugin.plots().at(b.getRelative(data.getHalf() == Bisected.Half.TOP ? BlockFace.DOWN : BlockFace.UP).getLocation()) == null;
      }
      return true;
   }

   private void invalidate(Location where) {
      Job old = pending.get(where);
      if (old == null) return;
      unloaded.remove(old);
      old.blocks.keySet().forEach(pending::remove);
   }

   @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
   public void placed(BlockPlaceEvent event) {
      invalidate(event.getBlock().getLocation());
      if (event instanceof BlockMultiPlaceEvent multi) {
         multi.getReplacedBlockStates().forEach(s -> invalidate(s.getLocation()));
      }
   }

   @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
   public void piston(BlockPistonExtendEvent e) {
      if (pending.isEmpty()) return;
      invalidate(e.getBlock().getRelative(e.getDirection()).getLocation());
      e.getBlocks().forEach(b -> invalidate(b.getRelative(e.getDirection()).getLocation()));
   }

   @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
   public void retract(BlockPistonRetractEvent e) {
      if (pending.isEmpty()) return;
      e.getBlocks().forEach(b -> invalidate(b.getRelative(e.getDirection()).getLocation()));
   }

   @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
   public void grow(StructureGrowEvent e) {
      if (!pending.isEmpty()) e.getBlocks().forEach(b -> invalidate(b.getLocation()));
   }

   @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
   public void broken(BlockBreakEvent event) {
      Block b = event.getBlock();
      invalidate(b.getLocation());
      if (!publicPlant(plugin, event.getPlayer(), b)) return;
      Map<Location,BlockData> blocks = new LinkedHashMap<>();
      if (b.getType() == Material.TALL_GRASS && b.getBlockData() instanceof Bisected data) {
         Block lower = data.getHalf() == Bisected.Half.TOP ? b.getRelative(BlockFace.DOWN) : b;
         Block upper = lower.getRelative(BlockFace.UP);
         if (lower.getType() != Material.TALL_GRASS || upper.getType() != Material.TALL_GRASS) return;
         blocks.put(lower.getLocation(), lower.getBlockData());
         blocks.put(upper.getLocation(), upper.getBlockData());
      } else blocks.put(b.getLocation(), b.getBlockData());
      long ticks = 20L * Math.max(1,plugin.getConfig().getInt("protection.regrowth-seconds",60));
      schedule(new Job(blocks,System.currentTimeMillis()+ticks*50L),ticks);
   }

   private void schedule(Job job,long ticks) {
      job.blocks.keySet().forEach(l -> { invalidate(l); pending.put(l,job); });
      Bukkit.getScheduler().runTaskLater(plugin, () -> restore(job), ticks);
   }

   private void restore(Job job) {
      Location first = job.blocks.keySet().iterator().next();
      if (pending.get(first) != job) return;
      World world = first.getWorld();
      if (!plugin.active(world)) { invalidate(first); return; }
      if (!world.isChunkLoaded(first.getBlockX() >> 4, first.getBlockZ() >> 4)) {
         unloaded.add(job);
         return;
      }
      invalidate(first);
      for (var entry : job.blocks.entrySet()) {
         Location at = entry.getKey();
         Material current = at.getBlock().getType();
         boolean water = current == Material.WATER && entry.getValue() instanceof Waterlogged w && w.isWaterlogged();
         if ((!at.getBlock().isEmpty() && !water) || plugin.plots().at(at) != null) return;
      }
      if (!first.getBlock().canPlace(job.blocks.get(first))) return;
      job.blocks.forEach((location,data) -> location.getBlock().setBlockData(data, false));
   }

   @EventHandler
   public void loaded(ChunkLoadEvent event) {
      if (unloaded.isEmpty()) return;
      var chunk = event.getChunk();
      for (Job job : List.copyOf(unloaded)) {
         Location l = job.blocks.keySet().iterator().next();
         if (l.getWorld() == chunk.getWorld() && (l.getBlockX() >> 4) == chunk.getX() && (l.getBlockZ() >> 4) == chunk.getZ())
            Bukkit.getScheduler().runTask(plugin, () -> restore(job));
      }
   }

   private Path file() { return plugin.getDataFolder().toPath().resolve("regrowth.txt"); }

   public void resume() {
      try {
         if (!Files.exists(file())) return;
         waiting.addAll(Files.readAllLines(file()));
         for (World world : Bukkit.getWorlds()) resume(world);
         Files.delete(file());
      } catch (Exception ex) {
         plugin.getLogger().warning("Could not resume city regrowth: " + ex.getMessage());
      }
   }

   @EventHandler
   public void world(WorldLoadEvent e) { resume(e.getWorld()); }

   private void resume(World world) {
      String prefix = world.getUID() + " ";
      for (Iterator<String> it = waiting.iterator();it.hasNext();) {
         String line = it.next();
         if (!line.startsWith(prefix)) continue;
         it.remove();
         try {
            String[] fields = line.split(" ");
            long due = Long.parseLong(fields[1]);
            int x = Integer.parseInt(fields[2]), y = Integer.parseInt(fields[3]), z = Integer.parseInt(fields[4]);
            Map<Location,BlockData> blocks = new LinkedHashMap<>();
            for (int i=5;i<fields.length;i++) {
               BlockData data = Bukkit.createBlockData(fields[i]);
               if (!plant(data.getMaterial()) || i>6) throw new IllegalArgumentException();
               blocks.put(new Location(world,x,y++,z),data);
            }
            if (!blocks.isEmpty()) schedule(new Job(blocks,due),Math.max(1,(due-System.currentTimeMillis())/50));
         } catch (RuntimeException bad) {
            plugin.getLogger().warning("Skipped invalid regrowth entry in " + world.getName());
         }
      }
   }

   public void shutdown() {
      List<String> lines = new ArrayList<>(waiting);
      for (Job job : new HashSet<>(pending.values())) {
         Location l = job.blocks.keySet().iterator().next();
         String row = l.getWorld().getUID()+" "+job.due+" "+l.getBlockX()+" "+l.getBlockY()+" "+l.getBlockZ();
         for (BlockData data : job.blocks.values()) row += " "+data.getAsString();
         lines.add(row);
      }
      try {
         if (!lines.isEmpty()) AtomicFiles.write(file(),String.join("\n",lines));
      } catch (java.io.IOException ex) {
         throw new IllegalStateException("Could not save city regrowth.",ex);
      }
   }
}
