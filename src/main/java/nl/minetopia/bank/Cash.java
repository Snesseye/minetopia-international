package nl.minetopia.bank;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import nl.minetopia.MinetopiaPlugin;
import nl.minetopia.ui.Style;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

public final class Cash {
   private final NamespacedKey key;
   private final LinkedHashMap<Material, Long> values = new LinkedHashMap<>();

   Cash(NamespacedKey key, Map<Material, Long> values) {
      this.key = key;
      this.values.putAll(values);
   }

   public Cash(MinetopiaPlugin plugin) {
      this(new NamespacedKey(plugin, "cash-value"), denominations(plugin));
   }

   public static void upgradeNotes(ConfigurationSection cfg){
      if(!cfg.contains("bank.denominations",true))return;
      var list=cfg.getConfigurationSection("bank.denominations");
      if(list==null || list.getValues(false).size()!=4 ||
         list.getLong("IRON_BLOCK")!=100 || list.getLong("GOLD_BLOCK")!=500 ||
         list.getLong("DIAMOND_BLOCK")!=2500 || list.getLong("EMERALD_BLOCK")!=10000)return;
      list.set("COAL_BLOCK",1);list.set("COPPER_BLOCK",50);list.set("LAPIS_BLOCK",5000);
   }

   public static void addThousand(ConfigurationSection cfg){
      var list=cfg.getConfigurationSection("bank.denominations");
      if(list==null || list.getKeys(false).size()!=7)return;
      var original=Map.of("COAL_BLOCK",1,"COPPER_BLOCK",50,"IRON_BLOCK",100,"GOLD_BLOCK",500,
         "DIAMOND_BLOCK",2500,"LAPIS_BLOCK",5000,"EMERALD_BLOCK",10000);
      if(original.entrySet().stream().allMatch(e->list.contains(e.getKey(),true) && list.getLong(e.getKey())==e.getValue()))
         list.set("REDSTONE_BLOCK",1000);
   }

   public static ItemStack art(ItemStack stack,long value){
      if(Set.of(1L,50L,100L,500L,1000L,2500L,5000L,10000L).contains(value))
         return nl.minetopia.Gear.model(stack,"note_"+value);
      return stack;
   }

   public void refreshNotes(org.bukkit.inventory.PlayerInventory inv){
      for(int i=0;i<inv.getSize();i++){
         var old=inv.getItem(i);
         if(old!=null && matches(old,old.getType()) && !old.getItemMeta().hasCustomModelData())
            inv.setItem(i,art(old,values.get(old.getType())));
      }
   }

   private static Map<Material, Long> denominations(MinetopiaPlugin plugin) {
      LinkedHashMap<Material, Long> values = new LinkedHashMap<>();
      ConfigurationSection section = Objects.requireNonNull(plugin.getConfig().getConfigurationSection("bank.denominations"));

      for (String name : section.getKeys(false)) {
         Material material = Material.matchMaterial(name);
         long value = section.getLong(name);
         if (material == null || !material.isBlock() || value <= 0L || value > 1000000000L) {
            throw new IllegalArgumentException("Invalid denomination: " + name);
         }

         values.put(material, value);
      }

      if (!values.isEmpty() && values.size() <= 8) {
         var sorted=new LinkedHashMap<Material,Long>();
         values.entrySet().stream().sorted(Map.Entry.comparingByValue()).forEach(e->sorted.put(e.getKey(),e.getValue()));
         return sorted;
      } else {
         throw new IllegalArgumentException("Configure between 1 and 8 cash denominations.");
      }
   }

   public Map<Material, Long> values() {
      return Collections.unmodifiableMap(this.values);
   }

   public boolean marked(ItemStack stack) {
      return stack != null && stack.hasItemMeta() && stack.getItemMeta().getPersistentDataContainer().has(this.key, PersistentDataType.LONG);
   }

   public boolean matches(ItemStack stack, Material material) {
      return stack != null
         && stack.getType() == material
         && this.marked(stack)
         && Objects.equals(this.values.get(material), stack.getItemMeta().getPersistentDataContainer().get(this.key, PersistentDataType.LONG));
   }

   public ItemStack item(Material material, int count) {
      return item(material,count,null);
   }

   private ItemStack item(Material material,int count,String city) {
      Long value = this.values.get(material);
      if (value == null) {
         throw new IllegalArgumentException("Unknown cash denomination.");
      } else {
         ItemStack item = Style.item(
            material, "&a&l" + Style.money(value), "&fCertified Minetopia money",
            "&7Issued by &f"+(city==null?"Minetopia Treasury":city+" City Bank"), "&7Accepted at every city ATM"
         );
         ItemMeta meta = item.getItemMeta();
         meta.getPersistentDataContainer().set(this.key, PersistentDataType.LONG, value);
         item.setItemMeta(meta);
         item.setAmount(count);
         return art(item,value);
      }
   }

   public static ItemStack[] copy(ItemStack[] contents) {
      return Arrays.stream(contents).map(i -> i == null ? null : i.clone()).toArray(ItemStack[]::new);
   }

   public ItemStack[] plan(ItemStack[] current, Material material, int amount, boolean deposit) {
      return plan(current,material,amount,deposit,null);
   }

   ItemStack[] plan(ItemStack[] current, Material material, int amount, boolean deposit, String city) {
      if (amount >= 1 && amount <= 64) {
         ItemStack[] result = copy(current);
         int remaining = amount;
         if (deposit) {
            for (int i = 0; i < result.length && remaining > 0; i++) {
               if (this.matches(result[i], material)) {
                  int take = Math.min(remaining, result[i].getAmount());
                  remaining -= take;
                  if (take == result[i].getAmount()) {
                     result[i] = null;
                  } else {
                     result[i].setAmount(result[i].getAmount() - take);
                  }
               }
            }

            if (remaining > 0) {
               throw new IllegalArgumentException("You do not have enough of this note.");
            }
         } else {
            ItemStack token = this.item(material, 1,city);

            for (ItemStack stack : result) {
               if (stack != null && stack.isSimilar(token) && remaining > 0) {
                  int put = Math.min(remaining, Math.max(0, stack.getMaxStackSize() - stack.getAmount()));
                  stack.setAmount(stack.getAmount() + put);
                  remaining -= put;
               }
            }

            for (int ix = 0; ix < result.length && remaining > 0; ix++) {
               if (result[ix] == null || Set.of(Material.AIR, Material.CAVE_AIR, Material.VOID_AIR).contains(result[ix].getType())) {
                  int put = Math.min(remaining, token.getMaxStackSize());
                  result[ix] = token.clone();
                  result[ix].setAmount(put);
                  remaining -= put;
               }
            }

            if (remaining > 0) {
               throw new IllegalArgumentException("Make space in your inventory first.");
            }
         }

         return result;
      } else {
         throw new IllegalArgumentException("Exchange 1 to 64 blocks at a time.");
      }
   }
}
