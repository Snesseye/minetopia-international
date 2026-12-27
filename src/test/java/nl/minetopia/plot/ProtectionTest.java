package nl.minetopia.plot;
import nl.minetopia.*;
import nl.minetopia.model.Plot;
import nl.minetopia.ui.StaffMenu;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.Event.Result;
import org.bukkit.event.block.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ProtectionTest {
   MinetopiaPlugin plugin;
   Player player;
   Plots plots;
   Block block;
   Location loc;
   Protection guard;
   @BeforeEach void setup() {
      plugin=mock(MinetopiaPlugin.class);
      player=mock(Player.class);
      plots=mock(Plots.class);
      block=mock(Block.class);
      World w=mock(World.class);
      loc=new Location(w,5,5,5);
      when(block.getWorld()).thenReturn(w);
      when(block.getLocation()).thenReturn(loc);
      when(plugin.active(w)).thenReturn(true);
      when(plugin.plots()).thenReturn(plots);
      when(plugin.getConfig()).thenReturn(new YamlConfiguration());
      when(plugin.staffMenu()).thenReturn(mock(StaffMenu.class));
      guard=new Protection(plugin);
   }
   @Test void staffAndOperatorsAlwaysHaveCityAndPrivateBuildAccess(){
      when(plugin.store()).thenReturn(new nl.minetopia.storage.Store(java.nio.file.Path.of("."),40.0,msg->{}));
      var real=spy(new Plots(plugin));
      when(plugin.plots()).thenReturn(real);
      for(Plot plot:new Plot[]{null,new Plot("private",null)}){
         doReturn(plot).when(real).at(loc);
         when(player.isOp()).thenReturn(false);
         when(player.hasPermission("minetopia.staff")).thenReturn(false);
         assertFalse(real.allowed(player,loc));
         when(player.isOp()).thenReturn(true);
         assertTrue(real.allowed(player,loc));
         when(player.isOp()).thenReturn(false);
         when(player.hasPermission("minetopia.staff")).thenReturn(true);
         assertTrue(real.allowed(player,loc));
      }
   }
   PlayerInteractEvent click(Material type) {
      when(block.getType()).thenReturn(type);
      var e=mock(PlayerInteractEvent.class);
      when(e.getAction()).thenReturn(Action.RIGHT_CLICK_BLOCK);
      when(e.getPlayer()).thenReturn(player);
      when(e.getClickedBlock()).thenReturn(block);
      guard.interact(e);
      return e;
   }
   @Test void publicWaterBottlesKeepTheLastWaterLevel(){
      when(block.getType()).thenReturn(Material.WATER_CAULDRON);
      var e=mock(PlayerInteractEvent.class);var glass=mock(org.bukkit.inventory.ItemStack.class);
      when(glass.getType()).thenReturn(Material.GLASS_BOTTLE);when(e.getItem()).thenReturn(glass);
      when(e.getAction()).thenReturn(Action.RIGHT_CLICK_BLOCK);when(e.getPlayer()).thenReturn(player);when(e.getClickedBlock()).thenReturn(block);
      guard.interact(e);
      verify(e,never()).setUseInteractedBlock(Result.DENY);
      var original=mock(org.bukkit.block.data.Levelled.class);
      when(original.getLevel()).thenReturn(1);
      when(block.getBlockData()).thenReturn(original);
      var next=mock(org.bukkit.block.BlockState.class);
      guard.refill(new CauldronLevelChangeEvent(block,player,CauldronLevelChangeEvent.ChangeReason.BOTTLE_FILL,next));
      guard.refill(new CauldronLevelChangeEvent(block,player,CauldronLevelChangeEvent.ChangeReason.BUCKET_FILL,next));
      verify(next,times(1)).setBlockData(original);
   }
   @Test void publicOreDeliversOnceAndRestoresOnlyBedrock(){
      var scheduler=mock(org.bukkit.scheduler.BukkitScheduler.class);
      try(var bukkit=mockStatic(Bukkit.class)){
         bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
         World world=loc.getWorld();
         when(world.isChunkLoaded(0,0)).thenReturn(true);
         when(world.getBlockAt(any(Location.class))).thenReturn(block);
         var ore=mock(org.bukkit.block.data.BlockData.class);
         when(block.getBlockData()).thenReturn(ore);when(ore.clone()).thenReturn(ore);
         when(ore.getMaterial()).thenReturn(Material.DEEPSLATE_DIAMOND_ORE);
         when(block.getType()).thenReturn(Material.DEEPSLATE_DIAMOND_ORE);
         var inventory=mock(org.bukkit.inventory.PlayerInventory.class);
         var pick=mock(org.bukkit.inventory.ItemStack.class);
         when(player.getGameMode()).thenReturn(GameMode.SURVIVAL);
         when(player.getInventory()).thenReturn(inventory);when(inventory.getItemInMainHand()).thenReturn(pick);
         when(pick.getType()).thenReturn(Material.IRON_PICKAXE);
         when(block.isPreferredTool(pick)).thenReturn(true);
         var growth=new Regrowth(plugin);
         when(plots.at(loc)).thenReturn(new Plot("private",null));
         assertFalse(Regrowth.mineable(plugin,player,block));
         when(plots.at(loc)).thenReturn(null);
         var event=new BlockBreakEvent(block,player);
         growth.mine(event);
         assertTrue(event.isCancelled());
         verify(inventory).addItem(argThat((org.bukkit.inventory.ItemStack i)->i.getType()==Material.DIAMOND));
         verify(block).setType(Material.BEDROCK,false);verify(player).giveExp(3);
         var restore=org.mockito.ArgumentCaptor.forClass(Runnable.class);
         verify(scheduler).runTaskLater(eq(plugin),restore.capture(),eq(120L));
         when(block.getType()).thenReturn(Material.BEDROCK);
         restore.getValue().run();restore.getValue().run();
         verify(block,times(1)).setBlockData(ore,false);
      }
   }
   @Test void regrowthRestoresOriginalButHonorsReplacement() {
      var scheduler=mock(org.bukkit.scheduler.BukkitScheduler.class);
      try (var bukkit=mockStatic(Bukkit.class)) {
         bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
         World world=loc.getWorld();
         when(world.isChunkLoaded(0,0)).thenReturn(true);
         when(world.getBlockAt(any(Location.class))).thenReturn(block);
         var leaves=mock(org.bukkit.block.data.BlockData.class);
         when(leaves.getMaterial()).thenReturn(Material.OAK_LEAVES);
         when(block.getBlockData()).thenReturn(leaves);
         when(block.canPlace(leaves)).thenReturn(true);
         Regrowth grow=new Regrowth(plugin);
         var run=org.mockito.ArgumentCaptor.forClass(Runnable.class);
         for(int i=0;i<3;i++) {
            when(block.getType()).thenReturn(Material.OAK_LEAVES);
            grow.broken(new BlockBreakEvent(block,player));
            verify(scheduler,times(i+1)).runTaskLater(eq(plugin),run.capture(),eq(1200L));
            if(i==1) {
               var place=mock(BlockPlaceEvent.class);
               when(place.getBlock()).thenReturn(block);
               grow.placed(place);
            }
            when(block.getType()).thenReturn(i==2?Material.STONE:Material.AIR);
            when(block.isEmpty()).thenReturn(i!=2);
            run.getValue().run();
            verify(block,times(1)).setBlockData(leaves,false);
         }
      }
   }
   @Test void cleanRestartResumesPendingLeaves(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) {
      var scheduler=mock(org.bukkit.scheduler.BukkitScheduler.class);
      World w=loc.getWorld();
      var leaves=mock(org.bukkit.block.data.BlockData.class);
      when(leaves.getAsString()).thenReturn("minecraft:oak_leaves");
      when(leaves.getMaterial()).thenReturn(Material.OAK_LEAVES);
      when(block.getType()).thenReturn(Material.OAK_LEAVES);
      when(block.getBlockData()).thenReturn(leaves);
      when(w.getUID()).thenReturn(java.util.UUID.randomUUID());
      when(plugin.getDataFolder()).thenReturn(dir.toFile());
      when(w.isChunkLoaded(0,0)).thenReturn(true);
      when(w.getBlockAt(any(Location.class))).thenReturn(block);
      when(block.canPlace(leaves)).thenReturn(true);
      try(var bukkit=mockStatic(Bukkit.class)) {
         bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
         bukkit.when(Bukkit::getWorlds).thenReturn(java.util.List.of(w));
         bukkit.when(()->Bukkit.createBlockData("minecraft:oak_leaves")).thenReturn(leaves);
         var grow=new Regrowth(plugin);
         grow.broken(new BlockBreakEvent(block,player));
         grow.shutdown();
         assertTrue(java.nio.file.Files.exists(dir.resolve("regrowth.txt")));
         new Regrowth(plugin).resume();
         var run=org.mockito.ArgumentCaptor.forClass(Runnable.class);
         verify(scheduler,times(2)).runTaskLater(eq(plugin),run.capture(),anyLong());
         when(block.getType()).thenReturn(Material.AIR);
         when(block.isEmpty()).thenReturn(true);
         run.getValue().run();
         verify(block).setBlockData(leaves,false);
      }
   }
   @Test void publicContainerChecksBothHalvesOfABorderChest(){
      var left=mock(org.bukkit.block.Chest.class);var right=mock(org.bukkit.block.Chest.class);
      var chest=mock(org.bukkit.block.DoubleChest.class);
      var second=loc.clone().add(1,0,0);
      when(left.getLocation()).thenReturn(loc);when(right.getLocation()).thenReturn(second);
      when(chest.getLeftSide()).thenReturn(left);when(chest.getRightSide()).thenReturn(right);
      assertTrue(guard.containerAllowed(player,chest));
      when(plots.at(second)).thenReturn(mock(Plot.class));
      assertFalse(guard.containerAllowed(player,chest));
      when(plots.allowed(player,second)).thenReturn(true);
      assertTrue(guard.containerAllowed(player,chest));
      plugin.getConfig().set("protection.public-controls",false);
      assertFalse(guard.containerAllowed(player,left));
   }
   @Test void ordinaryStreetUseLeavesBuildProtectionIntact(){
      var click=click(Material.BARREL);verify(click,never()).setUseInteractedBlock(Result.DENY);
      var event=new BlockBreakEvent(block,player);guard.breakBlock(event);assertTrue(event.isCancelled());
      var cash=mock(nl.minetopia.bank.Cash.class);when(plugin.cash()).thenReturn(cash);
      var place=mock(BlockPlaceEvent.class);
      when(place.getPlayer()).thenReturn(player);when(place.getBlock()).thenReturn(block);
      guard.place(place);verify(place).setCancelled(true);
   }
   @Test void accessAndStorage() {
      for(Material m : new Material[]{Material.OAK_TRAPDOOR,Material.STONE_BUTTON,Material.PURPUR_STAIRS,Material.RED_SANDSTONE_STAIRS})
         verify(click(m),never()).setUseInteractedBlock(Result.DENY);
      for(Material type : new Material[]{Material.CHEST,Material.TRAPPED_CHEST,Material.BARREL,Material.FURNACE,Material.OAK_DOOR,Material.ANVIL})
         verify(click(type),never()).setUseInteractedBlock(Result.DENY);
      assertTrue(guard.containerAllowed(player,player));
      when(plots.at(loc)).thenReturn(mock(Plot.class));
      verify(click(Material.CHEST)).setUseInteractedBlock(Result.DENY);
      verify(click(Material.OAK_TRAPDOOR)).setUseInteractedBlock(Result.DENY);
      verify(click(Material.PURPUR_STAIRS),never()).setUseInteractedBlock(Result.DENY);
      when(plots.allowed(player,loc)).thenReturn(true);
      verify(click(Material.OAK_TRAPDOOR),never()).setUseInteractedBlock(Result.DENY);
   }
   @Test void streetPlantsAndPlots() {
      for(Material m : new Material[]{Material.OAK_LEAVES,Material.SHORT_GRASS}) {
         when(block.getType()).thenReturn(m);
         var e=new BlockBreakEvent(block,player);
         guard.breakBlock(e);
         assertFalse(e.isCancelled());
         assertFalse(e.isDropItems());
      }
      when(block.getType()).thenReturn(Material.GRASS_BLOCK);
      var dirt=new BlockBreakEvent(block,player);
      guard.breakBlock(dirt);
      assertTrue(dirt.isCancelled());
      verify(plugin,never()).tell(any(),anyString());
      when(plots.at(loc)).thenReturn(mock(Plot.class));
      when(block.getType()).thenReturn(Material.OAK_LEAVES);
      var leaf=new BlockBreakEvent(block,player);
      guard.breakBlock(leaf);
      assertTrue(leaf.isCancelled());
   }
}
