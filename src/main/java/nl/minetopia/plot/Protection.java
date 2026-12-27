package nl.minetopia.plot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import nl.minetopia.MinetopiaPlugin;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.DoubleChest;
import org.bukkit.entity.AnimalTamer;
import org.bukkit.entity.Entity;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.Event.Result;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockDispenseArmorEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFertilizeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockMultiPlaceEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.block.EntityBlockFormEvent;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.block.SpongeAbsorbEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityInteractEvent;
import org.bukkit.event.entity.PlayerLeashEntityEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.hanging.HangingBreakEvent;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerHarvestBlockEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerShearEntityEvent;
import org.bukkit.event.player.PlayerTakeLecternBookEvent;
import org.bukkit.event.player.PlayerUnleashEntityEvent;
import org.bukkit.event.vehicle.VehicleDamageEvent;
import org.bukkit.event.vehicle.VehicleDestroyEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;
import org.bukkit.event.world.StructureGrowEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.projectiles.ProjectileSource;

public final class Protection implements Listener {
   private final MinetopiaPlugin plugin;
   private final Map<UUID, Long> notices = new HashMap<>();

   public Protection(MinetopiaPlugin var1) {
      this.plugin = var1;
   }

   private boolean protectedAt(Location var1) {
      return var1.getWorld() != null && this.plugin.active(var1.getWorld());
   }

   public boolean denied(Player var1, Location var2) {
      if (this.plugin.plots().allowed(var1, var2)) {
         return false;
      } else {
         long var3 = System.currentTimeMillis();
         if (var3 - this.notices.getOrDefault(var1.getUniqueId(), 0L) > 1500L) {
            this.notices.put(var1.getUniqueId(), var3);
            if (this.plugin.plots().at(var2) != null && !this.plugin.plots().at(var2).civic) {
               this.plugin.tell(var1, "&cYou need a house key to use or change this property.");
            }
         }

         return true;
      }
   }

   private boolean interactionDenied(Player p, Location loc){
      var plot=plugin.plots().at(loc);
      if((plot==null || plot.civic) && plugin.getConfig().getBoolean("protection.public-controls",true))return false;
      return denied(p,loc);
   }

   public boolean containerAllowed(Player var1, InventoryHolder var2) {
      if (var2 == var1) return true;
      if (!(var2 instanceof DoubleChest var3)) {
         if (var2 instanceof BlockState var5) {
            return !interactionDenied(var1,var5.getLocation());
         } else {
            return var2 instanceof Entity var4 ? !interactionDenied(var1,var4.getLocation()) : true;
         }
      } else {
         return this.containerAllowed(var1, var3.getLeftSide()) && this.containerAllowed(var1, var3.getRightSide());
      }
   }

