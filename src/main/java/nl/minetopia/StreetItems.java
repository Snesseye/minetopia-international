package nl.minetopia;

import java.util.*;
import nl.minetopia.ui.Style;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.potion.*;
import org.bukkit.scheduler.BukkitRunnable;

public final class StreetItems implements Listener {
   private final MinetopiaPlugin plugin;
   private final Map<UUID,Long> shot=new HashMap<>(),immune=new HashMap<>(),use=new HashMap<>();
   private final Set<UUID> stunned=new HashSet<>();
   public StreetItems(MinetopiaPlugin plugin){this.plugin=plugin;}
   public static ItemStack make(String id){
      String name=switch(id){
         case "taser" -> "&e&lTaser";
         case "vape_mint" -> "&bFrost • Mint vape";
         case "vape_berry" -> "&dBloom • Berry vape";
         case "haze" -> "&6Haze • Smoke";
         case "flux" -> "&3Flux • Tablet";
         default -> throw new IllegalArgumentException("Unknown street item");
      };
      String effect=switch(id){
         case "taser" -> "&fPolice • 10 blocks • 2 second stun";
         case "vape_mint" -> "&fMint cloud • Night vision";
         case "vape_berry" -> "&fBerry cloud • Slow falling";
         case "haze" -> "&fSmoke • Slowness and nausea";
         default -> "&fSpeed followed by weakness";
      };
      ItemStack item=Gear.model(Style.item(Material.PAPER,name,effect,
            id.equals("taser")?"&7Right-click to fire • 12s recharge":id.startsWith("vape_")?"&7Right-click to inhale • 12s cooldown":"&7Fictional drug • Single use • 45s cooldown"),id);
      if(id.equals("taser")||id.startsWith("vape_")){
         var meta=item.getItemMeta();meta.setMaxStackSize(1);item.setItemMeta(meta);
      }
      return item;
   }
   static boolean take(Map<UUID,Long> times,UUID id,long now,long duration){
      if(times.getOrDefault(id,0L)>now)return false;
      times.put(id,now+duration);return true;
   }
   private static boolean playable(Player p){
      return !p.isDead() && (p.getGameMode()==GameMode.SURVIVAL||p.getGameMode()==GameMode.ADVENTURE);
   }
   @EventHandler(priority=EventPriority.LOWEST)
   public void use(PlayerInteractEvent e){
      Player p=e.getPlayer();
      if(stunned.contains(p.getUniqueId())){e.setCancelled(true);return;}
      if(e.getHand()!=EquipmentSlot.HAND || (e.getAction()!=Action.RIGHT_CLICK_AIR&&e.getAction()!=Action.RIGHT_CLICK_BLOCK))return;
      ItemStack item=p.getInventory().getItemInMainHand();
      if(item.getType()!=Material.PAPER)return;
      String id=Gear.kind(item);
      if(!Set.of("taser","haze","flux","vape_berry","vape_mint").contains(id))return;
      e.setCancelled(true);
      if(!plugin.active(p.getWorld())||p.isDead()||p.getGameMode()==GameMode.SPECTATOR||plugin.cuffs().held(p))return;
      if(id.equals("taser")){fire(p);return;}
      if(!plugin.getConfig().getBoolean("services.street-items",true))return;
      boolean vape=id.startsWith("vape_");
      if(!take(use,p.getUniqueId(),System.currentTimeMillis(),vape?12000:45000)){
         plugin.tell(p,"&7Wait for the previous effect to wear off.");return;
      }
      if(!vape&&playable(p)){
         item.setAmount(item.getAmount()-1);
         p.getInventory().setItemInMainHand(item.getAmount()==0?null:item);
      }
      p.swingMainHand();
      switch(id){
         case "haze" -> {effect(p,PotionEffectType.NAUSEA,12);effect(p,PotionEffectType.SLOWNESS,16);}
         case "flux" -> {
            effect(p,PotionEffectType.SPEED,12);
            var world=p.getWorld();
            Bukkit.getScheduler().runTaskLater(plugin,()->{
               if(p.isOnline()&&playable(p)&&p.getWorld()==world&&plugin.active(world))effect(p,PotionEffectType.WEAKNESS,12);
            },240L);
         }
         case "vape_mint" -> effect(p,PotionEffectType.NIGHT_VISION,11);
         case "vape_berry" -> effect(p,PotionEffectType.SLOW_FALLING,8);
      }
      animate(p,id);
   }
   private static void effect(Player p,PotionEffectType type,int seconds){
      p.addPotionEffect(new PotionEffect(type,seconds*20,0,false,false,true));
   }
   private void animate(Player p,String id){
      var world=p.getWorld();boolean tablet=id.equals("flux");
      world.playSound(p.getLocation(),tablet?Sound.ENTITY_GENERIC_EAT:Sound.BLOCK_FIRE_EXTINGUISH,.18f,1.53f);
      int tint=switch(id){case "vape_mint"->0x92ffe2;case "vape_berry"->0xef89cf;case "flux"->0x40b8ff;default->0xc9bbac;};
      new BukkitRunnable(){
         int i;
         public void run(){
            if(!p.isOnline()||p.isDead()||p.getWorld()!=world||i>=12){cancel();return;}
            var eye=p.getEyeLocation();var d=eye.getDirection();
            var point=tablet?p.getLocation().add(.5*Math.sin(i),.18*i,.5*Math.cos(i)):
               eye.clone().add(d.clone().multiply(.38+.085*i)).add(0,-.17+i*i*.005,0);
            if(!tablet)world.spawnParticle(Particle.SMOKE,point,0,d.getX()*.4,.26,d.getZ()*.4,.12);
            world.spawnParticle(Particle.DUST,point,3,.07,.07,.07,0,new Particle.DustOptions(Color.fromRGB(tint),.65f+i*.052f));i++;
         }
      }.runTaskTimer(plugin,5,2);
   }
   static final long RECHARGE=12000;
   static int bars(long ready,long now){
      return (int)Math.clamp(6-(Math.max(0,ready-now)+1999)/2000,0,6);
   }
   private static final NamespacedKey READY=Gear.key("taser-ready");
   private static final NamespacedKey BARS=Gear.key("taser-bars");
   private static final org.bukkit.persistence.PersistentDataType<Long,Long> LONG=org.bukkit.persistence.PersistentDataType.LONG;
   private static long ready(ItemStack stack){
      return stack.getItemMeta().getPersistentDataContainer().getOrDefault(READY,LONG,0L);
   }
   private static void paint(ItemStack stack,long until,int bars){
      Gear.appearance(stack,bars==6?"taser":"taser_"+bars,"taser");
      var meta=stack.getItemMeta();
      var data=meta.getPersistentDataContainer();
      if(bars==6){data.remove(READY);data.remove(BARS);}
      else{data.set(READY,LONG,until);data.set(BARS,LONG,(long)bars);}
      stack.setItemMeta(meta);
   }
   private final Set<UUID> tracking=new HashSet<>();
   private void watch(Player p){
      UUID id=p.getUniqueId();
      if(!tracking.add(id))return;
      new BukkitRunnable(){
         public void run(){
            boolean pending=false;
            if(p.isOnline()){
               var inventory=p.getInventory();
               long now=System.currentTimeMillis();
               for(int i=0;i<inventory.getSize();i++){
                  var stack=inventory.getItem(i);
                  if(stack==null||stack.getType()!=Material.PAPER||!"taser".equals(Gear.kind(stack)))continue;
                  long until=ready(stack);
                  if(until==0)continue;
                  int n=bars(until,now);
                  if(n!=stack.getItemMeta().getPersistentDataContainer().getOrDefault(BARS,LONG,6L)){
                     paint(stack,until,n);inventory.setItem(i,stack);
                  }
                  pending|=n<6;
               }
            }
            if(!pending){tracking.remove(id);cancel();}
         }
      }.runTaskTimer(plugin,1,4);
   }
   @EventHandler public void join(PlayerJoinEvent e){watch(e.getPlayer());}
   @EventHandler public void held(PlayerItemHeldEvent e){watch(e.getPlayer());}
   @EventHandler public void close(org.bukkit.event.inventory.InventoryCloseEvent e){if(e.getPlayer() instanceof Player p)watch(p);}
   @EventHandler public void pickup(EntityPickupItemEvent e){
      if(e.getEntity() instanceof Player p&&"taser".equals(Gear.kind(e.getItem().getItemStack())))watch(p);
   }
   private void fire(Player p){
      var w=p.getWorld();
      if(!plugin.getConfig().getBoolean("police.enabled",true)||!plugin.getConfig().getBoolean("police.taser-enabled",true)||!w.getPVP())return;
      if(!p.hasPermission("minetopia.police")&&!p.hasPermission("minetopia.staff")){
         plugin.tell(p,"&ePolice equipment only.");return;
      }
      long now=System.currentTimeMillis();
      var stack=p.getInventory().getItemInMainHand();
      if(ready(stack)>now || !take(shot,p.getUniqueId(),now,RECHARGE)){
         watch(p);plugin.tell(p,"&7Taser recharging.");return;
      }
      paint(stack,now+RECHARGE,0);
      p.getInventory().setItemInMainHand(stack);
      watch(p);
      var eye=p.getEyeLocation();var d=eye.getDirection();
      var hit=w.rayTrace(eye,d,10,FluidCollisionMode.NEVER,true,.13,
         ent->ent instanceof Player t&&t!=p&&playable(t)&&p.canSee(t));
      double length=hit==null?10:hit.getHitPosition().distance(eye.toVector());
      for(double f=.36;f<length;f+=.21)
         w.spawnParticle(Particle.ELECTRIC_SPARK,eye.clone().add(d.clone().multiply(f)),2,.025,.025,.025,.005);
      w.playSound(eye,Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE,.35f,1.9f);
      if(hit==null || !(hit.getHitEntity() instanceof Player t) || t.isInsideVehicle() || plugin.cuffs().held(t))return;
      UUID target=t.getUniqueId();
      if(!take(immune,target,now,15000)){plugin.tell(p,"&7Target is recovering.");return;}
      stunned.add(target);
      t.sendTitle("§eStunned","§f2 seconds",2,30,8);
      w.spawnParticle(Particle.ELECTRIC_SPARK,t.getLocation().add(0,1,0),24,.27,.54,.27,.12);
      Bukkit.getScheduler().runTaskLater(plugin,()->stunned.remove(target),40L);
   }
   @EventHandler(ignoreCancelled=true) public void move(PlayerMoveEvent e){
      if(stunned.isEmpty()||e instanceof PlayerTeleportEvent||!stunned.contains(e.getPlayer().getUniqueId())||e.getTo()==null)return;
      var a=e.getFrom();var b=e.getTo();
      b.setX(a.getX());b.setZ(a.getZ());if(b.getY()>a.getY())b.setY(a.getY());e.setTo(b);
   }
   @EventHandler public void strike(EntityDamageByEntityEvent e){
      if(e.getDamager() instanceof Player p&&stunned.contains(p.getUniqueId()))e.setCancelled(true);
   }
   @EventHandler public void died(PlayerDeathEvent e){stunned.remove(e.getEntity().getUniqueId());}
   @EventHandler public void world(PlayerChangedWorldEvent e){stunned.remove(e.getPlayer().getUniqueId());}
   @EventHandler public void quit(PlayerQuitEvent e){
      stunned.remove(e.getPlayer().getUniqueId());
      UUID id=e.getPlayer().getUniqueId();
      if(shot.containsKey(id)||immune.containsKey(id)||use.containsKey(id))
         Bukkit.getScheduler().runTaskLater(plugin,()->{
            long now=System.currentTimeMillis();
            for(var m:List.of(shot,immune,use))if(m.getOrDefault(id,0L)<=now)m.remove(id);
         },940L);
   }
}
