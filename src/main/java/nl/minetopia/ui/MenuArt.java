package nl.minetopia.ui;

import java.util.*;
import nl.minetopia.Gear;
import org.bukkit.*;
import org.bukkit.inventory.ItemStack;

/** Inventory art lives in title glyphs and display-only item copies. */
public final class MenuArt {
   static final String[] THEMES={"staff","level","city","bank","terminal","garage","wardrobe","security","storage","snacks","property","identity"};
   static int theme(String title){
      String s=ChatColor.stripColor(ChatColor.translateAlternateColorCodes('&',title)).toLowerCase(Locale.ROOT);
      if(s.contains("level check"))return 1;
      if(s.contains("city")||s.contains("cities")||s.contains("npc")||s.contains("service"))return 2;
      if(s.contains("bank")||s.contains("treasury"))return 3;
      if(s.contains("terminal")||s.contains("payment"))return 4;
      if(s.contains("garage")||s.contains("cars"))return 5;
      if(s.contains("wardrobe"))return 6;
      if(s.contains("sentinel")||s.contains("security"))return 7;
      if(s.contains("trunk")||s.contains("transfer")||s.contains("cabinet")||s.contains("storage"))return 8;
      if(s.contains("bite")||s.contains("vending"))return 9;
      if(s.contains("propert")||s.contains("plots"))return 10;
      if(s.contains("trade")||s.contains("identity")||s.contains("citizens"))return 11;
      return 0;
   }
   public static String title(String raw){
      String name=ChatColor.stripColor(ChatColor.translateAlternateColorCodes('&',raw)).replace("Minetopia  /  ","").replace("  /  "," / ");
      return name.length()>24?name.substring(0,23)+"…":name;
   }

