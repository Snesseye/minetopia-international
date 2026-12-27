package nl.minetopia.ui;

import java.util.*;
import nl.minetopia.*;
import nl.minetopia.model.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import static nl.minetopia.ui.Style.*;

/** Persistent city service desks. Persistent click targets carry their settings. */
public final class Citizens implements Listener {
   private static final NamespacedKey ROLE=Gear.key("npc");
   private final MinetopiaPlugin plugin;
   private final Menus ui;
   private static final NamespacedKey STATIC=Gear.key("fixed"), SKIN=Gear.key("uniform"), NAME=Gear.key("npc-name");
   private final Map<UUID,Worker> workers=new HashMap<>();
   private static class Worker {
      final Interaction base;
      ItemDisplay body,head;
      TextDisplay label;
      long attack=-1;
      Worker(Interaction base) {
         this.base=base;
         if(base.getLastAttack()!=null)attack=base.getLastAttack().getTimestamp();
      }
      void clear(){
         if(body!=null)body.remove();
         if(head!=null)head.remove();
         if(label!=null)label.remove();
      }
   }

   public Citizens(MinetopiaPlugin plugin) { this.plugin=plugin; ui=plugin.menus(); }

   public String role(Entity e) {
      return e instanceof Villager || e instanceof Interaction ? e.getPersistentDataContainer().getOrDefault(ROLE,PersistentDataType.STRING,"") : "";
   }

   public void spawn(Player staff,String role) {
      if (!staff.hasPermission("minetopia.staff") || !plugin.active(staff.getWorld()))
         throw new IllegalArgumentException("Only staff can place service NPCs in a city.");
      if (!Set.of("level","mayor").contains(role)) throw new IllegalArgumentException("Unknown service.");
      Location at=staff.getLocation().clone();
      at.setYaw(at.getYaw()+180);
      at.setPitch(0);
      var npc=create(at,role);
      staff.closeInventory();
      plugin.tell(staff,"&aPlaced &f"+npc.getCustomName());
   }
   public boolean desk(Location at,String role){
      if(!Set.of("level","mayor").contains(role))throw new IllegalArgumentException("Unknown service.");
      var feet=at.getBlock();
      if(!feet.getRelative(0,-1,0).getType().isSolid()||!feet.isPassable()||!feet.getRelative(0,1,0).isPassable())
         throw new IllegalArgumentException("No desk space here.");
      at.getChunk().getEntities();
      for(var v:at.getWorld().getNearbyEntities(at,.5,1,.5))
         if(!role(v).isEmpty())return false;
      create(at,role);return true;
   }
   private Interaction create(Location at,String role) {
      var npc=at.getWorld().spawn(at,Interaction.class,v->{
         v.setPersistent(true);
         v.setGravity(false);
         v.setInteractionHeight(2);
         v.setInteractionWidth(.78f);
         v.setResponsive(true);
         v.getPersistentDataContainer().set(ROLE,PersistentDataType.STRING,role);
      });
      if(!npc.isValid())throw new IllegalArgumentException("NPC spawn was blocked here.");
      try{attach(npc);}catch(RuntimeException ex){detach(npc);npc.remove();throw ex;}
      return npc;
   }
   private String skin(Entity v) {
      return v.getPersistentDataContainer().getOrDefault(SKIN,PersistentDataType.STRING,role(v));
   }
   private ItemDisplay part(Location at,String id) {
      return at.getWorld().spawn(at,ItemDisplay.class,d->{
         d.setPersistent(false);
         d.setGravity(false);
         d.setTeleportDuration(3);
         d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
         d.setItemStack(Gear.model(new ItemStack(Material.PAPER),id));
      });
   }
   private void attach(Entity v) {
      String id=role(v);
      if(!v.isValid() || !Set.of("level","mayor").contains(id))return;
      if(v instanceof Villager){
         create(v.getLocation(),id);
         v.remove();
         return;
      }
      var city=plugin.store().cities.get(v.getWorld().getUID());
      String name=v.getPersistentDataContainer().getOrDefault(NAME,PersistentDataType.STRING,plugin.getConfig().getString("services."+id+"-name",id));
      v.setCustomName(color(plugin.cityColor(city)+"&l"+name));
      v.setCustomNameVisible(false);
      var worker=workers.computeIfAbsent(v.getUniqueId(),key->new Worker((Interaction)v));
      var at=v.getLocation();
      worker.clear();
      worker.body=part(at,skin(v)+"_body");
      worker.head=part(at.clone().add(0,1.75,0),skin(v)+"_head");
      worker.label=v.getWorld().spawn(at.clone().add(0,2.14,0),TextDisplay.class,t->{
         t.setPersistent(false);t.setGravity(false);
         t.setText(v.getCustomName());
         t.setBillboard(Display.Billboard.CENTER);
         t.setShadowed(true);
         t.setViewRange(.46f);
      });
      if(!worker.body.isValid() || !worker.head.isValid() || !worker.label.isValid())
         throw new IllegalArgumentException("NPC display spawn was blocked here.");
   }
   private void detach(Entity v) {
      var w=workers.remove(v.getUniqueId());
      if(w!=null)w.clear();
   }
   public void shutdown(){workers.values().forEach(Worker::clear);workers.clear();}
   public void refreshNames() {
      for(World world:Bukkit.getWorlds()) for(Entity v:world.getEntitiesByClasses(Villager.class,Interaction.class))if(!role(v).isEmpty())attach(v);
   }
   @EventHandler public void load(EntitiesLoadEvent e) {
      for(Entity v:e.getEntities())if(!role(v).isEmpty())Bukkit.getScheduler().runTask(plugin,()->attach(v));
   }
   @EventHandler public void unload(org.bukkit.event.world.EntitiesUnloadEvent e){
      for(Entity v:e.getEntities())if(v instanceof Interaction)detach(v);
   }

