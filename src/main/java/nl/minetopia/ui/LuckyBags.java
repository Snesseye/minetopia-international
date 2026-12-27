package nl.minetopia.ui;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import nl.minetopia.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Directional;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.*;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import static nl.minetopia.ui.Style.*;

/** A map fixture is defined by its blocks. Only nearby machines need a visual entity. */
public final class LuckyBags implements Listener {
   private final MinetopiaPlugin plugin;
   private final Map<Location,ItemDisplay> displays=new HashMap<>();
   private final Map<Location,Long> scanned=new HashMap<>();
   private long cycle;
   public LuckyBags(MinetopiaPlugin plugin){this.plugin=plugin;}
   private boolean enabled(){return plugin.getConfig().getBoolean("lucky-bags.enabled",true);}
   static int season(ConfigurationSection c){return c.getInt("lucky-bags.season",1)-1;}
   public static void validate(ConfigurationSection c){
      int glow=c.getInt("lucky-bags.glow-percent",20);
      if(glow<0 || glow>100)throw new IllegalArgumentException("Glow chance must be between 0 and 100.");
      int min=c.getInt("lucky-bags.min-money"),max=c.getInt("lucky-bags.max-money");
      if(season(c)<0||season(c)>=Wardrobe.SEASONS.length || c.getInt("lucky-bags.price")<1 || min<1 || max<min || max>1000000000)
         throw new IllegalArgumentException("Select season 1–6, a positive price and an ordered money range.");
   }
   public static ItemStack kit(){
      return Gear.model(item(Material.PISTON,"&6Lucky Bag machine","&7Place on the street with two clear blocks.","&7Piston + barrier"),"lucky_kit");
   }
   public static ItemStack bag(){
      return Gear.model(item(Material.PAPER,"&d&lLucky Bag","&7Right-click in a city to unwrap.","&7One prize • Current season"),"lucky_bag");
   }
   public static Block base(Block b){
      if(b==null)return null;
      if(b.getType()==Material.BARRIER && b.getY()>b.getWorld().getMinHeight())b=b.getRelative(BlockFace.DOWN);
      return b.getType()==Material.PISTON && b.getY()+1<b.getWorld().getMaxHeight() && b.getRelative(BlockFace.UP).getType()==Material.BARRIER?b:null;
   }
   @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
   public void place(BlockPlaceEvent e){
      if(!Gear.kind(e.getItemInHand()).equals("lucky_kit"))return;
      var b=e.getBlockPlaced();
      if(!enabled() || !plugin.active(b.getWorld()) || b.getY()+1>=b.getWorld().getMaxHeight() ||
         !b.getRelative(BlockFace.UP).isEmpty() || !plugin.plots().allowed(e.getPlayer(),b.getRelative(BlockFace.UP).getLocation())){
         e.setCancelled(true);plugin.tell(e.getPlayer(),"&7Choose a city location with two clear blocks and building access.");return;
      }
      var data=(Directional)b.getBlockData();
      data.setFacing(e.getPlayer().getFacing().getOppositeFace());
      b.setBlockData(data,false);
      Bukkit.getScheduler().runTask(plugin,()->{
         if(e.isCancelled() || b.getType()!=Material.PISTON || !b.getRelative(BlockFace.UP).isEmpty())return;
         b.getRelative(BlockFace.UP).setType(Material.BARRIER,false);
         show(b);
      });
   }
   @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
   public void piston(BlockPistonExtendEvent e){
      if(enabled()&&plugin.active(e.getBlock().getWorld())&&base(e.getBlock())!=null)e.setCancelled(true);
   }
   @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
   public void remove(BlockBreakEvent e){
      var b=e.getBlock();
      if(!enabled() || !plugin.active(b.getWorld()) || b.getType()!=Material.PISTON || base(b)==null)return;
      Bukkit.getScheduler().runTask(plugin,()->{
         if(!e.isCancelled() && b.getType().isAir() && b.getRelative(BlockFace.UP).getType()==Material.BARRIER)
            b.getRelative(BlockFace.UP).setType(Material.AIR,false);
      });
   }
   private void show(Block b){
      var pos=b.getLocation();
      if(displays.containsKey(pos))return;
      var face=((Directional)b.getBlockData()).getFacing();
      float yaw=switch(face){case NORTH->180;case EAST->-90;case WEST->90;default->0;};
      var at=pos.clone().add(.5,0,.5);at.setYaw(yaw);
      displays.put(pos,b.getWorld().spawn(at,ItemDisplay.class,d->{
         d.setPersistent(false);d.setGravity(false);d.setInvulnerable(true);
         d.setBrightness(new Display.Brightness(15,15));
         d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
         d.setItemStack(Gear.model(new ItemStack(Material.PAPER),"lucky_machine"));
         d.setTransformation(new Transformation(new Vector3f(),new Quaternionf(),new Vector3f(1.5f),new Quaternionf()));
         d.setDisplayWidth(0);d.setDisplayHeight(0);
      }));
   }
   private static final Particle.DustOptions[] SPARKS={
      new Particle.DustOptions(Color.fromRGB(255,198,45),.67f),
      new Particle.DustOptions(Color.fromRGB(27,255,222),.65f),
      new Particle.DustOptions(Color.fromRGB(255,61,154),.67f)
   };
   private int step;
   public void effects(){
      step=(step+1)%120;
      for(var entry:displays.entrySet()){
         if(!entry.getValue().isValid())continue;
         var pos=entry.getKey();
         for(int i=0;i<3;i++){
            double t=((step+40*i)%120)/120.0, angle=t*4*Math.PI;
            pos.getWorld().spawnParticle(Particle.DUST,pos.getX()+.5+.87*Math.cos(angle),
               pos.getY()+.1+1.98*t,pos.getZ()+.5+.87*Math.sin(angle),1,0,0,0,0,SPARKS[i]);
         }
      }
   }
   public void tick(){
      cycle++;
      if(!enabled()){shutdown();return;}
      var nearby=new ArrayList<Location>();
      for(var p:Bukkit.getOnlinePlayers()){
         var w=p.getWorld();if(!plugin.active(w))continue;
         var here=p.getLocation();nearby.add(here);
         int x=here.getBlockX()&~3,y=here.getBlockY()&~3,z=here.getBlockZ()&~3;
         for(int dx=-8;dx<=8;dx+=4)for(int dz=-8;dz<=8;dz+=4)for(int dy=-4;dy<=4;dy+=4){
            int a=x+dx,h=y+dy,c=z+dz;
            if(h<w.getMinHeight() || h>=w.getMaxHeight() || !w.isChunkLoaded(a>>4,c>>4))continue;
            var cell=new Location(w,a,h,c);
            if(scanned.getOrDefault(cell,-20L)>cycle-12)continue;
            scanned.put(cell,cycle);
            for(int i=0;i<64;i++){
               var b=w.getBlockAt(a+(i&3),h+(i>>4),c+((i>>2)&3));
               if(b.getType()==Material.PISTON && base(b)!=null)show(b);
            }
         }
      }
      scanned.values().removeIf(t->t<=cycle-12);
      displays.entrySet().removeIf(e->{
         var pos=e.getKey();
         if(e.getValue().isValid() && nearby.stream().anyMatch(l->l.getWorld()==pos.getWorld()&&l.distanceSquared(pos)<400)
            && pos.getWorld().isChunkLoaded(pos.getBlockX()>>4,pos.getBlockZ()>>4) && base(pos.getBlock())!=null)return false;
         e.getValue().remove();return true;
      });
   }
   public void shutdown(){displays.values().forEach(Entity::remove);displays.clear();scanned.clear();}
   @EventHandler(priority=EventPriority.LOWEST)
   public void interact(PlayerInteractEvent e){
      if(e.getAction()!=Action.RIGHT_CLICK_AIR && e.getAction()!=Action.RIGHT_CLICK_BLOCK)return;
      var p=e.getPlayer();
      if(!enabled() || !plugin.active(p.getWorld()))return;
      if(e.getClickedBlock()!=null && java.util.Set.of(Material.RED_SANDSTONE_STAIRS,Material.PURPUR_STAIRS,Material.DROPPER).contains(e.getClickedBlock().getType()))return;
      var b=base(e.getClickedBlock());
      boolean bag=Gear.kind(e.getItem()).equals("lucky_bag");
      if(!bag && b==null)return;
      if(b!=null && e.useInteractedBlock()==Event.Result.DENY || bag && e.useItemInHand()==Event.Result.DENY)return;
      e.setCancelled(true);
      if(e.getHand()!=EquipmentSlot.HAND || p.isDead() || p.getGameMode()==GameMode.SPECTATOR || plugin.cuffs().held(p))return;
      try{
         if(bag && b==null)open(p);
         else{show(b);shop(p,b);}
      }catch(IllegalArgumentException ex){plugin.tell(p,"&7"+ex.getMessage());}
      catch(RuntimeException ex){plugin.report(p,ex);}
   }
   private void shop(Player p,Block b){
      var menus=plugin.menus();
      int cost=plugin.getConfig().getInt("lucky-bags.price");
      var s=menus.screen(p,27,"Lucky Bags",null);
      s.getInventory().setItem(4,Gear.model(item(Material.PAPER,"&d"+Wardrobe.SEASONS[season(plugin.getConfig())],
         "&f32% &7Seasonal clothing","&a20% &7Bank prize","&b15% &7Ammunition","&d13% &7Color voucher","&e10% &7Vitamin","&d8% &7Knife or baton","&62% &7Firearm",
         "&d✦ "+plugin.getConfig().getInt("lucky-bags.glow-percent",20)+"% glint chance on items"),"lucky_bag"));
      menus.button(s,11,item(Material.EMERALD,"&aBuy one • "+money(cost),"&7Debited from your bank account"),click->{
         if(!enabled() || p.getWorld()!=b.getWorld() || p.getLocation().distanceSquared(b.getLocation())>49 || base(b)==null ||
            p.isDead() || plugin.cuffs().held(p) || cost!=plugin.getConfig().getInt("lucky-bags.price"))
            throw new IllegalArgumentException("Reopen the Lucky Bag machine.");
         plugin.bank().purchase(p,bag(),cost);
         p.closeInventory();plugin.refresh(p);plugin.tell(p,"&aLucky Bag purchased for "+money(cost)+".");
      });
      menus.button(s,15,item(Material.BARRIER,"&cCancel"),click->p.closeInventory());
      menus.show(p,s);
   }
   enum Prize {CLOTHING,MONEY,AMMO,MELEE,GUN,COLOR,VITAMIN}
   static Prize prize(int roll){
      if(roll<0||roll>=100)throw new IllegalArgumentException();
      return roll<32?Prize.CLOTHING:roll<52?Prize.MONEY:roll<67?Prize.AMMO:roll<80?Prize.COLOR:roll<90?Prize.VITAMIN:roll<98?Prize.MELEE:Prize.GUN;
   }
   private void open(Player p){
      var random=ThreadLocalRandom.current();
      var cfg=plugin.getConfig();
      // Do not let a full inventory or a full account filter the random draw.
      if(p.getInventory().getItemInMainHand().getAmount()>1 && p.getInventory().firstEmpty()<0)
         throw new IllegalArgumentException("Free one inventory slot to unwrap the bag.");
      if(plugin.maximumBalance()-plugin.profile(p).balance<cfg.getInt("lucky-bags.max-money"))
         throw new IllegalArgumentException("Make room in your bank account for a prize first.");
      var tier=prize(random.nextInt(100));
      ItemStack reward=switch(tier){
         case CLOTHING -> Wardrobe.make(Wardrobe.LOOKS.get(season(cfg)*5+random.nextInt(5)),random.nextInt(4));
         case AMMO -> plugin.guns().ammo(Guns.ROUNDS.get(random.nextInt(Guns.ROUNDS.size())));
         case MELEE -> random.nextInt(3)==0?Guns.combatKnife():Guns.melee(random.nextBoolean());
         case GUN -> plugin.guns().issue(Guns.TYPES.get(random.nextInt(Guns.TYPES.size())));
         case COLOR -> Rewards.ticket(Rewards.CHANNELS.get(random.nextInt(4)),Rewards.PALETTE.get(random.nextInt(Rewards.PALETTE.size())));
         case VITAMIN -> Rewards.vitamin(1+random.nextInt(5));
         case MONEY -> null;
      };
      long money=reward==null?random.nextInt(cfg.getInt("lucky-bags.min-money"),1+cfg.getInt("lucky-bags.max-money")):0;
      boolean radiant=reward!=null && random.nextInt(100)<cfg.getInt("lucky-bags.glow-percent",20);
      if(radiant){
         var meta=reward.getItemMeta();
         meta.setEnchantmentGlintOverride(true);
         var lore=meta.hasLore()?new ArrayList<String>(meta.getLore()):new ArrayList<String>();
         lore.add(color("&d✦ &fLucky Bag • Radiant edition"));
         meta.setLore(lore);
         reward.setItemMeta(meta);
      }
      plugin.bank().openBag(p,reward,money);
      String rarity=switch(tier){case CLOTHING->"&fCommon";case MONEY->"&aUncommon";case AMMO,COLOR,VITAMIN->"&bRare";case MELEE->"&dEpic";case GUN->"&6Legendary";};
      plugin.tell(p,(radiant?"&d✦ Radiant ":"")+rarity+" &8• &f"+(reward==null?money(money)+" bank credit":reward.getItemMeta().getDisplayName()));
      plugin.refresh(p);
      p.getWorld().playSound(p.getLocation(),Sound.ENTITY_PLAYER_LEVELUP,.45f,1.35f);
      for(var color:List.of(Color.YELLOW,Color.FUCHSIA,Color.AQUA,Color.LIME))
         p.getWorld().spawnParticle(Particle.DUST,p.getLocation().add(0,1.4,0),12,.48,.54,.48,0,new Particle.DustOptions(color,1.1f));
   }
}