   // Overlay only unused 18px cells. The inventory, its buttons and all storage
   // slots retain the client's own textures. Match the advances in interface.mjs.
   static String layout(Menus.Screen screen){
      var inv=screen.getInventory();
      BitSet visible=(BitSet)screen.openSlots.clone();
      for(int i=0;i<inv.getSize();i++){
         var item=inv.getItem(i);
         if(item!=null && !item.getType().isAir())visible.set(i);
      }
      return layout(screen.title,inv.getSize(),visible);
   }
   static String layout(String name,int size,BitSet visible){
      if(visible.nextClearBit(0)>=size)return name;
      var out=new StringBuilder("§f");
      for(int i=0;i<size;i++){
         if(visible.get(i))out.append('\ue601'); // advance one slot
         else out.append('\ue600').append((char)(0xe610+i/9)); // -1, then 18 + font spacing
         if(i%9==8)out.append('\ue602'); // back to the title's left edge
      }
      return out.append("§x§4§0§4§0§4§0").append(name).toString();
   }
   static String icon(Material m,String label,int theme){
      String s=label.toLowerCase(Locale.ROOT);
      if(s.isBlank())return null;
      if(s.equals("street machines"))return "ui_terminal";
      if(s.equals("city supplies"))return "ui_case";
      if(s.equals("currency"))return "ui_coin";
      if(s.equals("lucky bags"))return "ui_basket";
      if(s.equals("city guides"))return "ui_map";
      if(s.equals("tuning & fuel"))return "ui_fuel";
      if(s.equals("service npcs"))return "ui_identity";
      if(s.equals("permit desk"))return "ui_guide";
      if(s.equals("citizens"))return "ui_user";
      if(s.equals("vehicle garage"))return "ui_garage";
      if(s.equals("image boards"))return "ui_image";
      if(s.startsWith("+ "))return "ui_plus";
      if(s.startsWith("− "))return "ui_minus";
      if(s.startsWith("upgrade to level"))return "ui_up";
      if(s.startsWith("no upgrade"))return "ui_lock";
      if(s.contains("next") || s.startsWith("turn right"))return "ui_next";
      if(s.contains("back")||s.startsWith("previous")||s.startsWith("turn left"))return "ui_back";
      if(s.contains("settings")||s.contains("preferences"))return "ui_gear";
      if(s.contains("camera")||s.equals("security"))return "ui_camera";
      if(s.startsWith("motion recording"))return "ui_record";
      if(s.startsWith("refresh")||s.equals("reset"))return "ui_refresh";
      if(s.startsWith("wardrobe") || s.startsWith("s0"))return "ui_wardrobe";
      if(s.contains("trunk")||s.contains("pack car")||s.contains("complete set"))return "ui_case";
      if(s.equals("live view")||s.equals("resume")||s.startsWith("replay"))return "ui_play";
      if(s.equals("pause"))return "ui_pause";
      if(s.equals("stop"))return "ui_stop";
      if(s.contains("tilt down"))return "ui_down";
      if(s.contains("tilt up"))return "ui_up";
      if(s.contains("cities")||s.contains("registry"))return "ui_city";
      if(s.contains("properties")||s.contains("market"))return "ui_property";
      if(s.contains("owners")||s.contains("members"))return "ui_key";
      if(s.contains("account")||s.contains("treasury"))return "ui_bank";
      if(s.contains("terminal"))return "ui_terminal";
      if(s.contains("board"))return "ui_image";
      if(s.contains("confirm")||s.startsWith("request ")||s.startsWith("register")||s.startsWith("buy "))return "ui_accept";
      if(s.equals("atm"))return "ui_bank";
      if(s.equals("item cabinet"))return "ui_case";
      if(s.equals("drive"))return "ui_garage";
      if(s.startsWith("public building"))return s.endsWith("on")?"ui_on":"ui_off";
      String symbol=switch(m){
         case BARRIER,RED_CONCRETE,RED_DYE -> "close";
         case LIME_DYE,LIME_CONCRETE,EMERALD,EMERALD_BLOCK -> "accept";
         case ARROW -> "back";
         case SPECTRAL_ARROW -> "next";
         case BOOK,WRITABLE_BOOK,KNOWLEDGE_BOOK -> "guide";
         case NAME_TAG -> "tag";
         case MAP,COMPASS -> "map";
         case FILLED_MAP -> "play";
         case EXPERIENCE_BOTTLE -> "level";
         case COMPARATOR,REPEATER -> "gear";
         case GRAY_DYE,GRAY_CONCRETE -> "off";
         case CLOCK -> "time";
         case GOLD_INGOT,ENDER_CHEST -> "coin";
         case MINECART -> "garage";
         case BARREL,CHEST -> "case";
         case GRASS_BLOCK,OAK_FENCE -> "property";
         case DROPPER -> "trash";
         case APPLE,GOLDEN_APPLE -> "heart";
         case OBSERVER -> "security";
         case WRITTEN_BOOK,PAPER -> label.contains("$")?"coin":"edit";
         case NETHER_STAR -> THEMES[theme];
         case PAINTING -> "image";
         case PLAYER_HEAD,VILLAGER_SPAWN_EGG -> "user";
         default -> null;
      };
      return symbol==null?null:"ui_"+symbol;
   }
   static String tint(String line,String accent){
      return line.replaceAll("(?i)§[78]","§f").replaceAll("(?i)§[1-69a-e]",accent);
   }
   static void decorate(Menus.Screen screen){
      var inv=screen.getInventory();
      for(int slot=0;slot<inv.getSize();slot++){
         if(screen.openSlots.get(slot))continue;
         var old=inv.getItem(slot);
         if(old==null || !old.hasItemMeta())continue;
         var before=old.getItemMeta();
         if(screen.accent!=null && before.hasDisplayName() && !Wardrobe.piece(old)){
            before.setDisplayName(tint(before.getDisplayName(),screen.accent));
            if(before.hasLore())before.setLore(before.getLore().stream().map(line->tint(line,screen.accent)).toList());
            old.setItemMeta(before);inv.setItem(slot,old);
         }
         if(Wardrobe.piece(old) || before.hasCustomModelData() || !before.hasDisplayName() || before instanceof org.bukkit.inventory.meta.SkullMeta skull && skull.getOwnerProfile()!=null)continue;
         String id=icon(old.getType(),ChatColor.stripColor(before.getDisplayName()),screen.theme);
         if(id==null)continue;
         var art=Gear.model(new ItemStack(Material.PAPER,old.getAmount()),id);
         var meta=art.getItemMeta();meta.setDisplayName(before.getDisplayName());meta.setLore(before.getLore());
         art.setItemMeta(meta);inv.setItem(slot,art);
      }
   }
}
