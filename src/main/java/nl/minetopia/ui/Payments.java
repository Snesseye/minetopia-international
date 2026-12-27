package nl.minetopia.ui;

import java.util.*;
import net.md_5.bungee.api.chat.*;
import nl.minetopia.MinetopiaPlugin;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import static nl.minetopia.ui.Style.*;

public final class Payments implements Listener {
   private final MinetopiaPlugin plugin;
   private final Menus ui;
   private final Map<UUID,Request> requests = new HashMap<>();
   private final Map<UUID,Long> cooldown = new HashMap<>();
   private final Map<UUID,Long> punches = new HashMap<>();
   private record Request(UUID merchant, Location terminal, long amount, long expires, String merchantName, String code) {}

   public Payments(MinetopiaPlugin plugin) {
      this.plugin = plugin;
      this.ui = plugin.menus();
   }

   public ItemStack pass() {
      return nl.minetopia.Gear.model(item(Material.LIME_DYE, "&a&l"+plugin.getConfig().getString("items.pass","Bank pass"), "&7Punch to check your balance.", "&7Confirm payment requests in chat.","&7Available at city ATMs."),"pass");
   }

   private boolean balance(Player p) {
      if (!plugin.active(p.getWorld()) || p.getInventory().getItemInMainHand().getType() != Material.LIME_DYE) return false;
      long now = System.currentTimeMillis();
      if (now - punches.getOrDefault(p.getUniqueId(), 0L) >= 500) {
         plugin.tell(p, "&aBank balance &8• &f" + Style.balance(plugin.profile(p)));
         punches.put(p.getUniqueId(), now);
      }
      return true;
   }

   @EventHandler(priority=EventPriority.LOWEST)
   public void punch(PlayerInteractEvent e) {
      if (e.getHand() == EquipmentSlot.HAND && (e.getAction() == Action.LEFT_CLICK_AIR || e.getAction() == Action.LEFT_CLICK_BLOCK)
            && balance(e.getPlayer())) e.setCancelled(true);
   }

   @EventHandler(priority=EventPriority.LOWEST)
   public void attack(EntityDamageByEntityEvent e) {
      if (e.getDamager() instanceof Player p && e.getCause() == org.bukkit.event.entity.EntityDamageEvent.DamageCause.ENTITY_ATTACK
         && balance(p)) e.setCancelled(true);
   }

