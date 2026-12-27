package nl.minetopia.ui;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.nio.file.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.inventory.*;
import nl.minetopia.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.map.MapPalette;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class CityServicesTest {
   private Lens.Person walker(double x){
      return new Lens.Person("Visitor",x,0,4,-90,1.8,Math.sin(x*5),0x241e1b,0xcd1220,0x283858,0xf7eed4);
   }
   @Test void cameraProjectionAndOcclusion(){
      var lens=new Lens(.5,2.7,.5,0,20,16);
      lens.expose((x,y,z)->y<0?0x595959:-1,0x83a7df);
      assertTrue(lens.inView(0,1,6));assertFalse(lens.inView(.5,1,-1));
      assertFalse(lens.inView(12,1,1));assertFalse(lens.inView(0,1,18));
      var frame=lens.photograph(List.of(walker(0)));
      assertEquals(List.of("Visitor"),frame.names());
      lens.expose((x,y,z)->z==2?0x445583:-1,0x83a7df);
      assertTrue(lens.photograph(List.of(walker(0))).names().isEmpty());
      var reverse=new Lens(0,2.7,0,180,20,16);
      assertFalse(reverse.inView(0,1,6));assertTrue(reverse.inView(0,1,-6));
   }
   @Test void playerWalksAcrossRecordingEvenAfterRoomChangesAndRestart(@TempDir Path temp)throws Exception{
      var id=UUID.randomUUID();
      var lens=new Lens(.5,2.7,.5,0,20,16);
      lens.expose((x,y,z)->{
         if(y<0)return x==2?0xeed67a:0x525967;
         if(z==8 && y<5)return y==0?0x453e37:(x%4==0 || y==4)?0xab7860:0x4a706f;
         if(z==6 && x==-2 && y<3)return 0x876640;
         return -1;
      },0x9ed4ff);
      var recorder=new Footage.Recorder();
      for(int i=0;i<15;i++)assertNull(recorder.sample(id,1000+i*200,lens.photograph(List.of(walker(-2.3+i*.4))),15));
      var clip=recorder.finish(id);
      assertFalse(Arrays.equals(clip.frames().get(0),clip.frames().get(14)));
      try(var archive=new Footage(temp,msg->fail(msg))){archive.save(clip,12);}
      lens.expose((x,y,z)->0xffffff,0xffffff);
      try(var loaded=new Footage(temp,msg->fail(msg))){
         var copy=loaded.read(loaded.list(id).getFirst());
         assertEquals("Visitor",copy.entry().names());
         assertEquals(15,copy.frames().size());
         for(int i=0;i<15;i++)assertArrayEquals(clip.frames().get(i),copy.frames().get(i));
         var img=new java.awt.image.BufferedImage(1188,384,java.awt.image.BufferedImage.TYPE_INT_RGB);
         for(int i=0;i<3;i++){
            byte[] data=copy.frames().get(1+i*6);
            for(int y=0;y<384;y++)for(int x=0;x<384;x++)img.setRGB(x+i*402,y,MapPalette.getColor(data[(y/3)*128+x/3]).getRGB());
         }
         javax.imageio.ImageIO.write(img,"png",Path.of("target","Minetopia-Replay.png").toFile());
      }
   }
   @Test void quietTimeAndClipRotation(@TempDir Path dir)throws Exception{
      UUID id=UUID.randomUUID();var recorder=new Footage.Recorder();
      var quiet=new Lens.Frame(new byte[16384],List.of());
      assertNull(recorder.sample(id,10,quiet,15));assertFalse(recorder.active());
      try(var archive=new Footage(dir,msg->fail(msg))){
         for(int i=1;i<=4;i++){
            recorder.sample(id,1000*i,new Lens.Frame(new byte[16384],List.of("Alex")),15);
            for(int t=0;t<9;t++)assertNull(recorder.sample(id,0,quiet,15));
            var clip=recorder.sample(id,0,quiet,15);
            assertEquals(11,clip.frames().size());
            archive.save(clip,2);
         }
      }
      try(var loaded=new Footage(dir,msg->fail(msg))){
         assertEquals(List.of(4000L,3000L),loaded.list(id).stream().map(Footage.Entry::start).toList());
         assertTrue(loaded.list(UUID.randomUUID()).isEmpty());
      }
   }
   private ItemStack stack(Material type,int count){
      var s=mock(ItemStack.class);var n=new AtomicInteger(count);
      when(s.getType()).thenReturn(type);
      when(s.getAmount()).thenAnswer(call->n.get());
      doAnswer(call->{n.set(call.getArgument(0));return null;}).when(s).setAmount(anyInt());
      when(s.clone()).thenAnswer(call->stack(type,n.get()));
      when(s.getMaxStackSize()).thenReturn(64);
      when(s.isSimilar(any(ItemStack.class))).thenAnswer(call->call.<ItemStack>getArgument(0).getType()==type);
      return s;
   }
   @Test void fullInventoriesCanSwapSimultaneously(){
      var a=stack(Material.DIAMOND,4);var b=stack(Material.EMERALD,20);
      var result=Trading.plan(new ItemStack[]{a},new ItemStack[]{b},Map.of(0,a),Map.of(0,b));
      assertEquals(Material.EMERALD,result[0][0].getType());assertEquals(20,result[0][0].getAmount());
      assertEquals(Material.DIAMOND,result[1][0].getType());assertEquals(4,result[1][0].getAmount());
      assertEquals(4,a.getAmount());assertEquals(20,b.getAmount());
   }
   @Test void noRoomOrChangedSlotNeverTouchesOriginalStacks(){
      var a=stack(Material.APPLE,8);var b=stack(Material.APPLE,63);
      assertThrows(IllegalArgumentException.class,()->Trading.plan(new ItemStack[]{a},new ItemStack[]{b},Map.of(0,a),Map.of()));
      assertThrows(IllegalArgumentException.class,()->Trading.plan(new ItemStack[]{a},new ItemStack[]{b},Map.of(0,stack(Material.GOLD_INGOT,1)),Map.of()));
      assertEquals(8,a.getAmount());assertEquals(63,b.getAmount());
      var result=Trading.plan(new ItemStack[]{a},new ItemStack[]{b},Map.of(0,stack(Material.APPLE,1)),Map.of());
      assertEquals(7,result[0][0].getAmount());assertEquals(64,result[1][0].getAmount());
   }
   @Test void changingAnOfferRevokesBothAcceptances(){
      var deal=new Trading.Deal(null,null,1000);
      deal.a.ready=true;deal.b.ready=true;deal.reset();
      assertFalse(deal.a.ready);assertFalse(deal.b.ready);
   }
   @Test void requestOpensMirroredOffersAndClosingEitherCancels(@TempDir Path temp) throws Exception {
      var plugin=mock(MinetopiaPlugin.class);
      var ui=spy(new Menus(plugin));
      doReturn(null).when(ui).head(any(),anyString(),any(String[].class));
      when(plugin.menus()).thenReturn(ui);
      when(plugin.getDataFolder()).thenReturn(temp.toFile());
      when(plugin.cuffs()).thenReturn(mock(Cuffs.class));
      var cfg=new org.bukkit.configuration.file.YamlConfiguration();
      cfg.set("trading.enabled",true);cfg.set("trading.radius",6);
      cfg.set("trading.request-seconds",30);cfg.set("trading.timeout-seconds",120);
      when(plugin.getConfig()).thenReturn(cfg);
      var city=mock(World.class);when(plugin.active(city)).thenReturn(true);
      var sender=mock(Player.class);var other=mock(Player.class);
      when(sender.getName()).thenReturn("Alex");when(other.getName()).thenReturn("Em");
      var trade=new Trading(plugin);
      var scheduler=mock(org.bukkit.scheduler.BukkitScheduler.class);
      try(var bukkit=mockStatic(Bukkit.class);var style=mockStatic(Style.class);var gear=mockStatic(Gear.class)){
         bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
         doAnswer(call->{call.<Runnable>getArgument(1).run();return null;}).when(scheduler).runTask(eq(plugin),any(Runnable.class));
         bukkit.when(()->Bukkit.createInventory(any(InventoryHolder.class),anyInt(),anyString())).thenAnswer(call->{
            var inv=mock(Inventory.class);
            InventoryHolder holder=call.getArgument(0);int size=call.getArgument(1);
            when(inv.getHolder()).thenReturn(holder);when(inv.getSize()).thenReturn(size);
            return inv;
         });
         for(Player p:List.of(sender,other)){
            UUID id=UUID.randomUUID();when(p.getUniqueId()).thenReturn(id);
            bukkit.when(()->Bukkit.getPlayer(id)).thenReturn(p);
            when(p.getWorld()).thenReturn(city);when(p.isOnline()).thenReturn(true);
            when(p.getLocation()).thenReturn(new Location(city,0,64,0));
            when(p.getGameMode()).thenReturn(GameMode.SURVIVAL);
            when(p.canSee(any(Player.class))).thenReturn(true);
            when(p.spigot()).thenReturn(mock(Player.Spigot.class));
            var cursor=stack(Material.AIR,0);when(p.getItemOnCursor()).thenReturn(cursor);
            when(p.getInventory()).thenReturn(mock(PlayerInventory.class));
            var view=mock(InventoryView.class);when(p.getOpenInventory()).thenReturn(view);
            when(view.getTopInventory()).thenReturn(mock(Inventory.class));
            doAnswer(call->{Inventory inv=call.getArgument(0);when(view.getTopInventory()).thenReturn(inv);return view;}).when(p).openInventory(any(Inventory.class));
         }
         var interaction=new PlayerInteractEntityEvent(sender,other,EquipmentSlot.HAND);
         trade.clickPlayer(interaction);
         assertTrue(interaction.isCancelled());
         var prompt=(Menus.Screen)sender.getOpenInventory().getTopInventory().getHolder();
         prompt.actions.get(15).accept(ClickType.LEFT);
         assertEquals(List.of("Alex"),trade.awaiting(other));
         trade.answer(other,new String[]{"accept","Alex"});
         var mine=sender.getOpenInventory().getTopInventory();var theirs=other.getOpenInventory().getTopInventory();
         assertNotSame(mine,theirs);assertEquals(54,mine.getSize());assertEquals(54,theirs.getSize());
         var diamonds=stack(Material.DIAMOND,6);
         when(sender.getInventory().getItem(9)).thenReturn(diamonds);
         var click=mock(InventoryClickEvent.class);
         when(click.getWhoClicked()).thenReturn(sender);
         var view=sender.getOpenInventory();when(click.getView()).thenReturn(view);
         when(click.getSlot()).thenReturn(9);when(click.getRawSlot()).thenReturn(54);
         when(click.getClick()).thenReturn(ClickType.RIGHT);when(click.isRightClick()).thenReturn(true);
         trade.offer(click);
         verify(mine).setItem(eq(9),argThat(i->i!=null && i.getAmount()==1 && i.getType()==Material.DIAMOND));
         verify(theirs).setItem(eq(14),argThat(i->i!=null && i.getAmount()==1 && i.getType()==Material.DIAMOND));
         var close=mock(InventoryCloseEvent.class);
         when(close.getPlayer()).thenReturn(other);when(close.getInventory()).thenReturn(theirs);
         trade.close(close);
         verify(sender,times(2)).closeInventory();
         assertEquals(6,diamonds.getAmount());
         for(var p:List.of(sender,other))verify(p.getInventory(),never()).setStorageContents(any());
      }
   }
   @Test void seasonalLooksAndSignatureColors(){
      var outfits=Wardrobe.LOOKS;
      assertEquals(6,Wardrobe.SEASONS.length);assertEquals(30,outfits.size());
      assertEquals(30,outfits.stream().map(Wardrobe.Look::name).distinct().count());
      assertEquals(1,outfits.stream().filter(Wardrobe.Look::bureau).count());
      for(int i=0;i<4;i++){
         assertEquals(0xb00814,outfits.get(10).tint(i));
         assertEquals(i%2==0?0xff0000:0xffffff,outfits.get(15).tint(i));
         assertEquals(0,outfits.get(25).tint(i));
      }
   }
   @Test void cameraLinksSurviveRestartButNeverCrossOwnersOrWorlds()throws Exception{
      var city=UUID.randomUUID();var owner=UUID.randomUUID();
      var pc=new Security.Device(UUID.randomUUID(),owner,city,3,7,5,org.bukkit.block.BlockFace.NORTH,false);
      var cam=new Security.Device(UUID.randomUUID(),owner,city,8,2,1,org.bukkit.block.BlockFace.WEST,true);
      cam.pan=45;cam.tilt=30;
      var yaml=new org.bukkit.configuration.file.YamlConfiguration();
      cam.store(yaml);
      String data=yaml.saveToString();yaml.loadFromString(data);
      var restored=Security.Device.read(cam.id,yaml);
      assertTrue(pc.linked(restored));assertEquals(45,restored.pan);assertEquals(30,restored.tilt);
      yaml.set("owner",UUID.randomUUID().toString());
      assertFalse(pc.linked(Security.Device.read(cam.id,yaml)));
      yaml.set("owner",owner.toString());yaml.set("world",UUID.randomUUID().toString());
      assertFalse(pc.linked(Security.Device.read(cam.id,yaml)));
   }
   @Test void interruptedTradeRestoresEachSideExactlyOnce(@TempDir Path temp)throws Exception{
      var plugin=mock(nl.minetopia.MinetopiaPlugin.class);
      when(plugin.getDataFolder()).thenReturn(temp.toFile());
      var trade=new Trading(plugin);
      var left=UUID.randomUUID();var right=UUID.randomUUID();
      var a=mock(org.bukkit.entity.Player.class);var b=mock(org.bukkit.entity.Player.class);
      var one=mock(org.bukkit.inventory.PlayerInventory.class);var two=mock(org.bukkit.inventory.PlayerInventory.class);
      when(a.getInventory()).thenReturn(one);when(b.getInventory()).thenReturn(two);
      when(one.getStorageContents()).thenReturn(new ItemStack[36]);when(two.getStorageContents()).thenReturn(new ItemStack[36]);
      when(a.getUniqueId()).thenReturn(left);when(b.getUniqueId()).thenReturn(right);
      var file=Files.createDirectories(temp.resolve("trades")).resolve(left+"_"+right+".yml");
      var yaml=new org.bukkit.configuration.file.YamlConfiguration();
      for(var id:List.of(left,right))yaml.set(id+".size",36);
      var factory=mock(org.bukkit.inventory.ItemFactory.class);when(factory.equals(null,null)).thenReturn(true);
      var unsafe=mock(org.bukkit.UnsafeValues.class);
      when(unsafe.getDataVersion()).thenReturn(3953);
      when(unsafe.getMaterial("APPLE",3953)).thenReturn(Material.APPLE);
      try(var api=mockStatic(org.bukkit.Bukkit.class)){
         api.when(org.bukkit.Bukkit::getUnsafe).thenReturn(unsafe);
         api.when(org.bukkit.Bukkit::getItemFactory).thenReturn(factory);
         yaml.set(left+".7",new ItemStack(Material.APPLE,8));
         yaml.set(right+".20",new ItemStack(Material.APPLE,9));
         Files.writeString(file,yaml.saveToString());
         trade.recover(a);trade.recover(a);
         assertTrue(Files.exists(file));
         verify(one,times(1)).setStorageContents(argThat(items->items[7].getAmount()==8));
         trade.recover(b);
         verify(two,times(1)).setStorageContents(argThat(items->items[20].getAmount()==9));
         assertFalse(Files.exists(file));
      }
   }
   @Test void vendingRejectsNoSpaceAndInsufficientFunds(@TempDir Path temp){
      var plugin=mock(nl.minetopia.MinetopiaPlugin.class);
      when(plugin.getDataFolder()).thenReturn(temp.toFile());
      var store=mock(nl.minetopia.storage.Store.class);when(plugin.store()).thenReturn(store);
      var bank=new nl.minetopia.bank.Bank(plugin);
      var p=mock(org.bukkit.entity.Player.class);
      var id=UUID.randomUUID();when(p.getUniqueId()).thenReturn(id);
      var profile=new nl.minetopia.model.Profile(id,"Alex",40);
      when(plugin.profile(p)).thenReturn(profile);
      when(p.getGameMode()).thenReturn(org.bukkit.GameMode.SURVIVAL);
      var inv=mock(org.bukkit.inventory.PlayerInventory.class);
      when(p.getInventory()).thenReturn(inv);
      var full=new ItemStack[]{stack(Material.APPLE,64)};
      when(inv.getStorageContents()).thenReturn(full);
      var food=stack(Material.APPLE,1);
      profile.balance=2;
      assertThrows(IllegalArgumentException.class,()->bank.purchaseFood(p,food,3));
      profile.balance=10;
      assertThrows(IllegalArgumentException.class,()->bank.purchaseFood(p,food,3));
      assertEquals(10,profile.balance);
      verify(inv,never()).setStorageContents(any());
   }
   @Test void menuThemesAndControls(){
      assertEquals("ui_up",MenuArt.icon(Material.EMERALD_BLOCK,"Upgrade to level 2",1));
      assertEquals("ui_lock",MenuArt.icon(Material.GRAY_CONCRETE,"No upgrade available",1));
      assertEquals(9,MenuArt.theme("Night Bite / Menu"));
      assertEquals(11,MenuArt.theme("Trade / Alex"));
      assertEquals("Level check",MenuArt.title("&8Minetopia  /  &eLevel check"));
      assertEquals(6,Vending.Meal.values().length);
   }
   @Test void maskSkipsControlsAndBothTradeOffers(){
      var slots=new BitSet();
      for(int slot:new int[]{1,4,7,46,49,52})slots.set(slot);
      for(int row=1;row<=3;row++){
         slots.set(9*row,9*row+4);
         slots.set(9*row+5,9*row+9);
      }
      String title=MenuArt.layout("Trade",54,slots);
      int x=8,row=0;
      var masked=new BitSet();
      for(char ch:title.toCharArray()){
         if(ch=='\ue600')x--;
         if(ch=='\ue601')x+=18;
         if(ch>='\ue610' && ch<='\ue615'){
            assertEquals(row,ch-0xe610);
            assertEquals(0,(x-7)%18);
            masked.set(row*9+(x-7)/18);
            x+=19;
         }
         if(ch=='\ue602'){x-=162;assertEquals(8,x);row++;}
      }
      assertEquals(6,row);
      slots.flip(0,54);
      assertEquals(slots,masked);
      assertTrue(title.endsWith("Trade"));
   }
   @Test void fullRowsHaveNoDecorations(){
      for(int size=9;size<=54;size+=9){
         var slots=new BitSet();
         slots.set(0,size);
         assertEquals("Storage",MenuArt.layout("Storage",size,slots));
         slots.clear(size-1);
         assertTrue(MenuArt.layout("Menu",size,slots).contains("\ue600"+(char)(0xe610+size/9-1)));
      }
   }
   @Test void staffHomeIconsAreDistinct(){
      var icons=new HashSet<String>();
      for(String label:List.of("Cities","Properties","Citizens","Vehicle garage","Image boards",
            "Service NPCs","Wardrobe","Permit desk","Security","Item cabinet","Settings","Public building OFF")){
         String id=MenuArt.icon(Material.PAPER,label,0);
         assertNotNull(id,label);
         assertTrue(icons.add(id),label);
      }
   }
}
