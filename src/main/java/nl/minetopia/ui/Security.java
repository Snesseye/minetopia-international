package nl.minetopia.ui;

import java.nio.file.*;
import java.util.*;
import java.io.IOException;
import java.time.*;
import java.time.format.DateTimeFormatter;
import nl.minetopia.*;
import nl.minetopia.storage.AtomicFiles;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.hanging.HangingBreakEvent;
import org.bukkit.event.player.*;
import org.bukkit.event.world.EntitiesUnloadEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.*;
import org.bukkit.map.*;
import static nl.minetopia.ui.Style.*;
import static nl.minetopia.ui.Footage.*;

/** Wall-mounted devices. Cameras are linked by owner and city world. */
public final class Security implements Listener {
   private final MinetopiaPlugin plugin;
   private final Menus ui;
   private final Path file;
   private final Footage archive;
   private final Theater theater;
   public boolean viewing(Player p){return theater.viewing(p);}
   public void playback(Player p,String[] args){theater.command(p,args);}
   public void recover(Player p){theater.recover(p);}
   private final Map<UUID,Device> devices=new LinkedHashMap<>();
   private final Map<UUID,Device> targets=new HashMap<>();
   private final Map<UUID,Long> used=new HashMap<>();
   private final Map<UUID,Session> sessions=new HashMap<>();
   private long tick,serverTick;
   private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("dd-MM HH:mm:ss");
   private static final DateTimeFormatter TIME=DateTimeFormatter.ofPattern("HH:mm:ss");

   public Security(MinetopiaPlugin plugin){
      this.plugin=plugin;ui=plugin.menus();
      theater=new Theater(plugin);
      Path folder=plugin.getDataFolder().toPath();
      file=folder.resolve("security.yml");
      archive=new Footage(folder.resolve("recordings"),msg->plugin.getLogger().warning(msg));
   }
   public static void validate(ConfigurationSection cfg){
      for(var entry:Map.of("range",new int[]{6,24},"clip-seconds",new int[]{5,30},"clips-per-camera",new int[]{1,27},
              "cameras-per-owner",new int[]{1,27},"computers-per-owner",new int[]{1,12}).entrySet()){
         int[] limits=entry.getValue();
         long value=cfg.getLong("security."+entry.getKey());
         if(value<limits[0] || value>limits[1])throw new IllegalArgumentException(entry.getKey()+" must be between "+limits[0]+" and "+limits[1]+".");
      }
   }
   private int setting(String key){return plugin.getConfig().getInt("security."+key);}
   private boolean enabled(){return plugin.getConfig().getBoolean("security.enabled",true);}
   private ZoneId zone(){return CityClock.zone(plugin.getConfig().getString("clock.timezone","SYSTEM"));}
   static ItemStack item(boolean camera){
      ItemStack stack=Gear.model(Style.item(Material.PAPER,camera?"&b&lSentinel  &fSecurity camera":"&b&lSentinel  &fAccess computer",
         "&7Right-click a solid wall in your property.",camera?"&fFace the street • Click to adjust aim":"&fClick to review your linked cameras.",
         "&8Private network  /  Same owner and city"),camera?"camera":"computer");
      var meta=stack.getItemMeta();meta.setMaxStackSize(1);stack.setItemMeta(meta);
      return stack;
   }