   @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
   public void terminal(PlayerInteractEvent event) {
      Block b = event.getClickedBlock();
      if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK
         || b == null || b.getType() != Material.PURPUR_STAIRS || !plugin.active(b.getWorld()) || plugin.isWand(event.getItem())) return;
      event.setCancelled(true);
      Player p = event.getPlayer();
      if (valid(p, b.getLocation())) people(p,b.getLocation(),0);
      else plugin.tell(p,"&cOnly owners and members of this terminal’s plot can request payments.");
   }

   boolean valid(Player p, Location l) {
      return p != null && p.isOnline() && !p.isDead() && p.getWorld() == l.getWorld() && plugin.active(p.getWorld())
         && p.getLocation().distanceSquared(l.clone().add(.5,.5,.5)) <= 36 && l.getBlock().getType() == Material.PURPUR_STAIRS
         && authorized(p,l);
   }

   private boolean authorized(Player merchant,Location terminal) {
      // Building privileges never grant permission to collect money for a shop.
      var plot=plugin.plots().at(terminal);
      return plot!=null && plot.allows(merchant.getUniqueId());
   }

   boolean nearby(Player seller, Player payer, Location l) {
      double radius = plugin.getConfig().getDouble("payments.radius",10);
      return payer != null && payer.isOnline() && !payer.isDead() && !seller.getUniqueId().equals(payer.getUniqueId())
         && payer.getWorld() == l.getWorld() && seller.canSee(payer)
         && payer.getLocation().distanceSquared(l.clone().add(.5,.5,.5)) <= radius * radius;
   }

   public void tick() {
      for (Player p : Bukkit.getOnlinePlayers()) {
         if (p.getOpenInventory().getTopInventory().getHolder() instanceof Menus.Screen screen && screen.live != null)
            screen.live.run();
      }
      long now = System.currentTimeMillis();
      requests.entrySet().removeIf(entry -> {
         Request r = entry.getValue();
         if (now < r.expires && valid(Bukkit.getPlayer(r.merchant),r.terminal)
            && nearby(Bukkit.getPlayer(r.merchant),Bukkit.getPlayer(entry.getKey()),r.terminal)) return false;
         notifyBoth(entry.getKey(),r,"&7Payment request for " + money(r.amount) + " expired or left range.");
         return true;
      });
   }

   private void people(Player p, Location l, int page) {
      Menus.Screen screen = ui.screen(p,54,"&8Terminal  /  &5Customers",null);
      screen.live = new Runnable() {
         List<UUID> previous;
         public void run() {
            if (!valid(p,l)) { p.closeInventory(); return; }
            var list = p.getWorld().getPlayers().stream().filter(other -> nearby(p,other,l))
               .sorted(Comparator.comparing(Player::getName)).toList();
            var ids = list.stream().map(Player::getUniqueId).toList();
            if (ids.equals(previous)) return;
            previous = ids;
            int last = Math.max(0,(ids.size()-1)/28);
            int current = Math.min(page,last);
            var inv = screen.getInventory();
            inv.clear();
            screen.actions.clear();
            inv.setItem(4,item(Material.PURPUR_STAIRS,"&d&lSelect a customer",
               "&7Within &f" + plugin.getConfig().getDouble("payments.radius",10) + " blocks &8• &f" + ids.size() + " nearby",
               "&7Page " + (current+1) + " / " + (last+1)));
            if (ids.isEmpty()) inv.setItem(22,item(Material.CLOCK,"&fWaiting for customers","&7This list updates automatically."));
            for (int i=0;i<28 && current*28+i<ids.size();i++) {
               Player other = list.get(current*28+i);
               UUID id = other.getUniqueId();
               ui.button(screen,10+i+i/7*2,ui.head(id,"&f" + other.getName(),"&dChoose amount →"), c -> amount(p,l,id,0));
            }
            if (current>0) ui.button(screen,45,item(Material.ARROW,"&fPrevious"), c -> people(p,l,current-1));
            if (current<last) ui.button(screen,53,item(Material.ARROW,"&fNext"), c -> people(p,l,current+1));
            ui.button(screen,49,item(Material.BARRIER,"&cClose"), c -> p.closeInventory());
            if (p.getOpenInventory().getTopInventory().getHolder()==screen) {
               MenuArt.decorate(screen);
               p.getOpenInventory().setTitle(MenuArt.layout(screen));
            }
         }
      };
      screen.live.run();
      ui.show(p,screen);
   }

   private void amount(Player p, Location l, UUID id, long value) {
      Player buyer = Bukkit.getPlayer(id);
      if (!valid(p,l) || !nearby(p,buyer,l)) { p.closeInventory(); return; }
      Menus.Screen s = ui.screen(p,45,"Terminal / " + buyer.getName() + "  /  &5" + money(value),null);
      s.live = () -> { if (!valid(p,l) || !nearby(p,Bukkit.getPlayer(id),l)) p.closeInventory(); };
      s.getInventory().setItem(4,ui.head(id,"&f" + buyer.getName(),"&7To pay &f" + money(value)));
      long[] steps = {1,5,10,50,100,500,1000};
      for (int i=0;i<steps.length;i++) {
         long step = steps[i];
         for (int sign : new int[]{1,-1}) {
            boolean plus = sign == 1;
            Material icon = step < 100
               ? (plus ? Material.LIME_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE)
               : (plus ? Material.LIME_CONCRETE : Material.RED_CONCRETE);
            String prefix = plus ? "&a+ " : "&c− ";
            ItemStack button = item(icon,prefix + money(step),"&7Shift click  " + prefix + money(10*step));
            button.setAmount((int)(step >= 100 ? step/100 : step));
            ui.button(s,(plus?10:19)+i,button,c -> amount(p,l,id,
               Math.clamp(value + sign*step*(c.isShiftClick()?10:1),0L,plugin.maximumBalance())));
         }
      }
      s.getInventory().setItem(31,item(Material.BOOK,"&fAdjust the total","&aGreen adds &7• &cRed subtracts",
         "&7Hover for the exact value.","&7Shift click for ten times the amount."));
      ui.button(s,36,item(Material.ARROW,"&fCustomers"), c -> people(p,l,0));
      ui.button(s,38,item(Material.PAPER,"&eReset"), c -> amount(p,l,id,0));
      ui.button(s,42,item(Material.LIME_DYE,"&aRequest " + money(value),"&7The customer must approve first."), c -> request(p,l,id,value));
      ui.show(p,s);
   }

   void request(Player seller, Location l, UUID id, long value) {
      Player buyer = Bukkit.getPlayer(id);
      if (value <= 0 || value > plugin.maximumBalance()) throw new IllegalArgumentException("Choose a valid amount first.");
      if (!valid(seller,l) || !nearby(seller,buyer,l)) throw new IllegalArgumentException("Customer or terminal out of range.");
      long now = System.currentTimeMillis();
      if (requests.containsKey(id)) throw new IllegalArgumentException("This customer is already reviewing a request.");
      if (cooldown.getOrDefault(seller.getUniqueId(),0L)>now) throw new IllegalArgumentException("Wait before sending another request.");
      long seconds = plugin.getConfig().getInt("payments.expiry-seconds",60);
      String code = UUID.randomUUID().toString().substring(0,8);
      requests.put(id,new Request(seller.getUniqueId(),l.clone(),value,now+seconds*1000L,seller.getName(),code));
      cooldown.put(seller.getUniqueId(),now+plugin.getConfig().getInt("payments.request-cooldown-seconds",5)*1000L);
      seller.closeInventory();
      plugin.tell(seller,"&7Requested &f" + money(value) + " &7from &f" + buyer.getName() + "&7.");
      plugin.tell(buyer,"&f" + seller.getName() + " &7requests &f" + money(value) + " &7from your bank. &f" + seconds + "s");
      TextComponent yes = new TextComponent(color("&a[Confirm] /payment confirm " + seller.getName()));
      TextComponent no = new TextComponent(color("&c[Decline] /payment decline " + seller.getName()));
      yes.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/minetopia:payment confirm " + seller.getName()+" "+code));
      no.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/minetopia:payment decline " + seller.getName()+" "+code));
      buyer.spigot().sendMessage(yes,new TextComponent("   "),no);
   }

   public List<String> awaiting(Player p){
      var r=requests.get(p.getUniqueId());
      return r==null || r.expires<=System.currentTimeMillis()?List.of():List.of(r.merchantName);
   }

   public void answer(Player buyer, String[] args) {
      UUID id = buyer.getUniqueId();
      Request r = requests.get(id);
      if (args.length<2 || args.length>3 || !Set.of("confirm","decline").contains(args[0].toLowerCase(Locale.ROOT)))
         throw new IllegalArgumentException("Use /payment confirm <player> or /payment decline <player>.");
      // Clicks also carry a hidden nonce so replaying an old prompt cannot pay a new bill.
      if (r==null || !r.merchantName.equalsIgnoreCase(args[1]) || args.length==3 && !r.code.equals(args[2]))
         throw new IllegalArgumentException("No matching payment request.");
      if (args[0].equalsIgnoreCase("decline")) {
         requests.remove(id);
         notifyBoth(id,r,"&7Payment of " + money(r.amount) + " declined.");
         return;
      }
      Player seller = Bukkit.getPlayer(r.merchant);
      if (System.currentTimeMillis() >= r.expires || !valid(seller,r.terminal) || !nearby(seller,buyer,r.terminal)) {
         requests.remove(id);
         notifyBoth(id,r,"&cPayment expired or out of range.");
         return;
      }
      if (plugin.bank().pending(id) || plugin.bank().pending(r.merchant)) throw new IllegalArgumentException("Account awaiting recovery.");
      requests.remove(id);
      try {
         plugin.store().transfer(plugin.profile(buyer),plugin.profile(seller),r.amount,plugin.maximumBalance());
      } catch (IllegalArgumentException ex) {
         plugin.tell(seller,"&cPayment could not be completed.");
         throw ex;
      }
      plugin.getLogger().info("CARD " + id + " to " + r.merchant + " " + r.amount);
      plugin.tell(buyer,"&aPaid &f" + money(r.amount) + " &ato &f" + seller.getName());
      plugin.tell(seller,"&aReceived &f" + money(r.amount) + " &afrom &f" + buyer.getName());
      plugin.refresh(buyer);
      plugin.refresh(seller);
   }

   private void notifyBoth(UUID id, Request r, String message) {
      for (UUID who : List.of(id,r.merchant)) {
         Player p = Bukkit.getPlayer(who);
         if (p != null) plugin.tell(p,message);
      }
   }

   @EventHandler
   public void quit(PlayerQuitEvent e) {
      UUID id = e.getPlayer().getUniqueId();
      punches.remove(id);
      cooldown.remove(id);
      requests.entrySet().removeIf(entry -> {
         if (!entry.getKey().equals(id) && !entry.getValue().merchant.equals(id)) return false;
         notifyBoth(entry.getKey(),entry.getValue(),"&7Payment cancelled on disconnect.");
         return true;
      });
   }
}
