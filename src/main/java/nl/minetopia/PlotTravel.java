package nl.minetopia;

import java.util.*;
import java.util.regex.Pattern;
import net.md_5.bungee.api.chat.*;
import nl.minetopia.model.*;
import nl.minetopia.ui.Style;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;

final class PlotTravel {
   private static final Pattern ACTION=Pattern.compile("/(?:plottp|plotinfo|plotwand|plot|city|prefixcolor|chatcolor|levelcolor|namecolor|prefix|mt|minetopia|payment)\\b(?: (?:member|owner|register|config|mint|balance|fitness|grant|revoke|create|delete|expand|list|add|remove|confirm|decline|help)\\b)?");
   private static final Set<String> DIRECT=Set.of("/prefixcolor","/chatcolor","/namecolor","/levelcolor","/plottp","/plotinfo","/prefix","/city list","/mt config","/plotwand","/plot help","/city help","/mt help");
   private final MinetopiaPlugin plugin;
   PlotTravel(MinetopiaPlugin plugin){this.plugin=plugin;}
   static boolean clickable(Player player,String formatted){
      var matcher=ACTION.matcher(formatted);
      int last=0;
      var root=new TextComponent("");
      while(matcher.find()){
         var command=matcher.group();
         root.addExtra(new TextComponent(formatted.substring(last,matcher.start())));
         boolean run=DIRECT.contains(command);
         var link=new TextComponent(Style.color("&b&n"+command));
         link.setClickEvent(new ClickEvent(run?ClickEvent.Action.RUN_COMMAND:ClickEvent.Action.SUGGEST_COMMAND,command+(run?"":" ")));
         root.addExtra(link);last=matcher.end();
      }
      if(last==0)return false;
      root.addExtra(new TextComponent(formatted.substring(last)));player.spigot().sendMessage(root);return true;
   }
   private static TextComponent link(String label,String args){
      var t=new TextComponent(Style.color(label));
      t.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/minetopia:plottp "+args));
      return t;
   }
   private static int page(String[] a,int i,int count){
      try{return Math.clamp(a.length<=i?1:Integer.parseInt(a[i]),1,Math.max(1,(count+6)/7));}
      catch(NumberFormatException e){throw new IllegalArgumentException("Enter a page number.");}
   }
   private void nav(Player p,int page,int total,String command){
      int max=Math.max(1,(total+6)/7);
      var text=new TextComponent("");
      if(page>1)text.addExtra(link("&b[‹ Previous] ",command+" "+(page-1)));
      text.addExtra(new TextComponent(Style.color("&7 "+page+" / "+max+" ")));
      if(page<max)text.addExtra(link("&b[Next ›] ",command+" "+(page+1)));
      text.addExtra(link(" &f[All plots]","list"));text.addExtra(link(" &a[For sale]","free"));
      p.spigot().sendMessage(text);
   }
   void run(Player p,String[] a){
      String cmd=a.length==0?"list":a[0].toLowerCase(Locale.ROOT);
      if(cmd.equals("list") || cmd.equals("free")){
         var plots=plugin.store().plots.values().stream().filter(q->cmd.equals("list") || q.vacant())
            .sorted(Comparator.comparing(q->q.id)).toList();
         int n=page(a,1,plots.size());
         plugin.tell(p,"&b&l"+(cmd.equals("list")?"Plot directory":"For sale")+" &8• &f"+plots.size());
         for(var plot:plots.stream().skip((n-1)*7L).limit(7).toList()){
            var city=plugin.store().cities.get(plot.bounds.world());
            String name=city==null?"Offline":city.name();
            var line=link("&f"+plot.id+" &8· "+plugin.cityColor(city)+name+"  ", "info "+plot.id);
            line.addExtra(link(plot.civic?"&6[Public] ":plot.vacant()?"&a[Vacant] ":"&b[Keys] ","info "+plot.id));
            line.addExtra(link("&e[Travel]","go "+plot.id));
            p.spigot().sendMessage(line);
         }
         nav(p,n,plots.size(),cmd);return;
      }
      boolean info=cmd.equals("info");
      int index=info || cmd.equals("go")?1:0;
      if(a.length<=index)throw new IllegalArgumentException("Choose a plot in /plottp");
      var plot=plugin.store().plots.get(a[index].toLowerCase(Locale.ROOT));
      if(plot==null)throw new IllegalArgumentException("Unknown property. Browse /plottp");
      if(info || a.length>1 && a[1].equalsIgnoreCase("info") && index==0){
         var all=new ArrayList<>(plot.owners);all.addAll(plot.members);
         int n=page(a,2,all.size());
         plugin.tell(p,"&b&l"+plot.id+" &8• &f"+plot.owners.size()+" owners &7/ &f"+plot.members.size()+" members");
         if(plot.civic)plugin.tell(p,"&6Government property &f• Public service");
         if(plot.vacant())plugin.tell(p,"&aVacant &7• Travel there and use /plotinfo to see the price.");
         for(var id:all.stream().skip((n-1)*7L).limit(7).toList())
            plugin.tell(p,(plot.owners.contains(id)?"&6Owner":"&bMember")+" &f"+plugin.playerName(id));
         p.spigot().sendMessage(link("&e[Travel to "+plot.id+"]","go "+plot.id));
         nav(p,n,all.size(),"info "+plot.id);return;
      }
      if(p.isDead() || p.isInsideVehicle() || p.isSleeping() || plugin.cuffs().held(p))
         throw new IllegalArgumentException("You cannot travel right now.");
      var w=Bukkit.getWorld(plot.bounds.world());
      if(w==null || !plugin.active(w))throw new IllegalArgumentException("This city is offline.");
      boolean inside=plot.civic || plot.vacant() || plot.allows(p.getUniqueId()) || nl.minetopia.plot.Plots.bypasses(p);
      if(plot.civic && plot.marker!=null){
         var at=new Location(w,plot.marker.x()+.5,plot.marker.y(),plot.marker.z()+.5);
         var feet=at.getBlock();
         if(feet.isPassable() && !feet.isLiquid() && feet.getRelative(0,1,0).getType().isAir()
            && feet.getRelative(0,-1,0).getType().isSolid() && plugin.plots().at(at)==plot){
            if(!p.teleport(at,PlayerTeleportEvent.TeleportCause.COMMAND))throw new IllegalArgumentException("Travel was blocked.");
            p.setFallDistance(0);plugin.tell(p,"&aArrived at &f"+plot.id);return;
         }
      }
      for(int[] xz:columns(plot.bounds,inside)){
         Location dest=safe(w,plot,xz[0],xz[1],inside);
         if(dest==null)continue;
         if(!p.teleport(dest,PlayerTeleportEvent.TeleportCause.COMMAND))throw new IllegalArgumentException("Travel was blocked.");
         p.setFallDistance(0);
         plugin.tell(p,inside?"&aArrived at &f"+plot.id+" &7• /plotinfo":"&aArrived outside &f"+plot.id+" &7• Private property.");
         return;
      }
      throw new IllegalArgumentException("No safe landing was found for this property.");
   }
   static List<int[]> columns(Bounds b,boolean inside){
      int x=b.minX()+(b.maxX()-b.minX())/2,z=b.minZ()+(b.maxZ()-b.minZ())/2;
      List<int[]> result=new ArrayList<>();
      if(inside){
         for(int r=0;r<=3;r++)for(int i=-r;i<=r;i++)for(int j=-r;j<=r;j++)
            if(Math.max(Math.abs(i),Math.abs(j))==r && x+i>=b.minX() && x+i<=b.maxX() && z+j>=b.minZ() && z+j<=b.maxZ())
               result.add(new int[]{x+i,z+j});
      }else for(int r=1;r<=3;r++){
         result.add(new int[]{x,b.minZ()-r});result.add(new int[]{x,b.maxZ()+r});
         result.add(new int[]{b.minX()-r,z});result.add(new int[]{b.maxX()+r,z});
      }
      return result;
   }
   private Location safe(World w,Plot plot,int x,int z,boolean inside){
      var b=plot.bounds;
      if(!w.getWorldBorder().isInside(new Location(w,x+.5,64,z+.5)) || !w.isChunkGenerated(x>>4,z>>4))return null;
      int low=Math.max(w.getMinHeight(),b.minY()-1),high=Math.min(w.getMaxHeight()-3,b.maxY());
      int top=w.getHighestBlockYAt(x,z,HeightMap.MOTION_BLOCKING_NO_LEAVES);
      for(int y=Math.min(high,top);y>=low && y>=Math.min(high,top)-24;y--){
         var base=w.getBlockAt(x,y,z);
         var type=base.getType();
         if(!type.isSolid() || !type.isOccluding() || type==Material.MAGMA_BLOCK || type==Material.CACTUS ||
            type==Material.BARRIER || type==Material.POWDER_SNOW || type==Material.BEDROCK && w.getEnvironment()==World.Environment.NETHER)continue;
         if(!w.getBlockAt(x,y+1,z).getType().isAir() || !w.getBlockAt(x,y+2,z).getType().isAir())continue;
         var here=new Location(w,x+.5,y+1,z+.5);
         var feet=plugin.plots().at(here);
         var head=plugin.plots().at(here.clone().add(0,1,0));
         var floor=plugin.plots().at(base.getLocation());
         if(inside?(feet!=plot && floor!=plot || feet!=null && feet!=plot || head!=null && head!=plot || floor!=null && floor!=plot):
            (feet!=null || floor!=null || head!=null))continue;
         here.setYaw((float)Math.toDegrees(Math.atan2(x-(b.minX()+b.maxX())*.5,(b.minZ()+b.maxZ())*.5-z)));
         return here;
      }
      return null;
   }
}