   static final class Device {
      final UUID id,owner,world;
      final int x,y,z;
      final BlockFace face;
      final boolean camera;
      int mapId=-1,pan,tilt=15;
      boolean armed=true;
      final List<Entity> parts=new ArrayList<>();
      final Recorder recorder=new Recorder();
      final Map<UUID,Location> previous=new HashMap<>();
      ItemDisplay head;
      MapView map;
      Monitor renderer;
      Lens lens;
      Lens.Frame last;
      long refresh;
      int range;
      Device(UUID id,UUID owner,UUID world,int x,int y,int z,BlockFace face,boolean camera){
         this.id=id;this.owner=owner;this.world=world;this.x=x;this.y=y;this.z=z;this.face=face;this.camera=camera;
      }
      String label(){return (camera?"CAM ":"PC ")+id.toString().substring(0,4).toUpperCase(Locale.ROOT);}
      String coordinates(){return x+"  "+y+"  "+z;}
      float yaw(){return switch(face){case NORTH->180;case EAST->-90;case WEST->90;default->0;};}
      Location center(World w){return new Location(w,x+.5,y+.5,z+.5,yaw(),0);}
      boolean loaded(World w){
         return w!=null && w.isChunkLoaded(x>>4,z>>4) && w.isChunkLoaded((x-face.getModX())>>4,(z-face.getModZ())>>4);
      }
      boolean linked(Device other){return !camera && other.camera && world.equals(other.world) && owner.equals(other.owner);}
      boolean occupies(Block b){
         return b.getWorld().getUID().equals(world) && b.getY()==y && (b.getX()==x && b.getZ()==z ||
            b.getX()==x-face.getModX() && b.getZ()==z-face.getModZ());
      }
      void store(ConfigurationSection s){
         s.set("owner",owner.toString());s.set("world",world.toString());
         s.set("x",x);s.set("y",y);s.set("z",z);s.set("face",face.name());s.set("camera",camera);
         s.set("pan",pan);s.set("tilt",tilt);s.set("armed",armed);s.set("map",mapId);
      }
      static Device read(UUID id,ConfigurationSection s){
         var face=BlockFace.valueOf(s.getString("face"));
         if(Math.abs(face.getModX())+Math.abs(face.getModZ())!=1 || face.getModY()!=0)throw new IllegalArgumentException("Invalid wall");
         var d=new Device(id,UUID.fromString(s.getString("owner")),UUID.fromString(s.getString("world")),
            s.getInt("x"),s.getInt("y"),s.getInt("z"),face,s.getBoolean("camera"));
         d.pan=Math.clamp(s.getInt("pan"),-75,75);d.tilt=Math.clamp(s.getInt("tilt"),-15,60);
         d.armed=s.getBoolean("armed",true);d.mapId=s.getInt("map",-1);
         return d;
      }
   }
   public void load()throws Exception{
      if(Files.notExists(file))return;
      var yaml=new YamlConfiguration();yaml.load(file.toFile());
      for(String id:yaml.getKeys(false)){
         var d=Device.read(UUID.fromString(id),yaml.getConfigurationSection(id));
         devices.put(d.id,d);
      }
   }
   private void save(){
      var yaml=new YamlConfiguration();
      for(var d:devices.values())d.store(yaml.createSection(d.id.toString()));
      try{AtomicFiles.write(file,yaml.saveToString());}
      catch(IOException e){throw new IllegalStateException("Could not save security devices",e);}
   }
   public void shutdown(){
      theater.shutdown();
      sessions.clear();
      for(var d:devices.values())clear(d);
      archive.close();
   }
   private void clear(Device d){
      if(d.camera)archive.save(d.recorder.finish(d.id),setting("clips-per-camera"));
      d.last=null;d.lens=null;d.head=null;d.previous.clear();
      for(var entity:d.parts){targets.remove(entity.getUniqueId());entity.remove();}
      d.parts.clear();
      if(d.renderer!=null)d.map.removeRenderer(d.renderer);
      d.renderer=null;d.map=null;
   }
   @EventHandler public void unload(EntitiesUnloadEvent e){
      for(var entity:e.getEntities()){
         var d=targets.get(entity.getUniqueId());
         if(d!=null)clear(d);
      }
   }
   private <T extends Entity> T track(Device d,T part){
      if(!part.isValid())throw new IllegalArgumentException("Device placement was blocked here.");
      d.parts.add(part);targets.put(part.getUniqueId(),d);
      return part;
   }
   private ItemDisplay model(Device d,Location at,String name){
      return track(d,at.getWorld().spawn(at,ItemDisplay.class,v->{
         v.setPersistent(false);v.setInvulnerable(true);v.setGravity(false);
         v.setItemStack(Gear.model(new ItemStack(Material.PAPER),name));
         v.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
         v.setViewRange(1.25f);v.setTeleportDuration(5);
      }));
   }
   private void spawn(Device d,World w){
      Location center=d.center(w);
      if(!center.getBlock().getType().isAir() || !center.getBlock().getRelative(d.face.getOppositeFace()).getType().isSolid())
         throw new IllegalArgumentException("Use an empty space against a solid wall.");
      if(d.camera){
         model(d,center,"camera_base");
         center.setYaw(d.yaw()+d.pan);center.setPitch(d.tilt);
         d.head=model(d,center,"camera");
         track(d,w.spawn(center.clone().subtract(0,.27,0),Interaction.class,v->{
            v.setGravity(false);v.setPersistent(false);v.setInteractionWidth(.78f);v.setInteractionHeight(.65f);v.setResponsive(true);
         }));
      }else{
         model(d,center,"computer_shell");
         d.map=d.mapId<0?null:Bukkit.getMap(d.mapId);
         if(d.map==null){d.map=Bukkit.createMap(w);d.mapId=d.map.getId();if(devices.containsKey(d.id))save();}
         d.map.setLocked(true);d.map.setTrackingPosition(false);
         for(var r:List.copyOf(d.map.getRenderers()))d.map.removeRenderer(r);
         d.renderer=new Monitor(d);d.map.addRenderer(d.renderer);
         var stack=new ItemStack(Material.FILLED_MAP);
         var meta=(MapMeta)stack.getItemMeta();meta.setMapView(d.map);stack.setItemMeta(meta);
         var frame=track(d,w.spawn(center,GlowItemFrame.class,f->{
            f.setFacingDirection(d.face,true);f.setPersistent(false);f.setFixed(true);f.setInvulnerable(true);
            f.setVisible(false);f.setItemDropChance(0);
         }));
         if(frame.getFacing()!=d.face)throw new IllegalArgumentException("Choose a clear wall for the screen.");
         frame.setItem(stack,false);frame.setRotation(Rotation.NONE);
      }
   }
   @EventHandler(priority=EventPriority.LOW,ignoreCancelled=true)
   public void place(PlayerInteractEvent e){
      if(e.getAction()!=Action.RIGHT_CLICK_BLOCK || e.getClickedBlock()==null)return;
      String kind=Gear.kind(e.getItem());
      boolean camera=kind.equals("camera");
      if(!camera && !kind.equals("computer"))return;
      e.setCancelled(true);
      var p=e.getPlayer();var w=p.getWorld();
      if(e.getHand()!=EquipmentSlot.HAND || !enabled() || !plugin.active(w) || p.getGameMode()==GameMode.SPECTATOR)return;
      var face=e.getBlockFace();
      var spot=e.getClickedBlock().getRelative(face);
      if(face.getModY()!=0 || !e.getClickedBlock().getType().isSolid() || !spot.getType().isAir()){
         plugin.tell(p,"&7Right-click a vertical wall with clear space in front.");return;
      }
      if(!plugin.plots().allowed(p,spot.getLocation()) || !plugin.plots().allowed(p,e.getClickedBlock().getLocation())){
         plugin.tell(p,"&7Choose a wall within your property.");return;
      }
      if(devices.values().stream().filter(d->d.camera==camera && d.owner.equals(p.getUniqueId())).count()>=setting(camera?"cameras-per-owner":"computers-per-owner")){
         plugin.tell(p,"&7You have reached the device limit.");return;
      }
      var d=new Device(UUID.randomUUID(),p.getUniqueId(),w.getUID(),spot.getX(),spot.getY(),spot.getZ(),face,camera);
      if(devices.values().stream().anyMatch(a->a.occupies(spot)) ||
         !w.getNearbyEntities(d.center(w),.49,.49,.49,v->v instanceof Hanging || v instanceof Interaction).isEmpty()){
         plugin.tell(p,"&7That space is occupied.");return;
      }
      try{
         spawn(d,w);
         var hand=p.getInventory().getItemInMainHand();
         if(hand.getAmount()!=1 || !kind.equals(Gear.kind(hand)))throw new IllegalArgumentException("Select one device first.");
         devices.put(d.id,d);save();
      }catch(RuntimeException ex){
         devices.remove(d.id);clear(d);
         if(ex instanceof IllegalArgumentException)plugin.tell(p,"&7"+ex.getMessage());else plugin.report(p,ex);
         return;
      }
      p.getInventory().setItemInMainHand(null);
      plugin.tell(p,"&a"+d.label()+" online. &f"+(camera?"Click to aim. Motion recording is on.":"Click to browse your cameras in this city."));
   }
   @EventHandler public void damage(EntityDamageEvent e){if(targets.containsKey(e.getEntity().getUniqueId()))e.setCancelled(true);}
   @EventHandler public void hang(HangingBreakEvent e){if(targets.containsKey(e.getEntity().getUniqueId()))e.setCancelled(true);}
   @EventHandler(ignoreCancelled=true) public void block(BlockPlaceEvent e){
      if(devices.values().stream().anyMatch(d->d.occupies(e.getBlockPlaced())))e.setCancelled(true);
   }
   @EventHandler(ignoreCancelled=true) public void support(BlockBreakEvent e){
      if(devices.values().stream().anyMatch(d->d.occupies(e.getBlock()))){
         e.setCancelled(true);plugin.tell(e.getPlayer(),"&7Pack the security device first.");
      }
   }
   private boolean movable(List<Block> blocks,BlockFace f){
      for(var b:blocks)for(var d:devices.values())if(d.occupies(b)||d.occupies(b.getRelative(f)))return false;
      return true;
   }
   @EventHandler public void piston(BlockPistonExtendEvent e){if(!movable(e.getBlocks(),e.getDirection()))e.setCancelled(true);}
   @EventHandler public void retract(BlockPistonRetractEvent e){if(!movable(e.getBlocks(),e.getDirection()))e.setCancelled(true);}

