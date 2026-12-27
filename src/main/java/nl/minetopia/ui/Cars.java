package nl.minetopia.ui;

import java.util.*;
import nl.minetopia.*;
import nl.minetopia.model.Motor;
import nl.minetopia.model.Motor.*;
import org.bukkit.*;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.event.world.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.*;
import org.bukkit.util.Vector;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import static nl.minetopia.Gear.*;
import static nl.minetopia.ui.Style.*;
import static nl.minetopia.model.Motor.LITRE;
import static nl.minetopia.model.Motor.litres;

/** The parked seat owns the persistent state. Meshes and click targets are transient. */
public final class Cars implements Listener {
   private static final NamespacedKey DATA=key("vehicle"), OWNER=key("vehicle-owner"), GAS=key("gasoline");
   private final MinetopiaPlugin plugin;
   private final Menus ui;
   private final Road road;
   public final Trunks trunks;
   private final SeatMotion motionDriver=new SeatMotion();
   private final Map<UUID,Car> seats=new HashMap<>(),targets=new HashMap<>();
   private final Map<UUID,Long> interactions=new HashMap<>();
   private long ticks;
   private static final class Car {
      final ArmorStand seat;
      final UUID owner;
      final List<Interaction> hitboxes=new ArrayList<>();
      final List<ItemDisplay> meshes=new ArrayList<>(3);
      final ArmorStand[] riders=new ArmorStand[3];
      double roll,seatLift,steer,lastSteer;
      int meshCount(){return motor.model().aircraft()||motor.model().scooter()?3:4;}
      Road.Stance stance;
      Location base(){return seat.getLocation().clone().subtract(0,seatLift,0);}
      Motor motor;
      Location synced;
      double speed,fallSpeed;
      int gear;
      boolean manual,descending,running;
      long engineTick;
      UUID driver;
      Car(ArmorStand seat,UUID owner,Motor motor) { this.seat=seat;this.owner=owner;this.motor=motor; }
      void save(Motor updated) {
         seat.getPersistentDataContainer().set(DATA,PersistentDataType.STRING,updated.encode());
         motor=updated;
      }
   }

   public Cars(MinetopiaPlugin plugin) {
      this.plugin=plugin;
      ui=plugin.menus();
      road=new Road(plugin);
      trunks=new Trunks(plugin);
   }
   private FileConfiguration cfg() {return plugin.getConfig();}
   private boolean enabled() {return cfg().getBoolean("cars.enabled",true);}
   private ItemStack paper(String id,String title,String... lore) {
      var stack=model(item(Material.PAPER,title,lore),id);
      var meta=stack.getItemMeta();
      meta.setMaxStackSize(1);
      stack.setItemMeta(meta);
      return stack;
   }

   public ItemStack newCar(Model type) {
      return asItem(new Motor(type,UUID.randomUUID(),Math.min(type.scooter()?6:1000,cfg().getLong("cars.starting-litres",0))*LITRE,0));
   }
   private ItemStack asItem(Motor motor) {
      var spec=motor.specs(cfg());
      var stack=paper(motor.displayId(),"&b&l"+motor.model().title,
         "&7Gasoline  &f"+litres(motor.fuel())+" / "+litres(motor.capacity(cfg())),
         "&7Top speed  &f"+Math.round(spec.speed()*3.6)+" km/h",
         "&7Seats  &f"+motor.model().seats(),
         "&7Trunk  &f"+motor.model().slots+" slots",
         "&7Upgrades  &f"+Integer.bitCount(motor.installed())+" / "+Part.values().length,
         "","&fRight-click flat ground to place","&7Sneak-click the car for the garage",
         "&8ID "+motor.serial().toString().substring(0,8));
      var meta=stack.getItemMeta();
      meta.getPersistentDataContainer().set(DATA,PersistentDataType.STRING,motor.encode());
      stack.setItemMeta(meta);
      return stack;
   }
   public ItemStack part(Part part) {
      return paper(part.id(),"&6"+part.title,"&7"+part.effect,"&fRight-click a parked car to install.");
   }
   public ItemStack gasoline(long volume) {
      if(volume<=0 || volume>100*LITRE)throw new IllegalArgumentException("Invalid gasoline volume.");
      var stack=paper("gasoline","&e&lGasoline  &f"+litres(volume),"&7Right-click while driving or beside your vehicle.","&7Unused fuel stays in this can.");
      var meta=stack.getItemMeta();
      meta.getPersistentDataContainer().set(GAS,PersistentDataType.LONG,volume);
      stack.setItemMeta(meta);
      return stack;
   }

