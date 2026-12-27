package nl.minetopia;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.net.*;
import java.nio.file.*;
import java.security.*;
import java.util.jar.JarFile;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.event.server.TabCompleteEvent;
import org.bukkit.plugin.PluginDescriptionFile;

final class Releases implements Listener {
   static final String REPO="Snesseye/minetopia-international";
   static final String URL="https://github.com/"+REPO;
   private static final String API="https://api.github.com/repos/"+REPO+"/releases/latest";
   private static final Set<String> COMMANDS=Set.of("plugins","pl","version","ver","about","icanhasbukkit");
   private static final int LIMIT=32*1024*1024;
   private final MinetopiaPlugin plugin;
   private final AtomicBoolean busy=new AtomicBoolean();
   Releases(MinetopiaPlugin plugin){this.plugin=plugin;}
   private boolean details(CommandSender p){return p.hasPermission("minetopia.about")||p.hasPermission("minetopia.staff");}
   void about(CommandSender p){
      p.sendMessage("§bMinetopia §f"+plugin.getDescription().getVersion());
      if(details(p)){
         p.sendMessage("§7Author §fOofJoa");
         if(p instanceof org.bukkit.entity.Player player){
            var link=new net.md_5.bungee.api.chat.TextComponent("§b§n"+URL);
            link.setClickEvent(new net.md_5.bungee.api.chat.ClickEvent(net.md_5.bungee.api.chat.ClickEvent.Action.OPEN_URL,URL));
            player.spigot().sendMessage(link);
         }else p.sendMessage(URL);
      }
   }
   static String root(String line){
      String s=line.stripLeading().toLowerCase(Locale.ROOT).replaceFirst("^/+","").split("\\s+",2)[0];
      return s.substring(s.lastIndexOf(':')+1);
   }
   static boolean hidden(String line){return COMMANDS.contains(root(line));}
   private boolean hide(CommandSender p){return !details(p)&&plugin.getConfig().getBoolean("updates.hide-plugins",true);}
   @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
   public void command(PlayerCommandPreprocessEvent e){
      if(hidden(e.getMessage()) && (hide(e.getPlayer())||root(e.getMessage()).equals("about"))){
         e.setCancelled(true);about(e.getPlayer());
      }
   }
   @EventHandler public void list(PlayerCommandSendEvent e){
      if(hide(e.getPlayer()))e.getCommands().removeIf(k->k.contains(":")||hidden(k));
   }
   @EventHandler(priority=EventPriority.HIGHEST) public void tabs(TabCompleteEvent e){
      if(hide(e.getSender()) && hidden(e.getBuffer()))e.setCompletions(List.of());
   }
   static boolean newer(String candidate,String current){
      if(!candidate.matches("[0-9]{1,6}(\\.[0-9]{1,6}){2}")||!current.matches("[0-9]{1,6}(\\.[0-9]{1,6}){2}"))return false;
      var a=candidate.split("\\.");var b=current.split("\\.");
      for(int i=0;i<3;i++){int cmp=Integer.compare(Integer.parseInt(a[i]),Integer.parseInt(b[i]));if(cmp!=0)return cmp>0;}
      return false;
   }
   record Asset(String version,String name,long size,String hash,String url){}
   static Asset asset(JsonObject release,String current)throws IOException{
      if(release.get("draft").getAsBoolean()||release.get("prerelease").getAsBoolean())return null;
      String tag=release.get("tag_name").getAsString();
      if(!tag.startsWith("v")||!newer(tag.substring(1),current))return null;
      String name="Minetopia-"+tag.substring(1)+".jar";
      String url=URL+"/releases/download/"+tag+"/"+name;
      for(var entry:release.getAsJsonArray("assets")){
         var file=entry.getAsJsonObject();
         if(!name.equals(file.get("name").getAsString()))continue;
         long size=file.get("size").getAsLong();
         if(size<=0||size>LIMIT||!url.equals(file.get("browser_download_url").getAsString())
            ||!file.has("digest")||file.get("digest").isJsonNull()||!file.get("digest").getAsString().matches("sha256:[0-9a-f]{64}"))
            throw new IOException("Unexpected release asset or missing SHA-256");
         return new Asset(tag.substring(1),name,size,file.get("digest").getAsString().substring(7),url);
      }
      throw new IOException("Missing "+name);
   }
   private static byte[] read(String url,int limit)throws IOException{
      URI uri=URI.create(url);
      for(int i=0;i<5;i++){
         if(!"https".equals(uri.getScheme())||uri.getPort()!=-1||uri.getUserInfo()!=null||
            !Set.of("api.github.com","github.com","release-assets.githubusercontent.com","objects.githubusercontent.com").contains(uri.getHost()))
            throw new IOException("Unexpected GitHub redirect");
         var c=(HttpURLConnection)uri.toURL().openConnection();
         try{
            c.setRequestProperty("User-Agent","Minetopia-release-checker");
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(8000);c.setReadTimeout(18000);
            int status=c.getResponseCode();
            if(status>=300&&status<400){uri=uri.resolve(c.getHeaderField("Location"));continue;}
            if(status!=200)throw new IOException("GitHub returned HTTP "+status);
            try(var in=c.getInputStream()){
               byte[] data=in.readNBytes(limit+1);
               if(data.length>limit)throw new IOException("Download exceeds expected size");
               return data;
            }
         }finally{c.disconnect();}
      }
      throw new IOException("Too many redirects");
   }
   static String stage(Asset asset,byte[] jar,Path update)throws Exception{
      if(jar.length!=asset.size()||!HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(jar)).equals(asset.hash()))
         throw new IOException("Release checksum mismatch");
      Files.createDirectories(update);
      var dest=update.resolve(asset.name());
      if(Files.exists(dest)){
         if(Files.size(dest)==jar.length && Arrays.equals(Files.readAllBytes(dest),jar))return "Update already staged for restart.";
         throw new IOException("Conflicting update already staged");
      }
      try(var files=Files.list(update)){
         if(files.anyMatch(p->p.getFileName().toString().matches("(?i)Minetopia(?:-.*)?\\.jar")))
            throw new IOException("Another Minetopia update is pending restart");
      }
      var temp=Files.createTempFile(update,".minetopia-",".part");
      try{
         Files.write(temp,jar);
         try(var z=new JarFile(temp.toFile());var in=z.getInputStream(z.getJarEntry("plugin.yml"))){
            var info=new PluginDescriptionFile(in);
            if(!"Minetopia".equals(info.getName())||!asset.version().equals(info.getVersion())||
                  !"nl.minetopia.MinetopiaPlugin".equals(info.getMain())||z.getJarEntry("nl/minetopia/MinetopiaPlugin.class")==null)
               throw new IOException("Unexpected plugin descriptor");
         }
         Files.move(temp,dest,StandardCopyOption.ATOMIC_MOVE);
         return "Staged "+asset.name()+" for the next normal restart.";
      }finally{Files.deleteIfExists(temp);}
   }
   void check(CommandSender sender){
      if(!busy.compareAndSet(false,true)){if(sender!=null)sender.sendMessage("Minetopia is checking GitHub.");return;}
      String version=plugin.getDescription().getVersion();
      boolean automatic=plugin.getConfig().getBoolean("updates.automatic",true);
      Path folder=plugin.getServer().getUpdateFolderFile().toPath();
      Bukkit.getScheduler().runTaskAsynchronously(plugin,()->{
         String result;
         try{
            var json=JsonParser.parseString(new String(read(API,1048576),java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            var asset=asset(json,version);
            if(asset==null)result="Minetopia "+version+" is up to date.";
            else if(!automatic)result="New version "+asset.version()+" available at "+URL+"/releases/latest";
            else result=stage(asset,read(asset.url(),(int)asset.size()),folder);
         }catch(Exception e){result="Update check failed. "+e.getClass().getSimpleName()+": "+e.getMessage();}
         finally{busy.set(false);}
         final String message=result;
         plugin.getLogger().info(message);
         if(sender!=null && plugin.isEnabled())Bukkit.getScheduler().runTask(plugin,()->sender.sendMessage(message));
      });
   }
}