   private static final class Session {
      final Device pc,camera;
      final Clip clip;
      int frame;
      boolean paused;
      byte[] screen;
      Session(Device pc,Device camera,Clip clip){this.pc=pc;this.camera=camera;this.clip=clip;}
   }
   private boolean nearby(Player p,Device d){
      return enabled() && devices.get(d.id)==d && p.isOnline() && !p.isDead() && p.getGameMode()!=GameMode.SPECTATOR
         && p.getWorld().getUID().equals(d.world) && plugin.active(p.getWorld()) && !d.parts.isEmpty()
         && p.getLocation().distanceSquared(d.center(p.getWorld()))<=36;
   }
   private void require(Player p,Device d){
      if(!nearby(p,d) || !d.owner.equals(p.getUniqueId()))throw new IllegalArgumentException("Only the owner can use a nearby device.");
   }
   private void require(Player p,Device pc,Device camera){
      require(p,pc);
      if(!pc.linked(camera) || devices.get(camera.id)!=camera)throw new IllegalArgumentException("Camera disconnected.");
   }
   private final class Monitor extends MapRenderer {
      final Device pc;
      final byte[] idle=new byte[16384];
      final Map<UUID,byte[]> shown=new WeakHashMap<>();
      Monitor(Device pc){
         super(true);this.pc=pc;
         Lens.rect(idle,0,0,128,128,0x101b2c);
         for(int i=0;i<128;i+=8){Lens.rect(idle,i,0,1,128,0x192a3c);Lens.rect(idle,0,i,128,1,0x192a3c);}
         Lens.rect(idle,0,0,128,15,0x123f50);
         Lens.text(idle,6,4,"SENTINEL",0x6fffe0);
         Lens.text(idle,87,4,"LOCK",0xffffff);
         Lens.rect(idle,55,34,18,19,0x57caba);Lens.rect(idle,59,38,10,12,0x101b2c);
         Lens.rect(idle,50,45,28,21,0x6fffe0);Lens.rect(idle,62,52,4,8,0x14324c);
         Lens.text(idle,40,77,pc.label(),0xffffff);
         Lens.rect(idle,0,108,128,20,0x123f50);Lens.text(idle,19,114,"PRIVATE ACCESS",0x6fffe0);
      }
      @Override public void render(MapView map,MapCanvas canvas,Player p){
         var s=sessions.get(p.getUniqueId());
         byte[] data=s!=null && s.pc==pc && s.screen!=null && pc.owner.equals(p.getUniqueId()) && nearby(p,pc)?s.screen:idle;
         byte[] old=shown.put(p.getUniqueId(),data);
         if(old==data)return;
         for(int i=0;i<data.length;i++)if(old==null || old[i]!=data[i])canvas.setPixel(i%128,i/128,data[i]);
      }
   }
   private static int tint(ItemStack stack,int fallback){
      if(stack==null || stack.getType()==Material.AIR)return fallback;
      if(stack.getItemMeta() instanceof LeatherArmorMeta leather)return leather.getColor().asRGB();
      String n=stack.getType().name();
      return n.startsWith("DIAMOND")?0x4ddace:n.startsWith("GOLDEN")?0xf9bd29:n.startsWith("NETHERITE")?0x473944:0xc2cccf;
   }
   private static int sample(World w,int x,int y,int z,Device d,Map<Integer,String> snapshot){
      if(y<w.getMinHeight() || y>=w.getMaxHeight() || !w.isChunkLoaded(x>>4,z>>4))return -1;
      var block=w.getBlockAt(x,y,z);
      var m=block.getType();
      if(snapshot!=null)snapshot.put(Scene.key(x-d.x,y-d.y,z-d.z),m.isAir()?"minecraft:air":block.getBlockData().getAsString());
      if(m.isAir() || m==Material.GLASS || m==Material.GLASS_PANE || m==Material.LIGHT || m==Material.BARRIER)return -1;
      int rgb=block.getBlockData().getMapColor().asRGB();
      return rgb==0?(m.isOccluding()?0x343646:-1):rgb;
   }
   private void capture(Device d,World w){
      var at=Scene.eye(d,w,d.yaw()+d.pan,d.tilt);
      int range=setting("range");
      boolean live=sessions.values().stream().anyMatch(s->s.camera==d && s.clip==null);
      if(!d.armed && !live){d.last=null;d.refresh=0;return;}
      if(d.lens==null || d.range!=range){
         d.range=range;
         d.lens=new Lens(at.getX(),at.getY(),at.getZ(),at.getYaw(),at.getPitch(),range);
         d.refresh=0;
      }
      var players=new ArrayList<Lens.Person>();
      var actors=new ArrayList<Scene.Actor>();
      var seen=new HashSet<UUID>();
      var owner=Bukkit.getPlayer(d.owner);
      for(Player p:w.getPlayers()){
         if(p.isDead() || p.getGameMode()==GameMode.SPECTATOR || p.isInvisible() || (owner!=null && !owner.canSee(p) && !theater.masked(owner,p)))continue;
         var a=p.getLocation();
         if(!d.lens.inView(a.getX(),a.getY()+.9,a.getZ()))continue;
         var eye=a.toVector().add(new org.bukkit.util.Vector(0,p.getHeight()*.7,0)).subtract(at.toVector());
         if(eye.lengthSquared()>.01 && w.rayTraceBlocks(at,eye.clone().normalize(),eye.length(),FluidCollisionMode.NEVER,true)!=null)continue;
         seen.add(p.getUniqueId());
         var old=d.previous.put(p.getUniqueId(),a);
         double stride=old!=null && old.distanceSquared(a)>.002?Math.sin(tick*1.52):0;
         int key=p.getUniqueId().hashCode();
         int coat=0x304060|(key&0x8f9f9f);
         var inv=p.getInventory();
         players.add(new Lens.Person(p.getName(),a.getX(),a.getY(),a.getZ(),a.getYaw(),Math.max(1.46,p.getHeight()),stride,
            tint(inv.getHelmet(),0x4e301e),tint(inv.getChestplate(),coat),tint(inv.getLeggings(),0x263e70),tint(inv.getBoots(),0x22232c)));
         var person=players.getLast();
         actors.add(new Scene.Actor(p.getUniqueId(),p.getName(),a.getX()-d.x,a.getY()-d.y,a.getZ()-d.z,
               a.getYaw(),a.getPitch(),(float)stride,person.coat(),person.legs(),person.boots()));
      }
      d.previous.keySet().retainAll(seen);
      if(players.isEmpty() && !d.recorder.active() && !live){
         d.last=null;d.refresh=0;return;
      }
      Scene initial=null;
      boolean starting=d.armed && !d.recorder.active() && !players.isEmpty();
      if(tick>=d.refresh || starting){
         long time=w.getTime();
         Map<Integer,String> snapshot=starting?new HashMap<>():null;
         d.lens.expose((x,y,z)->sample(w,x,y,z,d,snapshot),time>13000 && time<23000?0x26304a:0x8ec9ea);
         if(starting)initial=new Scene(at.getYaw(),at.getPitch(),time,w.hasStorm(),snapshot);
         d.refresh=tick+10;
      }
      d.last=d.lens.photograph(players);
      if(d.armed){
         // Physical ray tests above respect partial blocks. The pixel preview may miss a player behind a slab.
         var recording=new Lens.Frame(d.last.pixels(),actors.stream().map(Scene.Actor::name).toList());
         archive.save(d.recorder.sample(d.id,System.currentTimeMillis(),recording,setting("clip-seconds"),initial,actors),setting("clips-per-camera"));
      }
   }
   public void tick(){
      theater.tick(d->enabled() && devices.get(d.id)==d && plugin.active(Bukkit.getWorld(d.world)));
      serverTick++;
      tick=serverTick/4;
      for(Device d:devices.values()){
         // Distribute loaded camera work over four ticks, preserving five frames/s.
         if((d.id.hashCode()&3)!=(serverTick&3))continue;
         var w=Bukkit.getWorld(d.world);
         if(!enabled() || !d.loaded(w) || !plugin.active(w)){
            if(!d.parts.isEmpty())clear(d);
            continue;
         }
         try{
            if(d.parts.stream().anyMatch(entity->!entity.isValid()))clear(d);
            if(d.parts.isEmpty()){
               if(tick<d.refresh)continue;
               spawn(d,w);
            }
            if(d.camera)capture(d,w);
         }catch(RuntimeException failure){
            clear(d);d.refresh=tick+50;
            plugin.getLogger().warning(d.label()+" unavailable • "+failure.getMessage());
         }
      }
      if((serverTick&3)!=3)return;
      for(var id:List.copyOf(sessions.keySet())){
         var s=sessions.get(id);var p=Bukkit.getPlayer(id);
         if(p==null || !nearby(p,s.pc) || devices.get(s.camera.id)!=s.camera || !s.pc.linked(s.camera)){
            stop(id);continue;
         }
         display(p,s);
      }
   }
   private void display(Player p,Session s){
      boolean live=s.clip==null;
      var d=s.camera;
      long now=System.currentTimeMillis();
      if(live){
         if(d.last==null){
            s.screen=new byte[16384];Lens.rect(s.screen,0,0,128,128,0x142232);
            Lens.text(s.screen,25,60,"NO SIGNAL",0xf4c562);
         }else s.screen=d.last.pixels().clone();
      }else{
         now=s.clip.entry().start()+s.frame*200L;
         s.screen=s.clip.frames().get(s.frame).clone();
      }
      var img=s.screen;
      Lens.rect(img,0,0,128,11,0x101b2c);Lens.rect(img,0,116,128,12,0x101b2c);
      Lens.text(img,3,2,d.label(),0xffffff);
      Lens.text(img,76,2,TIME.format(Instant.ofEpochMilli(now).atZone(zone())),0xffffff);
      Lens.rect(img,3,119,5,5,live?0xff443d:0x44f1c6);
      Lens.text(img,11,118,live?"LIVE":s.paused?"PAUSE":"PLAY",0xffffff);
      if(!live){
         int end=s.clip.frames().size()-1;
         Lens.rect(img,49,121,75,2,0x334a60);Lens.rect(img,49,121,75*(s.frame+1)/(end+1),2,0x44f1c6);
         if(s.frame==end)s.paused=true;else if(!s.paused)s.frame++;
      }else Lens.text(img,62,118,d.armed?"MOTION ON":"REC OFF",0x78dfd9);
      p.sendMap(s.pc.map);
   }
   private void stop(UUID id){
      var s=sessions.remove(id);
      var p=Bukkit.getPlayer(id);
      if(s!=null && p!=null && s.pc.map!=null && s.pc.renderer!=null)p.sendMap(s.pc.map);
   }
   @EventHandler public void quit(PlayerQuitEvent e){
      var id=e.getPlayer().getUniqueId();sessions.remove(id);used.remove(id);
   }

