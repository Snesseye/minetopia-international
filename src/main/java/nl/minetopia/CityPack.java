package nl.minetopia;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.*;

/** Push a pinned overlay above other packs without clearing the player's stack. */
public final class CityPack implements Listener {
   static final String URL="https://raw.githubusercontent.com/Snesseye/minetopia-international-pack/14264192f49ca33d44257e680aeeae3a846e73e4/Minetopia-1.9.5-Overlay-1.21-26.4.zip";
   static final String SHA1="8dc6b7f3ff60983d177ebd7e71b592790c1cdb29";
   static final UUID ID=UUID.fromString("5402052f-0989-4efe-a891-7959e10dd91f");
   private final MinetopiaPlugin plugin;
   private final Map<UUID,Player> pending=new HashMap<>();
   CityPack(MinetopiaPlugin plugin){this.plugin=plugin;}
   @EventHandler public void join(PlayerJoinEvent e){offer(e.getPlayer());}
   void offer(Player player){
      UUID id=player.getUniqueId();
      pending.put(id,player);
      Bukkit.getScheduler().runTaskLater(plugin,()->{
         if(player.isOnline() && pending.get(id)==player)
            player.addResourcePack(ID,URL,HexFormat.of().parseHex(SHA1),"Minetopia requires the city menus, models and clothing overlay.",true);
      },10L);
      Bukkit.getScheduler().runTaskLater(plugin,()->{
         if(pending.get(id)==player && pending.remove(id)!=null && player.isOnline())
            player.kickPlayer("Minetopia pack timed out. Enable server resource packs and reconnect.");
      },2400L);
   }
   @EventHandler public void status(PlayerResourcePackStatusEvent e){
      if(!ID.equals(e.getID()))return;
      Player p=e.getPlayer();
      switch(e.getStatus()){
         case SUCCESSFULLY_LOADED -> pending.remove(p.getUniqueId());
         case ACCEPTED,DOWNLOADED -> {}
         default -> {
            pending.remove(p.getUniqueId());
            p.kickPlayer("Minetopia needs its city resource pack. Enable Server Resource Packs and reconnect. ("+e.getStatus()+")");
         }
      }
   }
   @EventHandler public void quit(PlayerQuitEvent e){pending.remove(e.getPlayer().getUniqueId());}
}
