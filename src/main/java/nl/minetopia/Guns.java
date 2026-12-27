package nl.minetopia;

import java.util.*;
import nl.minetopia.ui.Style;
import org.bukkit.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.*;
import static nl.minetopia.Gear.*;

public final class Guns implements Listener {
   private final MinetopiaPlugin plugin;
   private final Map<UUID,Long> nextShot = new HashMap<>();
   private static final NamespacedKey POWER=key("shot-power");

   public Guns(MinetopiaPlugin plugin) { this.plugin=plugin; }
   public static final List<String> TYPES=List.of("pistol","carbine","smg","marksman");
   public static final List<String> ROUNDS=List.of("ammo","compact_ammo","heavy_ammo");
   public static boolean gun(String id) { return TYPES.contains(id); }
   public static String rounds(String id){
      return switch(id){case "smg"->"compact_ammo";case "marksman"->"heavy_ammo";default->"ammo";};
   }
   static String roundName(String id){
      return switch(id){case "compact_ammo"->"Compact rounds";case "heavy_ammo"->"Heavy rounds";default->"Cartridges";};
   }
   public static ItemStack melee(boolean baton){
      var stack=model(Style.item(baton?Material.STONE_SWORD:Material.IRON_SWORD,baton?"&9Patrol baton":"&fSwiss switchblade",
         baton?"&7Wapenstok • Patrol equipment":"&7Red enamel • Folding blade"),baton?"baton":"knife");
      var meta=stack.getItemMeta();meta.setUnbreakable(true);stack.setItemMeta(meta);return stack;
   }

   public static ItemStack combatKnife(){
      var stack=model(Style.item(Material.IRON_SWORD,"&6Combat knife","&7Black finish • Guarded grip"),"combat_knife");
      var meta=stack.getItemMeta();meta.setUnbreakable(true);stack.setItemMeta(meta);return stack;
   }

