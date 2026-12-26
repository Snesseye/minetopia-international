package nl.minetopia;

import java.util.*;
import nl.minetopia.ui.Style;
import org.bukkit.*;
import org.bukkit.block.ShulkerBox;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.BlockStateMeta;
import static nl.minetopia.Gear.*;

/** A suitcase GUI is a read-only mirror. The item itself is the only inventory of record. */
public final class Luggage implements Listener {
   private final MinetopiaPlugin plugin;
   public Luggage(MinetopiaPlugin plugin) { this.plugin=plugin; }

   public ItemStack suitcase() {
      ItemStack item=model(Style.item(Material.BROWN_SHULKER_BOX,"&6&l"+plugin.getConfig().getString("services.suitcase-name","Suitcase"),
         "&7Right-click to open 27 slots.","&eThe contents travel with this case."),"suitcase");
      var meta=item.getItemMeta();
      unique(meta);
      item.setItemMeta(meta);
      return item;
   }

   public static final class View implements InventoryHolder {
      final UUID user;
      final int slot;
      final String serial;
      final Location trash;
      final Inventory inventory;
      View(Player p,int slot,String serial,Location trash,String title) {
         this.user=p.getUniqueId();
         this.slot=slot;
         this.serial=serial;
         this.trash=trash;
         inventory=Bukkit.createInventory(this,27,trash!=null?Style.color(title):nl.minetopia.ui.MenuArt.title(title,27));
      }
      @Override public Inventory getInventory() { return inventory; }
   }

   private static ShulkerBox storage(ItemStack item) {
      return (ShulkerBox)((BlockStateMeta)item.getItemMeta()).getBlockState();
   }

   static boolean caseItem(ItemStack item) {
      return item!=null && item.getType()==Material.BROWN_SHULKER_BOX && item.getAmount()==1 && kind(item).equals("suitcase");
   }

   @EventHandler(priority=EventPriority.HIGHEST)
   public void use(PlayerInteractEvent e) {
      if (e.getAction()!=Action.RIGHT_CLICK_BLOCK && e.getAction()!=Action.RIGHT_CLICK_AIR) return;
      Player p=e.getPlayer();
      boolean city=plugin.active(p.getWorld());
      if (city && e.getClickedBlock()!=null && e.getClickedBlock().getType()==Material.DROPPER
         && plugin.getConfig().getBoolean("services.trashcans",true) && !plugin.isWand(e.getItem())) {
         if (e.useInteractedBlock()==Event.Result.DENY) return;
         e.setCancelled(true);
         if (e.getHand()==EquipmentSlot.HAND) {
            var view=new View(p,-1,"",e.getClickedBlock().getLocation(),"Trash");
            if(plugin.getConfig().getBoolean("services.trash-art",true))for(int i=0;i<27;i++) {
               ItemStack tile=model(new ItemStack(Material.PAPER),"trash_"+i);
               var meta=tile.getItemMeta();
               meta.setHideTooltip(true);
               tile.setItemMeta(meta);
               view.inventory.setItem(i,tile);
            }
            p.openInventory(view.inventory);
            plugin.tell(p,"&cTrash can &7• Drop an item in the top panel or shift-click to delete it permanently.");
         }
         return;
      }
      if (!caseItem(e.getItem())) return;
      if (city && e.getClickedBlock()!=null && (e.getClickedBlock().getType()==Material.PURPUR_STAIRS
         || e.getClickedBlock().getType()==Material.RED_SANDSTONE_STAIRS)) return;
      e.setCancelled(true);
      if (e.getHand()!=EquipmentSlot.HAND || !city || !plugin.getConfig().getBoolean("services.suitcases",true)
          || p.getGameMode()==GameMode.SPECTATOR) return;
      ItemStack item=p.getInventory().getItemInMainHand();
      if (!caseItem(item) || serial(item).isEmpty()) return;
      var view=new View(p,p.getInventory().getHeldItemSlot(),serial(item),null,
         "&8"+plugin.getConfig().getString("services.suitcase-name","Suitcase")+"  /  &6Transfer");
      view.inventory.setContents(storage(item).getInventory().getContents());
      p.openInventory(view.inventory);
      plugin.tell(p,"&6Suitcase &7• Click to move a stack. Right-click to move one.");
   }

   boolean usable(Player p,View v) {
      if (!v.user.equals(p.getUniqueId()) || !plugin.active(p.getWorld()) || p.isDead() || p.getGameMode()==GameMode.SPECTATOR) return false;
      if (v.trash!=null) return plugin.getConfig().getBoolean("services.trashcans",true) && v.trash.getWorld()==p.getWorld()
         && v.trash.distanceSquared(p.getLocation())<=49 && v.trash.getBlock().getType()==Material.DROPPER;
      ItemStack held=p.getInventory().getItem(v.slot);
      return plugin.getConfig().getBoolean("services.suitcases",true) && p.getInventory().getHeldItemSlot()==v.slot
         && caseItem(held) && serial(held).equals(v.serial);
   }

   private void discardCash(Player player,ItemStack stack) {
      if(empty(stack)||!stack.hasItemMeta())return;
      long value=markedValue(stack);
      if(caseItem(stack)) for(ItemStack item:storage(stack).getInventory().getStorageContents())
         if(!empty(item))value=Math.addExact(value,markedValue(item));
      if(value>0){
         var account=plugin.profile(player);
         account.netCashIssued=Math.subtractExact(account.netCashIssued,value);
         account.dirty=true;
      }
   }
   private long markedValue(ItemStack item) {
      var unit=plugin.cash().values().get(item.getType());
      return unit!=null && plugin.cash().matches(item,item.getType())?unit*item.getAmount():0;
   }

