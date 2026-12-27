package nl.minetopia.ui;

import java.text.NumberFormat;
import java.util.Arrays;
import java.util.Locale;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class Style {
   private Style() {
   }

   public static String color(String s) {
      return ChatColor.translateAlternateColorCodes('&', s == null ? "" : s);
   }

   public static String balance(nl.minetopia.model.Profile p){
      if(p.exact==null)return money(p.balance);
      var format=NumberFormat.getNumberInstance(Locale.US);
      format.setMaximumFractionDigits(Math.max(2,p.exact.scale()));
      if(p.exact.stripTrailingZeros().scale()>0)format.setMinimumFractionDigits(2);
      return "$"+format.format(p.exact);
   }

   public static String money(long value) {
      return "$" + NumberFormat.getIntegerInstance(Locale.US).format(value);
   }

   public static ItemStack item(Material material, String name, String... lore) {
      ItemStack item = new ItemStack(material);
      ItemMeta meta = item.getItemMeta();
      meta.setDisplayName(color(name));
      meta.setLore(Arrays.stream(lore).map(Style::color).toList());
      meta.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS});
      item.setItemMeta(meta);
      return item;
   }
}