   private Player actor(Entity var1) {
      if (var1 instanceof Player var8) {
         return var8;
      } else {
         Projectile var4;
         ProjectileSource var5;
         if (var1 instanceof Projectile && (var5 = (var4 = (Projectile)var1).getShooter()) instanceof Player) {
            Player var7 = (Player)var5;
            return var7;
         } else {
            Tameable var2;
            AnimalTamer var3;
            if (var1 instanceof Tameable && (var3 = (var2 = (Tameable)var1).getOwner()) instanceof Player) {
               Player var6 = (Player)var3;
               return var6;
            } else {
               return null;
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void breakBlock(BlockBreakEvent var1) {
      if (Regrowth.mineable(plugin,var1.getPlayer(),var1.getBlock()))return;
      if (Regrowth.publicPlant(plugin, var1.getPlayer(), var1.getBlock())) {
         var1.setDropItems(false);
         var1.setExpToDrop(0);
         return;
      }
      if (this.denied(var1.getPlayer(), var1.getBlock().getLocation())) {
         var1.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void openSign(org.bukkit.event.player.PlayerSignOpenEvent e) {
      if(!plugin.plots().allowed(e.getPlayer(),e.getSign().getLocation()))e.setCancelled(true);
   }

   @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
   public void sign(SignChangeEvent var1) {
      if (this.denied(var1.getPlayer(), var1.getBlock().getLocation())) {
         var1.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void place(BlockPlaceEvent var1) {
      if (this.plugin.cash().marked(var1.getItemInHand()) || this.denied(var1.getPlayer(), var1.getBlock().getLocation())) {
         var1.setCancelled(true);
      }

      if (var1 instanceof BlockMultiPlaceEvent var2) {
         for (BlockState var4 : var2.getReplacedBlockStates()) {
            if (this.denied(var1.getPlayer(), var4.getLocation())) {
               var1.setCancelled(true);
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void interact(PlayerInteractEvent event) {
      Block block = event.getClickedBlock();
      if (block == null || !plugin.active(block.getWorld()) || plugin.isWand(event.getItem())) return;
      Player player = event.getPlayer();
      Material type = block.getType();
      Location here = block.getLocation();
      boolean right = event.getAction() == Action.RIGHT_CLICK_BLOCK;
      if(right && type.name().endsWith("_SIGN") && !plugin.plots().allowed(player,here)){
         event.setCancelled(true);
         return;
      }
      if (right && type==Material.WATER_CAULDRON && event.getItem()!=null) {
         if (event.getItem().getType()==Material.GLASS_BOTTLE && plugin.getConfig().getBoolean("protection.endless-water-bottles",true))return;
      }
      if (right && (plugin.getConfig().getBoolean("lucky-bags.enabled",true) && nl.minetopia.ui.LuckyBags.base(block)!=null || type == Material.RED_SANDSTONE_STAIRS || type == Material.PURPUR_STAIRS || (type == Material.DROPPER && plugin.getConfig().getBoolean("services.trashcans",true)))) {
         // The device handler cancels ordinary use. Never undo another plugin's denial.
         return;
      }
      if (event.getAction() == Action.LEFT_CLICK_BLOCK && (Regrowth.publicPlant(plugin, player, block) || Regrowth.mineable(plugin,player,block))) return;
      if (plugin.plots().allowed(player, here)) return;
      var region=plugin.plots().at(here);
      boolean street=region==null || region.civic;
      if(street && plugin.getConfig().getBoolean("protection.public-controls",true)){
         // Leave vanilla interactions intact. BlockPlace, BlockBreak, bucket and sign events still enforce build rights.
         if(right && event.getItem()!=null){
            String tool=event.getItem().getType().name();
            if(tool.endsWith("_AXE") || tool.endsWith("_HOE") || tool.endsWith("_SHOVEL")
               || tool.equals("FLINT_AND_STEEL") || tool.equals("FIRE_CHARGE") || tool.equals("BONE_MEAL"))
               event.setUseItemInHand(Result.DENY);
         }
         return;
      }
      event.setUseInteractedBlock(Result.DENY);
      // Protect the clicked block separately from food, drinks and held items.
      ItemStack item = event.getItem();
      if (right && item != null) {
         Material held = item.getType();
         boolean personal = nl.minetopia.ui.Wardrobe.piece(item) || held.isEdible() || held == Material.POTION || held == Material.GLASS_BOTTLE || held == Material.MILK_BUCKET
            || held == Material.SHIELD || held == Material.BOW || held == Material.CROSSBOW
            || held == Material.SPYGLASS || held == Material.FISHING_ROD || held == Material.HONEY_BOTTLE;
         boolean buildIntoPlot = held.isBlock() && plugin.plots().allowed(player, block.getRelative(event.getBlockFace()).getLocation());
         if (!personal && !buildIntoPlot) event.setUseItemInHand(Result.DENY);
      }
   }

   // Vanilla performs the bottle exchange, including offhand and stacked bottles.
   // Preserve the entire state even when the last level would become an empty cauldron.
   @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
   public void refill(org.bukkit.event.block.CauldronLevelChangeEvent e) {
      if(e.getReason()==org.bukkit.event.block.CauldronLevelChangeEvent.ChangeReason.BOTTLE_FILL
         && e.getEntity() instanceof Player && e.getBlock().getType()==Material.WATER_CAULDRON
         && plugin.active(e.getBlock().getWorld()) && plugin.getConfig().getBoolean("protection.endless-water-bottles",true))
         e.getNewState().setBlockData(e.getBlock().getBlockData());
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void open(InventoryOpenEvent var1) {
      HumanEntity var3 = var1.getPlayer();
      Player var2;
      if (var3 instanceof Player && !this.containerAllowed(var2 = (Player)var3, var1.getInventory().getHolder())) {
         var1.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void click(InventoryClickEvent var1) {
      HumanEntity var3 = var1.getWhoClicked();
      Player var2;
      if (var3 instanceof Player && !this.containerAllowed(var2 = (Player)var3, var1.getView().getTopInventory().getHolder())) {
         var1.setCancelled(true);
         var2.closeInventory();
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void drag(InventoryDragEvent var1) {
      HumanEntity var3 = var1.getWhoClicked();
      Player var2;
      if (var3 instanceof Player && !this.containerAllowed(var2 = (Player)var3, var1.getView().getTopInventory().getHolder())) {
         var1.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void empty(PlayerBucketEmptyEvent var1) {
      if (this.denied(var1.getPlayer(), var1.getBlock().getLocation()) || this.denied(var1.getPlayer(), var1.getBlockClicked().getLocation())) {
         var1.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void fill(PlayerBucketFillEvent var1) {
      if (this.denied(var1.getPlayer(), var1.getBlock().getLocation())) {
         var1.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void entityUse(PlayerInteractEntityEvent var1) {
      if (interactionDenied(var1.getPlayer(), var1.getRightClicked().getLocation())) {
         var1.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void entityUseAt(PlayerInteractAtEntityEvent var1) {
      if (interactionDenied(var1.getPlayer(), var1.getRightClicked().getLocation())) {
         var1.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void armor(PlayerArmorStandManipulateEvent var1) {
      if (interactionDenied(var1.getPlayer(), var1.getRightClicked().getLocation())) {
         var1.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void damage(EntityDamageEvent var1) {
      if (!(var1.getEntity() instanceof Player) && this.protectedAt(var1.getEntity().getLocation())) {
         Player var2;
         if (var1 instanceof EntityDamageByEntityEvent var3) {
            var2 = this.actor(var3.getDamager());
         } else {
            var2 = null;
         }

         if (var2 == null || this.denied(var2, var1.getEntity().getLocation())) {
            var1.setCancelled(true);
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void hanging(HangingBreakEvent var1) {
      if (this.protectedAt(var1.getEntity().getLocation())) {
         Player var2;
         if (var1 instanceof HangingBreakByEntityEvent var3) {
            var2 = this.actor(var3.getRemover());
         } else {
            var2 = null;
         }

         if (var2 == null || this.denied(var2, var1.getEntity().getLocation())) {
            var1.setCancelled(true);
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void hangingPlace(HangingPlaceEvent var1) {
      if (var1.getPlayer() != null && this.denied(var1.getPlayer(), var1.getEntity().getLocation())) {
         var1.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void mob(EntityChangeBlockEvent var1) {
      if (this.protectedAt(var1.getBlock().getLocation())) {
         var1.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void mobInteract(EntityInteractEvent var1) {
      if (this.protectedAt(var1.getBlock().getLocation())) {
         var1.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void explode(EntityExplodeEvent var1) {
      var1.blockList().removeIf(var1x -> this.protectedAt(var1x.getLocation()));
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void explode(BlockExplodeEvent var1) {
      var1.blockList().removeIf(var1x -> this.protectedAt(var1x.getLocation()));
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void burn(BlockBurnEvent var1) {
      if (this.protectedAt(var1.getBlock().getLocation())) {
         var1.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void ignite(BlockIgniteEvent var1) {
      if (this.protectedAt(var1.getBlock().getLocation()) && (var1.getPlayer() == null || this.denied(var1.getPlayer(), var1.getBlock().getLocation()))) {
         var1.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void flow(BlockFromToEvent var1) {
      if (this.plugin.plots().boundary(var1.getBlock().getLocation(), var1.getToBlock().getLocation())) {
         var1.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void spread(BlockSpreadEvent var1) {
      if (var1.getSource().getType() == Material.FIRE && this.protectedAt(var1.getBlock().getLocation())
         || this.plugin.plots().boundary(var1.getSource().getLocation(), var1.getBlock().getLocation())) {
         var1.setCancelled(true);
      }
   }

   private boolean piston(Block var1, List<Block> var2, BlockFace var3) {
      if (this.plugin.plots().boundary(var1.getLocation(), var1.getRelative(var3).getLocation())) {
         return true;
      } else {
         for (Block var5 : var2) {
            if (this.plugin.plots().boundary(var1.getLocation(), var5.getLocation())
               || this.plugin.plots().boundary(var5.getLocation(), var5.getRelative(var3).getLocation())) {
               return true;
            }
         }

         return false;
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void extend(BlockPistonExtendEvent var1) {
      if (this.piston(var1.getBlock(), var1.getBlocks(), var1.getDirection())) {
         var1.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void retract(BlockPistonRetractEvent var1) {
      if (this.piston(var1.getBlock(), var1.getBlocks(), var1.getDirection())
         || this.piston(var1.getBlock(), var1.getBlocks(), var1.getDirection().getOppositeFace())) {
         var1.setCancelled(true);
      }
   }

   private List<Location> locations(Inventory var1) {
      if (var1.getHolder() instanceof DoubleChest var5) {
         ArrayList var4 = new ArrayList();
         var4.addAll(this.locations(var5.getLeftSide().getInventory()));
         var4.addAll(this.locations(var5.getRightSide().getInventory()));
         return var4;
      } else {
         Location var3 = var1.getLocation();
         return var3 == null ? List.of() : List.of(var3);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void hopper(InventoryMoveItemEvent var1) {
      for (Location var3 : this.locations(var1.getSource())) {
         for (Location var5 : this.locations(var1.getDestination())) {
            if (this.plugin.plots().boundary(var3, var5)) {
               var1.setCancelled(true);
               return;
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void pickup(InventoryPickupItemEvent var1) {
      for (Location var3 : this.locations(var1.getInventory())) {
         if (this.plugin.plots().boundary(var3, var1.getItem().getLocation())) {
            var1.setCancelled(true);
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void sponge(SpongeAbsorbEvent var1) {
      var1.getBlocks().removeIf(var2 -> this.plugin.plots().boundary(var1.getBlock().getLocation(), var2.getLocation()));
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void grow(StructureGrowEvent var1) {
      if(var1.getPlayer()!=null && Plots.bypasses(var1.getPlayer()))return;
      var1.getBlocks()
         .removeIf(
            var2 -> this.plugin.plots().boundary(var1.getLocation(), var2.getLocation())
               || var1.getPlayer() != null && !this.plugin.plots().allowed(var1.getPlayer(), var2.getLocation())
         );
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void fertilize(BlockFertilizeEvent var1) {
      if(var1.getPlayer()!=null && Plots.bypasses(var1.getPlayer()))return;
      var1.getBlocks()
         .removeIf(
            var2 -> this.plugin.plots().boundary(var1.getBlock().getLocation(), var2.getLocation())
               || var1.getPlayer() != null && !this.plugin.plots().allowed(var1.getPlayer(), var2.getLocation())
         );
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void vehicleEnter(VehicleEnterEvent var1) {
      Entity var3 = var1.getEntered();
      Player var2;
      if (var3 instanceof Player && plugin.plots().at(var1.getVehicle().getLocation()) != null && this.denied(var2 = (Player)var3, var1.getVehicle().getLocation())) {
         var1.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void vehicleDamage(VehicleDamageEvent var1) {
      Player var2;
      Entity var3;
      if (this.protectedAt(var1.getVehicle().getLocation())
         && (!((var3 = var1.getAttacker()) instanceof Player) || this.denied(var2 = (Player)var3, var1.getVehicle().getLocation()))) {
         var1.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void vehicleDestroy(VehicleDestroyEvent var1) {
      Player var2;
      Entity var3;
      if (this.protectedAt(var1.getVehicle().getLocation())
         && (!((var3 = var1.getAttacker()) instanceof Player) || this.denied(var2 = (Player)var3, var1.getVehicle().getLocation()))) {
         var1.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void shear(PlayerShearEntityEvent var1) {
      if (interactionDenied(var1.getPlayer(), var1.getEntity().getLocation())) {
         var1.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void leash(PlayerLeashEntityEvent var1) {
      if (interactionDenied(var1.getPlayer(), var1.getEntity().getLocation())) {
         var1.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void unleash(PlayerUnleashEntityEvent var1) {
      if (interactionDenied(var1.getPlayer(), var1.getEntity().getLocation())) {
         var1.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void fish(PlayerFishEvent var1) {
      if (var1.getCaught() != null && interactionDenied(var1.getPlayer(), var1.getCaught().getLocation())) {
         var1.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void harvest(PlayerHarvestBlockEvent var1) {
      if (interactionDenied(var1.getPlayer(), var1.getHarvestedBlock().getLocation())) {
         var1.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void lectern(PlayerTakeLecternBookEvent var1) {
      if (interactionDenied(var1.getPlayer(), var1.getLectern().getLocation())) {
         var1.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void frost(EntityBlockFormEvent var1) {
      Player var2;
      Entity var3;
      if (this.protectedAt(var1.getBlock().getLocation())
         && (!((var3 = var1.getEntity()) instanceof Player) || this.denied(var2 = (Player)var3, var1.getBlock().getLocation()))) {
         var1.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void dispenseArmor(BlockDispenseArmorEvent var1) {
      if (this.plugin.plots().boundary(var1.getBlock().getLocation(), var1.getTargetEntity().getLocation())) {
         var1.setCancelled(true);
      }
   }

   @EventHandler
   public void craft(PrepareItemCraftEvent var1) {
      for (ItemStack var5 : var1.getInventory().getMatrix()) {
         if (this.plugin.cash().marked(var5)) {
            var1.getInventory().setResult(null);
            return;
         }
      }
   }

   @EventHandler
   public void quit(PlayerQuitEvent var1) {
      this.notices.remove(var1.getPlayer().getUniqueId());
   }
}
