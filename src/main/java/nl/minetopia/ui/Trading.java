package nl.minetopia.ui;

import java.util.*;
import java.nio.file.*;
import java.io.IOException;
import nl.minetopia.*;
import nl.minetopia.bank.Cash;
import nl.minetopia.storage.AtomicFiles;
import net.md_5.bungee.api.chat.*;
import org.bukkit.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import static nl.minetopia.ui.Style.*;

/** Offers are mirrors of owned slots, never an escrow inventory. */
public final class Trading implements Listener {
   private final MinetopiaPlugin plugin;
   private final Menus ui;
   private final Path folder;
   private record Request(UUID from,String name,long expires,String nonce){}
   private final Map<UUID,Request> requests=new HashMap<>();
   private final Map<UUID,Long> cooldown=new HashMap<>();
   private final Map<UUID,Deal> deals=new HashMap<>();
   private static final int[] MINE={9,10,11,12,18,19,20,21,27,28,29,30};
   private static final int[] THEIRS={14,15,16,17,23,24,25,26,32,33,34,35};
   static final class Offer {
      final Player player;
      final Map<Integer,ItemStack> items=new LinkedHashMap<>();
      Menus.Screen screen;
      boolean ready;
      Offer(Player p){player=p;}
   }
   static final class Deal {
      final Offer a,b;
      final long expires;
      long changed;
      Deal(Player a,Player b,long expires){this.a=new Offer(a);this.b=new Offer(b);this.expires=expires;}
      Offer side(Player p){return a.player==p?a:b;}
      Offer other(Offer offer){return offer==a?b:a;}
      void reset(){a.ready=false;b.ready=false;changed=System.nanoTime();}
   }
   public Trading(MinetopiaPlugin plugin){
      this.plugin=plugin;ui=plugin.menus();folder=plugin.getDataFolder().toPath().resolve("trades");
   }
   public static void validate(ConfigurationSection cfg){
      long r=cfg.getLong("trading.radius"),seconds=cfg.getLong("trading.request-seconds"),timeout=cfg.getLong("trading.timeout-seconds");
      if(r<2 || r>16 || seconds<5 || seconds>120 || timeout<15 || timeout>600)
         throw new IllegalArgumentException("Use 2–16 blocks, 5–120 request seconds and a 15–600 second trade timeout.");
   }
   private boolean available(Player p){
      return p!=null && p.isOnline() && !p.isDead() && !plugin.cuffs().held(p)
         && (p.getGameMode()==GameMode.SURVIVAL || p.getGameMode()==GameMode.ADVENTURE);
   }
   private boolean near(Player a,Player b){
      double radius=plugin.getConfig().getDouble("trading.radius");
      return plugin.getConfig().getBoolean("trading.enabled") && available(a) && available(b) && a!=b
         && a.getWorld()==b.getWorld() && plugin.active(a.getWorld()) && a.canSee(b) && b.canSee(a)
         && a.getLocation().distanceSquared(b.getLocation())<=radius*radius;
   }
   @EventHandler(priority=EventPriority.LOW,ignoreCancelled=true)
   public void clickAt(PlayerInteractAtEntityEvent e){clickPlayer(e);}
   @EventHandler(priority=EventPriority.LOW,ignoreCancelled=true)
   public void clickPlayer(PlayerInteractEntityEvent e){
      if(e.getHand()!=EquipmentSlot.HAND || !(e.getRightClicked() instanceof Player other))return;
      Player p=e.getPlayer();
      if(!near(p,other) || p.isSneaking() || deals.containsKey(p.getUniqueId()))return;
      e.setCancelled(true);
      if(p.getOpenInventory().getTopInventory().getHolder() instanceof Menus.Screen)return;
      var s=ui.screen(p,27,"Trade / "+other.getName(),null);
      s.getInventory().setItem(11,ui.head(other.getUniqueId(),"&f"+other.getName(),"&7Nearby player"));
      ui.button(s,15,Gear.model(item(Material.PAPER,"&bTrade with "+other.getName(),"&7Both players review before exchanging.","&fClick to send a request."),"ui_basket"),
         click->request(p,other));
      ui.button(s,22,item(Material.BARRIER,"&cClose"),click->p.closeInventory());
      ui.show(p,s);
   }
   private void request(Player p,Player other){
      var id=p.getUniqueId();var target=other.getUniqueId();long now=System.currentTimeMillis();
      if(!near(p,other) || deals.containsKey(target) || deals.containsKey(id))throw new IllegalArgumentException("Player unavailable.");
      if(cooldown.getOrDefault(id,0L)>now || requests.containsKey(target))throw new IllegalArgumentException("Wait for the current request to end.");
      var r=new Request(id,p.getName(),now+1000L*plugin.getConfig().getInt("trading.request-seconds"),UUID.randomUUID().toString());
      requests.put(target,r);cooldown.put(id,now+5000);p.closeInventory();
      plugin.tell(p,"&7Trade request sent to &f"+other.getName());
      plugin.tell(other,"&f"+p.getName()+" &7wants to trade with you.");
      var accept=new TextComponent(color("&a[Accept trade] "));
      var decline=new TextComponent(color("&c[Decline]"));
      accept.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/minetopia:trade accept "+p.getName()+" "+r.nonce));
      decline.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/minetopia:trade decline "+p.getName()+" "+r.nonce));
      other.spigot().sendMessage(accept,decline);
   }
   public List<String> awaiting(Player p){var r=requests.get(p.getUniqueId());return r==null?List.of():List.of(r.name);}
   public void answer(Player p,String[] args){
      var id=p.getUniqueId();
      if(args.length==1 && args[0].equalsIgnoreCase("cancel")){
         var d=deals.get(id);
         if(d!=null)end(d,"&7Trade cancelled.");
         requests.entrySet().removeIf(e->e.getKey().equals(id)||e.getValue().from.equals(id));
         return;
      }
      var r=requests.get(id);
      if(args.length<2 || args.length>3 || r==null || !args[1].equalsIgnoreCase(r.name) ||
         args.length==3 && !r.nonce.equals(args[2]) || !Set.of("accept","decline").contains(args[0].toLowerCase(Locale.ROOT)))
         throw new IllegalArgumentException("No matching trade request.");
      requests.remove(id);
      var sender=Bukkit.getPlayer(r.from);
      if(args[0].equalsIgnoreCase("decline")){
         if(sender!=null)plugin.tell(sender,"&7Trade declined.");plugin.tell(p,"&7Trade declined.");return;
      }
      if(System.currentTimeMillis()>=r.expires || !near(p,sender) || deals.containsKey(id) || deals.containsKey(r.from))
         throw new IllegalArgumentException("Trade expired or out of range.");
      if(sender.getItemOnCursor().getType()!=Material.AIR || p.getItemOnCursor().getType()!=Material.AIR)
         throw new IllegalArgumentException("Clear both inventory cursors before starting a trade.");
      var d=new Deal(sender,p,System.currentTimeMillis()+plugin.getConfig().getInt("trading.timeout-seconds")*1000L);
      d.a.screen=ui.screen(sender,54,"Trade / "+p.getName(),null);
      d.b.screen=ui.screen(p,54,"Trade / "+sender.getName(),null);
      draw(d);
      deals.put(id,d);deals.put(r.from,d);
      requests.entrySet().removeIf(e->deals.containsKey(e.getKey())||deals.containsKey(e.getValue().from));
      ui.show(sender,d.a.screen);ui.show(p,d.b.screen);
      if(!valid(d))end(d,"&7Could not open both inventories.");
   }
   private boolean viewing(Offer o){return o.player.isOnline() && o.player.getOpenInventory().getTopInventory().getHolder()==o.screen;}
   private boolean valid(Deal d){
      return deals.get(d.a.player.getUniqueId())==d && deals.get(d.b.player.getUniqueId())==d &&
         System.currentTimeMillis()<d.expires && near(d.a.player,d.b.player) && viewing(d.a) && viewing(d.b);
   }
   private void draw(Deal d){
      for(var me:List.of(d.a,d.b)){
         var them=d.other(me);var inv=me.screen.getInventory();
         inv.setItem(1,ui.head(me.player.getUniqueId(),"&bYour offer","&7Click inventory stacks to offer.","&7Right-click adds one. Click above to remove."));
         inv.setItem(7,ui.head(them.player.getUniqueId(),"&f"+them.player.getName(),"&7Their offer • Read only"));
         inv.setItem(4,Gear.model(item(Material.PAPER,"&bReview both sides","&7Changes reset both confirmations.","&7Closing the window cancels safely."),"ui_lock"));
         inv.setItem(46,Gear.model(item(Material.PAPER,me.ready?"&aReady • Undo":"&aConfirm offer","&7Review every item first."),me.ready?"ui_check":"ui_accept"));
         inv.setItem(52,Gear.model(item(Material.PAPER,them.ready?"&aOther player ready":"&eWaiting for the other player"),them.ready?"ui_check":"ui_time"));
         inv.setItem(49,Gear.model(item(Material.PAPER,"&cCancel trade"),"ui_close"));
         for(int slot:MINE){me.screen.openSlots.set(slot);inv.setItem(slot,null);}
         for(int slot:THEIRS){me.screen.openSlots.set(slot);inv.setItem(slot,null);}
         MenuArt.decorate(me.screen);
         int i=0;
         for(var stack:me.items.values())inv.setItem(MINE[i++],stack.clone());
         i=0;
         for(var stack:them.items.values())inv.setItem(THEIRS[i++],stack.clone());
      }
   }
   @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
   public void offer(InventoryClickEvent e){
      if(!(e.getWhoClicked() instanceof Player p))return;
      var d=deals.get(p.getUniqueId());
      if(d==null)return;
      e.setCancelled(true);
      var me=d.side(p);
      if(!valid(d) || e.getView().getTopInventory().getHolder()!=me.screen || e.getRawSlot()<0 ||
         !Set.of(ClickType.LEFT,ClickType.RIGHT,ClickType.SHIFT_LEFT,ClickType.SHIFT_RIGHT).contains(e.getClick())
         || e.getCursor()!=null && e.getCursor().getType()!=Material.AIR)return;
      int raw=e.getRawSlot();
      if(raw==49){d.reset();Bukkit.getScheduler().runTask(plugin,()->end(d,"&7Trade cancelled."));return;}
      if(raw==46){
         if(d.a.items.isEmpty() && d.b.items.isEmpty())return;
         if(System.nanoTime()-d.changed<800000000L){plugin.tell(p,"&7The offer just changed. Review it before confirming.");return;}
         me.ready=!me.ready;
         draw(d);
         if(d.a.ready && d.b.ready){
            long revision=d.changed;
            Bukkit.getScheduler().runTask(plugin,()->{if(d.changed==revision && d.a.ready && d.b.ready && valid(d))commit(d);});
         }
         return;
      }
      if(raw>=54){
         int slot=e.getSlot();
         if(slot<0 || slot>=36 || me.items.size()>=12 && !me.items.containsKey(slot))return;
         var stack=p.getInventory().getItem(slot);
         if(stack==null || stack.getType()==Material.AIR || stack.getAmount()<1)return;
         var add=stack.clone();var old=me.items.get(slot);
         if(e.isRightClick())add.setAmount(Math.min(stack.getAmount(),old!=null && old.isSimilar(stack)?old.getAmount()+1:1));
         me.items.put(slot,add);
      }else{
         int i=0;while(i<MINE.length && MINE[i]!=raw)i++;
         if(i>=me.items.size())return;
         me.items.remove(new ArrayList<>(me.items.keySet()).get(i));
      }
      d.reset();draw(d);
   }
   static ItemStack[][] plan(ItemStack[] a,ItemStack[] b,Map<Integer,ItemStack> left,Map<Integer,ItemStack> right){
      var one=Cash.copy(a);var two=Cash.copy(b);
      reserve(one,left);reserve(two,right);
      give(one,right);give(two,left);
      return new ItemStack[][]{one,two};
   }
   private static void reserve(ItemStack[] slots,Map<Integer,ItemStack> items){
      items.forEach((slot,offer)->{
         var have=slots[slot];
         if(have==null || !have.isSimilar(offer) || have.getAmount()<offer.getAmount() || offer.getAmount()<1)
            throw new IllegalArgumentException("An offered item changed. Trade cancelled.");
         if(have.getAmount()==offer.getAmount())slots[slot]=null;else have.setAmount(have.getAmount()-offer.getAmount());
      });
   }
   private static void give(ItemStack[] dest,Map<Integer,ItemStack> items){
      for(var stack:items.values()){
         var single=new ItemStack[]{stack};
         if(!Luggage.transfer(single,dest,0,stack.getAmount()) || single[0]!=null)
            throw new IllegalArgumentException("Not enough inventory space. Trade cancelled.");
      }
   }
   private void commit(Deal d){
      var a=d.a.player;var b=d.b.player;
      boolean logged=false;
      try{
         if(plugin.bank().pending(a.getUniqueId()) || plugin.bank().pending(b.getUniqueId()))throw new IllegalArgumentException("Account recovery pending.");
         var after=plan(a.getInventory().getStorageContents(),b.getInventory().getStorageContents(),d.a.items,d.b.items);
         var path=folder.resolve(a.getUniqueId()+"_"+b.getUniqueId()+"_"+UUID.randomUUID()+".yml");
         var yaml=new YamlConfiguration();
         write(yaml,a,after[0]);write(yaml,b,after[1]);
         AtomicFiles.write(path,yaml.saveToString());logged=true;
         a.getInventory().setStorageContents(after[0]);b.getInventory().setStorageContents(after[1]);
         a.saveData();b.saveData();Files.delete(path);logged=false;
      }catch(Exception ex){
         end(d,logged?"&eReconnect to finish trade recovery.":"&7"+(ex instanceof IllegalArgumentException?ex.getMessage():"Trade cancelled."));
         if(logged){a.kickPlayer("Reconnect to finish your trade.");b.kickPlayer("Reconnect to finish your trade.");}
         if(!(ex instanceof IllegalArgumentException))plugin.getLogger().severe("Trade failed • "+ex.getMessage());
         return;
      }
      end(d,"&aTrade complete.");
   }
   private void write(YamlConfiguration yaml,Player p,ItemStack[] items){
      var section=yaml.createSection(p.getUniqueId().toString());
      section.set("size",items.length);
      for(int i=0;i<items.length;i++)if(items[i]!=null)section.set(""+i,items[i]);
   }
   public void recover(Player p){
      if(!Files.isDirectory(folder))return;
      String id=p.getUniqueId().toString();
      try(var logs=Files.newDirectoryStream(folder,"*"+id+"*.yml")){
         for(var file:logs){
            var yaml=new YamlConfiguration();yaml.load(file.toFile());
            var section=yaml.getConfigurationSection(id);
            if(section==null)continue;
            int n=p.getInventory().getStorageContents().length;
            if(section.getInt("size")!=n)throw new IOException("Unexpected inventory size");
            ItemStack[] after=new ItemStack[n];
            for(int i=0;i<n;i++)if(section.contains(""+i))after[i]=Objects.requireNonNull(section.getItemStack(""+i));
            p.getInventory().setStorageContents(after);p.saveData();
            yaml.set(id,null);
            if(yaml.getKeys(false).isEmpty())Files.delete(file);else AtomicFiles.write(file,yaml.saveToString());
            plugin.tell(p,"&aYour pending trade was recovered.");
         }
      }catch(Exception ex){throw new IllegalStateException("Trade recovery failed.",ex);}
   }
   private void end(Deal d,String message){
      if(!deals.remove(d.a.player.getUniqueId(),d))return;
      deals.remove(d.b.player.getUniqueId(),d);
      for(var o:List.of(d.a,d.b))if(o.player.isOnline()){
         if(viewing(o))o.player.closeInventory();
         plugin.tell(o.player,message);
      }
   }
   @EventHandler public void close(InventoryCloseEvent e){
      var d=deals.get(e.getPlayer().getUniqueId());
      if(d!=null && e.getInventory().getHolder()==d.side((Player)e.getPlayer()).screen){
         d.reset();Bukkit.getScheduler().runTask(plugin,()->end(d,"&7Trade cancelled."));
      }
   }
   @EventHandler public void drop(PlayerDropItemEvent e){if(deals.containsKey(e.getPlayer().getUniqueId()))e.setCancelled(true);}
   @EventHandler public void swap(PlayerSwapHandItemsEvent e){if(deals.containsKey(e.getPlayer().getUniqueId()))e.setCancelled(true);}
   @EventHandler public void quit(PlayerQuitEvent e){
      UUID id=e.getPlayer().getUniqueId();var d=deals.get(id);
      if(d!=null)end(d,"&7Trade cancelled.");
      requests.entrySet().removeIf(v->v.getKey().equals(id)||v.getValue().from.equals(id));
      cooldown.remove(id);
   }
   public void tick(){
      for(var d:Set.copyOf(deals.values()))if(!valid(d))end(d,"&7Trade ended. Your items stayed in your inventory.");
      requests.entrySet().removeIf(v->v.getValue().expires<=System.currentTimeMillis() || !near(Bukkit.getPlayer(v.getKey()),Bukkit.getPlayer(v.getValue().from)));
   }
   public void shutdown(){for(var d:Set.copyOf(deals.values()))end(d,"&7Trade cancelled.");}
}
