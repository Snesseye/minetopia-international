package nl.minetopia.ui;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Predicate;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.*;
import nl.minetopia.MinetopiaPlugin;
import org.bukkit.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.boss.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.EulerAngle;
import static nl.minetopia.ui.Style.color;

/** Private, fixed-camera sessions. Only the viewer receives replicas and block overrides. */
final class Theater implements Listener {
   private static final DateTimeFormatter STAMP=DateTimeFormatter.ofPattern("dd-MM-yyyy  HH:mm:ss");
   private static final int STEP=20/Footage.FPS;
   private final MinetopiaPlugin plugin;
   private final NamespacedKey ticket;
   private final Map<UUID,View> views=new HashMap<>();
   Theater(MinetopiaPlugin plugin){
      this.plugin=plugin;
      ticket=new NamespacedKey(plugin,"camera-return");
      Bukkit.getPluginManager().registerEvents(this,plugin);
   }
   boolean viewing(Player p){return views.containsKey(p.getUniqueId());}
   boolean masked(Player owner,Player subject){
      var view=views.get(owner.getUniqueId());
      return view!=null && view.hidden.contains(subject);
   }
   // The return ticket travels with the player's saved game mode and location, even across a crash.
   record Return(UUID world,double x,double y,double z,float yaw,float pitch,GameMode mode,boolean allow,boolean flying,float fall){
      static Return capture(Player p){
         var at=p.getLocation();
         return new Return(at.getWorld().getUID(),at.getX(),at.getY(),at.getZ(),at.getYaw(),at.getPitch(),
               p.getGameMode(),p.getAllowFlight(),p.isFlying(),p.getFallDistance());
      }
      String encode(){
         return world+" "+x+" "+y+" "+z+" "+yaw+" "+pitch+" "+mode+" "+allow+" "+flying+" "+fall;
      }
      static Return decode(String value){
         var f=value.split(" ");
         return new Return(UUID.fromString(f[0]),Double.parseDouble(f[1]),Double.parseDouble(f[2]),Double.parseDouble(f[3]),
            Float.parseFloat(f[4]),Float.parseFloat(f[5]),GameMode.valueOf(f[6]),Boolean.parseBoolean(f[7]),Boolean.parseBoolean(f[8]),Float.parseFloat(f[9]));
      }
   }
   void recover(Player p){
      var data=p.getPersistentDataContainer();
      String value=data.get(ticket,PersistentDataType.STRING);
      if(value==null)return;
      var origin=Return.decode(value);
      if(p.getGameMode()==GameMode.SPECTATOR && p.getSpectatorTarget()!=null)p.setSpectatorTarget(null);
      var world=Bukkit.getWorld(origin.world);
      if(world==null)throw new IllegalStateException("Camera return world is unavailable");
      var dest=new Location(world,origin.x,origin.y,origin.z,origin.yaw,origin.pitch);
      if(!p.teleport(dest,PlayerTeleportEvent.TeleportCause.PLUGIN) || p.getWorld()!=world || p.getLocation().distanceSquared(dest)>.1)
         throw new IllegalStateException("Camera return was blocked");
      if(p.getGameMode()!=origin.mode)p.setGameMode(origin.mode);
      if(p.getGameMode()!=origin.mode)throw new IllegalStateException("Could not restore the original game mode");
      p.setAllowFlight(origin.allow);p.setFlying(origin.allow && origin.flying);p.setFallDistance(origin.fall);
      data.remove(ticket);
      p.saveData();
   }
   static final class Cursor {
      final int length;
      int tick;
      boolean paused;
      Cursor(int frames){length=frames*STEP;}
      int frame(){return tick/STEP;}
      double fraction(){return (tick%STEP)/(double)STEP;}
      void advance(){
         if(paused)return;
         if(tick+1>=length)paused=true;
         else tick++;
      }
      void control(String code){
         switch(code){
            case "pause"->paused=true;
            case "play"->{if(tick==length-1)tick=0;paused=false;}
            case "back","forward"->tick=Math.clamp(tick+(code.equals("back")?-100:100),0,length-1);
            case "restart"->{tick=0;paused=false;}
            default->throw new IllegalArgumentException("Use /cctv pause, play, back, forward, restart or exit.");
         }
      }
   }
   private static final class View {
      final Security.Device pc,cam;
      final Player viewer;
      final Footage.Clip clip;
      final Cursor cursor;
      final Location eye;
      final ZoneId zone;
      final Set<Entity> hidden=new HashSet<>();
      final Map<UUID,Figure> figures=new HashMap<>();
      final Map<Location,BlockData> overrides=new LinkedHashMap<>();
      final BossBar bar;
      final long originalTime;
      final boolean relative;
      final WeatherType weather;
      ItemDisplay mount;
      int age,still,rendered=-1;
      boolean attaching;
      View(Player viewer,Security.Device pc,Security.Device cam,Footage.Clip clip,ZoneId zone){
         this.viewer=viewer;this.pc=pc;this.cam=cam;this.clip=clip;this.zone=zone;
         originalTime=viewer.getPlayerTimeOffset();relative=viewer.isPlayerTimeRelative();weather=viewer.getPlayerWeather();
         var scene=clip==null?null:clip.scene();
         eye=Scene.eye(cam,viewer.getWorld(),scene==null?cam.yaw()+cam.pan:scene.yaw(),scene==null?cam.tilt:scene.pitch());
         cursor=clip==null?null:new Cursor(clip.motion().size());
         bar=Bukkit.createBossBar(color("&b"+cam.label()+"  &8/  &fConnecting…"),BarColor.BLUE,BarStyle.SOLID);
      }
   }
   void start(Player p,Security.Device pc,Security.Device cam,Footage.Clip clip,ZoneId zone){
      if(viewing(p) || p.isInsideVehicle() || p.isSleeping() || p.isGliding() || plugin.cuffs().held(p)
         || p.getGameMode()==GameMode.SPECTATOR || p.isDead() || p.isSneaking() || p.isFlying() && p.getGameMode()!=GameMode.CREATIVE)
         throw new IllegalArgumentException("Stand up at the computer before entering full screen.");
      if(!pc.linked(cam) || !pc.owner.equals(p.getUniqueId()) || !cam.world.equals(p.getWorld().getUID())
         || clip!=null && (!clip.entry().camera().equals(cam.id) || clip.scene()==null || clip.motion().isEmpty()))
         throw new IllegalArgumentException("This feed is unavailable.");
      var v=new View(p,pc,cam,clip,zone);
      p.closeInventory();
      var data=p.getPersistentDataContainer();
      if(data.has(ticket))throw new IllegalArgumentException("Reconnect to finish camera recovery.");
      data.set(ticket,PersistentDataType.STRING,Return.capture(p).encode());
      views.put(p.getUniqueId(),v);
      try{
         v.attaching=true;
         p.setGameMode(GameMode.SPECTATOR);
         if(p.getGameMode()!=GameMode.SPECTATOR || !p.teleport(v.eye,PlayerTeleportEvent.TeleportCause.PLUGIN)
            || p.getWorld()!=v.eye.getWorld() || p.getLocation().distanceSquared(v.eye)>.1)
            throw new IllegalStateException("Camera teleport was blocked");
         v.mount=p.getWorld().spawn(v.eye,ItemDisplay.class,a->{
            a.setVisibleByDefault(false);a.setGravity(false);a.setPersistent(false);a.setInvulnerable(true);
         });
         v.mount.setRotation(v.eye.getYaw(),v.eye.getPitch());
         p.showEntity(plugin,v.mount);
         if(clip!=null){
            p.setPlayerTime(clip.scene().time(),false);
            p.setPlayerWeather(clip.scene().rain()?WeatherType.DOWNFALL:WeatherType.CLEAR);
         }
         hidePresent(v);
         v.bar.addPlayer(p);
         actions(v);
      }catch(RuntimeException ex){
         finish(v);
         throw new IllegalArgumentException("Full screen unavailable here. Right-click for monitor playback.",ex);
      }finally{v.attaching=false;}
   }
   private void actions(View v){
      var line=new TextComponent(color("&3Sentinel  "));
      if(v.clip!=null){
         link(line,"&b[−5s]","back");link(line,"&f[Pause]","pause");link(line,"&a[Play]","play");
         link(line,"&b[+5s]","forward");link(line,"&e[Restart]","restart");
      }
      link(line,"&c[Exit]","exit");
      v.viewer.spigot().sendMessage(line);
   }
   private static void link(TextComponent line,String label,String code){
      var part=new TextComponent(color(label+" "));
      part.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/minetopia:cctv "+code));
      line.addExtra(part);
   }
   void command(Player p,String[] args){
      var v=views.get(p.getUniqueId());
      if(v==null)throw new IllegalArgumentException("Open a camera on your access computer first.");
      if(args.length!=1){actions(v);return;}
      var cmd=args[0].toLowerCase(Locale.ROOT);
      if(cmd.equals("exit")){finish(v);return;}
      if(v.cursor==null){actions(v);return;}
      v.cursor.control(cmd);v.still=0;
   }
   private void hidePresent(View v){
      var p=v.viewer;
      for(Entity e:p.getWorld().getNearbyEntities(v.eye,48,48,48)){
         if(e==p || e==v.mount || !e.isVisibleByDefault() || v.hidden.contains(e) || !p.canSee(e))continue;
         if(v.clip==null && !v.cam.parts.contains(e))continue;
         if(v.clip!=null && e instanceof Hanging && !v.cam.parts.contains(e))continue;
         v.hidden.add(e);
         if(e instanceof Player other)p.hidePlayer(plugin,other);else p.hideEntity(plugin,e);
      }
   }
   // Send only changed states to this client. No world writes or copied inventories.
   private void restoreScene(View v){
      var w=v.eye.getWorld();
      var palette=new HashMap<String,BlockData>();
      for(var entry:v.clip.scene().blocks().entrySet()){
         int k=entry.getKey(),x=v.cam.x+Scene.dx(k),y=v.cam.y+Scene.dy(k),z=v.cam.z+Scene.dz(k);
         if(!w.isChunkLoaded(x>>4,z>>4) || y<w.getMinHeight() || y>=w.getMaxHeight())continue;
         var b=w.getBlockAt(x,y,z);
         if(entry.getValue().equals("minecraft:air") && b.getType().isAir())continue;
         var wanted=palette.computeIfAbsent(entry.getValue(),Bukkit::createBlockData);
         if(!wanted.equals(b.getBlockData()))v.overrides.put(b.getLocation(),wanted);
      }
      v.overrides.forEach(v.viewer::sendBlockChange);
   }
   private static ItemStack garment(Material material,int rgb){
      var item=new ItemStack(material);
      var meta=(LeatherArmorMeta)item.getItemMeta();
      meta.setColor(Color.fromRGB(rgb&0xffffff));item.setItemMeta(meta);
      return item;
   }
   private static final class Figure {
      final ArmorStand body;
      Scene.Actor last;
      Figure(ArmorStand body){this.body=body;}
      void pose(Scene.Actor a,Location where){
         if(last==null || last.coat()!=a.coat() || last.legs()!=a.legs() || last.boots()!=a.boots()){
            var gear=body.getEquipment();
            gear.setChestplate(garment(Material.LEATHER_CHESTPLATE,a.coat()));
            gear.setLeggings(garment(Material.LEATHER_LEGGINGS,a.legs()));
            gear.setBoots(garment(Material.LEATHER_BOOTS,a.boots()));
         }
         if(!body.teleport(where))throw new IllegalStateException("Unable to move camera actor");
         var left=new EulerAngle(a.stride()*.54,0,0);
         var right=new EulerAngle(-a.stride()*.54,0,0);
         body.setHeadPose(new EulerAngle(Math.toRadians(a.pitch()),0,0));
         body.setRightLegPose(left);body.setLeftLegPose(right);body.setLeftArmPose(left);body.setRightArmPose(right);
         last=a;
      }
   }
   private Figure create(View v,Scene.Actor a,Location at){
      var head=new ItemStack(Material.PLAYER_HEAD);var meta=(SkullMeta)head.getItemMeta();
      meta.setOwningPlayer(Bukkit.getOfflinePlayer(a.id()));head.setItemMeta(meta);
      var body=at.getWorld().spawn(at,ArmorStand.class,b->{
         b.setVisibleByDefault(false);b.setMarker(true);b.setVisible(false);b.setArms(true);b.setBasePlate(false);
         b.setSilent(true);b.setInvulnerable(true);b.setGravity(false);b.setPersistent(false);b.setCanPickupItems(false);
         b.setCustomName(color("&b● &f")+a.name());b.setCustomNameVisible(true);
         b.getEquipment().setHelmet(head);
      });
      v.viewer.showEntity(plugin,body);
      return new Figure(body);
   }
   private void animate(View v){
      var cursor=v.cursor;
      if(v.rendered==cursor.tick)return;
      var motion=v.clip.motion();int i=cursor.frame();
      var next=new HashMap<UUID,Scene.Actor>();
      if(i+1<motion.size())for(var a:motion.get(i+1))next.put(a.id(),a);
      var visible=new HashSet<UUID>();
      for(var current:motion.get(i)){
         var a=current.blend(next.get(current.id()),cursor.fraction());
         var at=new Location(v.eye.getWorld(),v.cam.x+a.x(),v.cam.y+a.y(),v.cam.z+a.z(),a.yaw(),0);
         if(!at.getWorld().isChunkLoaded(at.getBlockX()>>4,at.getBlockZ()>>4))continue;
         visible.add(a.id());
         var f=v.figures.computeIfAbsent(a.id(),id->create(v,a,at));
         f.pose(a,at);
      }
      v.figures.entrySet().removeIf(entry->{
         if(visible.contains(entry.getKey()))return false;
         entry.getValue().body.remove();return true;
      });
      v.rendered=cursor.tick;
   }
   private void status(View v){
      var c=v.cursor;
      String state=c==null?"&c● LIVE":c.paused?(c.tick==c.length-1?"&eEND":"&ePAUSED"):"&b▶ REPLAY";
      long ms=c==null?System.currentTimeMillis():v.clip.entry().start()+c.tick*50L;
      String stamp=STAMP.format(Instant.ofEpochMilli(ms).atZone(v.zone));
      v.bar.setTitle(color("&f"+v.cam.label()+"   "+state+"   &f"+stamp));
      v.bar.setColor(c==null?BarColor.RED:c.paused?BarColor.YELLOW:BarColor.BLUE);
      v.bar.setProgress(c==null?1:(c.tick+1)/(double)c.length);
      String time=c==null?"":String.format(Locale.ROOT,"&f%.1fs &7/ &f%.1fs     &bT &fControls     ",(c.tick+1)/20d,c.length/20d);
      v.viewer.spigot().sendMessage(ChatMessageType.ACTION_BAR,TextComponent.fromLegacyText(color(time+"&bShift &fReturn to computer")));
   }
   void tick(Predicate<Security.Device> valid){
      for(var v:List.copyOf(views.values())){
         try{
            var p=v.viewer;
            if(!p.isOnline() || p.isDead() || p.getGameMode()!=GameMode.SPECTATOR || p.isSneaking()
               || !valid.test(v.pc) || !valid.test(v.cam) || !v.pc.linked(v.cam) || p.getWorld()!=v.eye.getWorld()
               || p.getLocation().distanceSquared(v.eye)>1 || !v.mount.isValid() || ++v.age>2400){
               finish(v);continue;
            }
            if(v.age<=10){
               if(v.age==10){
                  v.attaching=true;
                  try{p.setSpectatorTarget(v.mount);}finally{v.attaching=false;}
                  if(v.clip!=null)restoreScene(v);
               }
               continue;
            }
            if(!v.mount.equals(p.getSpectatorTarget())){finish(v);continue;}
            if(v.age%5==1)hidePresent(v);
            if(v.cursor!=null){
               if(v.age==30 || v.age%60==0)restoreScene(v);
               animate(v);
               if(v.cursor.paused && ++v.still>600){finish(v);continue;}
            }
            if(v.age%4==3)status(v);
            if(v.cursor!=null)v.cursor.advance();
         }catch(RuntimeException ex){
            plugin.getLogger().warning("Camera view interrupted • "+ex.getMessage());
            finish(v);
         }
      }
   }
   private void finish(View v){finish(v,false);}
   private void finish(View v,boolean leaving){
      var p=v.viewer;
      if(!views.remove(p.getUniqueId(),v))return;
      try{
         v.bar.removeAll();
         if(p.getGameMode()==GameMode.SPECTATOR && p.getSpectatorTarget()!=null)p.setSpectatorTarget(null);
         if(v.mount!=null)v.mount.remove();
         for(var f:v.figures.values())f.body.remove();
         for(var e:v.hidden){
            if(e instanceof Player other)p.showPlayer(plugin,other);else if(e.isValid())p.showEntity(plugin,e);
         }
         if(v.clip!=null){
            p.setPlayerTime(v.originalTime,v.relative);
            if(v.weather==null)p.resetPlayerWeather();else p.setPlayerWeather(v.weather);
            for(var at:v.overrides.keySet())if(at.getWorld().isChunkLoaded(at.getBlockX()>>4,at.getBlockZ()>>4))
               p.sendBlockChange(at,at.getBlock().getBlockData());
         }
      }catch(RuntimeException ex){plugin.getLogger().warning("Camera cleanup • "+ex.getMessage());}
      finally{
         try{
            recover(p);
            if(!leaving && p.isOnline()){
               p.spigot().sendMessage(ChatMessageType.ACTION_BAR,new TextComponent(color("&bSentinel &7• &fFeed closed")));
               p.playSound(p.getLocation(),Sound.UI_BUTTON_CLICK,.25f,.9f);
            }
         }catch(RuntimeException ex){
            plugin.getLogger().severe("Return pending for "+p.getName()+" • "+ex.getMessage());
            if(!leaving && p.isOnline())p.kickPlayer("Reconnect to finish your camera return.");
         }
      }
   }
   void shutdown(){for(var v:List.copyOf(views.values()))finish(v);}
   @EventHandler(priority=EventPriority.LOWEST) public void quit(PlayerQuitEvent e){
      var v=views.get(e.getPlayer().getUniqueId());if(v!=null)finish(v,true);
   }
   @EventHandler(priority=EventPriority.LOWEST) public void sneak(PlayerToggleSneakEvent e){
      var v=views.get(e.getPlayer().getUniqueId());if(v!=null && e.isSneaking()){e.setCancelled(true);finish(v);}
   }
   @EventHandler(priority=EventPriority.LOWEST) public void use(PlayerInteractEvent e){
      if(viewing(e.getPlayer()))e.setCancelled(true);
   }
   @EventHandler(priority=EventPriority.LOWEST) public void useEntity(PlayerInteractEntityEvent e){
      if(viewing(e.getPlayer()))e.setCancelled(true);
   }
   @EventHandler(priority=EventPriority.LOWEST) public void useAt(PlayerInteractAtEntityEvent e){useEntity(e);}
   @EventHandler(priority=EventPriority.HIGHEST) public void inventory(org.bukkit.event.inventory.InventoryOpenEvent e){
      if(e.getPlayer() instanceof Player p && viewing(p))e.setCancelled(true);
   }
   @EventHandler(priority=EventPriority.HIGHEST) public void move(PlayerMoveEvent e){
      if(e instanceof PlayerTeleportEvent || !viewing(e.getPlayer()) || e.getTo()==null)return;
      var view=views.get(e.getPlayer().getUniqueId());
      if(view.age<=10 || e.getFrom().distanceSquared(e.getTo())>.0001)e.setCancelled(true);
   }
   @EventHandler(priority=EventPriority.HIGHEST) public void teleport(PlayerTeleportEvent e){
      var v=views.get(e.getPlayer().getUniqueId());if(v!=null && !v.attaching)e.setCancelled(true);
   }
   @EventHandler(priority=EventPriority.HIGHEST) public void mode(PlayerGameModeChangeEvent e){
      var v=views.get(e.getPlayer().getUniqueId());if(v!=null && !v.attaching)e.setCancelled(true);
   }
   @EventHandler(priority=EventPriority.LOWEST) public void command(PlayerCommandPreprocessEvent e){
      if(!viewing(e.getPlayer()))return;
      String name=e.getMessage().split(" ",2)[0];
      if(!name.equalsIgnoreCase("/cctv") && !name.equalsIgnoreCase("/minetopia:cctv")){
         e.setCancelled(true);plugin.tell(e.getPlayer(),"&7Press Shift to leave the feed first.");
      }
   }
}
