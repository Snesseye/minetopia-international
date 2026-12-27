package nl.minetopia;

import java.util.UUID;
import java.util.List;
import org.bukkit.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

public final class Gear {
   public static final String[] MODELS = {"pistol","carbine","ammo","bullet","suitcase","pass","wand","kit",
      "gasoline","mustang","corvette","ram","compact","v8","transmission","brakes","injection","tank","spoiler",
      "mustang_sport","corvette_sport","ram_sport","compact_sport","mayor_body","mayor_head","level_body","level_head"};
   private static final String[] DRIVE = {
      "drive_mustang", "drive_mustang_sport", "axle_mustang_front", "axle_mustang_rear",
      "drive_corvette", "drive_corvette_sport", "axle_corvette_front", "axle_corvette_rear",
      "drive_ram", "drive_ram_sport", "axle_ram_front", "axle_ram_rear",
      "drive_compact", "drive_compact_sport", "axle_compact_front", "axle_compact_rear"};
   private static final String[] SECURITY={"camera","computer","camera_base"};
   private static final String[] ART={
      "vending", "computer_shell", "ui_staff", "ui_level", "ui_city", "ui_bank",
      "ui_terminal", "ui_garage", "ui_wardrobe", "ui_security", "ui_storage", "ui_snacks",
      "ui_property", "ui_identity", "ui_back", "ui_next", "ui_close", "ui_accept",
      "ui_plus", "ui_minus", "ui_gear", "ui_lock", "ui_up", "ui_guide",
      "ui_time", "ui_key", "ui_camera", "ui_play", "ui_pause", "ui_stop",
      "ui_refresh", "ui_coin", "ui_case", "ui_map", "ui_heart", "ui_record",
      "ui_image", "ui_check", "ui_user", "ui_card", "ui_basket", "ui_trash",
      "ui_fuel", "ui_edit", "ui_screen", "ui_tag", "ui_folder", "ui_down",
      "ui_on", "ui_off", "tile_staff", "tile_level", "tile_city", "tile_bank",
      "tile_terminal", "tile_garage", "tile_wardrobe", "tile_security", "tile_storage", "tile_snacks",
      "tile_property", "tile_identity", "food_apple", "food_bread", "food_cookie", "food_baked_potato",
      "food_cooked_beef", "food_golden_carrot"};
   private static final List<String> EXTRA=List.of(
      "smg", "marksman", "compact_ammo", "heavy_ammo",
      "knife", "baton", "lucky_bag", "lucky_machine",
      "lucky_kit", "atlas", "atlas_sport", "drive_atlas",
      "drive_atlas_sport", "axle_atlas_front", "axle_atlas_rear", "summit",
      "summit_sport", "drive_summit", "drive_summit_sport", "axle_summit_front",
      "axle_summit_rear", "formula", "formula_sport", "drive_formula",
      "drive_formula_sport", "axle_formula_front", "axle_formula_rear", "falcon",
      "falcon_sport", "drive_falcon", "drive_falcon_sport", "axle_falcon_front",
      "axle_falcon_rear", "rescue", "rescue_sport", "drive_rescue",
      "drive_rescue_sport", "axle_rescue_front", "axle_rescue_rear",
      "note_1", "note_50", "note_100", "note_500", "note_2500", "note_5000", "note_10000", "bank_board", "hall_board", "note_1000", "combat_knife",
      "charger", "charger_sport", "drive_charger", "drive_charger_sport", "axle_charger_front", "axle_charger_rear",
      "royal", "royal_sport", "drive_royal", "drive_royal_sport", "axle_royal_front", "axle_royal_rear",
      "gto", "gto_sport", "drive_gto", "drive_gto_sport", "axle_gto_front", "axle_gto_rear",
      "fire_board", "permit_board", "police_board", "prison_board", "building_board", "warehouse_board",
      "wheel_mustang_left", "wheel_mustang_right", "wheel_corvette_left", "wheel_corvette_right",
      "wheel_ram_left", "wheel_ram_right", "wheel_compact_left", "wheel_compact_right",
      "wheel_atlas_left", "wheel_atlas_right", "wheel_summit_left", "wheel_summit_right",
      "wheel_formula_left", "wheel_formula_right", "wheel_charger_left", "wheel_charger_right",
      "wheel_royal_left", "wheel_royal_right", "wheel_gto_left", "wheel_gto_right",
      "vitamin_a", "vitamin_b", "vitamin_c", "vitamin_d",
      "vitamin_e", "color_voucher", "taser", "vape_mint", "vape_berry", "haze", "flux",
      "taser_0", "taser_1", "taser_2", "taser_3", "taser_4", "taser_5",
      "riviera", "riviera_sport", "drive_riviera", "drive_riviera_sport", "axle_riviera_front", "axle_riviera_rear",
      "sprint", "sprint_sport", "drive_sprint", "drive_sprint_sport", "axle_sprint_front", "axle_sprint_rear");
   private static final NamespacedKey KIND = key("gear");
   public static NamespacedKey key(String id) { return new NamespacedKey("minetopia",id); }
   private Gear() {}

   public static ItemStack model(ItemStack stack, String id) {
      return appearance(stack,id,id);
   }
   static ItemStack appearance(ItemStack stack,String id,String kind) {
      ItemMeta meta = stack.getItemMeta();
      int index = java.util.Arrays.asList(MODELS).indexOf(id);
      if(id.matches("trash_([0-9]|1[0-9]|2[0-6])"))index=MODELS.length+Integer.parseInt(id.substring(6));
      if(id.equals("cuffs"))index=MODELS.length+27;
      if(index<0){
         int part=java.util.Arrays.asList(DRIVE).indexOf(id);
         if(part>=0)index=MODELS.length+28+part;
      }
      if(index<0){
         int part=java.util.Arrays.asList(SECURITY).indexOf(id);
         if(part>=0)index=MODELS.length+28+DRIVE.length+part;
      }
      if(index<0){
         int part=java.util.Arrays.asList(ART).indexOf(id);
         if(part>=0)index=MODELS.length+28+DRIVE.length+SECURITY.length+part;
      }
      if(index<0 && EXTRA.contains(id))index=MODELS.length+28+DRIVE.length+SECURITY.length+ART.length+EXTRA.indexOf(id);
      if (index < 0) throw new IllegalArgumentException("Unknown item model");
      meta.setCustomModelData(62101 + index);
      meta.getPersistentDataContainer().set(KIND,PersistentDataType.STRING,kind);
      // 1.21.4+ supports an isolated item definition, so no vanilla definitions need replacing.
      try {
         String server = Bukkit.getBukkitVersion().split("-")[0];
         if (!server.matches("1[.]21([.][123])?")) {
            ItemMeta.class.getMethod("setItemModel",NamespacedKey.class).invoke(meta,key(id));
         }
      } catch (ReflectiveOperationException ignored) {
         // Older Spigot versions use the model data fallback.
      }
      stack.setItemMeta(meta);
      return stack;
   }

   public static String kind(ItemStack stack) {
      if (stack == null || !stack.hasItemMeta()) return "";
      return stack.getItemMeta().getPersistentDataContainer().getOrDefault(KIND,PersistentDataType.STRING,"");
   }

   public static void unique(ItemMeta meta) {
      meta.getPersistentDataContainer().set(key("serial"),PersistentDataType.STRING,UUID.randomUUID().toString());
   }

   public static String serial(ItemStack item) {
      if (item == null || !item.hasItemMeta()) return "";
      return item.getItemMeta().getPersistentDataContainer().getOrDefault(key("serial"),PersistentDataType.STRING,"");
   }
}
