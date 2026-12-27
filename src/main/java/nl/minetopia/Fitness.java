package nl.minetopia;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import nl.minetopia.model.Profile;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

public final class Fitness implements Listener {
   private final MinetopiaPlugin plugin;
   private final Map<UUID, Fitness.Sample> samples = new HashMap<>();
   private final Map<UUID, Long> fruit = new HashMap<>();
   private final Map<UUID, Long> jump = new HashMap<>();
   private final Map<UUID,Integer> bonuses=new HashMap<>();
   private final Map<UUID, Float> original = new HashMap<>();
   private final Map<UUID, Float> applied = new HashMap<>();

   public Fitness(MinetopiaPlugin plugin) {
      this.plugin = plugin;
   }

   private boolean eligible(Player p) {
      return this.plugin.active(p.getWorld())
         && !plugin.cuffs().held(p)
         && !p.isDead()
         && !p.isFlying()
         && !p.isGliding()
         && !p.isInsideVehicle()
         && !p.isSwimming()
         && (p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE);
   }

   static boolean water(org.bukkit.inventory.ItemStack item) {
      return item.getType() == Material.POTION && item.getItemMeta() instanceof org.bukkit.inventory.meta.PotionMeta meta
         && meta.getBasePotionType() == org.bukkit.potion.PotionType.WATER && !meta.hasCustomEffects();
   }

   static long remaining(Profile data, long now, long seconds) {
      if (data.lastDrink == 0) return 0;
      return Math.max(0, (data.lastDrink + seconds * 1000L - now + 999L) / 1000L);
   }

   @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
   public void limitWater(PlayerItemConsumeEvent e) {
      Player p = e.getPlayer();
      if (!plugin.active(p.getWorld()) || !water(e.getItem())) return;
      long left = remaining(plugin.profile(p), System.currentTimeMillis(), plugin.getConfig().getLong("hydration.cooldown-seconds",300));
      if (left > 0) {
         e.setCancelled(true);
         plugin.tell(p, "&7Drink again in &f" + (left / 60) + "m " + (left % 60) + "s&7.");
      }
   }

   static boolean drain(Profile data, long grace, double loss) {
      data.thirstySeconds++;
      data.dirty = true;
      long overdue = data.thirstySeconds - grace;
      if (overdue <= 0 || overdue % 60 != 0) return false;
      data.fitness = Math.max(0, data.fitness - loss);
      return true;
   }

   public void hydrate() {
      long grace = plugin.getConfig().getLong("hydration.grace-seconds",600);
      double loss = plugin.getConfig().getDouble("hydration.loss-per-minute",0.1);
      for (Player p : Bukkit.getOnlinePlayers()) {
         if (!plugin.active(p.getWorld()) || p.isDead() ||
             (p.getGameMode() != GameMode.SURVIVAL && p.getGameMode() != GameMode.ADVENTURE)) continue;
         Profile data = plugin.profile(p);
         if (drain(data,grace,loss)) apply(p);
         if (data.thirstySeconds == grace || (data.thirstySeconds > grace && (data.thirstySeconds - grace) % 600 == 0))
            plugin.tell(p, "&bYou are thirsty. &7Drink a water bottle to maintain your condition.");
      }
   }