   // An avatar attaches 0.60 above its feet and looks from 1.62.
   // These pivots put eyes in the actual windscreen opening of each mesh.
   static double cushion(Model m){
      return switch(m){case RIVIERA,SPRINT->.94;case RAM->.33;case MUSTANG->.19;case COMPACT->.165;case CORVETTE->.22;case FORMULA->.23;case GTO->.16;case CHARGER->.17;case ROYAL->.27;case ATLAS,SUMMIT->.39;case FALCON,RESCUE->.42;};
   }
   private static void size(ArmorStand seat,Model type){
      seat.setSmall(true);
      var attr=Registry.ATTRIBUTE.get(NamespacedKey.minecraft("scale"));
      if(attr==null)attr=Registry.ATTRIBUTE.get(NamespacedKey.minecraft("generic.scale"));
      if(attr!=null && seat.getAttribute(attr)!=null)
         seat.getAttribute(attr).setBaseValue(cushion(type)/.9875);
   }
   private void tagSeat(ArmorStand seat,UUID owner,Motor motor) {
      seat.setVisible(false);
      seat.setSmall(true);
      seat.setBasePlate(false);
      seat.setGravity(false);
      seat.setSilent(true);
      seat.setInvulnerable(true);
      seat.setPersistent(true);
      seat.setCollidable(false);
      seat.setCanPickupItems(false);
      seat.setRemoveWhenFarAway(false);
      for (EquipmentSlot slot:List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET,EquipmentSlot.HAND,EquipmentSlot.OFF_HAND))
         for (ArmorStand.LockType lock:ArmorStand.LockType.values()) seat.addEquipmentLock(slot,lock);
      size(seat,motor.model());
      var data=seat.getPersistentDataContainer();
      data.set(DATA,PersistentDataType.STRING,motor.encode());
      data.set(OWNER,PersistentDataType.STRING,owner.toString());
   }

   @EventHandler(priority=EventPriority.LOW,ignoreCancelled=true)
   public void place(PlayerInteractEvent event) {
      if(event.getAction()!=Action.RIGHT_CLICK_BLOCK || event.getHand()!=EquipmentSlot.HAND || event.getClickedBlock()==null)return;
      ItemStack held=event.getItem();
      if(held==null || held.getType()!=Material.PAPER || Model.of(kind(held))==null)return;
      event.setCancelled(true);
      Player p=event.getPlayer();
      if(!enabled() || !plugin.active(p.getWorld()) || p.isInsideVehicle() || p.getGameMode()==GameMode.SPECTATOR || held.getAmount()!=1)return;
      var b=event.getClickedBlock();
      if(event.getBlockFace()!=BlockFace.UP || b.isPassable() && !Road.cover(b)) {plugin.tell(p,"&7Choose the top of a flat road.");return;}
      Location pos=new Location(p.getWorld(),b.getX()+.5,Road.top(b,b.getBoundingBox()),b.getZ()+.5,p.getLocation().getYaw(),0);
      ArmorStand seat=null;
      try {
         Motor motor=Motor.decode(held.getItemMeta().getPersistentDataContainer().getOrDefault(DATA,PersistentDataType.STRING,""));
         if(!motor.displayId().equals(kind(held))) throw new IllegalArgumentException("Invalid vehicle item.");
         for(Car other:seats.values()) if(other.motor.serial().equals(motor.serial()))
            throw new IllegalArgumentException("This car is already parked.");
         if(!clear(p,pos,motor.model(),null,true)) throw new IllegalArgumentException("Choose a clear, flat parking spot with access on all sides.");
         seat=p.getWorld().spawn(pos,ArmorStand.class,a->tagSeat(a,p.getUniqueId(),motor));
         if(!seat.isValid()) throw new IllegalArgumentException("Placement was blocked here.");
         attach(seat,p.getUniqueId(),motor);
         if(!held.equals(p.getInventory().getItemInMainHand())) throw new IllegalArgumentException("Your held item changed.");
         p.getInventory().setItemInMainHand(null);
      } catch(RuntimeException ex) {
         if(seat!=null){detach(seat.getUniqueId());seat.remove();}
         if(ex instanceof IllegalArgumentException)plugin.tell(p,"&c"+ex.getMessage());else plugin.report(p,ex);
         return;
      }
      plugin.tell(p,"&aParked. &fRight-click to sit. Use gasoline to drive. &7Sneak-click for the garage.");
   }

   private boolean clear(Player p,Location pos,Model type,Car self,boolean placing) {
      for(Car other:seats.values()) if(other!=self && other.seat.isValid() && Road.overlaps(pos,type,other.base(),other.motor.model()))return false;
      return type.aircraft()?road.airspace(p,pos,type):road.clear(p,pos,type,placing);
   }
   private void attach(ArmorStand seat,UUID owner,Motor motor) {
      if(seats.containsKey(seat.getUniqueId()))return;
      Car car=new Car(seat,owner,motor);
      if(seat.isMarker())car.seatLift=cushion(motor.model());
      car.descending=motor.model().aircraft();
      seats.put(seat.getUniqueId(),car);
      targets.put(seat.getUniqueId(),car);
      if(plugin.active(seat.getWorld()))render(car);
   }
   private void visual(Car car) {
      if(!car.meshes.isEmpty())car.meshes.getFirst().setItemStack(model(new ItemStack(Material.PAPER),"drive_"+car.motor.displayId()));
   }
   private void render(Car car) {
      clearVisuals(car);
      var pos=car.base();
      pos.setYaw(0);pos.setPitch(0);
      var id="axle_"+car.motor.model().id();
      var wheel="wheel_"+car.motor.model().id();
      var body="drive_"+car.motor.displayId();
      var parts=car.motor.model().aircraft()||car.motor.model().scooter()?List.of(body,id+"_front",id+"_rear"):List.of(body,wheel+"_left",id+"_rear",wheel+"_right");
      for(String part:parts){
         var mesh=pos.getWorld().spawn(pos,ItemDisplay.class,d->{
            d.setPersistent(false);
            d.setInvulnerable(true);
            d.setGravity(false);
            d.setTeleportDuration(3);
            d.setInterpolationDuration(1);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setItemStack(model(new ItemStack(Material.PAPER),part));
            // Zero disables frustum culling. The driver's pivot can leave the
            // camera frustum long before a wing, bumper or wheel does.
            d.setViewRange(2.4f);
            d.setDisplayWidth(0);d.setDisplayHeight(0);
         });
         if(!mesh.isValid())throw new IllegalArgumentException("Car display was blocked.");
         car.meshes.add(mesh);
         targets.put(mesh.getUniqueId(),car);
      }
      for(int i=0;i<3;i++){
         var hit=pos.getWorld().spawn(pos,Interaction.class,h->{
            h.setPersistent(false);
            h.setInteractionWidth((float)car.motor.model().width);
            h.setInteractionHeight(1.52f);
            h.setResponsive(true);
            h.setGravity(false);
         });
         if(!hit.isValid())throw new IllegalArgumentException("Car interaction was blocked.");
         car.hitboxes.add(hit);
         targets.put(hit.getUniqueId(),car);
      }
      sync(car);
   }
   // Keep the seat as the only moving root. Independent teleports cause a
   // full network interpolation interval of drift between driver and body.
   static boolean mount(ArmorStand seat,ItemDisplay mesh) {
      return seat.equals(mesh.getVehicle()) || seat.addPassenger(mesh);
   }
   static double wheelStep(Model model,Location a,Location b){
      double distance=(b.getX()-a.getX())*Road.x(b.getYaw())+(b.getZ()-a.getZ())*Road.z(b.getYaw());
      // The client takes the shorter quaternion arc. Never alias into reverse.
      return Math.clamp(distance/model.radius,-3.10,3.10);
   }
   static Transformation pose(Model m,int part,float yaw,double lift,double roll){
      return pose(m,part,yaw,lift,roll,0);
   }
   static Transformation pose(Model m,int part,float yaw,double lift,double roll,double angle){
      if(m.aircraft() && part!=0){
         boolean main=part==1;
         float z=main?-.255f:-3.165f;
         return new Transformation(new Vector3f((float)Road.x(yaw)*z,(float)((main?2.49:1.55)-lift),(float)Road.z(yaw)*z),
            new Quaternionf().rotationY((float)-Math.toRadians(yaw)),new Vector3f(2.4f),
            main?new Quaternionf().rotationY((float)roll):new Quaternionf().rotationX((float)-roll));
      }
      double along=part==1?m.front:part==2?-m.rear:0;
      double y=part==0?0:m.radius*m.scaleY/2.4;
      double z=along*Math.cos(angle)-y*Math.sin(angle);
      double height=y*Math.cos(angle)+along*Math.sin(angle)-lift;
      return new Transformation(new Vector3f((float)(Road.x(yaw)*z),(float)height,(float)(Road.z(yaw)*z)),
         new Quaternionf().rotationY((float)-Math.toRadians(yaw)).rotateX((float)-angle),new Vector3f(2.4f,m.scaleY,2.4f),
         new Quaternionf().rotationX(part==0?0:(float)roll));
   }
   // Each front wheel has its own pivot. Turn the steering knuckle first,
   // then spin the wheel around the local axle, leaving the hub in place.
   static Transformation steeringPose(Model m,int part,float yaw,double lift,double roll,double pitch,double steer){
      if(m.aircraft() || part!=1&&part!=3)return pose(m,part,yaw,lift,roll,pitch);
      var axle=pose(m,1,yaw,lift,roll,pitch);
      double track=switch(m){
         case RIVIERA,SPRINT->0;case MUSTANG->.69975;case CORVETTE->.71198;case RAM->.86273;case COMPACT->.79538;
         case ATLAS,SUMMIT->.74873;case FORMULA->.85868;case CHARGER->.7221;case ROYAL->.8073;case GTO->.76245;
         default->throw new IllegalArgumentException();
      };
      double side=part==1?-track:track;
      var at=new Vector3f(axle.getTranslation()).add((float)(Road.z(yaw)*side),0,(float)(-Road.x(yaw)*side));
      double turn=Math.atan2(Math.tan(steer),1+side*Math.tan(steer)/(m.front+m.rear));
      return new Transformation(at,new Quaternionf(axle.getLeftRotation()).rotateY((float)-turn),axle.getScale(),axle.getRightRotation());
   }
   private void sync(Car car) {
      Location pos=car.base();
      if(car.meshes.size()!=car.meshCount())return;
      boolean flying=car.motor.model().aircraft();
      boolean turned=car.steer!=car.lastSteer;
      if(!turned && !flying && pos.equals(car.synced) && car.driver!=null && ticks%10!=0)return;
      Model type=car.motor.model();
      Road.Stance stance=flying||car.fallSpeed>0?new Road.Stance(pos.getY(),0):Road.stance(pos,type);
      if(!turned && pos.equals(car.synced) && stance.equals(car.stance) && !(flying && car.driver!=null))return;
      float yaw=pos.getYaw()+cfg().getInt("cars.model-yaw-offset",0);
      if(flying && car.running)car.roll=(car.roll+.53)%(2*Math.PI);
      else if(car.driver!=null && car.synced!=null)
         car.roll=(car.roll+wheelStep(car.motor.model(),car.synced,pos))%(2*Math.PI);
      Location root=pos.clone();
      root.setYaw(0);root.setPitch(0);root.setY(stance.y());
      for(int i=0;i<car.meshes.size();i++){
         var d=car.meshes.get(i);
         boolean mounted=car.driver!=null && mount(car.seat,d);
         if(!mounted){
            if(d.isInsideVehicle())d.leaveVehicle();
            d.teleport(root);
         }
         if(i!=0 || car.synced==null || car.synced.getYaw()!=pos.getYaw() || !mounted || !stance.equals(car.stance)){
            double attachment=car.seatLift!=0?car.seatLift:car.seat.getHeight();
            double lift=mounted?pos.getY()+attachment-stance.y():0;
            d.setTransformation(steeringPose(type,i,yaw,lift,car.roll,stance.angle(),car.steer));
            d.setInterpolationDelay(0);
         }
      }
      car.lastSteer=car.steer;
      double offset=(car.motor.model().length-car.motor.model().width)/2;
      for(int i=0;i<car.hitboxes.size();i++){
         double dist=(i-1)*offset;
         car.hitboxes.get(i).teleport(pos.clone().add(Road.x(pos.getYaw())*dist,stance.at(dist)-pos.getY(),Road.z(pos.getYaw())*dist));
      }
      car.stance=stance;car.synced=pos;
   }
   private void clearVisuals(Car car) {
      for(var d:car.meshes){targets.remove(d.getUniqueId());d.remove();}
      car.meshes.clear();
      for(var h:car.hitboxes){targets.remove(h.getUniqueId());h.remove();}
      car.hitboxes.clear();
      car.synced=null;
   }
   private void detach(UUID id) {
      Car car=seats.remove(id);
      if(car==null)return;
      trunks.close(car.motor.serial());
      clearRiders(car);
      targets.remove(id);
      clearVisuals(car);
   }
   private void restore(Entity entity) {
      if(!(entity instanceof ArmorStand seat) || !seat.isValid() || seats.containsKey(seat.getUniqueId()))return;
      var data=seat.getPersistentDataContainer();
      String raw=data.get(DATA,PersistentDataType.STRING);
      if(raw==null)return;
      try {
         Motor motor=Motor.decode(raw);
         UUID owner=UUID.fromString(data.get(OWNER,PersistentDataType.STRING));
         seat.eject();
         if(seat.isMarker()){
            // A chunk can be saved while occupied. Normalize the raised pivot once.
            var base=seat.getLocation().clone().subtract(0,cushion(motor.model()),0);
            seat.setMarker(false);
            if(!seat.teleport(base))seat.setMarker(true);
         }
         seat.setGravity(false);
         seat.setVelocity(new Vector());
         attach(seat,owner,motor);
      }catch(RuntimeException ex){plugin.getLogger().warning("Could not restore car "+seat.getUniqueId()+": "+ex.getMessage());}
   }
   public void load() { for(World world:Bukkit.getWorlds()) for(ArmorStand a:world.getEntitiesByClass(ArmorStand.class))restore(a); }
   @EventHandler public void load(EntitiesLoadEvent e) {
      for (Entity entity:e.getEntities()) if(entity instanceof ArmorStand && entity.getPersistentDataContainer().has(DATA,PersistentDataType.STRING))
         Bukkit.getScheduler().runTask(plugin,()->restore(entity));
   }
   @EventHandler public void unload(EntitiesUnloadEvent e) {
      for (Entity entity:e.getEntities()) if(entity instanceof ArmorStand && seats.containsKey(entity.getUniqueId()))detach(entity.getUniqueId());
   }
   public void shutdown() {
      for(Car c:List.copyOf(seats.values())){park(c);detach(c.seat.getUniqueId());}
   }

   private boolean owner(Player p,Car c) {return c.owner.equals(p.getUniqueId()) || p.hasPermission("minetopia.staff");}
   private boolean nearby(Player p,Car c) {
      return c.seat.isValid() && seats.get(c.seat.getUniqueId())==c && p.isOnline() && !p.isDead()
         && p.getGameMode()!=GameMode.SPECTATOR && p.getWorld()==c.seat.getWorld() && plugin.active(p.getWorld())
         && p.getLocation().distanceSquared(c.seat.getLocation())<=42.25 && !p.isInsideVehicle() && c.seat.getPassengers().isEmpty();
   }
   private void check(Player p,Car c) {
      if(!nearby(p,c) || !owner(p,c)) throw new IllegalArgumentException("Only the owner or staff can manage a nearby parked car.");
   }
   private boolean driverFuel(Player p,EquipmentSlot hand,Cancellable event){
      if(hand!=EquipmentSlot.HAND || !p.isInsideVehicle() || !kind(p.getInventory().getItemInMainHand()).equals("gasoline"))return false;
      Car car=driving(p);
      if(car==null)return false;
      event.setCancelled(true);
      if(ticks-interactions.getOrDefault(p.getUniqueId(),-10L)>=4){
         interactions.put(p.getUniqueId(),ticks);
         try{refuel(p,car,p.getInventory().getHeldItemSlot());}
         catch(IllegalArgumentException ex){plugin.tell(p,"&7"+ex.getMessage());}
      }
      return true;
   }
   @EventHandler(priority=EventPriority.LOWEST)
   public void fuel(PlayerInteractEvent e){
      if(e.getAction()==Action.RIGHT_CLICK_AIR || e.getAction()==Action.RIGHT_CLICK_BLOCK)driverFuel(e.getPlayer(),e.getHand(),e);
   }
   @EventHandler(priority=EventPriority.LOWEST,ignoreCancelled=true)
   public void useAt(PlayerInteractAtEntityEvent e) {use(e);}
   @EventHandler(priority=EventPriority.LOWEST,ignoreCancelled=true)
   public void use(PlayerInteractEntityEvent e) {
      if(driverFuel(e.getPlayer(),e.getHand(),e))return;
      Car c=targets.get(e.getRightClicked().getUniqueId());
      if(c==null)return;
      e.setCancelled(true);
      Player p=e.getPlayer();
      if(e.getHand()!=EquipmentSlot.HAND || ticks-interactions.getOrDefault(p.getUniqueId(),-10L)<4)return;
      interactions.put(p.getUniqueId(),ticks);
      if(c.descending)return;
      if(c.driver!=null && c.motor.model().seats()>1){
         if(enabled() && plugin.active(p.getWorld()) && !p.isInsideVehicle() && !p.isDead() && !plugin.cuffs().held(p)
            && p.getGameMode()!=GameMode.SPECTATOR && c.seat.getWorld()==p.getWorld()
            && p.getLocation().distanceSquared(c.seat.getLocation())<=25){
            try{board(p,c);}catch(IllegalArgumentException ex){plugin.tell(p,"&7"+ex.getMessage());}
         }
         return;
      }
      if(!nearby(p,c))return;
      try{
         String id=kind(p.getInventory().getItemInMainHand());
         if(p.isSneaking() || !enabled())garage(p,c);
         else if(id.equals("gasoline"))refuel(p,c,p.getInventory().getHeldItemSlot());
         else if(Part.of(id)!=null)fit(p,c,Part.of(id),true,p.getInventory().getHeldItemSlot());
         else drive(p,c);
      }catch(IllegalArgumentException ex){plugin.tell(p,"&7"+ex.getMessage());}
   }
   @EventHandler(priority=EventPriority.LOWEST)
   public void protect(EntityDamageEvent e) {if(targets.containsKey(e.getEntity().getUniqueId()))e.setCancelled(true);}
   @EventHandler(priority=EventPriority.LOWEST)
   public void protect(PlayerArmorStandManipulateEvent e) {if(seats.containsKey(e.getRightClicked().getUniqueId()))e.setCancelled(true);}
   @EventHandler(priority=EventPriority.LOWEST)
   public void portal(EntityPortalEvent e) {if(targets.containsKey(e.getEntity().getUniqueId()))e.setCancelled(true);}

   private int find(Player p,String kind) {
      for(int i=0;i<36;i++)if(Gear.kind(p.getInventory().getItem(i)).equals(kind))return i;
      throw new IllegalArgumentException("Carry the matching item in your inventory first.");
   }
   private void refuel(Player p,Car car,int slot) {
      boolean seated=driving(p)==car;
      if(!seated)check(p,car);
      else if(!enabled()||!plugin.active(p.getWorld())||p.isDead()||!car.seat.isValid()||p.getGameMode()==GameMode.SPECTATOR||plugin.cuffs().held(p))
         throw new IllegalArgumentException("Cannot refuel right now.");
      ItemStack item=p.getInventory().getItem(slot);
      if(!kind(item).equals("gasoline") || item.getAmount()!=1)throw new IllegalArgumentException("Select one gasoline can.");
      long volume=item.getItemMeta().getPersistentDataContainer().getOrDefault(GAS,PersistentDataType.LONG,0L);
      var fill=car.motor.fill(volume,cfg());
      ItemStack leftover=fill.remaining()>0?gasoline(fill.remaining()):null;
      car.save(fill.state());
      p.getInventory().setItem(slot,leftover);
      if(seated&&!car.running){
         car.running=true;engine(car,"start",.85f,1);car.engineTick=ticks+13;
      }
      plugin.tell(p,"&aAdded "+litres(volume-fill.remaining())+" &7• Tank &f"+litres(car.motor.fuel()));
      p.playSound(p.getLocation(),Sound.ITEM_BUCKET_EMPTY,0.6f,1.3f);
   }
   private void fit(Player p,Car car,Part part,boolean installing,int slot) {
      check(p,car);
      Motor changed=car.motor.fit(part,installing,cfg());
      if(installing){
         var held=p.getInventory().getItem(slot);
         if(!kind(held).equals(part.id()) || held.getAmount()!=1)throw new IllegalArgumentException("Carry this part first.");
         car.save(changed);
         p.getInventory().setItem(slot,null);
      } else {
         int free=p.getInventory().firstEmpty();
         if(free<0)throw new IllegalArgumentException("Make room in your inventory.");
         ItemStack returned=part(part);
         car.save(changed);
         p.getInventory().setItem(free,returned);
      }
      if(part==Part.SPOILER)visual(car);
      plugin.tell(p,"&a"+part.title+(installing?" installed.":" returned."));
      p.playSound(p.getLocation(),Sound.BLOCK_ANVIL_USE,.28f,1.4f);
   }
   private void pickup(Player p,Car car) {
      check(p,car);
      int free=p.getInventory().firstEmpty();
      if(free<0)throw new IllegalArgumentException("Free an inventory slot first.");
      ItemStack item=asItem(car.motor);
      detach(car.seat.getUniqueId());
      car.seat.remove();
      p.getInventory().setItem(free,item);
      p.closeInventory();
      plugin.tell(p,"&aCar packed with its trunk, fuel and fitted parts.");
   }
   private void garage(Player p,Car car) {
      check(p,car);
      var m=car.motor;
      var s=ui.screen(p,45,"&8Garage  /  &3"+m.model().title,null);
      s.live=()->{if(!nearby(p,car) || !owner(p,car)) p.closeInventory();};
      s.getInventory().setItem(4,asItem(m));
      var stats=m.specs(cfg());
      s.getInventory().setItem(13,item(Material.COMPARATOR,"&bPerformance",
         "&7Top speed  &f"+Math.round(stats.speed()*3.6)+" km/h",
         "&7Acceleration  &f"+String.format(Locale.ROOT,"%.1f m/s²",stats.acceleration()),
         "&7Range  &f"+(int)(m.fuel()/(double)LITRE*stats.economy())+" blocks",
         "&7Green parts are fitted. Click to remove."));
      ui.button(s,10,item(Material.LIME_CONCRETE,m.fuel()>0?"&aDrive":"&eTake a seat",m.fuel()>0?"&7Shift to park":"&fRefuel before driving"),click->drive(p,car));
      ui.button(s,16,item(Material.CHEST,"&ePack car","&7Keep trunk contents, fuel and upgrades."),click->pickup(p,car));
      int slot=19;
      for(Part part:Part.values()){
         boolean fitted=m.has(part);
         ItemStack icon=model(item(Material.PAPER,(fitted?"&a✔ ":"&7+ ")+part.title,"&7"+part.effect,
            fitted?"&eClick to remove":"&bClick to fit from inventory"),part.id());
         ui.button(s,slot++,icon,click->{
            fit(p,car,part,!fitted,fitted?-1:find(p,part.id()));
            garage(p,car);
         });
      }
      ui.button(s,29,item(Material.BARREL,"&bTrunk  &f"+m.model().slots+" slots",
         "&7Stored in this vehicle, even when packed.","&fClick to open"),click->{
            check(p,car);
            trunks.open(p,car.motor,()->nearby(p,car) && owner(p,car));
         });
      ui.button(s,31,model(item(Material.PAPER,"&eRefuel  &f"+litres(m.fuel())+" / "+litres(m.capacity(cfg())),
         "&7Use the first can in your inventory.","&7Any leftover gasoline stays in the can."),"gasoline"),
         click->{refuel(p,car,find(p,"gasoline"));garage(p,car);});
      ui.button(s,40,item(Material.BARRIER,"&cClose"),click->p.closeInventory());
      ui.show(p,s);
   }

   static Location passenger(Location base,Model m,int index){
      double side=(index-1)*.68,dx=Road.x(base.getYaw()),dz=Road.z(base.getYaw());
      return base.clone().add(dz*side-dx*1.03,cushion(m),-dx*side-dz*1.03);
   }
   private void removeRider(Car c,int i){
      var seat=c.riders[i];
      if(seat!=null){targets.remove(seat.getUniqueId());seat.eject();seat.remove();c.riders[i]=null;}
   }
   private void clearRiders(Car c){for(int i=0;i<3;i++)removeRider(c,i);}
   private void board(Player p,Car c){
      if(Math.abs(c.speed)>.5)throw new IllegalArgumentException("Ask the driver to stop to board.");
      for(int i=0;i<3;i++)if(c.riders[i]==null){
         var seat=p.getWorld().spawn(passenger(c.base(),c.motor.model(),i),ArmorStand.class,a->{
            a.setVisible(false);a.setMarker(true);a.setGravity(false);a.setPersistent(false);
            a.setInvulnerable(true);a.setSilent(true);a.setCollidable(false);a.setCanPickupItems(false);
         });
         c.riders[i]=seat;
         targets.put(seat.getUniqueId(),c);
         if(!seat.isValid() || !seat.addPassenger(p)){
            removeRider(c,i);
            throw new IllegalArgumentException("Could not board.");
         }
         plugin.tell(p,"&aPassenger seat "+(i+1)+" &7• Shift to exit.");
         return;
      }
      throw new IllegalArgumentException("All seats are occupied.");
   }
   private void syncRiders(Car c){
      for(int i=0;i<3;i++){
         var seat=c.riders[i];
         if(seat==null)continue;
         if(!seat.isValid() || seat.getPassengers().isEmpty()){removeRider(c,i);continue;}
         var target=passenger(c.base(),c.motor.model(),i);
         if(c.stance!=null)target.setY(c.stance.at(-1.03)+cushion(c.motor.model()));
         if(!motionDriver.move(seat,seat.getLocation(),target))seat.setVelocity(target.toVector().subtract(seat.getLocation().toVector()));
      }
   }

   private void drive(Player p,Car car) {
      if(!enabled() || !nearby(p,car))throw new IllegalArgumentException("The car is unavailable.");
      if(cfg().getBoolean("cars.owner-lock",true) && !owner(p,car))throw new IllegalArgumentException("This car is locked.");
      var base=car.base();
      var model=car.motor.model();
      // Boarding a parked vehicle does not require placing it all over
      // again. Check access at the seat. Sweep obstacles when it moves.
      var plot=plugin.plots().at(base);
      if(plot!=null && !plot.civic && !plot.allows(p.getUniqueId()) && !nl.minetopia.plot.Plots.bypasses(p))
         throw new IllegalArgumentException("You need access to this plot to drive here.");
      p.closeInventory();
      trunks.close(car.motor.serial());
      var seat=car.seat;
      boolean direct=motionDriver.direct(seat);
      if(model.aircraft() && !direct)throw new IllegalArgumentException("Flight requires a server with direct seat movement.");
      if(direct){
         // A marker has zero passenger height even on servers that ignore stand scale.
         var start=seat.getLocation().clone();
         var pivot=base.clone();pivot.setY((model.aircraft()?base.getY():Road.stance(base,model).y())+cushion(model));
         seat.setMarker(true);
         if(!motionDriver.move(seat,start,pivot)){
            seat.setMarker(false);seat.setGravity(false);seat.setVelocity(new Vector());
            throw new IllegalArgumentException("Try boarding again.");
         }
         car.seatLift=cushion(model);
      }else{
         size(seat,model);
      }
      seat.setGravity(!direct);
      if(!seat.addPassenger(p)){park(car);throw new IllegalArgumentException("Could not take the driver's seat.");}
      car.speed=0;
      car.gear=0;
      car.manual=!road.keyboard();
      car.descending=false;
      car.driver=p.getUniqueId();
      car.synced=null;
      sync(car);
      if(car.synced==null)car.synced=car.base();
      car.running=car.motor.fuel()>0;
      if(!car.running){
         plugin.tell(p,"&eEmpty tank. &fYou can sit here. Right-click with a gasoline can to refuel.");
         return;
      }
      if(model.aircraft())plugin.tell(p,"&fSpace &7climb • Look down to descend • W/S fly • A/D turn • Shift after landing");
      else plugin.tell(p,road.keyboard()?"&fW/S &7drive and reverse • &fA/D &7steer • &fSpace &7brake • &fShift &7park • &fF &7cruise":
         "&fF &7cycles drive, stop, reverse and stop • Look to steer • &fShift &7park");
      engine(car,"start",.85f,1);
      car.engineTick=ticks+13;
   }
   private Car driving(Player p) {
      Entity ride=p.getVehicle();
      if(ride==null)return null;
      Car car=seats.get(ride.getUniqueId());
      return car!=null && p.getUniqueId().equals(car.driver)?car:null;
   }
   @EventHandler(priority=EventPriority.LOWEST)
   public void shift(PlayerSwapHandItemsEvent e) {
      Car c=driving(e.getPlayer());
      if(c==null)return;
      if(!c.running){e.setCancelled(true);return;}
      if(c.manual && road.keyboard() && c.gear==3){
         c.gear=0;
         c.manual=false;
         e.setCancelled(true);
         plugin.tell(e.getPlayer(),"&bWASD controls restored.");
         return;
      }
      c.manual=true;
      e.setCancelled(true);
      c.gear=(c.gear+1)%4;
      plugin.tell(e.getPlayer(),switch(c.gear){case 1->"&aDrive";case 3->"&eReverse";default->"&7Brake";});
   }
   @EventHandler public void quit(PlayerQuitEvent e) {
      var car=driving(e.getPlayer());
      if(car!=null)park(car);
      interactions.remove(e.getPlayer().getUniqueId());
   }
   public String dashboard(Player p) {
      Car c=driving(p);
      if(c==null)return "";
      return color("   &8│  &f"+Math.round(Math.abs(c.speed)*3.6)+" km/h   "+(c.motor.fuel()<3*LITRE?"&c":"&e")+litres(c.motor.fuel()));
   }

   private void park(Car car) {
      clearRiders(car);
      if(car.motor.model().aircraft() && car.driver!=null){
         car.descending=true;
         Player pilot=Bukkit.getPlayer(car.driver);
         if(pilot!=null && pilot.isOnline() && !pilot.isDead() && pilot.getWorld()==car.seat.getWorld() &&
            car.base().clone().subtract(0,.35,0).getBlock().isPassable())
            pilot.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SLOW_FALLING,20*45,0,false,false));
      }
      if(car.running && car.seat.isValid())engine(car,"stop",.7f,1);
      car.running=false;car.steer=0;
      if(!car.motor.model().aircraft())car.descending=true;
      car.driver=null;
      car.synced=null;
      car.gear=0;
      car.speed=0;
      if(car.seat.isValid()){
         if(!car.seat.getPassengers().isEmpty())car.seat.eject();
         car.seat.setVelocity(new Vector());
         car.seat.setGravity(false);
         if(car.seatLift!=0){
            var base=car.base();
            if(car.seat.teleport(base)){
               car.seat.setMarker(false);car.seatLift=0;
            }
         }
      }
   }
   public void tick() {
      ticks++;
      if(ticks%5==0)trunks.tick();
      for(Car car:List.copyOf(seats.values())){
         if(!car.seat.isValid()){detach(car.seat.getUniqueId());continue;}
         try {
            if(!plugin.active(car.seat.getWorld())){
               if(car.driver!=null)park(car);
               if(!car.meshes.isEmpty())clearVisuals(car);
               continue;
            }
            if(ticks%20==0 && (car.meshes.size()!=car.meshCount()||car.meshes.stream().anyMatch(d->!d.isValid())||car.hitboxes.size()!=3||car.hitboxes.stream().anyMatch(h->!h.isValid())))render(car);
            if(car.driver!=null)move(car);
            else if(!car.motor.model().aircraft() && (car.descending || ticks%20==0)){
               var next=car.base();
               double start=next.getY();
               fall(car,null,next);
               car.descending=next.getY()<start && car.seat.teleport(next);
               if(car.descending)sync(car);
            }
            else if(car.descending){
               // A pilot who disconnects or runs dry must not strand a vehicle above the street.
               var next=car.base().subtract(0,.15,0);
               if(road.airspace(car.owner,false,next) && seats.values().stream().noneMatch(o->o!=car && Road.overlaps(next,car.motor.model(),o.base(),o.motor.model()))){
                  if(!car.seat.teleport(next))car.descending=false;
                  car.roll=(car.roll+.3)%(2*Math.PI);
                  sync(car);
               }else car.descending=false;
            }
            if(car.driver!=null && car.motor.model().seats()>1)syncRiders(car);
            if(!car.meshes.isEmpty() && (car.driver!=null || ticks%10==0))sync(car);
         }catch(RuntimeException ex) {
            boolean driving=car.driver!=null;
            park(car);
            if(ticks%100==0 || driving) plugin.getLogger().warning("Car update failed for "+car.motor.serial()+": "+ex.getMessage());
         }
      }
   }

   private void fall(Car car,Player driver,Location target){
      Model type=car.motor.model();
      var w=target.getWorld();
      if(car.fallSpeed==0 && Double.isFinite(Road.ground(w,target.getX(),target.getY(),target.getZ(),.12,1.13)))return;
      double start=target.getY(),drop=Math.min(1.8,(car.fallSpeed+.08)*.98);
      double landing=road.descent(driver==null?car.owner:driver.getUniqueId(),
         driver!=null && nl.minetopia.plot.Plots.bypasses(driver),target,type,drop);
      if(!Double.isFinite(landing)){car.fallSpeed=0;return;}
      target.setY(landing);
      for(Car other:seats.values())if(other!=car && other.seat.isValid() && Road.overlaps(target,type,other.base(),other.motor.model())){
         target.setY(start);car.fallSpeed=0;return;
      }
      car.fallSpeed=landing>start-drop+.001?0:drop;
   }
   private void move(Car car) {
      var seat=car.seat;
      var p=Bukkit.getPlayer(car.driver);
      Location here=car.base();
      var spec=car.motor.specs(cfg());
      if(!motionDriver.direct(seat) && car.synced!=null && car.synced.getWorld()==here.getWorld()){
         double travel=Math.hypot(here.getX()-car.synced.getX(),here.getZ()-car.synced.getZ());
         if(travel>1e-5 && travel<4)car.save(car.motor.travel(travel,spec));
      }
      if(p==null || !enabled() || p.isDead() || driving(p)!=car){
         park(car);
         sync(car);
         return;
      }
      if(car.motor.fuel()==0){
         if(car.running){
            car.running=false;
            engine(car,"stop",.7f,1);
            plugin.tell(p,"&eOut of gasoline. &fRight-click with a gasoline can to refuel.");
         }
         car.speed=0;car.gear=0;
         if(car.motor.model().aircraft()){
            var lower=here.clone().subtract(0,.15,0);
            if(clear(p,lower,car.motor.model(),car,false))motionDriver.move(seat,seat.getLocation(),lower.add(0,car.seatLift,0));
         }else if(car.fallSpeed>0 || ticks%5==0){
            var lower=here.clone();
            fall(car,p,lower);
            if(lower.getY()<here.getY())motionDriver.move(seat,seat.getLocation(),lower.add(0,car.seatLift,0));
         }
         if(!motionDriver.direct(seat))seat.setVelocity(new Vector(0,seat.getVelocity().getY(),0));
         return;
      }
      if(car.motor.model().aircraft()){fly(car,p,here,spec);return;}
      var keys=car.manual?Road.lookInput(p.getLocation().getYaw(),here.getYaw(),car.gear):road.input(p,here.getYaw(),car.gear);
      double targetSteer=keys.steering()*Math.toRadians(29-13*Math.min(1,Math.abs(car.speed)/spec.speed()));
      car.steer+=Math.clamp(targetSteer-car.steer,-.105,.105);
      var motion=car.motor.next(car.speed,here.getYaw(),keys,spec);
      double distance=motion.speed()/20;
      double vx=Road.x(motion.yaw())*distance,vz=Road.z(motion.yaw())*distance;
      int steps=Math.max(1,(int)Math.ceil(Math.abs(distance)/.38));
      Location target=here.clone();
      target.setYaw(motion.yaw());
      boolean blocked=false;
      for(int i=1;i<=steps && distance!=0;i++){
         target.add(vx/steps,0,vz/steps);
         double floor=car.fallSpeed>0?Double.NaN:road.surface(p,target,car.motor.model(),false);
         if(!Double.isFinite(floor))floor=road.descent(p.getUniqueId(),nl.minetopia.plot.Plots.bypasses(p),target,car.motor.model(),0);
         if(!Double.isFinite(floor)){blocked=true;break;}
         target.setY(floor);
         for(Car other:seats.values())if(other!=car && other.seat.isValid() && Road.overlaps(target,car.motor.model(),other.base(),other.motor.model())){
            // Permit an already touching pair to separate after a model
            // resize or when restored in close parking formation.
            if(!Road.separating(here,target,car.motor.model(),other.base(),other.motor.model())){
               blocked=true;break;
            }
         }
         if(blocked)break;
      }
      if(blocked){
         if(Math.abs(car.speed)>4)p.playSound(here,Sound.BLOCK_WOODEN_TRAPDOOR_CLOSE,.12f,.55f);
         car.speed=0;
         if(car.manual)car.gear=0;
         target=here.clone();distance=0;
      } else {
         car.speed=motion.speed();
      }
      if(motionDriver.direct(seat))fall(car,p,target);
      boolean vertical=Math.abs(target.getY()-here.getY())>1e-6;
      if(distance!=0 || vertical){
         if(car.seatLift!=0){
            if(car.fallSpeed==0)target.setY(Road.stance(target,car.motor.model()).y());
            target.setY(target.getY()+car.seatLift);
         }
         if(motionDriver.move(seat,seat.getLocation(),target) && distance!=0) {
            car.save(car.motor.travel(Math.abs(distance),spec));
         }
      }else if(!motionDriver.direct(seat))seat.setVelocity(new Vector(0,seat.getVelocity().getY(),0));
      if(cfg().getBoolean("cars.exhaust-particles",true) && ticks%(Math.abs(car.speed)<1?12:5)==0){
         var at=car.base();
         var back=Road.stance(at,car.motor.model());
         at.setY(back.at(-car.motor.model().length*.5));
         at.setYaw(at.getYaw()+cfg().getInt("cars.model-yaw-offset",0));
         for(var tip:exhaust(at,car.motor.model()))
            tip.getWorld().spawnParticle(Particle.SMOKE,tip,0,-Road.x(at.getYaw()),.48,-Road.z(at.getYaw()),.043);
      }
      if(ticks>=car.engineTick){
         double load=Math.min(1,Math.abs(car.speed)/spec.speed());
         float pitch=engine(car,"run",(float)(.45+load*.5),(float)(.76+load*.92));
         car.engineTick=ticks+Math.max(4,Math.round(10f/pitch));
      }
   }
   private void fly(Car car,Player p,Location here,Motor.Specs spec){
      var keys=car.manual?Road.lookInput(p.getLocation().getYaw(),here.getYaw(),car.gear):road.input(p,here.getYaw(),car.gear);
      float pitch=p.getLocation().getPitch();
      double dy=(!car.manual && keys.stop()) || pitch<-30?.18:pitch>28?-.15:0;
      var motion=car.motor.next(car.speed,here.getYaw(),new Motor.Input(keys.throttle(),0,false),spec);
      float yaw=(float)(here.getYaw()+keys.steering()*spec.steering()/20);
      double distance=motion.speed()/20;
      int steps=Math.max(1,(int)Math.ceil(Math.abs(distance)/.4));
      var target=here.clone();target.setYaw(yaw);
      boolean blocked=false;
      for(int i=0;i<steps;i++){
         var next=target.clone().add(Road.x(yaw)*distance/steps,dy/steps,Road.z(yaw)*distance/steps);
         if(!clear(p,next,car.motor.model(),car,false)){blocked=true;break;}
         target=next;
      }
      if(blocked){
         target=here.clone().add(0,dy,0);
         if(!clear(p,target,car.motor.model(),car,false))target=here.clone();
      }
      car.speed=blocked?0:motion.speed();
      double travel=Math.max(.04,target.distance(here));
      target.add(0,car.seatLift,0);
      if(!motionDriver.move(car.seat,car.seat.getLocation(),target)){park(car);return;}
      car.save(car.motor.travel(travel,spec));
      if(ticks>=car.engineTick){engine(car,"run",.74f,1.3f);car.engineTick=ticks+8;}
   }
   // Coordinates match the tailpipe rims baked into the normal and tuned meshes.
   static List<Location> exhaust(Location at,Model model) {
      double gap=switch(model){case RIVIERA,SPRINT -> .216;case MUSTANG -> .56;case CORVETTE -> .35;case RAM -> .82;case COMPACT -> .48;case ATLAS,SUMMIT -> .72;case FORMULA -> .23;case CHARGER,ROYAL,GTO -> .57;case FALCON,RESCUE -> .45;};
      double height=switch(model){case RAM -> .35;case CORVETTE -> .21;default -> .235;};
      double back=model.length*.5+.08,dx=Road.x(at.getYaw()),dz=Road.z(at.getYaw());
      var tips=new ArrayList<Location>();
      for(int side:new int[]{-1,1}){
         tips.add(at.clone().add(-dx*back+side*dz*gap,height,-dz*back-side*dx*gap));
         if(model==Model.COMPACT||model.scooter())break;
      }
      return tips;
   }
   private float engine(Car car,String sample,float volume,float pitch) {
      float tone=switch(car.motor.model()){case MUSTANG -> .91f; case RAM -> .84f; case COMPACT -> 1.15f;default -> 1f;};
      pitch=Math.clamp(pitch*tone*(car.motor.has(Part.V8)?.89f:1f),.5f,2f);
      if(cfg().getBoolean("cars.engine-sound",true))
         car.seat.getWorld().playSound(car.seat.getLocation(),"minetopia:engine."+sample,SoundCategory.NEUTRAL,
            .16f*volume*(float)cfg().getDouble("cars.engine-volume",.65),pitch);
      return pitch;
   }
}
