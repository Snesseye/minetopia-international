package nl.minetopia.ui;

import java.util.*;
import nl.minetopia.*;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Each sign is one world-persistent display. Staff target its floor block to remove it. */
public final class CityGuides implements TabExecutor {
   private static final NamespacedKey KEY=Gear.key("street-guide");
   private final MinetopiaPlugin plugin;
   public CityGuides(MinetopiaPlugin plugin){this.plugin=plugin;}
   static String lines(boolean bank,String accent,String body){
      String title=bank?"CITY BANK":"TOWN HALL";
      String content=body.isBlank()?(bank?"Use an ATM to manage cash.|Collect a card for payments.":"Register with the mayor.|Visit Level Check to upgrade."):body;
      var lines=Arrays.stream(content.split("\\|")).map(String::strip).toList();
      if(lines.size()>5 || lines.stream().anyMatch(v->v.length()>40))
         throw new IllegalArgumentException("Use up to five lines of 40 characters each.");
      return accent+"§l"+title+"\n\n§f"+String.join("\n§f",lines);
   }
   @Override public boolean onCommand(CommandSender sender,Command command,String alias,String[] a){
      if(!(sender instanceof Player p)||!p.hasPermission("minetopia.staff"))return true;
      try{
         if(a.length<1)return false;
         if(!plugin.active(p.getWorld()))throw new IllegalArgumentException("Stand in a registered city.");
         var floor=p.getTargetBlockExact(12);
         if(floor==null || floor.isPassable())throw new IllegalArgumentException("Look at the floor below the guide.");
         var anchor=floor.getLocation().add(.5,0,.5);anchor.setY(floor.getBoundingBox().getMaxY());
         String key=floor.getX()+","+floor.getY()+","+floor.getZ();
         var nearby=p.getWorld().getNearbyEntities(anchor.clone().add(0,2,0),3,4,3);
         boolean remove=a[0].equalsIgnoreCase("remove");
         boolean bank=a[0].equalsIgnoreCase("bank");
         boolean board=a.length>1&&a[1].equalsIgnoreCase("board");
         if(!remove && (a.length<2 || !bank&&!a[0].equalsIgnoreCase("townhall") || !board&&!a[1].equalsIgnoreCase("guide")))return false;
         int count=0;
         for(var entity:nearby){
            if(!(entity instanceof Display))continue;
            String value=entity.getPersistentDataContainer().get(KEY,PersistentDataType.STRING);
            if(value==null||!value.startsWith(key+"/"))continue;
            if(remove){entity.remove();count++;}
            else if(value.equals(key+"/"+board))throw new IllegalArgumentException("A display is already here. Use /cityguide remove first.");
         }
         if(remove){plugin.tell(p,"&7Removed "+count+" city display(s).");return true;}
         if(board){
            ItemStack art=Gear.model(new ItemStack(Material.PAPER),bank?"bank_board":"hall_board");
            p.getWorld().spawn(anchor.add(0,3.55,0),ItemDisplay.class,d->{
               prepare(d,key,true);
               d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
               d.setItemStack(art);d.setDisplayWidth(5);d.setDisplayHeight(3);
               d.setTransformation(scale(4.5f));
            });
         }else{
            String accent=plugin.cityColor(plugin.store().cities.get(p.getWorld().getUID()));
            String text=lines(bank,accent,String.join(" ",Arrays.copyOfRange(a,2,a.length)));
            p.getWorld().spawn(anchor.add(0,1,0),TextDisplay.class,d->{
               prepare(d,key,false);
               d.setText(text);d.setAlignment(TextDisplay.TextAlignment.CENTER);d.setLineWidth(248);
               d.setShadowed(true);d.setSeeThrough(false);d.setBackgroundColor(Color.fromARGB(92,14,16,19));
               d.setTransformation(scale(1.05f));
            });
         }
         plugin.tell(p,"&aPlaced. &7Aim at the same floor block and use /cityguide remove to take it down.");
      }catch(IllegalArgumentException ex){plugin.tell(p,"&7"+ex.getMessage());}
      return true;
   }
   private static Transformation scale(float value){
      return new Transformation(new Vector3f(),new Quaternionf(),new Vector3f(value),new Quaternionf());
   }
   private static void prepare(Display d,String key,boolean board){
      d.setPersistent(true);d.setInvulnerable(true);d.setGravity(false);
      d.setBillboard(Display.Billboard.VERTICAL);d.setBrightness(new Display.Brightness(15,15));
      d.getPersistentDataContainer().set(KEY,PersistentDataType.STRING,key+"/"+board);
   }
   @Override public List<String> onTabComplete(CommandSender sender,Command command,String alias,String[] args){
      return args.length==1?List.of("bank","townhall","remove"):args.length==2?List.of("guide","board"):List.of();
   }
}
