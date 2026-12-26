package nl.minetopia.ui;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import nl.minetopia.*;
import nl.minetopia.model.Motor;
import nl.minetopia.storage.AtomicFiles;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;

/** One live inventory per vehicle serial, including through packing and resale. */
public final class Trunks implements Listener {
   private final MinetopiaPlugin plugin;
   private final Map<UUID,View> open=new HashMap<>();
   Trunks(MinetopiaPlugin plugin){this.plugin=plugin;}

   private static final class View implements InventoryHolder {
      final Player player;
      final Motor motor;
      final BooleanSupplier nearby;
      final Inventory inventory;
      View(Player player,Motor motor,BooleanSupplier nearby){
         this.player=player;this.motor=motor;this.nearby=nearby;
         inventory=Bukkit.createInventory(this,motor.model().slots,MenuArt.title("Trunk  /  "+motor.model().title,motor.model().slots));
      }
      @Override public Inventory getInventory(){return inventory;}
   }
   Path file(Motor m){return plugin.getDataFolder().toPath().resolve("trunks").resolve(m.serial()+".yml");}
   ItemStack[] read(Motor m)throws Exception {
      var items=new ItemStack[m.model().slots];
      var path=file(m);
      if(Files.notExists(path))return items;
      var yaml=new YamlConfiguration();
      yaml.load(path.toFile());
      if(!m.model().id().equals(yaml.getString("model")))throw new IOException("Wrong vehicle model");
      var slots=yaml.getConfigurationSection("slots");
      if(slots==null)throw new IOException("Missing trunk inventory");
      for(String key:slots.getKeys(false)){
         int i=Integer.parseInt(key);
         var stack=slots.getItemStack(key);
         if(i<0 || i>=items.length || stack==null)throw new IOException("Invalid trunk slot");
         items[i]=stack;
      }
      return items;
   }
   void save(Motor motor,ItemStack[] contents)throws IOException {
      if(contents.length!=motor.model().slots)throw new IOException("Wrong trunk size");
      var yaml=new YamlConfiguration();
      yaml.set("model",motor.model().id());
      var slots=yaml.createSection("slots");
      for(int i=0;i<contents.length;i++)if(contents[i]!=null && contents[i].getType()!=org.bukkit.Material.AIR)
         slots.set(String.valueOf(i),contents[i]);
      AtomicFiles.write(file(motor),yaml.saveToString());
   }
   void open(Player player,Motor motor,BooleanSupplier nearby){
      if(open.containsKey(motor.serial()))throw new IllegalArgumentException("The trunk is already open.");
      var v=new View(player,motor,nearby);
      try{v.inventory.setContents(read(motor));}
      catch(Exception e){plugin.report(player,new IllegalStateException("Cannot read this trunk",e));return;}
      open.put(motor.serial(),v);
      if(player.openInventory(v.inventory)==null){open.remove(motor.serial(),v);return;}
      plugin.tell(player,"&bTrunk &7• Click a stack to transfer it. Right-click moves one.");
   }
   void close(UUID id){
      var v=open.remove(id);
      if(v!=null && v.player.getOpenInventory().getTopInventory().getHolder()==v)v.player.closeInventory();
   }
   void tick(){
      for(var v:List.copyOf(open.values()))if(!v.nearby.getAsBoolean())close(v.motor.serial());
   }
   @EventHandler public void close(InventoryCloseEvent e){
      if(e.getInventory().getHolder() instanceof View v)open.remove(v.motor.serial(),v);
   }
   @EventHandler public void drag(InventoryDragEvent e){
      if(e.getView().getTopInventory().getHolder() instanceof View)e.setCancelled(true);
   }
   @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
   public void click(InventoryClickEvent e){
      if(!(e.getView().getTopInventory().getHolder() instanceof View v))return;
      e.setCancelled(true);
      var p=v.player;
      if(p!=e.getWhoClicked() || open.get(v.motor.serial())!=v || !v.nearby.getAsBoolean())return;
      if(!Set.of(ClickType.LEFT,ClickType.RIGHT,ClickType.SHIFT_LEFT,ClickType.SHIFT_RIGHT).contains(e.getClick())
         || e.getCursor()!=null && !e.getCursor().getType().isAir() || e.getRawSlot()<0)return;
      var cargo=v.inventory.getContents();
      var player=p.getInventory().getStorageContents();
      boolean top=e.getRawSlot()<cargo.length;
      int slot=e.getSlot();
      var from=top?cargo:player;
      if(slot<0 || slot>=from.length || from[slot]==null || from[slot].getType().isAir())return;
      if(!top && Motor.Model.of(Gear.kind(from[slot]))!=null){
         plugin.tell(p,"&7You cannot store a vehicle inside another car.");return;
      }
      if(!Luggage.transfer(from,top?player:cargo,slot,e.isRightClick()?1:from[slot].getAmount())){
         plugin.tell(p,"&7No room for this item.");return;
      }
      try{save(v.motor,cargo);}
      catch(Exception ex){plugin.report(p,new IllegalStateException("Trunk transfer cancelled",ex));return;}
      p.getInventory().setStorageContents(player);
      v.inventory.setContents(cargo);
      p.updateInventory();
   }
}