   public void look() {
      double range=plugin.getConfig().getInt("services.npc-look-distance",10);
      for(Worker w:List.copyOf(workers.values())) {
         var v=w.base;
         if(!v.isValid()){detach(v);continue;}
         if(!plugin.active(v.getWorld()))continue;
         if(w.body==null||w.head==null||w.label==null||!w.body.isValid()||!w.head.isValid()||!w.label.isValid())attach(v);
         var hit=v.getLastAttack();
         if(hit!=null && hit.getTimestamp()!=w.attack){
            w.attack=hit.getTimestamp();
            var player=hit.getPlayer().getPlayer();
            if(player!=null && !(player.getOpenInventory().getTopInventory().getHolder() instanceof Menus.Screen))open(player,v);
         }
         if(v.getPersistentDataContainer().has(STATIC,PersistentDataType.BYTE))continue;
         var eye=v.getLocation().add(0,1.75,0);
         Player target=nearest(v.getWorld().getPlayers(),eye,range);
         if(target==null)continue;
         eye.setDirection(target.getEyeLocation().toVector().subtract(eye.toVector()));
         eye.setPitch(Math.clamp(eye.getPitch(),-35f,35f));
         var feet=v.getLocation();
         feet.setYaw(eye.getYaw());feet.setPitch(0);
         if(!feet.equals(w.body.getLocation()))w.body.teleport(feet);
         if(!eye.equals(w.head.getLocation()))w.head.teleport(eye);
      }
   }

   static Player nearest(List<Player> players,Location eye,double range) {
      Player target=null;
      double best=range*range;
      for(var player:players) {
         if(player.isDead() || player.getGameMode()==GameMode.SPECTATOR || player.isInvisible())continue;
         double d=eye.distanceSquared(player.getEyeLocation());
         if(d<=best && d>.001){target=player;best=d;}
      }
      return target;
   }

   private void edit(Player p,Entity v,Runnable change) {
      if(!p.hasPermission("minetopia.staff") || !valid(p,v))throw new IllegalArgumentException("Stand near this NPC as staff.");
      change.run();
      attach(v);
      settings(p,v);
   }

   private void settings(Player p,Entity v) {
      if(!p.hasPermission("minetopia.staff") || !valid(p,v))return;
      var s=ui.screen(p,36,"&8Service desk  /  &3Settings",null);
      s.staff=true;
      s.live=()->{if(!valid(p,v)||!s.allowed(p))p.closeInventory();};
      var data=v.getPersistentDataContainer();
      boolean fixed=data.has(STATIC,PersistentDataType.BYTE);
      ui.button(s,10,item(Material.ENDER_EYE,"&bFollow nearby players  &f"+(fixed?"Off":"On"),"&7Switch off to face your position."),click->edit(p,v,()->{
         if(fixed)data.remove(STATIC);
         else {
            data.set(STATIC,PersistentDataType.BYTE,(byte)1);
            var pos=v.getLocation();
            pos.setDirection(p.getLocation().toVector().subtract(pos.toVector()));
            v.setRotation(pos.getYaw(),0);
         }
      }));
      ui.button(s,12,item(Material.LEATHER_CHESTPLATE,"&bUniform","&7Switch government worker skin"),click->edit(p,v,()->
         data.set(SKIN,PersistentDataType.STRING,skin(v).equals("mayor")?"level":"mayor")));
      ui.button(s,14,item(Material.NAME_TAG,"&bName","&7Right-click to restore the default"),click->{
         if(click.isRightClick())edit(p,v,()->data.remove(NAME));
         else plugin.staffMenu().ask(p,"Enter a plain name of up to 30 characters",text->edit(p,v,()->{
            if(text.length()>30 || text.contains("§")||text.contains("&"))throw new IllegalArgumentException("Use a short plain name.");
            data.set(NAME,PersistentDataType.STRING,text);
         }));
      });
      ui.button(s,16,item(Material.WRITABLE_BOOK,"&bSwitch service","&7Mayor or level check"),click->edit(p,v,()->{
         data.set(ROLE,PersistentDataType.STRING,role(v).equals("level")?"mayor":"level");
         data.remove(NAME);data.remove(SKIN);
      }));
      ui.button(s,31,item(Material.ARROW,"&fReturn to service"),click->open(p,v));
      ui.show(p,s);
   }

