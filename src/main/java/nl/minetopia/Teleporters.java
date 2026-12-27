package nl.minetopia;

import java.util.*;
import net.md_5.bungee.api.chat.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.sign.Side;
import org.bukkit.block.data.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.player.*;

/** Pre-existing signs are the registry. Never scan worlds or load chunks looking for signs. */
public final class Teleporters implements Listener,TabExecutor {
   private static final Material PLATE=Material.HEAVY_WEIGHTED_PRESSURE_PLATE;
   private static final BlockFace[] SIDES={BlockFace.SELF,BlockFace.NORTH,BlockFace.SOUTH,BlockFace.EAST,BlockFace.WEST};
   private final MinetopiaPlugin plugin;
   private final Map<UUID,Long> cooldown=new HashMap<>();
   private final Set<UUID> pending=new HashSet<>();
   private final Map<UUID,Block> arrivals=new HashMap<>();
   Teleporters(MinetopiaPlugin plugin){this.plugin=plugin;}
   static String clean(String line){
      return line==null?"":ChatColor.stripColor(ChatColor.translateAlternateColorCodes('&',line)).strip();
   }
   static boolean title(String line){
      return clean(line).matches("(?i)(?:\\[\\s*teleporter\\s*\\]|teleporter)");
   }
   record Destination(String world,double x,double y,double z,Float yaw,Float pitch){
      Destination {
         if(world.isBlank() || !Double.isFinite(x+y+z) || Math.abs(x)>=30000000 || Math.abs(z)>=30000000
            || Math.abs(y)>4096 || yaw!=null && (!Float.isFinite(yaw) || !Float.isFinite(pitch) || Math.abs(pitch)>90))
            throw new IllegalArgumentException("Invalid destination.");
      }
      Location at(World w,Location from){
         return new Location(w,x,y,z,yaw==null?from.getYaw():yaw,pitch==null?from.getPitch():pitch);
      }
   }
   static String[] fields(String line){
      return clean(line).replace('−','-').split("\\s*[;,:|]\\s*|\\s+");
   }
   static double coord(String value){
      double number=Double.parseDouble(value);
      return value.matches("[+-]?\\d+")?number+.5:number;
   }
   static Destination parse(String[] text){
      if(text.length!=4 || !title(text[0]))return null;
      var xyz=fields(text[2]);
      if(xyz.length!=3)return null;
      try{
         Float yaw=null,pitch=null;
         var facing=fields(text[3]);
         if(facing.length==2){
            float a=Float.parseFloat(facing[0]),b=Float.parseFloat(facing[1]);
            // Legacy maps write pitch first. Accept unambiguous yaw-first pairs too.
            boolean reverse=Math.abs(a)>90 && Math.abs(b)<=90;
            yaw=reverse?a:b;pitch=reverse?b:a;
         }
         return new Destination(clean(text[1]),coord(xyz[0]),Double.parseDouble(xyz[1]),coord(xyz[2]),yaw,pitch);
      }catch(IllegalArgumentException ex){return null;}
   }
   private World world(String name){
      for(var w:Bukkit.getWorlds())if(w.getName().equalsIgnoreCase(name))return w;
      World found=null;
      for(var city:plugin.store().cities.values()){
         if(!clean(city.name()).equalsIgnoreCase(name) && !city.worldName().equalsIgnoreCase(name))continue;
         var w=Bukkit.getWorld(city.world());
         if(w==null)continue;
         if(found!=null && found!=w)return null;
         found=w;
      }
      return found;
   }
   private static boolean tagged(Sign sign){
      for(Side side:Side.values())if(title(sign.getSide(side).getLine(0)))return true;
      return false;
   }
   record Station(Sign sign,Destination dest){}
   static Station find(Block plate){
      var w=plate.getWorld();
      for(BlockFace side:SIDES)for(int dy:new int[]{1,2,3,0}){
         int x=plate.getX()+side.getModX(),y=plate.getY()+dy,z=plate.getZ()+side.getModZ();
         if(y>=w.getMaxHeight() || !w.isChunkLoaded(x>>4,z>>4))continue;
         var block=w.getBlockAt(x,y,z);
         if(!block.getType().name().endsWith("_SIGN") || !(block.getState() instanceof Sign sign))continue;
         for(Side face:Side.values()){
            var target=parse(sign.getSide(face).getLines());
            if(target!=null)return new Station(sign,target);
         }
      }
      return null;
   }
   @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
   public void protect(SignChangeEvent e){
      if(e.getPlayer().isOp() || e.getPlayer().hasPermission("minetopia.staff"))return;
      if(title(e.getLine(0)) || e.getBlock().getState() instanceof Sign s && tagged(s)){
         e.setCancelled(true);plugin.tell(e.getPlayer(),"&7Only staff can edit teleporter signs.");
      }
   }
   @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
   public void prefilled(BlockPlaceEvent e){
      if(!e.getPlayer().isOp() && !e.getPlayer().hasPermission("minetopia.staff") && e.getBlockPlaced().getType().name().endsWith("_SIGN")
         && e.getBlockPlaced().getState() instanceof Sign s && tagged(s))e.setCancelled(true);
   }
   @EventHandler(priority=EventPriority.MONITOR)
   public void press(PlayerInteractEvent e){
      if(e.getAction()!=Action.PHYSICAL || e.useInteractedBlock()==Event.Result.DENY || e.getClickedBlock()==null)return;
      if(e.getClickedBlock().getType()==PLATE)trigger(e.getPlayer(),e.getClickedBlock());
   }
   @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
   public void walk(PlayerMoveEvent e){
      var to=e.getTo();var from=e.getFrom();
      if(to==null || e instanceof PlayerTeleportEvent || (from.getBlockX()==to.getBlockX() && from.getBlockY()==to.getBlockY() && from.getBlockZ()==to.getBlockZ()))return;
      var block=to.getBlock();var p=e.getPlayer();
      if(!block.equals(arrivals.get(p.getUniqueId())))arrivals.remove(p.getUniqueId());
      // A plate already held down by someone else may have no new redstone transition.
      if(block.getType()==PLATE && block.getBlockData() instanceof AnaloguePowerable power && power.getPower()>0)trigger(p,block);
   }
   private boolean allowed(Player p,Block plate){
      return p.isOnline() && !p.isDead() && !p.isInsideVehicle() && !p.isSleeping() && p.getGameMode()!=GameMode.SPECTATOR
         && !plugin.cuffs().held(p) && p.getWorld()==plate.getWorld() && plate.getType()==PLATE;
   }
   private void trigger(Player p,Block plate){
      var id=p.getUniqueId();
      if(plate.equals(arrivals.get(id)) || cooldown.getOrDefault(id,0L)>System.currentTimeMillis() || pending.contains(id)
            || !allowed(p,plate))return;
      var station=find(plate);
      if(station==null){cooldown.put(id,System.currentTimeMillis()+350);return;}
      pending.add(id);
      Bukkit.getScheduler().runTask(plugin,()->{
         if(!pending.remove(id) || !allowed(p,plate))return;
         var from=p.getLocation();
         if(Math.abs(from.getX()-plate.getX()-.5)>.96 || Math.abs(from.getZ()-plate.getZ()-.5)>.96 || Math.abs(from.getY()-plate.getY())>1)return;
         cooldown.put(id,System.currentTimeMillis()+1250);
         var current=find(plate);
         if(current==null || !station.dest.equals(current.dest))return;
         var to=landing(p,current.dest);
         if(to==null){
            plugin.tell(p,"&7This teleporter has no safe, accessible arrival point.");return;
         }
         if(!p.teleport(to,PlayerTeleportEvent.TeleportCause.PLUGIN))return;
         p.setFallDistance(0);
         var here=p.getLocation();
         if(here.getBlock().getType()==PLATE)arrivals.put(id,here.getBlock());
         p.playSound(here,Sound.ENTITY_ENDERMAN_TELEPORT,.25f,1.25f);
         p.spawnParticle(Particle.PORTAL,here.clone().add(0,1,0),18,.25,.5,.25,.1);
      });
   }
   @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
   public void externalMove(PlayerTeleportEvent e){
      arrivals.remove(e.getPlayer().getUniqueId());
      pending.remove(e.getPlayer().getUniqueId());
   }
   @EventHandler public void quit(PlayerQuitEvent e){
      var id=e.getPlayer().getUniqueId();pending.remove(id);cooldown.remove(id);arrivals.remove(id);
   }
   private static boolean hazard(Material m){
      return switch(m){
         case FIRE,SOUL_FIRE,LAVA,MAGMA_BLOCK,CACTUS,CAMPFIRE,SOUL_CAMPFIRE,POWDER_SNOW,SWEET_BERRY_BUSH,
              WITHER_ROSE,NETHER_PORTAL,END_PORTAL,END_GATEWAY,POINTED_DRIPSTONE -> true;
         default -> false;
      };
   }
   private boolean accessible(Player p,Block b){
      var plot=plugin.plots().at(b.getLocation());
      return plot==null || plot.vacant() || plot.allows(p.getUniqueId()) || nl.minetopia.plot.Plots.bypasses(p);
   }
   Location landing(Player p,Destination d){
      var w=world(d.world);if(w==null)return null;
      var at=d.at(w,p.getLocation());
      if(!w.getWorldBorder().isInside(at) || !w.isChunkGenerated(at.getBlockX()>>4,at.getBlockZ()>>4))return null;
      for(int dy:new int[]{0,1,-1}){
         var spot=at.clone().add(0,dy,0);
         if(spot.getBlockY()<=w.getMinHeight() || spot.getBlockY()+2>=w.getMaxHeight())continue;
         var feet=spot.getBlock();var head=feet.getRelative(BlockFace.UP);
         var floor=feet.getRelative(BlockFace.DOWN);
         if(!feet.isPassable() && feet.getBoundingBox().getMaxY()<=spot.getY()+.125 && feet.getBoundingBox().getMaxY()>=spot.getY()-.1){
            floor=feet;spot.setY(floor.getBoundingBox().getMaxY());
         }else if(!feet.isPassable() || feet.isLiquid() || hazard(feet.getType()))continue;
         if(!head.isPassable() || head.isLiquid() || hazard(head.getType()) || hazard(floor.getType())
            || floor.isLiquid() || floor.isPassable() || floor.getBoundingBox().getMaxY()>spot.getY()+.125
            || !accessible(p,feet) || !accessible(p,head) || !accessible(p,floor))continue;
         var box=floor.getBoundingBox();
         if(spot.getY()-box.getMaxY()>.75 || spot.getX()<box.getMinX() || spot.getX()>box.getMaxX()
               || spot.getZ()<box.getMinZ() || spot.getZ()>box.getMaxZ())continue;
         if(spot.getY()+1.8>spot.getBlockY()+2){
            var top=head.getRelative(BlockFace.UP);
            if(!top.isPassable() || top.isLiquid() || hazard(top.getType()) || !accessible(p,top))continue;
         }
         return spot;
      }
      return null;
   }
   private static BlockFace away(Player p){
      return new BlockFace[]{BlockFace.SOUTH,BlockFace.WEST,BlockFace.NORTH,BlockFace.EAST}[Math.floorMod(Math.round(p.getLocation().getYaw()/90f),4)];
   }
   private static void write(Sign sign,String[] lines){
      var face=sign.getSide(Side.FRONT);
      for(int i=0;i<4;i++)face.setLine(i,lines[i]);
      if(!sign.update(false,true))throw new IllegalArgumentException("The sign changed. Try again.");
   }
   private void create(Player p,Block target,String[] lines,boolean update){
      if(target.getType().name().endsWith("_SIGN") && target.getState() instanceof Sign s){
         if(!update && Arrays.stream(s.getSide(Side.FRONT).getLines()).anyMatch(v->!clean(v).isBlank()))
            throw new IllegalArgumentException("Use /teleporter set to replace an existing sign.");
         write(s,lines);
         plugin.tell(p,"&aSign ready. &fPlace an iron pressure plate below or one block in front.");return;
      }
      if(update)throw new IllegalArgumentException("Look at the sign you want to update.");
      boolean existing=target.getType()==PLATE;
      var plate=existing?target:target.getRelative(BlockFace.UP);
      var dir=away(p);
      var sign=plate.getRelative(dir);
      if(sign.getType().isSolid())sign=sign.getRelative(BlockFace.UP);
      if((!existing && (!target.getType().isSolid() || !plate.getType().isAir())) || !sign.getType().isAir()
            || !sign.getRelative(BlockFace.DOWN).getType().isSolid() || !plate.getRelative(BlockFace.UP).getType().isAir()
            || find(plate)!=null)throw new IllegalArgumentException("Aim at two clear floor blocks or an empty sign.");
      var old=sign.getState();var oldPlate=plate.getState();
      try{
         var board=(Rotatable)Material.OAK_SIGN.createBlockData();
         board.setRotation(dir.getOppositeFace());
         sign.setBlockData(board,true);
         if(!(sign.getState() instanceof Sign station))throw new IllegalArgumentException("The sign needs a solid floor.");
         write(station,lines);
         if(!existing)plate.setType(PLATE,true);
         if(plate.getType()!=PLATE || find(plate)==null)throw new IllegalArgumentException("Cannot place a station here.");
      }catch(RuntimeException ex){
         old.update(true,false);if(!existing)oldPlate.update(true,false);throw ex;
      }
      plugin.tell(p,"&aTeleporter created. &fStep on the iron plate to travel.");
   }
   @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
      if(!(sender instanceof Player p) || !p.hasPermission("minetopia.staff"))return true;
      try{
         if(args.length==0 || args[0].equalsIgnoreCase("help")){
            plugin.tell(p,"&bTeleporter &7• Aim at the floor, an iron plate or a sign.");
            for(String action:List.of("create","set","inspect")){
               var button=new TextComponent("§b["+action+"] §f/teleporter "+action+(action.equals("inspect")?"":" <world> <x> <y> <z> [yaw pitch]"));
               button.setClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,"/teleporter "+action+" "));
               p.spigot().sendMessage(button);
            }
            return true;
         }
         var target=p.getTargetBlockExact(7);
         if(target==null)throw new IllegalArgumentException("Look at a nearby sign, iron pressure plate or floor.");
         if(args[0].equalsIgnoreCase("inspect")){
            Station station=null;
            if(target.getType()==PLATE)station=find(target);
            else if(target.getState() instanceof Sign sign)for(Side face:Side.values()){
               var d=parse(sign.getSide(face).getLines());
               if(d!=null){station=new Station(sign,d);break;}
            }
            if(station==null)throw new IllegalArgumentException("No readable teleporter found.");
            var d=station.dest;
            plugin.tell(p,"&bDestination &f"+d.world+"  "+d.x+" "+d.y+" "+d.z+
               (landing(p,d)==null?" &e• Check world, access or landing":" &a• Ready"));
            return true;
         }
         boolean update=args[0].equalsIgnoreCase("set");
         if(!update && !args[0].equalsIgnoreCase("create") || args.length!=5 && args.length!=7)
            throw new IllegalArgumentException("Use /teleporter create <world> <x> <y> <z> [yaw pitch]");
         String[] lines={"§f[§aTeleporter§f]",args[1],String.join(";",args[2],args[3],args[4]),args.length==7?args[6]+";"+args[5]:""};
         var d=parse(lines);
         if(d==null || world(d.world)==null || args.length==7 && (d.yaw==null || Math.abs(Float.parseFloat(args[6]))>90))
            throw new IllegalArgumentException("Check the loaded world, coordinates and facing.");
         if(landing(p,d)==null)throw new IllegalArgumentException("Check the destination floor, headroom and plot access.");
         create(p,target,lines,update);
      }catch(IllegalArgumentException ex){plugin.tell(p,"&7"+ex.getMessage());}
      catch(RuntimeException ex){plugin.report(p,ex);}
      return true;
   }
   @Override public List<String> onTabComplete(CommandSender sender,Command cmd,String label,String[] args){
      if(!(sender instanceof Player p) || !p.hasPermission("minetopia.staff"))return List.of();
      var at=p.getLocation();
      List<String> options=switch(args.length){
         case 1->List.of("create","set","inspect","help");
         case 2->Bukkit.getWorlds().stream().map(World::getName).toList();
         case 3->List.of(""+at.getBlockX());
         case 4->List.of(""+at.getBlockY());
         case 5->List.of(""+at.getBlockZ());
         case 6->List.of(""+Math.round(at.getYaw()));
         case 7->List.of(""+Math.round(at.getPitch()));
         default->List.of();
      };
      return options.stream().filter(s->s.regionMatches(true,0,args[args.length-1],0,args[args.length-1].length())).toList();
   }
}
