package nl.minetopia;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.*;

/** Push a pinned overlay above other packs without clearing the player's stack. */
public final class CityPack implements Listener {
   static final String URL="https://raw.githubusercontent.com/Snesseye/minetopia-international-pack/cd9d452634708263b4851e69ae81d94873ba90c3/Minetopia-1.7.0-Overlay-1.21-26.4.zip";
   static final String SHA1="de737b4e9e001006f70322195dacd37ae4becd51";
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
