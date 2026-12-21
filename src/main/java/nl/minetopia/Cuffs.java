package nl.minetopia;

import java.util.*;
import nl.minetopia.ui.Style;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.potion.*;
import org.bukkit.util.Vector;

/** One officer and one escorted player. Walk the officer's recent route through turns. */
public final class Cuffs implements Listener {
   private final MinetopiaPlugin plugin;
   private final Map<UUID,Escort> detained=new HashMap<>(),officers=new HashMap<>();
   private long ticks;
   private static final class Escort {
      final Player officer,subject;
      final Deque<Location> trail=new ArrayDeque<>();
      final long started;
      int stuck;
      boolean blind;
      double lastDistance=Double.MAX_VALUE;
      Location goal;
      Escort(Player officer,Player subject,long started){
         this.officer=officer;this.subject=subject;this.started=started;
      }
   }
   public Cuffs(MinetopiaPlugin plugin){this.plugin=plugin;}
   public ItemStack item(){
      ItemStack stack=Gear.model(Style.item(Material.PAPER,"&b&l"+plugin.getConfig().getString("items.cuffs","Handcuffs"),
         "&7Punch to escort or release.","&7Sneak + right-click to release your escort."),"cuffs");
      var meta=stack.getItemMeta();
      meta.setMaxStackSize(1);
      stack.setItemMeta(meta);
      return stack;
   }
   public boolean held(Player p){return detained.containsKey(p.getUniqueId());}
   private boolean authorized(Player p){
      return !plugin.getConfig().getBoolean("police.permission-required",true) ||
         p.hasPermission("minetopia.police") || p.hasPermission("minetopia.staff");
   }
   private boolean cuffs(Player p){return Gear.kind(p.getInventory().getItemInMainHand()).equals("cuffs");}
   private boolean available(Player p) {
      return p.isOnline() && !p.isDead() && p.getGameMode()!=GameMode.SPECTATOR && !p.isFlying() && !p.isInsideVehicle();
   }
   @EventHandler(priority=EventPriority.LOWEST)
   public void hit(EntityDamageByEntityEvent e){
      if(!(e.getDamager() instanceof Player p))return;
      if(held(p)){e.setCancelled(true);return;}
      if(!(e.getEntity() instanceof Player other) || e.getCause()!=EntityDamageEvent.DamageCause.ENTITY_ATTACK
         || !cuffs(p) || p==other)return;
      boolean denied=e.isCancelled();
      e.setCancelled(true);
      var existing=detained.get(other.getUniqueId());
      if(existing!=null){
         if(existing.officer==p || p.hasPermission("minetopia.staff"))release(existing);
         else plugin.tell(p,"&7This player is already being escorted.");
         return;
      }
      if(denied || !plugin.active(p.getWorld()) || !plugin.getConfig().getBoolean("police.enabled",true))return;
      if(!authorized(p)){plugin.tell(p,"&7Police access required.");return;}
      if(officers.containsKey(p.getUniqueId()) || officers.containsKey(other.getUniqueId())){
         plugin.tell(p,"&7Finish the current escort first.");return;
      }
      if(!available(p) || !available(other) || p.getWorld()!=other.getWorld() || p.getLocation().distanceSquared(other.getLocation())>25)return;
      var escort=new Escort(p,other,ticks);
      officers.put(p.getUniqueId(),escort);detained.put(other.getUniqueId(),escort);
      other.closeInventory();other.setSprinting(false);
      other.sendTitle(Style.color("&b&lYou're handcuffed"),Style.color("&7Escorted by &f"+p.getName()),6,58,14);
      other.getWorld().playSound(other.getLocation(),Sound.BLOCK_CHAIN_PLACE,.92f,.85f);
      other.getWorld().spawnParticle(Particle.CRIT,other.getLocation().add(0,1,0),16,.28,.16,.28,.06);
      plugin.tell(p,"&bEscorting &f"+other.getName()+"&7. Punch again or sneak-use the cuffs to release.");
   }
   @EventHandler(priority=EventPriority.LOWEST)
   public void use(PlayerInteractEvent e) {
      Player p=e.getPlayer();
      if(held(p)){e.setCancelled(true);return;}
      if(e.getHand()==EquipmentSlot.HAND && p.isSneaking() && cuffs(p) &&
         (e.getAction()==Action.RIGHT_CLICK_AIR || e.getAction()==Action.RIGHT_CLICK_BLOCK)){
         var current=officers.get(p.getUniqueId());
         if(current!=null){e.setCancelled(true);release(current);}
      }
   }
   @EventHandler(priority=EventPriority.LOWEST) public void at(PlayerInteractAtEntityEvent e){interact(e);}
   @EventHandler(priority=EventPriority.LOWEST) public void interact(PlayerInteractEntityEvent e){
      var p=e.getPlayer();
      if(held(p)){e.setCancelled(true);return;}
      if(e.getHand()!=EquipmentSlot.HAND || !cuffs(p))return;
      var target=detained.get(e.getRightClicked().getUniqueId());
      if(target!=null && (target.officer==p || p.hasPermission("minetopia.staff"))){e.setCancelled(true);release(target);}
   }
   @EventHandler(priority=EventPriority.LOWEST)public void open(InventoryOpenEvent e){if(e.getPlayer() instanceof Player p && held(p))e.setCancelled(true);}
   @EventHandler public void drop(PlayerDropItemEvent e){if(held(e.getPlayer()))e.setCancelled(true);}
   @EventHandler public void place(BlockPlaceEvent e){if(held(e.getPlayer()))e.setCancelled(true);}
   @EventHandler public void destroy(BlockBreakEvent e){if(held(e.getPlayer()))e.setCancelled(true);}
   @EventHandler public void quit(PlayerQuitEvent e){end(e.getPlayer());}
   @EventHandler public void death(PlayerDeathEvent e){end(e.getEntity());}
   @EventHandler public void change(PlayerChangedWorldEvent e){end(e.getPlayer());}
   @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
   public void teleport(PlayerTeleportEvent e){
      if(e.getTo()==null || e.getFrom().getWorld()!=e.getTo().getWorld() || e.getFrom().distanceSquared(e.getTo())>64)end(e.getPlayer());
   }
   private void end(Player p){
      var current=detained.getOrDefault(p.getUniqueId(),officers.get(p.getUniqueId()));
      if(current!=null)release(current);
   }
   private void release(Escort escort){
      var p=escort.subject;
      if(!detained.remove(p.getUniqueId(),escort))return;
      officers.remove(escort.officer.getUniqueId(),escort);
      if(p.isOnline()){
         if(escort.blind){
            var active=p.getPotionEffect(PotionEffectType.BLINDNESS);
            if(active!=null && active.getAmplifier()==0 && active.getDuration()<=55 && active.isAmbient() && !active.hasParticles() && !active.hasIcon())
               p.removePotionEffect(PotionEffectType.BLINDNESS);
         }
         p.sendTitle(Style.color("&aReleased"),"",3,20,8);
         p.playSound(p.getLocation(),Sound.BLOCK_CHAIN_BREAK,.7f,1.3f);
      }
      if(escort.officer.isOnline())plugin.tell(escort.officer,"&7Escort ended for &f"+p.getName()+".");
   }
   public void shutdown(){for(var escort:List.copyOf(detained.values()))release(escort);}
   public void tick(){
      ticks++;
      if(detained.isEmpty())return;
      var cfg=plugin.getConfig();
      for(var escort:List.copyOf(detained.values())){
         var officer=escort.officer;var subject=escort.subject;
         long max=cfg.getLong("police.maximum-seconds");
         if(!available(officer)||!available(subject)||officer.getWorld()!=subject.getWorld()
            || !plugin.active(officer.getWorld())|| !authorized(officer)||!cfg.getBoolean("police.enabled",true)
            || max>0 && ticks-escort.started>=max*20 || officer.getLocation().distanceSquared(subject.getLocation())>24*24){
            release(escort);continue;
         }
         if((ticks-escort.started)%20==1){
            var effect=subject.getPotionEffect(PotionEffectType.BLINDNESS);
            if(effect==null || (!effect.isInfinite() && effect.getDuration()<=35 && effect.getAmplifier()==0))
               escort.blind=subject.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS,55,0,true,false,false));
         }
         if(ticks%2==0)follow(escort,cfg.getDouble("police.follow-distance",1.65));
      }
   }
   static Vector pull(Vector delta,double vertical,boolean grounded){
      double length=Math.hypot(delta.getX(),delta.getZ());
      double speed=Math.min(.52,length*.37);
      double y=grounded && delta.getY()>.28?.43:vertical;
      double ratio=speed/Math.max(.001,length);
      return new Vector(delta.getX()*ratio,y,delta.getZ()*ratio);
   }
   private void follow(Escort escort,double leash){
      Player p=escort.subject;
      var here=p.getLocation();
      var to=escort.officer.getLocation();
      var path=escort.trail;
      if(path.isEmpty()||path.getLast().distanceSquared(to)>.22)path.addLast(to);
      while(path.size()>60 || path.size()>1 && here.distanceSquared(path.getFirst())<.64)path.removeFirst();
      if(here.distanceSquared(to)<=leash*leash) {
         path.clear();escort.stuck=0;escort.goal=null;escort.lastDistance=Double.MAX_VALUE;return;
      }
      Location goal=path.getFirst();
      escort.goal=goal;
      double d=here.distanceSquared(goal);
      if(d>=escort.lastDistance-.01)escort.stuck++;else escort.stuck=0;
      escort.lastDistance=d;
      p.setSprinting(false);
      p.setVelocity(pull(goal.toVector().subtract(here.toVector()),p.getVelocity().getY(),p.isOnGround()));
      if(escort.stuck>12 || here.distanceSquared(to)>49){
         // Only catch up to a recorded, walkable position on the officer's path.
         Location safe=null;
         for(Location spot:path) {
            double dist=spot.distanceSquared(to);
            if(!spot.getWorld().isChunkLoaded(spot.getBlockX()>>4,spot.getBlockZ()>>4) || dist<1 || spot.distanceSquared(here)>60)continue;
            var feet=spot.getBlock();
            if(feet.isPassable() && feet.getRelative(0,1,0).isPassable() && !feet.getRelative(0,-1,0).isPassable()
               && !feet.isLiquid() && feet.getType()!=Material.FIRE && feet.getType()!=Material.SOUL_FIRE)safe=spot;
         }
         if(safe!=null){
            var move=safe.clone();move.setYaw(here.getYaw());move.setPitch(here.getPitch());
            if(p.teleport(move)){
               while(!path.isEmpty() && path.removeFirst()!=safe){}
               escort.stuck=0;escort.goal=null;
            }
         }
      }
   }
   @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
   public void move(PlayerMoveEvent e){
      var escort=detained.get(e.getPlayer().getUniqueId());
      if(escort==null||e instanceof PlayerTeleportEvent || e.getTo()==null)return;
      var goal=escort.goal==null?escort.officer.getLocation():escort.goal;
      if(e.getTo().getWorld()!=goal.getWorld() || e.getFrom().getWorld()!=goal.getWorld())return;
      double limit=plugin.getConfig().getDouble("police.follow-distance",1.65);
      double before=horizontal(e.getFrom(),goal),after=horizontal(e.getTo(),goal);
      if(after>Math.max(limit*limit,before+.001)){
         Location keep=e.getTo().clone();
         keep.setX(e.getFrom().getX());keep.setZ(e.getFrom().getZ());e.setTo(keep);
      }
   }
   private static double horizontal(Location a,Location b){
      double dx=a.getX()-b.getX(),dz=a.getZ()-b.getZ();return dx*dx+dz*dz;
   }
}