   static boolean empty(ItemStack i) { return i==null || i.getType()==Material.AIR || i.getAmount()<1; }

   @EventHandler(priority=EventPriority.HIGHEST)
   public void click(InventoryClickEvent e) {
      if (!(e.getView().getTopInventory().getHolder() instanceof View v)) return;
      boolean denied=e.isCancelled();
      e.setCancelled(true);
      if (denied || !(e.getWhoClicked() instanceof Player p)) return;
      if (!usable(p,v)) { Bukkit.getScheduler().runTask(plugin,()->closeIfViewing(p,v)); return; }
      if (e.getRawSlot()<0 || !Set.of(ClickType.LEFT,ClickType.RIGHT,ClickType.SHIFT_LEFT,ClickType.SHIFT_RIGHT).contains(e.getClick())) return;
      boolean top=e.getRawSlot()<v.inventory.getSize();
      if (v.trash!=null) {
         if (top) {
            if (!empty(e.getCursor())) { discardCash(p,e.getCursor());e.getView().setCursor(null); }
         } else if (e.isShiftClick() && empty(e.getCursor())) { discardCash(p,e.getCurrentItem());e.setCurrentItem(null); }
         else if (!e.isShiftClick()) e.setCancelled(false);
         return;
      }
      if (!empty(e.getCursor()) || (!top && (e.getSlot()==v.slot || e.getSlot()<0 || e.getSlot()>=36))) return;
      var inv=p.getInventory();
      ItemStack[] player=inv.getStorageContents();
      ItemStack copy=player[v.slot].clone();
      ShulkerBox box=storage(copy);
      ItemStack[] contents=box.getInventory().getContents();
      if (top && !Objects.equals(contents[e.getSlot()],e.getCurrentItem())) {
         v.inventory.setContents(contents);
         return;
      }
      ItemStack source=(top ? contents : player)[e.getSlot()];
      if (empty(source)) return;
      if (!top && (source.getType().name().endsWith("SHULKER_BOX") || source.getType().name().endsWith("BUNDLE"))) {
         plugin.tell(p,"&7Nested storage cannot go inside a suitcase."); return;
      }
      if (!transfer(top ? contents : player,top ? player : contents,e.getSlot(),e.getClick().isRightClick()?1:source.getAmount())) {
         plugin.tell(p,"&7No room for this item."); return;
      }
      box.getInventory().setContents(contents);
      BlockStateMeta data=(BlockStateMeta)copy.getItemMeta();
      data.setBlockState(box);
      if (!copy.setItemMeta(data)) throw new IllegalStateException("Suitcase data could not be saved.");
      player[v.slot]=copy;
      inv.setStorageContents(player);
      v.inventory.setContents(contents);
      p.updateInventory();
   }

   public static boolean transfer(ItemStack[] from,ItemStack[] to,int slot,int limit) {
      ItemStack source=from[slot];
      if (empty(source) || limit<=0) return false;
      int count=Math.min(limit,source.getAmount()),left=count;
      for(int pass=0;pass<2 && left>0;pass++) {
         for(int i=0;i<to.length && left>0;i++) {
            boolean vacant=empty(to[i]);
            if (vacant!=(pass==1) || (!vacant && !source.isSimilar(to[i]))) continue;
            int current=vacant?0:to[i].getAmount();
            int add=Math.min(left,source.getMaxStackSize()-current);
            if (add<=0) continue;
            to[i]=source.clone();
            to[i].setAmount(current+add);
            left-=add;
         }
      }
      if (left==count) return false;
      int remaining=source.getAmount()-count+left;
      from[slot]=remaining==0?null:source.clone();
      if (remaining>0) from[slot].setAmount(remaining);
      return true;
   }

   private void closeIfViewing(Player p,View v) {
      if (p.getOpenInventory().getTopInventory().getHolder()==v) p.closeInventory();
   }
   public void tick() {
      for (Player p : Bukkit.getOnlinePlayers())
         if (p.getOpenInventory().getTopInventory().getHolder() instanceof View v && !usable(p,v)) p.closeInventory();
   }

   @EventHandler public void drag(InventoryDragEvent e) {
      if (e.getView().getTopInventory().getHolder() instanceof View) e.setCancelled(true);
   }
   @EventHandler public void drop(PlayerDropItemEvent e) {
      if (e.getPlayer().getOpenInventory().getTopInventory().getHolder() instanceof View v && v.trash==null && v.serial.equals(serial(e.getItemDrop().getItemStack()))) e.setCancelled(true);
   }
   @EventHandler public void swap(PlayerSwapHandItemsEvent e) {
      if (e.getPlayer().getOpenInventory().getTopInventory().getHolder() instanceof View v && v.trash==null) e.setCancelled(true);
   }
   @EventHandler public void place(BlockPlaceEvent e) { if (caseItem(e.getItemInHand())) e.setCancelled(true); }
   @EventHandler public void dispense(BlockDispenseEvent e) { if (caseItem(e.getItem())) e.setCancelled(true); }
}
