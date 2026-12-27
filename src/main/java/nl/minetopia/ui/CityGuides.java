package nl.minetopia.ui;

import java.util.*;
import nl.minetopia.*;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Each sign is one world-persistent display. Staff target its floor block to remove it. */
public final class CityGuides implements TabExecutor, Listener {
   private static final NamespacedKey KEY=Gear.key("street-guide");
   private final MinetopiaPlugin plugin;
   public CityGuides(MinetopiaPlugin plugin){this.plugin=plugin;}
   private static final NamespacedKey SITE=Gear.key("guide-institution");
   enum Site {
      BANK("City Bank","bank","Right-click an ATM for cash.|Left-click a note to deposit it.|Right-click to withdraw it.|Punch with a card to check funds.|Confirm card requests in chat."),
      TOWNHALL("Town Hall","hall","Register with the mayor.|Visit Level Check for upgrades.|Check the cost before you pay.|Find property with /plottp.|Ask at the permit desk for forms."),
      FIRE("Fire Station","fire","Report fires to the duty crew.|Give your street and plot number.|Tell us if anyone is trapped.|Leave the building by a safe exit.|Keep the engine bays clear."),
      PERMIT("Permit Center","permit","Tell the clerk what you plan to do.|Give your name and plot number.|Review the terms with the clerk.|Collect your signed permit book.|Keep it for inspections."),
      POLICE("Police Station","police","Report incidents to an officer.|Give the time and location.|Name any witnesses you saw.|Mention nearby security cameras.|Keep the vehicle entrance clear."),
      PRISON("Prison","prison","Check in with the duty officer.|Give the name of the inmate.|Wait for approval before entering.|Stay with your escort inside.|Keep cell doors and exits clear."),
      BUILDING("Building Center","building","Find a site with /plottp.|Check its limits with /plotinfo.|Bring your plans to the counter.|Ask which permits you need.|Add builders through /plotinfo."),
      WAREHOUSE("Wholesale Warehouse","warehouse","Right-click here to buy food.|Choose a product for your shop.|Order 16, 32 or 64 at a time.|Review the total before paying.|Orders come out of your bank.");
      final String title,art,body;
      Site(String title,String art,String body){this.title=title;this.art=art+"_board";this.body=body;}
      String id(){return name().toLowerCase(Locale.ROOT);}
      static Site find(String id){
         for(var site:values())if(site.id().equalsIgnoreCase(id))return site;
         throw new IllegalArgumentException("Select an institution from /cityguide.");
      }
   }
   private static boolean warehouse(Display d){
      return "warehouse".equals(d.getPersistentDataContainer().get(SITE,PersistentDataType.STRING));
   }
   private final Map<UUID,Interaction> targets=new HashMap<>();
   private boolean staff(Player p){return p.isOp() || p.hasPermission("minetopia.staff");}
   private final Map<String,TextDisplay> addresses=new HashMap<>();
   private void addresses(){
      var nearby=new HashSet<String>();
      for(var p:Bukkit.getOnlinePlayers()){
         var pos=p.getLocation();
         if(!plugin.active(pos.getWorld()))continue;
         for(var plot:plugin.store().plots.values()){
            var m=plot.marker;
            if(m==null||plot.civic||!plot.bounds.world().equals(pos.getWorld().getUID()))continue;
            if(Math.abs(pos.getX()-m.x())>12||Math.abs(pos.getZ()-m.z())>12||Math.abs(pos.getY()-m.y())>4)continue;
            if(!pos.getWorld().isChunkLoaded(m.x()>>4,m.z()>>4)||!nearby.add(plot.id))continue;
            var text=addresses.get(plot.id);
            if(text==null||!text.isValid()){
               var at=new Location(pos.getWorld(),m.x()+.5,m.y()+1.09,m.z()+.5);
               text=pos.getWorld().spawn(at,TextDisplay.class,t->{
                  t.setPersistent(false);t.setGravity(false);t.setInvulnerable(true);
                  t.setBillboard(Display.Billboard.VERTICAL);t.setSeeThrough(false);t.setShadowed(true);
                  t.setTransformation(scale(.68f));t.setViewRange(.18f);
               });
               addresses.put(plot.id,text);
            }
            String label="§f"+plot.id+"  "+(plot.vacant()?"§aFor sale":"§6Private");
            if(!label.equals(text.getText()))text.setText(label);
         }
      }
      addresses.entrySet().removeIf(e->{if(nearby.contains(e.getKey()))return false;e.getValue().remove();return true;});
   }
   public void tick(){
      addresses();
      var active=new HashSet<UUID>();
      for(var p:Bukkit.getOnlinePlayers()){
         if(!plugin.active(p.getWorld()))continue;
         for(var entity:p.getNearbyEntities(12,9,12)){
            if(!(entity instanceof Display d) || !d.getPersistentDataContainer().has(KEY,PersistentDataType.STRING))continue;
            if(!staff(p)&&!warehouse(d))continue;
            var id=d.getUniqueId();
            active.add(id);
            var hit=targets.get(id);
            if(hit==null || !hit.isValid()){
               boolean board=d instanceof ItemDisplay;
               hit=d.getWorld().spawn(d.getLocation().add(0,board?-1.1:0,0),Interaction.class,t->{
                  t.setPersistent(false);t.setVisibleByDefault(false);t.setGravity(false);t.setInvulnerable(true);
                  t.setInteractionWidth(board?3.7f:2.55f);
                  t.setInteractionHeight(board?2.2f:1.85f);
               });
               targets.put(id,hit);
            }
            if(!p.canSee(hit))p.showEntity(plugin,hit);
         }
      }
      targets.entrySet().removeIf(entry->{
         if(!active.contains(entry.getKey())){entry.getValue().remove();return true;}
         if(Bukkit.getEntity(entry.getKey()) instanceof Display d && !warehouse(d))
            for(var p:Bukkit.getOnlinePlayers())if(!staff(p)&&p.canSee(entry.getValue()))p.hideEntity(plugin,entry.getValue());
         return false;
      });
   }
   public void shutdown(){addresses.values().forEach(Entity::remove);addresses.clear();targets.values().forEach(Entity::remove);targets.clear();}
   @EventHandler public void precise(PlayerInteractAtEntityEvent e){click(e);}
   @EventHandler public void click(PlayerInteractEntityEvent e){
      var p=e.getPlayer();
      if(!(e.getRightClicked() instanceof Interaction hit) || e.getHand()!=EquipmentSlot.HAND)return;
      for(var entry:targets.entrySet()){
         if(!hit.equals(entry.getValue()))continue;
         e.setCancelled(true);
         if(!(Bukkit.getEntity(entry.getKey()) instanceof Display display))return;
         if(warehouse(display)&&(!staff(p)||!p.isSneaking())){shop(p,display,16);return;}
         if(!staff(p))return;
         var ui=plugin.menus();
         var s=ui.screen(p,27,display instanceof ItemDisplay?"Remove city board?":"Remove hologram?",null);
         ui.button(s,11,Style.item(Material.RED_CONCRETE,"&cRemove this display","&fKeep the floor and other signs."),click->{
            if(!staff(p)||!display.isValid()||p.getWorld()!=display.getWorld()||p.getLocation().distanceSquared(display.getLocation())>81)return;
            targets.remove(display.getUniqueId());
            hit.remove();display.remove();p.closeInventory();
            plugin.tell(p,"&aRemoved. &fPlace a replacement from the item cabinet.");
         });
         ui.button(s,15,Style.item(Material.LIME_DYE,"&aKeep display"),click->p.closeInventory());
         ui.show(p,s);return;
      }
   }
   static long wholesale(long unit,int qty,int discount){
      if(unit<1 || unit>1000000 || (qty!=16&&qty!=32&&qty!=64) || discount<0 || discount>90)
         throw new IllegalArgumentException("Invalid wholesale order.");
      return (unit*qty*(100-discount)+99)/100;
   }
   private long price(Vending.Meal meal,int qty){
      return wholesale(plugin.getConfig().getLong(meal.path()),qty,plugin.getConfig().getInt("vending.warehouse-discount-percent",25));
   }
   private boolean valid(Player p,Display d){
      return d.isValid() && warehouse(d) && p.getWorld()==d.getWorld() && plugin.active(p.getWorld())
         && p.getLocation().distanceSquared(d.getLocation())<=64 && !p.isDead();
   }
   private void shop(Player p,Display d,int qty){
      if(!valid(p,d)){p.closeInventory();return;}
      var ui=plugin.menus();
      var s=ui.screen(p,45,"Warehouse / "+qty+" per case",null);
      s.live=()->{if(!valid(p,d))p.closeInventory();};
      int i=0;
      for(var meal:Vending.Meal.values()){
         long total=price(meal,qty);
         var icon=meal.make("&f"+qty+" for "+Style.money(total),"&aReview order");
         icon.setAmount(qty);
         ui.button(s,new int[]{11,13,15,20,22,24}[i++],icon,c->review(p,d,meal,qty,total));
      }
      int slot=30;
      for(int size:new int[]{16,32,64}){
         var icon=Style.item(qty==size?Material.LIME_DYE:Material.CHEST,(qty==size?"&a":"&f")+size+" per case","&fChange order size");
         icon.setAmount(size);
         ui.button(s,slot++,icon,c->shop(p,d,size));
      }
      ui.button(s,40,Style.item(Material.BARRIER,"&cClose"),c->p.closeInventory());
      ui.show(p,s);
   }
   private void review(Player p,Display d,Vending.Meal meal,int qty,long total){
      if(!valid(p,d)){p.closeInventory();return;}
      var ui=plugin.menus();
      var s=ui.screen(p,36,"Warehouse / Review order",null);
      s.live=()->{if(!valid(p,d))p.closeInventory();};
      var icon=meal.make("&f"+qty+" items  •  "+Style.money(total),"&fBank  "+Style.money(plugin.profile(p).balance));
      icon.setAmount(qty);s.getInventory().setItem(13,icon);
      ui.button(s,20,Style.item(Material.ARROW,"&fBack to warehouse"),c->shop(p,d,qty));
      ui.button(s,24,Style.item(Material.LIME_DYE,"&aBuy "+qty+" × "+meal.title,"&fPay "+Style.money(total)+" from your bank"),c->{
         if(p.getOpenInventory().getTopInventory().getHolder()!=s || !valid(p,d)){p.closeInventory();return;}
         if(price(meal,qty)!=total){shop(p,d,qty);return;}
         var food=meal.make("&7Night Bite");food.setAmount(qty);
         plugin.bank().purchaseFood(p,food,total);
         p.closeInventory();plugin.refresh(p);
         plugin.tell(p,"&aReceived "+qty+" × "+meal.title+" &f−"+Style.money(total));
      });
      ui.show(p,s);
   }
   static String lines(Site site,String accent,String body){
      var rows=Arrays.stream((body.isBlank()?site.body:body).split("\\|")).map(String::strip).toList();
      if(rows.isEmpty() || rows.size()>5 || rows.stream().anyMatch(v->v.length()>40))
         throw new IllegalArgumentException("Use up to five lines of 40 characters each.");
      return accent+"§l"+site.title.toUpperCase(Locale.ROOT)+"\n\n§f"+String.join("\n§f",rows);
   }
   @Override public boolean onCommand(CommandSender sender,Command command,String alias,String[] a){
      if(!sender.hasPermission("minetopia.staff"))return true;
      try{
         if(a.length<1)return false;
         org.bukkit.block.Block floor;
         String body="";
         if(sender instanceof Player player){
            floor=player.getTargetBlockExact(12);
            if(a.length>2)body=String.join(" ",Arrays.copyOfRange(a,2,a.length));
         }else{
            if(a.length!=7 || !a[2].equalsIgnoreCase("at"))return false;
            World w=Bukkit.getWorld(a[3]);
            if(w==null)throw new IllegalArgumentException("World not found.");
            floor=w.getBlockAt(Integer.parseInt(a[4]),Integer.parseInt(a[5]),Integer.parseInt(a[6]));
            floor.getChunk().getEntities();
            for(int i=1;i<=5;i++)if(!floor.getRelative(0,i,0).isPassable())throw new IllegalArgumentException("Display space obstructed.");
         }
         if(floor==null || floor.isPassable())throw new IllegalArgumentException("Look at the floor below the guide.");
         World world=floor.getWorld();
         if(!plugin.active(world))throw new IllegalArgumentException("Choose a registered city.");
         var anchor=floor.getLocation().add(.5,0,.5);anchor.setY(floor.getBoundingBox().getMaxY());
         String key=floor.getX()+","+floor.getY()+","+floor.getZ();
         boolean remove=a[0].equalsIgnoreCase("remove");
         String type=a.length<2?"both":a[1].toLowerCase(Locale.ROOT);
         if(!remove&&!List.of("board","guide","both").contains(type))return false;
         Site site=remove?null:Site.find(a[0]);
         String text=remove?"":lines(site,plugin.cityColor(plugin.store().cities.get(world.getUID())),body);
         boolean board=!type.equals("guide"),guide=!type.equals("board");
         int count=0;
         for(var entity:world.getNearbyEntities(anchor.clone().add(0,2,0),2,4,2)){
            if(!(entity instanceof Display d))continue;
            var data=d.getPersistentDataContainer();
            String value=data.get(KEY,PersistentDataType.STRING);
            if(value==null||!value.startsWith(key+"/"))continue;
            if(remove){
               Interaction hit=targets.remove(d.getUniqueId());
               if(hit!=null)hit.remove();
               d.remove();count++;continue;
            }
            String saved=data.get(SITE,PersistentDataType.STRING);
            if(saved==null && d instanceof TextDisplay old && guide){
               String legacy=site==Site.TOWNHALL?"TOWN HALL\n\nRegister with the mayor.\nVisit Level Check to upgrade.":
                     site==Site.BANK?"CITY BANK\n\nUse an ATM to manage cash.\nPunch with a card to check funds.":null;
               if(legacy!=null && legacy.equals(ChatColor.stripColor(old.getText()))){
                  old.setText(text);data.set(SITE,PersistentDataType.STRING,site.id());saved=site.id();
               }
            }
            if(saved!=null&&!saved.equals(site.id()))throw new IllegalArgumentException("Another institution is here. Use /cityguide remove first.");
            if(value.equals(key+"/true"))board=false;else guide=false;
         }
         if(remove){sender.sendMessage("Removed "+count+" city display(s).");return true;}
         if(board){
            ItemStack art=Gear.model(new ItemStack(Material.PAPER),site.art);
            world.spawn(anchor.clone().add(0,4.12,0),ItemDisplay.class,d->{
               prepare(d,key,true,site);
               d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
               d.setItemStack(art);d.setDisplayWidth(0);d.setDisplayHeight(0);
               d.setTransformation(scale(4.5f));
            });
         }
         if(guide){
            world.spawn(anchor.clone().add(0,1,0),TextDisplay.class,d->{
               prepare(d,key,false,site);
               d.setText(text);d.setAlignment(TextDisplay.TextAlignment.CENTER);d.setLineWidth(248);
               d.setShadowed(true);d.setSeeThrough(false);d.setBackgroundColor(Color.fromARGB(92,14,16,19));
               d.setTransformation(scale(1.05f));
            });
         }
         sender.sendMessage(site.title+" at "+key+" • "+(board||guide?"Placed":"Already here")+
            (site==Site.WAREHOUSE?". Sneak-click to remove.":". Right-click to remove."));
      }catch(IllegalArgumentException ex){sender.sendMessage(ex.getMessage());}
      return true;
   }
   private static Transformation scale(float value){
      return new Transformation(new Vector3f(),new Quaternionf(),new Vector3f(value),new Quaternionf());
   }
   private static void prepare(Display d,String key,boolean board,Site site){
      d.getPersistentDataContainer().set(SITE,PersistentDataType.STRING,site.id());
      d.setPersistent(true);d.setInvulnerable(true);d.setGravity(false);
      d.setBillboard(Display.Billboard.VERTICAL);d.setBrightness(new Display.Brightness(15,15));
      d.getPersistentDataContainer().set(KEY,PersistentDataType.STRING,key+"/"+board);
   }
   @Override public List<String> onTabComplete(CommandSender sender,Command command,String alias,String[] args){
      if(args.length==1){
         var ids=new ArrayList<String>();for(var site:Site.values())ids.add(site.id());
         ids.add("remove");return ids;
      }
      return args.length==2?List.of("both","guide","board"):List.of();
   }
}