   @EventHandler(priority=EventPriority.LOWEST,ignoreCancelled=true)
   public void clickAt(PlayerInteractAtEntityEvent e){click(e);}
   @EventHandler(priority=EventPriority.LOWEST,ignoreCancelled=true)
   public void click(PlayerInteractEntityEvent e){
      var d=targets.get(e.getRightClicked().getUniqueId());
      if(d==null)return;
      e.setCancelled(true);
      var p=e.getPlayer();
      if(e.getHand()!=EquipmentSlot.HAND || Objects.equals(used.put(p.getUniqueId(),tick),tick) || !nearby(p,d))return;
      if(!d.owner.equals(p.getUniqueId())){
         if(p.hasPermission("minetopia.staff"))confirmPack(p,d);else plugin.tell(p,"&7This device is private.");
         return;
      }
      if(d.camera)aim(p,d);
      else{
         var session=sessions.get(p.getUniqueId());
         if(session!=null && session.pc==d)controls(p,session);
         else select(p,d);
      }
   }
   private Menus.Screen page(Player p,Device d,String title){
      var s=ui.screen(p,54,"&8Sentinel  /  &3"+title,null);
      for(int i:new int[]{0,1,7,8,45,46,52,53})s.getInventory().setItem(i,Style.item(Material.CYAN_STAINED_GLASS_PANE," "));
      s.live=()->{if(!nearby(p,d))p.closeInventory();};
      return s;
   }
   private void button(Menus.Screen s,int slot,Material icon,String label,String hint,Runnable action){
      ui.button(s,slot,Style.item(icon,label,"&7"+hint),c->action.run());
   }
   private void select(Player p,Device pc){
      require(p,pc);stop(p.getUniqueId());
      var s=page(p,pc,pc.label());
      var linked=devices.values().stream().filter(pc::linked).toList();
      s.getInventory().setItem(4,Style.item(Material.ENDER_EYE,"&b&lCamera network","&f"+linked.size()+" &7linked • Select a feed"));
      int slot=9;
      for(var d:linked){
         var icon=Gear.model(Style.item(Material.PAPER,"&f&l"+d.label(),"&7Wall  &f"+d.coordinates(),
            d.parts.isEmpty()?"&8Offline  •  Archive available":d.armed?"&aOnline  •  Motion recording":"&eOnline  •  Recording off",
            "","&bOpen camera"),"camera");
         ui.button(s,slot++,icon,c->library(p,pc,d));
      }
      if(linked.isEmpty())s.getInventory().setItem(22,Style.item(Material.STRING,"&7No linked cameras","&fMount a camera in this city.","&7Your devices link automatically."));
      button(s,49,Material.CHEST,"&ePack computer","Keeps all camera archives",()->confirmPack(p,pc));
      ui.show(p,s);
   }
   private void library(Player p,Device pc,Device camera){
      require(p,pc,camera);stop(p.getUniqueId());
      var s=page(p,pc,camera.label());
      ui.button(s,3,Style.item(Material.ENDER_EYE,"&aLive view","&fClick • Full screen","&7Right-click • Computer monitor"),click->{
         require(p,pc,camera);
         if(click.isRightClick() && camera.parts.isEmpty())throw new IllegalArgumentException("Camera unloaded. Left-click for full screen.");
         play(p,pc,camera,null,click.isRightClick());
      });
      button(s,5,Material.CLOCK,"&bRefresh clips","Latest motion first",()->library(p,pc,camera));
      int slot=9;
      for(var e:archive.list(camera.id)){
         if(slot>=36)break;
         ui.button(s,slot++,Style.item(Material.FILLED_MAP,"&f"+DATE.format(Instant.ofEpochMilli(e.start()).atZone(zone())),
            "&b"+String.format(Locale.ROOT,"%.1f s",e.length()/(double)FPS),"&7"+e.names(),"",e.spatial()?"&fClick • Full screen":"&fLegacy clip • Computer monitor",
            e.spatial()?"&7Right-click • Computer monitor":"&7Recorded before 3D playback"),click->{
            require(p,pc,camera);
            Clip clip;
            try{clip=archive.read(e);}
            catch(Exception ex){throw new IllegalArgumentException("Clip expired or unreadable. Refresh the archive.");}
            play(p,pc,camera,clip,click.isRightClick());
         });
      }
      if(slot==9)s.getInventory().setItem(22,Style.item(Material.PAPER,"&7No saved motion yet","&7Clips close two seconds after the last sighting."));
      if(camera.recorder.active())ui.button(s,40,Style.item(Material.REDSTONE,"&cReplay current recording","&fClick • Full screen","&7Right-click • Computer monitor"),click->{
         require(p,pc,camera);
         var clip=camera.recorder.snapshot(camera.id);
         if(clip==null)library(p,pc,camera);else play(p,pc,camera,clip,click.isRightClick());
      });
      button(s,45,Material.ARROW,"&fCameras","Return to the network",()->select(p,pc));
      ui.show(p,s);
   }
   private void play(Player p,Device pc,Device camera,Clip clip,boolean monitor){
      require(p,pc,camera);
      if(monitor || clip!=null && clip.scene()==null){watch(p,new Session(pc,camera,clip));return;}
      stop(p.getUniqueId());
      theater.start(p,pc,camera,clip,zone());
   }
   private void watch(Player p,Session s){
      require(p,s.pc,s.camera);
      p.closeInventory();sessions.put(p.getUniqueId(),s);
      plugin.tell(p,"&b"+s.camera.label()+" &7• Watch the screen. Right-click for controls.");
      p.playSound(p.getLocation(),Sound.UI_BUTTON_CLICK,.25f,1.3f);
      display(p,s);
   }
   private void controls(Player p,Session s){
      require(p,s.pc,s.camera);
      var menu=page(p,s.pc,s.camera.label()+"  /  Playback");
      if(s.clip!=null){
         boolean wasPaused=s.paused;
         s.paused=true;
         button(menu,20,Material.ARROW,"&b−5 seconds","Jump back",()->{s.frame=Math.max(0,s.frame-25);s.paused=false;watch(p,s);});
         button(menu,22,wasPaused?Material.LIME_DYE:Material.ORANGE_DYE,wasPaused?"&aResume":"&ePause","Return to the screen",()->{s.paused=!wasPaused;watch(p,s);});
         button(menu,24,Material.SPECTRAL_ARROW,"&b+5 seconds","Skip ahead",()->{s.frame=Math.min(s.frame+25,s.clip.frames().size()-1);s.paused=false;watch(p,s);});
         button(menu,31,Material.CLOCK,"&fReplay","Start from the beginning",()->{s.frame=0;s.paused=false;watch(p,s);});
      }else button(menu,22,Material.ENDER_EYE,"&aLive view","Return to the monitor",p::closeInventory);
      button(menu,45,Material.BOOK,"&bRecordings","Select a clip",()->library(p,s.pc,s.camera));
      button(menu,49,Material.BARRIER,"&cStop","Lock the screen",()->{stop(p.getUniqueId());p.closeInventory();});
      button(menu,53,Material.COMPASS,"&bCameras","Choose another feed",()->select(p,s.pc));
      ui.show(p,menu);
   }
   private void aim(Player p,Device d){
      require(p,d);
      var s=page(p,d,d.label()+"  /  Setup");
      s.getInventory().setItem(4,Style.item(Material.COMPASS,"&b"+d.face+" &7• &f"+d.coordinates(),
         "&7Pan  &f"+d.pan+"°    &7Tilt  &f"+d.tilt+"°","&7Linked to your computers in this city"));
      button(s,20,Material.ARROW,"&fTurn left","15 degrees",()->adjust(p,d,-15,0,false));
      button(s,24,Material.SPECTRAL_ARROW,"&fTurn right","15 degrees",()->adjust(p,d,15,0,false));
      button(s,13,Material.FEATHER,"&fTilt up","15 degrees",()->adjust(p,d,0,-15,false));
      button(s,31,Material.ANVIL,"&fTilt down","15 degrees",()->adjust(p,d,0,15,false));
      button(s,22,Material.TARGET,"&bCenter","Restore the original angle",()->adjust(p,d,-d.pan,15-d.tilt,false));
      button(s,39,d.armed?Material.REDSTONE_TORCH:Material.LEVER,d.armed?"&aMotion recording on":"&eMotion recording off","Click to toggle",()->adjust(p,d,0,0,true));
      button(s,41,Material.CHEST,"&ePack camera","Removes recordings after confirmation",()->confirmPack(p,d));
      ui.show(p,s);
   }
   private void adjust(Player p,Device d,int pan,int tilt,boolean toggle){
      require(p,d);
      int before=d.pan,angle=d.tilt;boolean armed=d.armed;
      d.pan=Math.clamp(before+pan,-75,75);d.tilt=Math.clamp(angle+tilt,-15,60);
      if(toggle)d.armed=!armed;
      try{save();}catch(RuntimeException e){d.pan=before;d.tilt=angle;d.armed=armed;throw e;}
      archive.save(d.recorder.finish(d.id),setting("clips-per-camera"));
      d.lens=null;d.last=null;
      var at=d.center(p.getWorld());at.setYaw(d.yaw()+d.pan);at.setPitch(d.tilt);
      d.head.teleport(at);
      aim(p,d);
   }
   private void confirmPack(Player p,Device d){
      var menu=page(p,d,"Remove "+d.label()+"?");
      button(menu,20,Material.RED_CONCRETE,d.camera?"&cPack and erase clips":"&cPack computer",d.camera?"All footage will be deleted permanently.":"Your camera footage stays saved.",()->{
         if(!nearby(p,d) || !(p.getUniqueId().equals(d.owner)||p.hasPermission("minetopia.staff")))return;
         int slot=p.getInventory().firstEmpty();
         if(slot<0)throw new IllegalArgumentException("Free an inventory slot first.");
         var stack=item(d.camera);
         devices.remove(d.id);
         try{save();}catch(RuntimeException ex){devices.put(d.id,d);throw ex;}
         for(var id:List.copyOf(sessions.keySet())){
            var s=sessions.get(id);
            if(s.pc==d || s.camera==d)stop(id);
         }
         d.recorder.finish(d.id);clear(d);
         p.getInventory().setItem(slot,stack);p.closeInventory();
         if(d.camera)archive.erase(d.id);
      });
      button(menu,24,Material.LIME_CONCRETE,"&aCancel","Keep the device in place",p::closeInventory);
      ui.show(p,menu);
   }
}