   public Entity closest(Player p) {
      return p.getNearbyEntities(5,5,5).stream().filter(e -> !role(e).isEmpty() && e.getLocation().distanceSquared(p.getLocation())<=25)
         .min(Comparator.comparingDouble(e->e.getLocation().distanceSquared(p.getLocation())))
         .orElseThrow(()->new IllegalArgumentException("Stand within five blocks of the NPC."));
   }

   public void remove(Player p,Entity npc) {
      if (!p.hasPermission("minetopia.staff") || role(npc).isEmpty() || !npc.isValid() || npc.getWorld()!=p.getWorld()
         || npc.getLocation().distanceSquared(p.getLocation())>25) throw new IllegalArgumentException("NPC out of range.");
      detach(npc);
      npc.remove();
      plugin.tell(p,"&aNPC removed.");
   }

   @EventHandler(priority=EventPriority.LOWEST,ignoreCancelled=true)
   public void interactAt(PlayerInteractAtEntityEvent e) { interact(e); }

   @EventHandler(priority=EventPriority.LOWEST,ignoreCancelled=true)
   public void interact(PlayerInteractEntityEvent e) {
      if (role(e.getRightClicked()).isEmpty()) return;
      e.setCancelled(true);
      if (e.getHand()==EquipmentSlot.HAND && !(e.getPlayer().getOpenInventory().getTopInventory().getHolder() instanceof Menus.Screen))
         open(e.getPlayer(),e.getRightClicked());
   }

   @EventHandler(priority=EventPriority.LOWEST)
   public void damage(EntityDamageEvent e) {
      if (role(e.getEntity()).isEmpty()) return;
      e.setCancelled(true);
      if (e instanceof EntityDamageByEntityEvent attack && attack.getDamager() instanceof Player p
         && e.getCause()==EntityDamageEvent.DamageCause.ENTITY_ATTACK) open(p,e.getEntity());
   }

   @EventHandler public void change(EntityTransformEvent e) {
      if (!role(e.getEntity()).isEmpty()) e.setCancelled(true);
   }

   private boolean valid(Player p, Entity npc) {
      double range=plugin.getConfig().getInt("services.npc-distance",6);
      return npc.isValid() && !role(npc).isEmpty() && npc.getWorld()==p.getWorld() && plugin.active(p.getWorld())
         && npc.getLocation().distanceSquared(p.getLocation())<=range*range;
   }

   static void purchase(Profile profile,int available,long price,Runnable save){
      int old=profile.level;
      int next=upgrade(old,available);
      long before=profile.balance;
      long after=price==0?before:Progression.debit(before,price);
      profile.balance=after;profile.level=next;
      try{save.run();}
      catch(RuntimeException failure){profile.level=old;profile.balance=before;throw failure;}
   }
   public static int upgrade(int current,int available) {
      if (current>=available) throw new IllegalArgumentException("You have no new level to claim yet.");
      return current+1;
   }