   static boolean scoped(String id){return id.equals("marksman") || id.equals("carbine");}
   static boolean meleeWeapon(String id){return Set.of("knife","combat_knife","baton").contains(id);}
   private final Map<UUID,Integer> aiming=new HashMap<>();
   private final Map<UUID,Long> switches=new HashMap<>();
   private int ticks;
   private void zoom(Player p){
      var effect=p.getPotionEffect(PotionEffectType.SLOWNESS);
      if(effect==null || ownZoom(effect))
         p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,14,4,true,false,false));
   }
   private static boolean ownZoom(PotionEffect e){
      return e.getAmplifier()==4 && e.isAmbient() && !e.hasParticles() && !e.hasIcon() && e.getDuration()<=14;
   }
   private void endScope(Player p){
      if(aiming.remove(p.getUniqueId())==null)return;
      p.resetTitle();
      var slow=p.getPotionEffect(PotionEffectType.SLOWNESS);
      if(slow!=null && ownZoom(slow))p.removePotionEffect(PotionEffectType.SLOWNESS);
   }
   private boolean toggle(Player p){
      if(!p.isSneaking() || !plugin.active(p.getWorld()) || p.isDead() || p.getGameMode()==GameMode.SPECTATOR
         || !plugin.getConfig().getBoolean("guns.enabled",true) || plugin.cuffs().held(p)
         || !scoped(kind(p.getInventory().getItemInMainHand())))return false;
      long now=System.currentTimeMillis();
      var id=p.getUniqueId();
      if(now-switches.getOrDefault(id,0L)<250)return true;
      switches.put(id,now);
      if(aiming.containsKey(id))endScope(p);
      else{
         aiming.put(id,p.getInventory().getHeldItemSlot());
         zoom(p);
         p.sendTitle("§f\uE5A0","",0,35,0);
      }
      p.playSound(p.getLocation(),Sound.ITEM_ARMOR_EQUIP_IRON,.32f,1.8f);
      return true;
   }
   @EventHandler(priority=EventPriority.LOW)
   public void scope(PlayerInteractEvent e){
      if(e.getHand()==EquipmentSlot.HAND && (e.getAction()==Action.LEFT_CLICK_AIR || e.getAction()==Action.LEFT_CLICK_BLOCK)
         && toggle(e.getPlayer()))e.setCancelled(true);
   }
   @EventHandler(priority=EventPriority.LOW)
   public void scopeHit(EntityDamageByEntityEvent e){
      if(e.getDamager() instanceof Player p && e.getCause()==EntityDamageEvent.DamageCause.ENTITY_ATTACK && toggle(p))e.setCancelled(true);
   }
   @EventHandler public void held(PlayerItemHeldEvent e){endScope(e.getPlayer());}
   @EventHandler public void swap(PlayerSwapHandItemsEvent e){endScope(e.getPlayer());}
   @EventHandler public void world(PlayerChangedWorldEvent e){endScope(e.getPlayer());}
   @EventHandler public void died(PlayerDeathEvent e){endScope(e.getEntity());}
   @EventHandler public void inventory(InventoryOpenEvent e){if(e.getPlayer() instanceof Player p)endScope(p);}

   // Authorize projectile damage at impact, independent of the shooter's current hand.
   private Snowball impacting;
   @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
   public void combat(EntityDamageByEntityEvent e){
      if(!(e.getEntity() instanceof Player victim) || !plugin.active(victim.getWorld())
         || !plugin.getConfig().getBoolean("protection.weapon-only-pvp",true))return;
      Entity direct=e.getDamager();
      if(direct==impacting)return;
      if(direct instanceof Player p){
         var held=p.getInventory().getItemInMainHand();
         String id=kind(held);
         if(meleeWeapon(id) && held.getType()==(id.equals("baton")?Material.STONE_SWORD:Material.IRON_SWORD)
            && e.getCause()==EntityDamageEvent.DamageCause.ENTITY_ATTACK)return;
         e.setCancelled(true);
      }else if(direct instanceof Projectile shot && shot.getShooter() instanceof Player
         || direct instanceof TNTPrimed tnt && tnt.getSource() instanceof Player
         || direct instanceof Tameable pet && pet.getOwner() instanceof Player
         || e.getDamageSource().getCausingEntity() instanceof Player)e.setCancelled(true);
   }
   static void validate(ConfigurationSection c) {
      for (String id : TYPES) {
         bounds(c,id+"-power",0.1,100);
         bounds(c,id+"-capacity",1,1000);
         bounds(c,id+"-durability",1,1000000);
         bounds(c,id+"-delay-ms",100,60000);
      }
      bounds(c,"projectile-speed",0.5,4);
      bounds(c,"ammo-bundle",1,64);
   }

   private static void bounds(ConfigurationSection c,String name,double min,double max) {
      double value=c.getDouble("guns."+name);
      if (!Double.isFinite(value) || value<min || value>max) throw new IllegalArgumentException(name+" must be "+min+"–"+max);
   }

   record State(int ammo,int capacity,int wear,int maximum,double power) {
      boolean ready() { return ammo>0 && wear>0; }
      State shot() {
         if (!ready()) throw new IllegalArgumentException("Reload or service the gun first.");
         return new State(ammo-1,capacity,wear-1,maximum,power);
      }
      State reload(int supply) { return new State(ammo+Math.min(capacity-ammo,Math.max(0,supply)),capacity,wear,maximum,power); }
      State repair() { return new State(ammo,capacity,maximum,maximum,power); }
      String status() { return Style.color("&bAmmo: &f"+ammo+"/"+capacity+"\n&bDurability: &f"+wear+"/"+maximum); }
   }

   public ItemStack issue(String id) {
      if (!gun(id)) throw new IllegalArgumentException("Unknown gun.");
      String path="guns."+id+"-";
      int mag=plugin.getConfig().getInt(path+"capacity"), wear=plugin.getConfig().getInt(path+"durability");
      ItemStack stack=model(Style.item(Material.IRON_HOE,(id.equals("pistol")?"&f&l":"&6&l")+plugin.getConfig().getString("items."+id,id)),id);
      ItemMeta meta=stack.getItemMeta();
      unique(meta);
      meta.setUnbreakable(true);
      meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
      stack.setItemMeta(meta);
      save(stack,new State(mag,mag,wear,wear,plugin.getConfig().getDouble(path+"power")));
      return stack;
   }

   public ItemStack ammo() {return ammo("ammo");}
   public ItemStack ammo(String id) {
      if(!ROUNDS.contains(id))throw new IllegalArgumentException("Invalid ammunition.");
      String fit=switch(id){case "compact_ammo"->"SMG";case "heavy_ammo"->"Marksman";default->"Pistol / Carbine";};
      ItemStack stack=model(Style.item(Material.IRON_NUGGET,"&6"+plugin.getConfig().getString("items."+id,roundName(id)),"&7Fits  &f"+fit,"&7Sneak and right-click with a gun to reload."),id);
      stack.setAmount(plugin.getConfig().getInt("guns.ammo-bundle",24));
      return stack;
   }

   public ItemStack kit() {
      return model(Style.item(Material.BRICK,"&b"+plugin.getConfig().getString("items.kit","Service kit"),"&7Carry this and sneak-use a worn gun.","&7Repairs a worn-out or fully loaded gun."),"kit");
   }

   private State read(ItemStack stack) {
      var c=stack.getItemMeta().getPersistentDataContainer();
      return new State(c.getOrDefault(key("ammo"),PersistentDataType.INTEGER,0),
         c.getOrDefault(key("capacity"),PersistentDataType.INTEGER,0),
         c.getOrDefault(key("wear"),PersistentDataType.INTEGER,0),
         c.getOrDefault(key("maximum"),PersistentDataType.INTEGER,0),
         c.getOrDefault(POWER,PersistentDataType.DOUBLE,0.0));
   }

   private void save(ItemStack stack,State state) {
      var meta=stack.getItemMeta();
      var c=meta.getPersistentDataContainer();
      c.set(key("ammo"),PersistentDataType.INTEGER,state.ammo);
      c.set(key("capacity"),PersistentDataType.INTEGER,state.capacity);
      c.set(key("wear"),PersistentDataType.INTEGER,state.wear);
      c.set(key("maximum"),PersistentDataType.INTEGER,state.maximum);
      c.set(POWER,PersistentDataType.DOUBLE,state.power);
      var lines=new java.util.ArrayList<>(List.of(Style.color("&7Power  &f"+state.power),Style.color("&bAmmo  &f"+state.ammo+"/"+state.capacity),
         Style.color("&bDurability  &f"+state.wear+"/"+state.maximum),Style.color("&7Supply  &f"+roundName(rounds(kind(stack)))),"",Style.color("&fRight-click &7to fire"),Style.color("&fSneak + right-click &7to reload or repair")));
      if(scoped(kind(stack)))lines.add(Style.color("&fSneak + punch &7to toggle scope • Unscope to reload"));
      if(meta.hasEnchantmentGlintOverride() && Boolean.TRUE.equals(meta.getEnchantmentGlintOverride()))
         lines.add(Style.color("&d✦ &fLucky Bag • Radiant edition"));
      meta.setLore(lines);
      stack.setItemMeta(meta);
   }

   private static int consume(PlayerInventory inv,String type,int wanted) {
      int remaining=wanted;
      for(int i=0;i<36 && remaining>0;i++) {
         ItemStack item=inv.getItem(i);
         if (!kind(item).equals(type)) continue;
         int take=Math.min(item.getAmount(),remaining);
         remaining-=take;
         if (take==item.getAmount()) inv.setItem(i,null);
         else { item.setAmount(item.getAmount()-take); inv.setItem(i,item); }
      }
      return wanted-remaining;
   }

   @EventHandler(priority=EventPriority.LOW)
   public void use(PlayerInteractEvent e) {
      if (e.getAction()!=Action.RIGHT_CLICK_AIR && e.getAction()!=Action.RIGHT_CLICK_BLOCK) return;
      String id=kind(e.getItem());
      if (!gun(id)) return;
      if (e.getClickedBlock()!=null && (Set.of(Material.RED_SANDSTONE_STAIRS,Material.PURPUR_STAIRS).contains(e.getClickedBlock().getType())
         || e.getClickedBlock().getType()==Material.DROPPER && plugin.getConfig().getBoolean("services.trashcans",true))
         && plugin.active(e.getPlayer().getWorld())) return;
      boolean denied=e.useItemInHand()==Event.Result.DENY;
      e.setCancelled(true);
      Player p=e.getPlayer();
      if (e.getHand()!=EquipmentSlot.HAND || denied || !plugin.active(p.getWorld()) || p.isDead() || p.getGameMode()==GameMode.SPECTATOR
         || !plugin.getConfig().getBoolean("guns.enabled",true)) return;
      long now=System.currentTimeMillis();
      if (nextShot.getOrDefault(p.getUniqueId(),0L)>now) return;
      ItemStack item=p.getInventory().getItemInMainHand();
      if (item.getAmount()!=1 || !kind(item).equals(id)) return;
      State state=read(item);
      if (p.isSneaking() && !aiming.containsKey(p.getUniqueId())) {
         if (state.wear<state.maximum && (state.wear==0 || state.ammo==state.capacity)) {
            if (consume(p.getInventory(),"kit",1)==0) { plugin.tell(p,"&7Carry a service kit to repair this gun."); return; }
            state=state.repair();
         } else {
            int amount=consume(p.getInventory(),rounds(id),state.capacity-state.ammo);
            if (amount==0) { plugin.tell(p,state.ammo==state.capacity?"&7Already loaded.":"&7Carry "+roundName(rounds(id))+" to reload."); return; }
            state=state.reload(amount);
         }
         p.playSound(p.getLocation(),Sound.ITEM_ARMOR_EQUIP_IRON,0.45f,1.3f);
      } else {
         if (!state.ready()) {
            plugin.tell(p,state.wear==0?"&eService required. &7Sneak-use with a service kit.":"&eEmpty. &7Sneak-use with cartridges.");
            return;
         }
         if (!p.getWorld().getPVP()) { plugin.tell(p,"&7PvP is disabled here."); return; }
         var shot=p.launchProjectile(Snowball.class,p.getEyeLocation().getDirection().multiply(plugin.getConfig().getDouble("guns.projectile-speed",3)));
         if (!shot.isValid()) return;
         shot.setVisibleByDefault(false);
         try {
            Location pos=position(shot);
            ItemDisplay mesh=p.getWorld().spawn(pos,ItemDisplay.class,d->{
               d.setPersistent(false);
               d.setInvulnerable(true);
               d.setGravity(false);
               d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
               d.setItemStack(model(new ItemStack(Material.SNOWBALL),"bullet"));
               d.setTeleportDuration(1);
               orient(d,shot.getVelocity());
            });
            bullets.put(shot,mesh);
         } catch(RuntimeException failure){ shot.remove(); throw failure; }
         shot.getPersistentDataContainer().set(POWER,PersistentDataType.DOUBLE,state.power);
         shot.setPersistent(false);
         state=state.shot();
         p.getWorld().playSound(p.getLocation(),Sound.ENTITY_FIREWORK_ROCKET_BLAST,0.55f,id.equals("pistol")?1.5f:1.0f);
      }
      nextShot.put(p.getUniqueId(),now+plugin.getConfig().getInt("guns."+id+"-delay-ms",450));
      save(item,state);
      p.getInventory().setItemInMainHand(item);
      p.sendMessage(state.status().split("\n"));
   }

   @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
   public void impact(ProjectileHitEvent e) {
      if (!(e.getEntity() instanceof Snowball ball)) return;
      Double damage=ball.getPersistentDataContainer().get(POWER,PersistentDataType.DOUBLE);
      if (damage==null) return;
      e.setCancelled(true);
      ball.getPersistentDataContainer().remove(POWER);
      try {
         if (!(e.getHitEntity() instanceof Player target) || !(ball.getShooter() instanceof Player owner)
            || owner==target || !owner.isOnline() || owner.getWorld()!=target.getWorld() || !target.getWorld().getPVP()
            || !plugin.active(target.getWorld()) || !plugin.getConfig().getBoolean("guns.enabled",true)
            || target.getGameMode()==GameMode.CREATIVE || target.getGameMode()==GameMode.SPECTATOR) return;
         var team=owner.getScoreboard().getEntryTeam(owner.getName());
         if (team!=null && !team.allowFriendlyFire() && team.hasEntry(target.getName())) return;
         impacting=ball;
         try{target.damage(damage,ball);}finally{impacting=null;}
      } finally { var mesh=bullets.remove(ball); if(mesh!=null)mesh.remove(); ball.remove(); }
   }

   private final Map<Snowball,ItemDisplay> bullets=new HashMap<>();
   private static Location position(Snowball ball) {
      var loc=ball.getLocation();
      loc.setYaw(0);
      loc.setPitch(0);
      return loc;
   }
   static org.joml.Quaternionf axis(org.bukkit.util.Vector v) {
      // The mesh tip is +X. The item display renderer first turns it 180 degrees about Y.
      if(v.lengthSquared()<1e-10)return new org.joml.Quaternionf();
      return new org.joml.Quaternionf().rotationTo(-1,0,0,(float)v.getX(),(float)v.getY(),(float)v.getZ());
   }
   private static void orient(ItemDisplay mesh,org.bukkit.util.Vector v) {
      var t=mesh.getTransformation();
      t.getScale().set(.64f);
      t.getLeftRotation().set(axis(v));
      mesh.setTransformation(t);
   }
   public void tick(){
      ticks++;
      for(var id:List.copyOf(aiming.keySet())){
         var p=Bukkit.getPlayer(id);
         if(p==null){aiming.remove(id);continue;}
         if(p.isDead() || !plugin.active(p.getWorld()) || plugin.cuffs().held(p) || p.getGameMode()==GameMode.SPECTATOR
            || !plugin.getConfig().getBoolean("guns.enabled",true) || p.getInventory().getHeldItemSlot()!=aiming.get(id)
            || !scoped(kind(p.getInventory().getItemInMainHand()))){endScope(p);continue;}
         if(ticks%5==0)zoom(p);
         if(ticks%20==0)p.sendTitle("§f\uE5A0","",0,35,0);
      }
      bullets.entrySet().removeIf(pair->{
         Snowball ball=pair.getKey();
         var mesh=pair.getValue();
         if(!ball.isValid() || !mesh.isValid() || ball.getTicksLived()>200 || ball.getWorld()!=mesh.getWorld()){
            mesh.remove();ball.remove();return true;
         }
         orient(mesh,ball.getVelocity());
         mesh.teleport(position(ball));
         return false;
      });
   }
   public void shutdown(){
      for(var id:List.copyOf(aiming.keySet())){var p=Bukkit.getPlayer(id);if(p!=null)endScope(p);}
      aiming.clear();switches.clear();
      bullets.forEach((ball,mesh)->{ball.remove();mesh.remove();});
      bullets.clear();
   }

   @EventHandler public void quit(PlayerQuitEvent e) { endScope(e.getPlayer());switches.remove(e.getPlayer().getUniqueId());nextShot.remove(e.getPlayer().getUniqueId()); }

   @EventHandler public void craft(PrepareItemCraftEvent e) {
      for (ItemStack stack : e.getInventory().getMatrix()) {
         if (!kind(stack).isEmpty()) { e.getInventory().setResult(null); return; }
      }
   }
}
