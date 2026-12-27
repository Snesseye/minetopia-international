package nl.minetopia.ui;

import java.nio.file.*;
import java.util.*;
import nl.minetopia.*;
import nl.minetopia.storage.AtomicFiles;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import static nl.minetopia.ui.Style.*;

public final class Vending implements Listener {
   private final MinetopiaPlugin plugin;
   private final Menus ui;
   private final Path file;
   private record Machine(UUID world,int x,int y,int z,int yaw){
      Location center(World w){return new Location(w,x+.5,y+1,z+.5,yaw,0);}
      boolean at(Block b){return b.getWorld().getUID().equals(world) && b.getX()==x && b.getZ()==z && (b.getY()==y || b.getY()==y+1);}
   }
   private final Map<Machine,ItemDisplay> machines=new LinkedHashMap<>();
   private final Set<ItemDisplay> snacks=new HashSet<>();
   enum Meal {
      APPLE("Orchard apple"),BREAD("Bakery loaf"),COOKIE("Chocolate chip"),BAKED_POTATO("Jacket potato"),
      COOKED_BEEF("Grilled steak"),GOLDEN_CARROT("Gold rush");
      final String title;
      Meal(String title){this.title=title;}
      String path(){return "vending."+name().toLowerCase(Locale.ROOT).replace('_','-');}
      ItemStack make(String... lore){
         return Gear.model(Style.item(Material.valueOf(name()),"&6"+title,lore),"food_"+name().toLowerCase(Locale.ROOT));
      }
   }
   public static void validate(ConfigurationSection cfg){
      int discount=cfg.getInt("vending.warehouse-discount-percent",25);
      if(discount<0 || discount>90)throw new IllegalArgumentException("Warehouse discount must be between 0 and 90 percent.");
      for(var m:Meal.values())if(cfg.getLong(m.path())<1 || cfg.getLong(m.path())>1000000)
         throw new IllegalArgumentException("Set each snack price between 1 and 1,000,000.");
   }
   public Vending(MinetopiaPlugin plugin){
      this.plugin=plugin;ui=plugin.menus();file=plugin.getDataFolder().toPath().resolve("vending.yml");
   }
   static ItemStack item(){
      var stack=Gear.model(Style.item(Material.PAPER,"&6&lNight Bite  &fVending machine","&7Staff • Right-click the ground.","&7Sneak-click to pack the machine."),"vending");
      var meta=stack.getItemMeta();meta.setMaxStackSize(1);stack.setItemMeta(meta);return stack;
   }
   public void load()throws Exception{
      if(Files.notExists(file))return;
      var yaml=new YamlConfiguration();yaml.load(file.toFile());
      for(String entry:yaml.getStringList("locations")){
         String[] a=entry.split(",");
         machines.put(new Machine(UUID.fromString(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2]),Integer.parseInt(a[3]),Integer.parseInt(a[4])),null);
      }
   }
   private void save(){
      var yaml=new YamlConfiguration();
      yaml.set("locations",machines.keySet().stream().map(m->m.world+","+m.x+","+m.y+","+m.z+","+m.yaw).toList());
      try{AtomicFiles.write(file,yaml.saveToString());}
      catch(Exception ex){throw new IllegalStateException("Cannot save vending machines.",ex);}
   }
   private ItemDisplay display(Location at,ItemStack stack){
      var v=at.getWorld().spawn(at,ItemDisplay.class,d->{
         d.setPersistent(false);d.setInvulnerable(true);d.setGravity(false);d.setViewRange(1.6f);
         d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);d.setItemStack(stack);
      });
      if(!v.isValid())throw new IllegalArgumentException("Display placement was blocked here.");
      return v;
   }
   public void tick(){
      for(var entry:machines.entrySet()){
         var m=entry.getKey();
         var w=Bukkit.getWorld(m.world);
         if(w==null || !w.isChunkLoaded(m.x>>4,m.z>>4))continue;
         if(entry.getValue()==null || !entry.getValue().isValid())entry.setValue(display(m.center(w),item()));
      }
   }
   public void shutdown(){
      for(var v:machines.values())if(v!=null)v.remove();
      for(var v:snacks)v.remove();
   }
   private Machine find(Block b){
      if(b.getType()!=Material.BARRIER)return null;
      for(var m:machines.keySet())if(m.at(b))return m;
      return null;
   }
   @EventHandler(ignoreCancelled=true) public void protect(BlockBreakEvent e){
      if(find(e.getBlock())!=null && !nl.minetopia.plot.Plots.bypasses(e.getPlayer()))e.setCancelled(true);
   }
   @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
   public void dismantle(BlockBreakEvent e){
      var m=find(e.getBlock());
      if(m==null)return;
      var world=e.getBlock().getWorld();
      Bukkit.getScheduler().runTask(plugin,()->{
         if(!e.isCancelled() && machines.containsKey(m) && e.getBlock().getType()!=Material.BARRIER)remove(world,m);
      });
   }
   @EventHandler(priority=EventPriority.LOW,ignoreCancelled=true)
   public void use(PlayerInteractEvent e){
      var b=e.getClickedBlock();
      if(b==null || e.getAction()!=Action.RIGHT_CLICK_BLOCK || e.getHand()!=EquipmentSlot.HAND)return;
      var m=find(b);
      var p=e.getPlayer();var w=p.getWorld();
      boolean placing=Gear.kind(e.getItem()).equals("vending");
      if(m==null && !placing)return;
      e.setCancelled(true);
      if(p.getGameMode()==GameMode.SPECTATOR)return;
      try{
         if(m!=null){
            if(p.isSneaking() && p.hasPermission("minetopia.staff"))pack(p,m);
            else if(valid(p,m))shop(p,m);
            return;
         }
         if(!p.hasPermission("minetopia.staff") || !plugin.active(w))return;
         var base=b.getRelative(BlockFace.UP);
         if(e.getBlockFace()!=BlockFace.UP || !b.getType().isSolid() || base.getY()+1>=w.getMaxHeight()
            || !base.getType().isAir() || !base.getRelative(BlockFace.UP).getType().isAir() || e.getItem().getAmount()!=1
            || !w.getNearbyEntities(base.getLocation().add(.5,1,.5),.49,.99,.49).isEmpty())
            throw new IllegalArgumentException("Choose two free blocks above a solid floor.");
         if(!plugin.plots().allowed(p,base.getLocation()) || !plugin.plots().allowed(p,base.getRelative(BlockFace.UP).getLocation()))
            throw new IllegalArgumentException("You need building access here.");
         int yaw=Math.round((p.getLocation().getYaw()+180)/90)*90;
         m=new Machine(w.getUID(),base.getX(),base.getY(),base.getZ(),yaw);
         var visual=display(m.center(w),item());
         machines.put(m,visual);
         try{save();}catch(RuntimeException ex){machines.remove(m);visual.remove();throw ex;}
         base.setType(Material.BARRIER,false);base.getRelative(BlockFace.UP).setType(Material.BARRIER,false);
         p.getInventory().setItemInMainHand(null);
         plugin.tell(p,"&aNight Bite installed.");
      }catch(IllegalArgumentException ex){plugin.tell(p,"&7"+ex.getMessage());}
       catch(RuntimeException ex){plugin.report(p,ex);}
   }
   private void pack(Player p,Machine m){
      int free=p.getInventory().firstEmpty();
      if(free<0)throw new IllegalArgumentException("Free a slot first.");
      var stack=item();
      remove(p.getWorld(),m);
      p.getInventory().setItem(free,stack);
   }
   private void remove(World world,Machine m){
      var display=machines.remove(m);
      try{save();}catch(RuntimeException ex){machines.put(m,display);throw ex;}
      if(display!=null)display.remove();
      for(int y=m.y;y<=m.y+1;y++){
         var b=world.getBlockAt(m.x,y,m.z);
         if(b.getType()==Material.BARRIER)b.setType(Material.AIR,false);
      }
   }
   private boolean valid(Player p,Machine m){
      return machines.containsKey(m) && plugin.getConfig().getBoolean("vending.enabled",true) && p.isOnline() && !p.isDead()
         && plugin.active(p.getWorld()) && p.getWorld().getUID().equals(m.world)
         && p.getLocation().distanceSquared(m.center(p.getWorld()))<=36;
   }
   private void shop(Player p,Machine m){
      if(!valid(p,m))return;
      var s=ui.screen(p,45,"Night Bite / Menu",null);
      s.live=()->{if(!valid(p,m))p.closeInventory();};
      s.getInventory().setItem(4,Style.item(Material.GOLD_INGOT,"&fBank  &a"+Style.balance(plugin.profile(p)),"&7Choose a snack to review."));
      int i=0;
      for(var meal:Meal.values()){
         long price=plugin.getConfig().getLong(meal.path());
         ui.button(s,new int[]{11,13,15,20,22,24}[i++],meal.make("&f"+money(price),"&7Click to review"),click->confirm(p,m,meal,price));
      }
      ui.button(s,40,Style.item(Material.BARRIER,"&cClose"),click->p.closeInventory());
      ui.show(p,s);
   }
   private void confirm(Player p,Machine m,Meal meal,long price){
      if(!valid(p,m))return;
      var s=ui.screen(p,36,"Night Bite / Order",null);
      s.live=()->{if(!valid(p,m))p.closeInventory();};
      s.getInventory().setItem(13,meal.make("&7Price  &f"+money(price),"&7Bank  &f"+Style.balance(plugin.profile(p))));
      ui.button(s,20,Style.item(Material.ARROW,"&fBack to menu"),click->shop(p,m));
      ui.button(s,24,Style.item(Material.LIME_DYE,"&aBuy "+meal.title,"&fPay "+money(price)+" from your bank"),click->{
         if(!valid(p,m) || plugin.getConfig().getLong(meal.path())!=price){shop(p,m);return;}
         var food=meal.make("&7Night Bite");
         plugin.bank().purchaseFood(p,food,price);
         p.closeInventory();plugin.refresh(p);
         plugin.tell(p,"&6Night Bite &8• &f"+meal.title+" &7−"+money(price));
         dispense(m,p.getWorld(),food);
      });
      ui.show(p,s);
   }
   private void dispense(Machine m,World w,ItemStack food){
      var at=m.center(w);
      at.add(at.getDirection().multiply(.53)).subtract(0,.1,0);
      var packet=display(at,food);
      snacks.add(packet);
      var t=packet.getTransformation();t.getScale().set(.44f);packet.setTransformation(t);
      packet.setTeleportDuration(8);
      w.playSound(at,Sound.BLOCK_DISPENSER_DISPENSE,.44f,1.34f);
      Bukkit.getScheduler().runTaskLater(plugin,()->packet.teleport(at.clone().subtract(0,.56,0)),2);
      Bukkit.getScheduler().runTaskLater(plugin,()->{
         packet.remove();snacks.remove(packet);w.playSound(at,Sound.ENTITY_ITEM_PICKUP,.38f,1.28f);
      },14);
   }
}