   static int jumpTier(double value,double max,double first,double second) {
      if(max<=0)return 0;
      return value*100>=max*second?2:value*100>=max*first?1:0;
   }
   private void jumpEffect(Player p,double value){
      var cfg=plugin.getConfig();
      int level=jumpTier(value,plugin.maximumFitness(),cfg.getDouble("fitness.jump-one-percent",60),cfg.getDouble("fitness.jump-two-percent",92));
      if(level==0 || p.isDead() || (p.getGameMode()!=GameMode.SURVIVAL && p.getGameMode()!=GameMode.ADVENTURE)){
         resetBonus(p);return;
      }
      var active=p.getPotionEffect(PotionEffectType.JUMP_BOOST);
      boolean ours=managed(active,bonuses.get(p.getUniqueId()));
      if(active!=null && !ours) {bonuses.remove(p.getUniqueId());return;}
      if(ours && active.getAmplifier()==level-1 && active.getDuration()>35)return;
      if(ours && active.getAmplifier()!=level-1)resetBonus(p);
      if(p.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST,65,level-1,true,false,true)))
         bonuses.put(p.getUniqueId(),level-1);
   }
   private static boolean managed(PotionEffect active,Integer amplifier){
      return active!=null && amplifier!=null && active.getAmplifier()==amplifier && !active.isInfinite()
         && active.getDuration()<=65 && active.isAmbient() && !active.hasParticles() && active.hasIcon();
   }
   private void resetBonus(Player p){
      Integer last=bonuses.remove(p.getUniqueId());
      if(last!=null && managed(p.getPotionEffect(PotionEffectType.JUMP_BOOST),last))p.removePotionEffect(PotionEffectType.JUMP_BOOST);
   }

   public void sample() {
      for (Player p : Bukkit.getOnlinePlayers()) {
         if(plugin.active(p.getWorld()))jumpEffect(p,plugin.profile(p).condition(plugin.maximumFitness(),System.currentTimeMillis()));
         if (!this.eligible(p)) {
            this.samples.remove(p.getUniqueId());
         } else {
            Location now = p.getLocation();
            Fitness.Sample previous = this.samples.put(p.getUniqueId(), new Fitness.Sample(now, p.isOnGround()));
            if (previous != null && previous.location.getWorld().equals(now.getWorld())) {
               double squared = previous.location.distanceSquared(now);
               if (!(squared <= 0.001) && !(squared > 36.0)) {
                  Material block = now.getBlock().getType();
                  boolean ladder = block == Material.LADDER || block == Material.VINE || block.name().contains("VINES");
                  double distance = ladder ? Math.sqrt(squared) : Math.hypot(now.getX() - previous.location.getX(), now.getZ() - previous.location.getZ());
                  if (ladder || p.isOnGround() || previous.grounded) {
                     double multiplier = ladder
                        ? this.plugin.getConfig().getDouble("fitness.ladder-multiplier")
                        : (p.isSprinting() ? this.plugin.getConfig().getDouble("fitness.sprint-multiplier") : 1.0);
                     this.gain(p, (1+.1*plugin.profile(p).dose(System.currentTimeMillis())) * distance * this.plugin.getConfig().getDouble("fitness.points-per-meter") * multiplier);
                  }
               }
            }
         }
      }
   }

   private void gain(Player p, double value) {
      if (Double.isFinite(value) && !(value <= 0.0)) {
         Profile data = this.plugin.profile(p);
         double before = data.fitness;
         data.fitness = Math.max(before, Math.min(plugin.maximumFitness(), before + value));
         if (before != data.fitness) {
            data.dirty = true;
            this.apply(p);
         }
      }
   }

   public void apply(Player p) {
      UUID id = p.getUniqueId();
      if (!this.plugin.active(p.getWorld())) {
         this.restore(p);
      } else {
         this.original.putIfAbsent(id, p.getWalkSpeed());
         double fitness = this.plugin.profile(p).condition(plugin.maximumFitness(),System.currentTimeMillis());
         jumpEffect(p,fitness);
         double min = this.plugin.getConfig().getDouble("fitness.minimum-speed");
         double max = this.plugin.getConfig().getDouble("fitness.maximum-speed");
         float speed = (float)(fitness <= 40.0 ? min + (0.2 - min) * fitness / 40.0 : 0.2 + (max - 0.2) * Math.clamp((fitness - 40.0) / (plugin.maximumFitness() - 40.0), 0.0, 1.0));
         if (Float.compare(p.getWalkSpeed(), speed) != 0) {
            p.setWalkSpeed(speed);
         }

         this.applied.put(id, speed);
      }
   }

   public void restore(Player p) {
      UUID id = p.getUniqueId();
      resetBonus(p);
      Float old = this.original.remove(id);
      Float last = this.applied.remove(id);
      if (old != null && last != null && Float.compare(p.getWalkSpeed(), last) == 0) {
         p.setWalkSpeed(old);
      }

      this.samples.remove(id);
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void consume(PlayerItemConsumeEvent e) {
      Player p = e.getPlayer();
      if (plugin.active(p.getWorld()) && water(e.getItem())) {
         Profile data = plugin.profile(p);
         data.lastDrink = System.currentTimeMillis();
         data.thirstySeconds = 0;
         data.dirty = true;
         if (p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE)
            gain(p, plugin.getConfig().getDouble("hydration.drink-points",0.25));
         plugin.tell(p, "&bRefreshed &7• &fWater replenished");
         return;
      }
      if (this.eligible(p) && this.plugin.getConfig().getStringList("fitness.healthy-foods").contains(e.getItem().getType().name())) {
         long now = System.currentTimeMillis();
         if (now - this.fruit.getOrDefault(p.getUniqueId(), 0L) >= this.plugin.getConfig().getLong("fitness.fruit-cooldown-seconds") * 1000L) {
            this.fruit.put(p.getUniqueId(), now);
            this.gain(p, this.plugin.getConfig().getDouble("fitness.fruit-points"));
         }
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void move(PlayerMoveEvent e) {
      Player p = e.getPlayer();
      if (e.getTo() != null && this.eligible(p)) {
         double dy = e.getTo().getY() - e.getFrom().getY();
         if (!(dy < 0.3) && !(dy > 0.69) && e.getFrom().clone().subtract(0.0, 0.1, 0.0).getBlock().getType().isSolid()) {
            long now = System.currentTimeMillis();
            if (now - this.jump.getOrDefault(p.getUniqueId(), 0L) >= 800L) {
               this.jump.put(p.getUniqueId(), now);
               this.gain(p, (1+.1*plugin.profile(p).dose(now))*this.plugin.getConfig().getDouble("fitness.jump-points"));
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void teleport(PlayerTeleportEvent e) {
      this.samples.remove(e.getPlayer().getUniqueId());
   }

   @EventHandler
   public void quit(PlayerQuitEvent e) {
      UUID id = e.getPlayer().getUniqueId();
      this.restore(e.getPlayer());
      this.fruit.remove(id);
      this.jump.remove(id);
   }

   private record Sample(Location location, boolean grounded) {
   }
}
