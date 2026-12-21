package nl.minetopia.boards;

import java.util.*;
import java.util.concurrent.*;
import java.nio.file.*;
import java.io.IOException;
import nl.minetopia.*;
import nl.minetopia.boards.Wall.*;
import nl.minetopia.storage.AtomicFiles;
import nl.minetopia.ui.Style;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.hanging.HangingBreakEvent;
import org.bukkit.event.player.*;
import org.bukkit.event.world.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.*;
import org.bukkit.persistence.PersistentDataType;

public final class Boards implements Listener {
   private static final NamespacedKey ID=Gear.key("poster"), TOOL=Gear.key("board-selector");
   private final MinetopiaPlugin plugin;
   private final Path folder;
   private final Map<UUID,Board> boards=new HashMap<>();
   private final Map<UUID,Corner> first=new HashMap<>();
   private final Map<UUID,Installation> installing=new HashMap<>();
   private final Set<UUID> busy=new HashSet<>();
   private final Map<Integer,Tile> renderers=new HashMap<>();
   private final ExecutorService worker=Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("Minetopia poster").factory());
   public Boards(MinetopiaPlugin plugin) {
      this.plugin=plugin;
      folder=plugin.getDataFolder().toPath().resolve("boards");
   }
   private static class Tile extends MapRenderer {
      final byte[] data;
      boolean painted;
      Tile(byte[] data){super(false);this.data=data;}
      @Override public void render(MapView view,MapCanvas canvas,Player player) {
         if(painted)return;
         for(int i=0;i<16384;i++)canvas.setPixel(i%128,i/128,data[i]);
         painted=true;
      }
   }
   private void bind(MapView map,byte[] pixels){
      map.setTrackingPosition(false);
      map.setLocked(true);
      for(var old:List.copyOf(map.getRenderers()))map.removeRenderer(old);
      var tile=new Tile(pixels);
      map.addRenderer(tile);
      renderers.put(map.getId(),tile);
   }
   private void bind(Board b){
      for(int i=0;i<b.wall().size();i++){
         MapView view=Bukkit.getMap(b.maps()[i]);
         if(view!=null)bind(view,b.pixels()[i]);
      }
   }
   private void release(Board b){
      for(int id:b.maps()){
         var renderer=renderers.remove(id);
         MapView view=Bukkit.getMap(id);
         if(view!=null && renderer!=null)view.removeRenderer(renderer);
      }
   }
   private Path file(UUID id){return folder.resolve(id+".mtboard");}
   public void load() {
      if(!Files.isDirectory(folder))return;
      try(var files=Files.newDirectoryStream(folder,"*.mtboard")){
         for(Path path:files)try{
            var b=Board.decode(Files.readString(path));
            if(!file(b.id()).equals(path))throw new IOException("Wrong board ID");
            boards.put(b.id(),b);
            bind(b);
         }catch(Exception e){plugin.getLogger().warning("Board load failed for "+path.getFileName()+" • "+e.getMessage());}
      }catch(IOException e){plugin.getLogger().severe("Cannot read boards folder.");}
      Bukkit.getScheduler().runTaskLater(plugin,()->{
         for(World world:Bukkit.getWorlds())for(ItemFrame frame:world.getEntitiesByClass(ItemFrame.class))cleanOrphan(frame);
         boards.values().forEach(b->repair(b,null));
      },15);
   }
   public void shutdown(){
      worker.shutdownNow();
      for(var job:List.copyOf(installing.values()))job.rollback();
      boards.values().forEach(this::release);
   }
   private boolean staff(Player p){return p.isOnline() && p.hasPermission("minetopia.staff") && plugin.active(p.getWorld());}
   public ItemStack tool(){
      var stack=Style.item(Material.BRICKS,"&b&lBoard selector","&fRight-click two opposite wall corners.","&7Sneak-click to clear your selection.");
      var m=stack.getItemMeta();
      m.getPersistentDataContainer().set(TOOL,PersistentDataType.BYTE,(byte)1);
      m.getPersistentDataContainer().set(Gear.key("gear"),PersistentDataType.STRING,"board-tool");
      stack.setItemMeta(m);
      return stack;
   }
   private boolean tool(ItemStack s){
      return s!=null && s.getType()==Material.BRICKS && s.hasItemMeta() && s.getItemMeta().getPersistentDataContainer().has(TOOL,PersistentDataType.BYTE);
   }
   @EventHandler public void place(BlockPlaceEvent e){if(tool(e.getItemInHand()))e.setCancelled(true);}
   @EventHandler public void leave(PlayerQuitEvent e){first.remove(e.getPlayer().getUniqueId());}
   @EventHandler(priority=EventPriority.LOWEST)
   public void select(PlayerInteractEvent e) {
      if(!tool(e.getItem()) || e.getAction()!=Action.RIGHT_CLICK_BLOCK)return;
      e.setCancelled(true);
      var p=e.getPlayer();
      if(e.getHand()!=EquipmentSlot.HAND || !staff(p))return;
      UUID id=p.getUniqueId();
      if(p.isSneaking()){first.remove(id);plugin.tell(p,"&7Board selection cleared.");return;}
      if(e.getBlockFace().getModY()!=0 || !e.getClickedBlock().getType().isSolid()){plugin.tell(p,"&7Click the front of a solid wall.");return;}
      var corner=Corner.of(e.getClickedBlock(),e.getBlockFace());
      var start=first.putIfAbsent(id,corner);
      if(start==null){plugin.tell(p,"&bFirst corner saved. &fRight-click the opposite corner on this face.");return;}
      try{
         Wall wall=Wall.between(start,corner);
         check(p,wall,null);
         first.remove(id);
         plugin.staffMenu().posterPrompt(p,wall.width(),wall.height(),link->request(p,wall,null,link));
      }catch(IllegalArgumentException ex){plugin.tell(p,"&c"+ex.getMessage()+" &7Sneak-click to reset.");}
   }
   private String tag(Entity v){
      return v instanceof ItemFrame?v.getPersistentDataContainer().get(ID,PersistentDataType.STRING):null;
   }
   private Board board(Entity v){
      String name=tag(v);
      if(name==null)return null;
      try{return boards.get(UUID.fromString(name));}catch(IllegalArgumentException ex){return null;}
   }
   @EventHandler(priority=EventPriority.LOWEST)public void clickAt(PlayerInteractAtEntityEvent e){click(e);}
   @EventHandler(priority=EventPriority.LOWEST)
   public void click(PlayerInteractEntityEvent e){
      var b=board(e.getRightClicked());
      if(tag(e.getRightClicked())==null)return;
      e.setCancelled(true);
      if(b==null || installing.containsKey(b.id()))return;
      var p=e.getPlayer();
      if(staff(p) && e.getHand()==EquipmentSlot.HAND && p.isSneaking())
         plugin.staffMenu().posterMenu(p,b.wall().width(),b.wall().height(),link->request(p,b.wall(),b,link),()->remove(p,b));
   }
   @EventHandler public void damage(EntityDamageEvent e){if(tag(e.getEntity())!=null)e.setCancelled(true);}
   @EventHandler public void protect(HangingBreakEvent e){if(tag(e.getEntity())!=null)e.setCancelled(true);}
   @EventHandler public void support(BlockBreakEvent e){
      Block b=e.getBlock();
      for(var job:installing.values()){
         var w=job.board.wall();
         if(w.world().equals(b.getWorld().getUID()) && w.contains(b.getX(),b.getY(),b.getZ())){e.setCancelled(true);return;}
      }
      for(var board:boards.values())if(board.wall().world().equals(b.getWorld().getUID()) &&
            board.wall().contains(b.getX(),b.getY(),b.getZ())){
         e.setCancelled(true);
         if(staff(e.getPlayer()))plugin.tell(e.getPlayer(),"&7Sneak-click the poster to remove it first.");
         return;
      }
   }
   static Location front(World world,Corner c){
      return new Location(world,c.x()+c.face().getModX()+.5,c.y()+.5,c.z()+c.face().getModZ()+.5);
   }
   private Collection<Entity> hanging(Location loc){
      return loc.getWorld().getNearbyEntities(loc,.495,.495,.495,v->v instanceof Hanging);
   }
   private void check(Player p,Wall wall,Board existing){
      if(!staff(p) || !p.getWorld().getUID().equals(wall.world()) || existing!=null && boards.get(existing.id())!=existing)
         throw new IllegalArgumentException("Board or staff access changed.");
      if(existing!=null && installing.containsKey(existing.id()))throw new IllegalArgumentException("Board update in progress.");
      var world=p.getWorld();
      var a=front(world,wall.tile(0));
      var b=front(world,wall.tile(wall.size()-1));
      if(!world.getWorldBorder().isInside(a) || !world.getWorldBorder().isInside(b))
         throw new IllegalArgumentException("The board must be inside the world border.");
      var here=p.getLocation();
      double x=Math.clamp(here.getX(),Math.min(a.getX(),b.getX()),Math.max(a.getX(),b.getX()));
      double y=Math.clamp(here.getY(),b.getY(),a.getY());
      double z=Math.clamp(here.getZ(),Math.min(a.getZ(),b.getZ()),Math.max(a.getZ(),b.getZ()));
      if(here.distanceSquared(new Location(world,x,y,z))>144)throw new IllegalArgumentException("Stand within 12 blocks of the board.");
   }
   private void request(Player p,Wall wall,Board old,String link) {
      check(p,wall,old);
      var uri=Poster.url(link);
      var id=p.getUniqueId();
      if(busy.size()>=4 || !busy.add(id))throw new IllegalArgumentException("An image is still processing. Try again shortly.");
      int max=plugin.getConfig().getInt("boards.max-download-mb",6)*1024*1024;
      plugin.tell(p,"&bFitting image… &7Stay near the wall.");
      worker.execute(()->{
         byte[][] pixels=null;
         try{pixels=Poster.render(Poster.download(uri,max),wall);}
         catch(Exception failure){plugin.getLogger().warning("Poster import failed • "+failure.getClass().getSimpleName());}
         final var ready=pixels;
         if(!worker.isShutdown())Bukkit.getScheduler().runTask(plugin,()->{
            busy.remove(id);
            if(!p.isOnline())return;
            try{
               if(ready==null)throw new IllegalArgumentException("Use a direct public HTTPS image, PNG/JPEG/WebP/GIF up to "+(max>>20)+" MB and 16 MP. Check the server has enough memory. Redirects are disabled.");
               check(p,wall,old);
               publish(p,wall,old,ready);
            }catch(IllegalArgumentException ex){plugin.tell(p,"&c"+ex.getMessage());}
             catch(Exception ex){plugin.report(p,new IllegalStateException("Could not save board",ex));}
         });
      });
   }

   void publish(Player p,Wall wall,Board old,byte[][] pixels)throws IOException {
      var job=new Installation(p,wall,old,pixels);
      if(installing.putIfAbsent(job.board.id(),job)!=null)throw new IllegalArgumentException("Board update in progress.");
      busy.add(p.getUniqueId());
      job.step();
   }
   private final class Installation {
      final Player player;
      final World world;
      final Board old,board;
      final List<ItemFrame> created=new ArrayList<>();
      int done;
      Installation(Player p,Wall wall,Board previous,byte[][] pixels){
         player=p;world=p.getWorld();old=previous;
         int[] ids=old==null?new int[wall.size()]:old.maps().clone();
         board=new Board(old==null?UUID.randomUUID():old.id(),wall,ids,pixels);
      }
      void finish(){
         installing.remove(board.id());
         busy.remove(player.getUniqueId());
      }
      void rollback(){
         finish();
         created.forEach(Entity::remove);
         for(int n=0;n<done;n++){
            int i=index(n);
            int id=board.maps()[i];
            var tile=renderers.remove(id);
            var view=Bukkit.getMap(id);
            if(view!=null && tile!=null)view.removeRenderer(tile);
            if(old!=null && view!=null && id==old.maps()[i])bind(view,old.pixels()[i]);
         }
      }
      // Walk columns so a tall board only touches a couple of chunks per batch.
      int index(int n){return (n%board.wall().height())*board.wall().width()+n/board.wall().height();}
      void step()throws IOException {
         var wall=board.wall();
         try{
            int stop=done+Math.min(12,wall.size()-done);
            while(done<stop){
               int i=index(done);
               var c=wall.tile(i);
               var pos=front(world,c);
               if(!world.isChunkLoaded(c.x()>>4,c.z()>>4))world.getChunkAt(c.x()>>4,c.z()>>4);
               if(!world.isChunkLoaded(pos.getBlockX()>>4,pos.getBlockZ()>>4))pos.getChunk();
               if(old==null){
                  if(!world.getBlockAt(c.x(),c.y(),c.z()).getType().isSolid() || !pos.getBlock().getType().isAir() || !hanging(pos).isEmpty())
                     throw new IllegalArgumentException("Use an empty, solid wall with air in front.");
                  for(var other:boards.values()){
                     var w=other.wall();
                     if(w.world().equals(wall.world()) && w.contains(pos.getBlockX()-w.face().getModX(),pos.getBlockY(),pos.getBlockZ()-w.face().getModZ()))
                        throw new IllegalArgumentException("Boards would overlap.");
                  }
               }
               MapView view=old==null?null:Bukkit.getMap(old.maps()[i]);
               if(view==null)view=Bukkit.createMap(world);
               board.maps()[i]=view.getId();
               done++;
               bind(view,board.pixels()[i]);
               frame(world,board,i,created);
               for(Player viewer:world.getPlayers())if(viewer.getLocation().distanceSquared(pos)<64*64)viewer.sendMap(view);
            }
            if(done<wall.size()){
               Bukkit.getScheduler().runTask(plugin,()->{
                  if(!staff(player) || player.getWorld()!=world){rollback();return;}
                  try{step();}
                  catch(IllegalArgumentException ex){plugin.tell(player,"&c"+ex.getMessage());}
                  catch(Exception ex){plugin.report(player,new IllegalStateException("Could not save board",ex));}
               });
               return;
            }
            if(wall.size()>12){
               // Deflate off the tick thread. Commit on the main thread only
               // while this installation still owns the board.
               var scheduler=Bukkit.getScheduler();
               CompletableFuture.supplyAsync(()->{
                  try{return board.encode();}
                  catch(IOException ex){throw new CompletionException(ex);}
               },worker).whenComplete((encoded,error)->{
                  if(worker.isShutdown())return;
                  scheduler.runTask(plugin,()->{
                     if(installing.get(board.id())!=this)return;
                     try{
                        if(error!=null)throw new IOException("Compression failed",error);
                        commit(encoded);
                     }catch(Exception ex){
                        rollback();
                        plugin.report(player,new IllegalStateException("Could not save board",ex));
                     }
                  });
               });
               return;
            }
            commit(board.encode());
         }catch(Exception e){rollback();throw e;}
      }
      void commit(String encoded)throws IOException {
         var wall=board.wall();
         AtomicFiles.write(file(board.id()),encoded);
         boards.put(board.id(),board);
         finish();
         plugin.tell(player,"&aBoard saved &f"+wall.width()+" × "+wall.height()+" &7• Sneak-click to edit.");
      }
   }
   private void frame(World w,Board b,int index,List<ItemFrame> spawned){
      var c=b.wall().tile(index);
      var pos=front(w,c);
      ItemFrame frame=null;
      for(Entity v:hanging(pos)){
         if(!(v instanceof ItemFrame found) || !b.id().toString().equals(tag(v)))throw new IllegalArgumentException("The board space is occupied.");
         frame=found;
      }
      if(frame!=null && frame.getItem().getItemMeta() instanceof MapMeta old &&
          old.hasMapView() && old.getMapView()!=null && old.getMapView().getId()==b.maps()[index] && frame.getRotation()==Rotation.NONE)return;
      if(frame==null){
         if(!pos.getBlock().getType().isAir() || !w.getBlockAt(c.x(),c.y(),c.z()).getType().isSolid())throw new IllegalArgumentException("The wall has changed.");
         Class<? extends ItemFrame> kind=plugin.getConfig().getBoolean("boards.glowing-frames",true)?GlowItemFrame.class:ItemFrame.class;
         frame=w.spawn(pos,kind,f->{
            f.setFacingDirection(c.face(),true);
            f.setPersistent(true);f.setInvulnerable(true);f.setFixed(true);f.setVisible(false);
            f.setItemDropChance(0);
            f.getPersistentDataContainer().set(ID,PersistentDataType.STRING,b.id().toString());
         });
         spawned.add(frame);
         if(!frame.isValid()||frame.getFacing()!=c.face())throw new IllegalArgumentException("Frame placement was blocked.");
      }
      ItemStack stack=new ItemStack(Material.FILLED_MAP);
      MapMeta meta=(MapMeta)stack.getItemMeta();
      meta.setMapView(Objects.requireNonNull(Bukkit.getMap(b.maps()[index])));
      stack.setItemMeta(meta);
      frame.setItem(stack,false);frame.setRotation(Rotation.NONE);
   }
   private void remove(Player p,Board b) {
      check(p,b.wall(),b);
      try{Files.delete(file(b.id()));}catch(IOException ex){throw new IllegalStateException("Board storage unavailable.",ex);}
      boards.remove(b.id());
      release(b);
      for(var v:p.getWorld().getEntitiesByClass(ItemFrame.class))
         if(b.id().toString().equals(tag(v)))v.remove();
      plugin.tell(p,"&aBoard removed. The wall is unchanged.");
   }
   @EventHandler public void load(EntitiesLoadEvent e){
      Chunk chunk=e.getChunk();
      // A deleted or interrupted installation may have frames in unloaded chunks.
      for(Entity entity:e.getEntities())cleanOrphan(entity);
      if(boards.isEmpty())return;
      Bukkit.getScheduler().runTask(plugin,()->{
         if(chunk.isLoaded())for(var b:boards.values())if(b.wall().world().equals(chunk.getWorld().getUID()))repair(b,chunk);
      });
   }
   private void cleanOrphan(Entity entity){
      String name=tag(entity);
      if(name==null)return;
      try{
         UUID id=UUID.fromString(name);
         if(!boards.containsKey(id) && !installing.containsKey(id) && Files.notExists(file(id)))entity.remove();
      }catch(IllegalArgumentException ignored){}
   }
   private void repair(Board b,Chunk only){
      if(installing.containsKey(b.id()))return;
      World w=Bukkit.getWorld(b.wall().world());
      if(w==null)return;
      boolean changed=false;
      var wall=b.wall();
      int first=0,last=wall.width()-1;
      if(only!=null){
         boolean horizontal=wall.face().getModZ()!=0;
         int cross=horizontal?wall.z():wall.x(), normal=horizontal?wall.face().getModZ():wall.face().getModX();
         int chunk=horizontal?only.getZ():only.getX();
         if((cross>>4)!=chunk && ((cross+normal)>>4)!=chunk)return;
         int start=horizontal?wall.x():wall.z(), step=horizontal?wall.face().getModZ():-wall.face().getModX();
         int a=(((horizontal?only.getX():only.getZ())<<4)-start)*step, end=a+15*step;
         first=Math.max(first,Math.min(a,end));last=Math.min(last,Math.max(a,end));
      }
      for(int col=first;col<=last;col++)for(int row=0;row<wall.height();row++){
         int i=row*wall.width()+col;
         try{
            Corner c=wall.tile(i);
            Location pos=front(w,c);
            int x=pos.getBlockX()>>4,z=pos.getBlockZ()>>4;
            if(!w.isChunkLoaded(x,z)||!w.isChunkLoaded(c.x()>>4,c.z()>>4))continue;
            var view=Bukkit.getMap(b.maps()[i]);
            if(view==null){
               view=Bukkit.createMap(w);b.maps()[i]=view.getId();changed=true;
            }
            if(!renderers.containsKey(view.getId()))bind(view,b.pixels()[i]);
            frame(w,b,i,new ArrayList<>());
         }catch(RuntimeException ex){plugin.getLogger().warning("Could not restore board "+b.id()+" tile "+i+" • "+ex.getMessage());}
      }
      if(changed)try{AtomicFiles.write(file(b.id()),b.encode());}catch(IOException ex){plugin.getLogger().severe("Could not save replacement map IDs.");}
   }
}
