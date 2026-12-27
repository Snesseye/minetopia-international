package nl.minetopia.ui;

import java.util.*;
import nl.minetopia.Gear;
import nl.minetopia.MinetopiaPlugin;
import nl.minetopia.model.Profile;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;

public final class Rewards implements Listener,TabExecutor {
   public static final List<String> CHANNELS=List.of("prefix","chat","name","level");
   static final List<ChatColor> PALETTE=Arrays.stream(ChatColor.values()).filter(ChatColor::isColor).toList();
   private static final NamespacedKey TICKET=Gear.key("color-unlock");
   private final MinetopiaPlugin plugin;
   public Rewards(MinetopiaPlugin plugin){this.plugin=plugin;}
   private static String key(ChatColor shade){return shade.name().toLowerCase(Locale.ROOT);}
   private static String title(String id){return Character.toUpperCase(id.charAt(0))+id.substring(1).replace('_',' ');}
   private static ChatColor shade(String id){
      for(var c:PALETTE)if(key(c).equalsIgnoreCase(id))return c;
      return null;
   }
   public static String color(Profile data,String channel,String fallback){
      var id=data.selectedColors.get(channel);
      if(id==null || !data.colors.contains(channel+":"+id))return fallback;
      var c=shade(id);return c==null?fallback:c.toString();
   }
   static String timer(Profile data,long now){
      int tier=data.dose(now);
      if(tier==0)return "";
      long seconds=(data.vitaminUntil-now+999)/1000;
      return " &a"+(char)('A'+tier-1)+" "+String.format(Locale.ROOT,"%d:%02d",seconds/60,seconds%60);
   }
   static ItemStack ticket(String channel,ChatColor shade){
      var result=Gear.model(Style.item(Material.PAPER,"&f"+title(channel)+" color • "+shade+title(key(shade)),
         "&fRight-click to unlock permanently.","&7Select with &f/"+channel+"color","&7Duplicates can be traded."),"color_voucher");
      var meta=result.getItemMeta();
      meta.getPersistentDataContainer().set(TICKET,PersistentDataType.STRING,channel+":"+key(shade));
      result.setItemMeta(meta);return result;
   }
   static ItemStack vitamin(int tier){
      char v=(char)('A'+tier-1);
      return Gear.model(Style.item(Material.PAPER,"&"+"c6ebd".charAt(tier-1)+"&lVitamin "+v,
         "&f+"+tier*10+" condition  •  15 minutes","&a+"+tier*10+"% movement training","&fRight-click to take one.","&7Only one vitamin at a time."),"vitamin_"+Character.toLowerCase(v));
   }
   @EventHandler(priority=EventPriority.LOWEST)
   public void use(PlayerInteractEvent e){
      if(e.getHand()!=EquipmentSlot.HAND || !e.getAction().name().startsWith("RIGHT_CLICK"))return;
      Player p=e.getPlayer();
      if(!plugin.active(p.getWorld()) || p.isDead() || p.getGameMode()==GameMode.SPECTATOR || plugin.cuffs().held(p))return;
      var item=p.getInventory().getItemInMainHand();
      String kind=Gear.kind(item);
      boolean ticket=kind.equals("color_voucher");
      if(!ticket && !kind.matches("vitamin_[a-e]"))return;
      e.setCancelled(true);
      var data=plugin.profile(p);
      var now=System.currentTimeMillis();
      String token=null,message;
      int old=data.vitamin;
      long until=data.vitaminUntil;
      if(ticket){
         token=item.getItemMeta().getPersistentDataContainer().get(TICKET,PersistentDataType.STRING);
         if(token==null)return;
         String[] pair=token.split(":");
         if(pair.length!=2 || !CHANNELS.contains(pair[0]) || shade(pair[1])==null)return;
         if(!data.colors.add(token)){
            plugin.tell(p,"&eAlready unlocked. &fYou can trade this voucher.");return;
         }
         message="&aUnlocked "+title(pair[1])+" &ffor /"+pair[0]+"color";
      }else{
         int tier=kind.charAt(8)-'a'+1;
         if(!data.takeVitamin(tier,now)){
            plugin.tell(p,"&eA vitamin is still active."+timer(data,now));return;
         }
         message="&aVitamin "+(char)('A'+tier-1)+" &f• +"+tier*10+" condition for 15 minutes";
      }
      try{plugin.store().saveProfile(data);}
      catch(RuntimeException failure){
         if(ticket)data.colors.remove(token);
         data.vitamin=old;data.vitaminUntil=until;
         plugin.report(p,failure);return;
      }
      item.setAmount(item.getAmount()-1);p.getInventory().setItemInMainHand(item.getAmount()==0?null:item);
      p.saveData();plugin.refresh(p);plugin.tell(p,message);
      p.playSound(p.getLocation(),ticket?Sound.ENTITY_PLAYER_LEVELUP:Sound.ENTITY_GENERIC_DRINK,.45f,1.22f);
   }
   private static String channel(Command c){String s=c.getName();return s.substring(0,s.length()-5);}
   @Override public boolean onCommand(CommandSender sender,Command cmd,String label,String[] args){
      if(!(sender instanceof Player p))return true;
      String id=channel(cmd);
      try{
         if(!plugin.active(p.getWorld()))throw new IllegalArgumentException("Visit a city to select colors.");
         if(args.length==0)menu(p,id);
         else if(args.length==1)apply(p,id,args[0].toLowerCase(Locale.ROOT));
         else return false;
      }catch(IllegalArgumentException ex){plugin.tell(p,"&e"+ex.getMessage());}
      return true;
   }
   static void choose(Profile data,String channel,String value){
      if(value.equals("reset")){data.selectedColors.remove(channel);return;}
      if(shade(value)==null || !data.colors.contains(channel+":"+value))
         throw new IllegalArgumentException("Unlock this color first with a Lucky Bag voucher.");
      data.selectedColors.put(channel,value);
   }
   private void apply(Player p,String id,String value){
      var data=plugin.profile(p);
      var previous=data.selectedColors.get(id);
      choose(data,id,value);
      try{plugin.store().saveProfile(data);}
      catch(RuntimeException failure){
         if(previous==null)data.selectedColors.remove(id);else data.selectedColors.put(id,previous);
         plugin.report(p,failure);return;
      }
      plugin.refresh(p);p.closeInventory();
      plugin.tell(p,"&a"+title(id)+" color &f• "+color(data,id,"&f")+(value.equals("reset")?"Default":title(value)));
   }
   private void menu(Player p,String id){
      var data=plugin.profile(p);
      var ui=plugin.menus();var s=ui.screen(p,45,title(id)+" colors",null);
      int i=0;
      for(var c:PALETTE){
         String key=key(c);
         boolean owned=data.colors.contains(id+":"+key),active=key.equals(data.selectedColors.get(id));
         var item=Style.item(owned?Material.LIME_DYE:Material.GRAY_DYE,c+"■ &f"+title(key),
            active?"&aSelected":owned?"&aClick to apply":"&7Locked • Find a Lucky Bag voucher");
         ui.button(s,10+(i%7)+9*(i/7)+(i>=14?2:0),item,click->apply(p,id,key));i++;
      }
      ui.button(s,40,Style.item(Material.MILK_BUCKET,"&fReset to default"),click->apply(p,id,"reset"));
      ui.show(p,s);
   }
   @Override public List<String> onTabComplete(CommandSender sender,Command cmd,String label,String[] a){
      if(!(sender instanceof Player p)||a.length!=1)return List.of();
      var owned=plugin.profile(p).colors;
      var result=new ArrayList<String>();result.add("reset");
      for(var c:PALETTE)if(owned.contains(channel(cmd)+":"+key(c)))result.add(key(c));
      return result;
   }
}