   private void open(Player p,Entity npc) {
      if (!valid(p,npc)) return;
      City city=plugin.store().cities.get(p.getWorld().getUID());
      boolean mayor=role(npc).equals("mayor");
      String accent=plugin.cityColor(city);
      Profile profile=plugin.profile(p);
      var s=ui.screen(p,45,(mayor?"City registry":"Level check")+"  /  "+city.name(),null);
      s.live=()->{ if (!valid(p,npc) || mayor!=role(npc).equals("mayor")) p.closeInventory(); };
      var inv=s.getInventory();
      inv.setItem(4,ui.head(p.getUniqueId(),"&f"+p.getName(),accent+"Level  &f"+plugin.level(profile)));
      ui.button(s,40,item(Material.BARRIER,"&cClose"),click->p.closeInventory());
      if(p.hasPermission("minetopia.staff"))ui.button(s,42,item(Material.COMPARATOR,"&bNPC settings","&7Name, uniform, service and gaze"),click->settings(p,npc));
      if (mayor) {
         City home=plugin.store().cities.get(profile.city);
         boolean registered=city.world().equals(profile.city);
         inv.setItem(20,item(Material.MAP,accent+"&l"+city.name(),"&7Current home  &f"+(home==null?"Unregistered":home.name())));
         inv.setItem(24,item(Material.WRITABLE_BOOK,"&fCity registry","&7Registration updates your home","&7and your name color in city chat."));
         ui.button(s,22,item(registered?Material.EMERALD:Material.LIME_CONCRETE,registered?"&aRegistered":"&aRegister here",
            "&7Home city  "+accent+city.name()),click->{
            if (!valid(p,npc) || !role(npc).equals("mayor") || plugin.store().cities.get(p.getWorld().getUID())!=city) { p.closeInventory(); return; }
            if (!city.world().equals(profile.city)) {
               UUID old=profile.city;
               profile.city=city.world();
               try { plugin.store().saveProfile(profile); } catch(RuntimeException ex) {profile.city=old;throw ex;}
               plugin.refreshAll();
               plugin.tell(p,"&aRegistered in "+accent+city.name()+"&a.");
            }
            p.closeInventory();
         });
      } else {
         int current=plugin.level(profile), available=plugin.availableLevel(profile);
         long price=Progression.Plan.from(plugin.getConfig()).price(current+1);
         boolean earned=current<available;
         int count=plugin.upgrades(profile);
         boolean unlocked=count>0;
         int max=plugin.getConfig().getInt("services.maximum-level",100);
         for(int step=1;step<=7;step++){
            boolean reached=step*max<=current*7;
            inv.setItem(28+step-1,nl.minetopia.Gear.model(item(Material.PAPER,"&fLevel "+current+" / "+max,
               "&7Milestone  &f"+((step*max+6)/7)),reached?"ui_on":"ui_off"));
         }
         inv.setItem(20,item(Material.EXPERIENCE_BOTTLE,accent+"&lLevel "+current,
            "&7Ready to claim  &a+"+count,"&7Earned level  &f"+available,"&7Server maximum  &f"+plugin.getConfig().getInt("services.maximum-level",100)));
         inv.setItem(24,item(Material.BOOK,"&fHow to level up","&7Improve condition, save money,","&7earn titles or own property.","",
            accent+"Condition  &f"+String.format(Locale.ROOT,"%.1f",profile.fitness),accent+"Bank  &f"+Style.balance(profile),
            accent+"Titles  &f"+profile.prefixes.size(),accent+"Properties  &f"+plugin.plots().owned(p.getUniqueId())));
         ui.button(s,22,item(unlocked?Material.EMERALD_BLOCK:Material.GRAY_CONCRETE,unlocked?"&a&lUpgrade to level "+(current+1):"&7No upgrade available",
            current>=max?"&aMaximum level reached":price==0?"&aFree upgrade":"&7Next level  &f"+money(price),
            "&7Bank  &f"+Style.balance(profile),
            unlocked?(price==0?"&fClick to claim your level.":"&fClick to pay from your bank."):
            earned?"&cYou need "+money(price-profile.balance)+" more.":"&7Check the book for ways to progress."),click->{
            if (!valid(p,npc) || !role(npc).equals("level")) {p.closeInventory();return;}
            if(!unlocked || plugin.level(profile)!=current || Progression.Plan.from(plugin.getConfig()).price(current+1)!=price){
               open(p,npc);return;
            }
            if(plugin.bank().pending(p.getUniqueId()))throw new IllegalArgumentException("Account recovery pending.");
            plugin.store().refreshBalance(profile);
            long prior=profile.balance;
            purchase(profile,plugin.availableLevel(profile),price,()->plugin.store().saveWithBalance(profile,prior,false));
            plugin.refresh(p);
            p.playSound(p.getLocation(),Sound.ENTITY_PLAYER_LEVELUP,0.6f,1.2f);
            plugin.tell(p,"&aLevel unlocked &8• &f"+profile.level+(price>0?" &8• &f−"+money(price):""));
            open(p,npc);
         });
      }
      ui.show(p,s);
   }
}
