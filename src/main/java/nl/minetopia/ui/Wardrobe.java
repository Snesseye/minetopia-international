package nl.minetopia.ui;

import java.util.*;
import nl.minetopia.Gear;
import org.bukkit.*;
import org.bukkit.attribute.*;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.persistence.PersistentDataType;

/** The stable collection code stays on each piece through trades and storage. */
public final class Wardrobe implements Listener {
   static final String[] SEASONS={"First Light","High Summer","After Dark","Cold Front","City Limits","Midnight Bureau"};
   static final String[] PIECES={"Cap","Jacket","Trousers","Boots"};
   static final EquipmentSlotGroup[] SLOTS={EquipmentSlotGroup.HEAD,EquipmentSlotGroup.CHEST,EquipmentSlotGroup.LEGS,EquipmentSlotGroup.FEET};
   static final Material[] LEATHER={Material.LEATHER_HELMET,Material.LEATHER_CHESTPLATE,Material.LEATHER_LEGGINGS,Material.LEATHER_BOOTS};
   record Look(String name,String line,int hat,int coat,int legs,int boots){
      int tint(int slot){return switch(slot){case 0->hat;case 1->coat;case 2->legs;default->boots;};}
      boolean bureau(){return name.equals("FBI Takeover");}
   }
   static final List<Look> LOOKS=List.of(
      new Look("Cherry Metro","Petals on the six o’clock train.",0xffc9de,0xe275a8,0x552949,0xffddec),
      new Look("Mint Condition","Fresh paint on the canal railings.",0x66eac1,0x167965,0x103e3e,0xc0ffe9),
      new Look("Courtyard Club","White lines and a grass court.",0xffffed,0x86bd39,0x224b37,0xf5ebca),
      new Look("Rain Check","Last tram through the drizzle.",0xf5cb39,0xf7a833,0x385573,0x14293b),
      new Look("Lilac Static","A pirate station at sunrise.",0xcbb1ff,0x8e74c9,0x433069,0xe0d5ff),
      new Look("Boardwalk","Salt on the cuffs. Sand in the seams.",0xfaf0d7,0x168bb6,0x225386,0xf59a53),
      new Look("Sunset Rally","One more lap along the coast.",0xf25737,0xff8430,0x642535,0xffd154),
      new Look("Lemon Ice","Served cold from the pier.",0xefff58,0xfff597,0x47c8bc,0xf7ffdb),
      new Look("Deep End","For the last swim of summer.",0x19e0fb,0x1362a6,0x0b2548,0x07afbb),
      new Look("Melon Soda","The corner shop’s summer special.",0x228357,0xff6379,0x3c9f69,0xffead9),
      new Look("Devil Red","A red light on every corner.",0xb00814,0xb00814,0xb00814,0xb00814),
      new Look("Pumpkin Riot","The market closes at midnight.",0x3b4d2b,0xe36717,0x472818,0x8c3917),
      new Look("Violet Hour","Velvet rope. No guest list.",0x291733,0x7226a6,0x31164b,0xe5a8ff),
      new Look("Copper Mile","Old coins, newer ambitions.",0xb86737,0x764130,0x254e4a,0xd18c52),
      new Look("Phantom Taxi","No meter after twelve.",0x201c2a,0xf5bd19,0x141217,0xe7d174),
      new Look("Candycane","Wrapped at the winter market.",0xff0000,0xffffff,0xff0000,0xffffff),
      new Look("Polar Expressway","Follow the lights through the snow.",0xc7f7ff,0x599fca,0x173b58,0xf3fcff),
      new Look("Black Ice","The road shines before it freezes.",0x0c131d,0x1b2d42,0x10141d,0x8cb5c7),
      new Look("Evergreen","Pine needles and brass bells.",0x1c6434,0x13442d,0x71232b,0xc09542),
      new Look("Aurora","Northern lights over the harbor.",0x37edbd,0x265b8b,0x462478,0xc687fb),
      new Look("Track Zero","The departure board skipped a line.",0xe6e9ed,0xdb343c,0x232837,0xf8f8ff),
      new Look("Night Courier","A sealed envelope before dawn.",0x22344b,0x244daf,0x142135,0xff8029),
      new Look("Radio Crush","Bass from a rooftop party.",0xfa74ee,0x8b22ae,0x20243d,0x31f8fc),
      new Look("Market Maker","Tailored above the exchange.",0x19312b,0x23614d,0x16251f,0x784728),
      new Look("Concrete Rose","A little color between the towers.",0x767881,0xb23768,0x3c4049,0xffb4ca),
      new Look("FBI Takeover","Black file. Iron footsteps.",0x000000,0x000000,0x000000,0x000000),
      new Look("Redacted","Even the label is classified.",0x141519,0x272729,0x151515,0x8c1025),
      new Look("Signal Sweep","Three short bursts on channel nine.",0x242c2c,0x41665b,0x192b2d,0xa0d349),
      new Look("White Collar","No fingerprints on the ledger.",0xf4eee4,0xece3d6,0x323445,0x171922),
      new Look("Witness Blue","Last seen under the bridge.",0x163376,0x172a51,0x13182b,0x4064aa)
   );
   public static boolean piece(ItemStack stack){return Gear.kind(stack).startsWith("wear_");}
   static Attribute attribute(String name){
      var a=Registry.ATTRIBUTE.get(NamespacedKey.minecraft(name));
      return Objects.requireNonNull(a!=null?a:Registry.ATTRIBUTE.get(NamespacedKey.minecraft("generic."+name)));
   }
   static ItemStack make(Look look,int part){
      int index=LOOKS.indexOf(look),season=index/5;
      String code="S0"+(season+1)+"."+String.format(Locale.ROOT,"%02d",index%5+1);
      boolean fast=look.bureau() && part==3;
      var item=Style.item(fast?Material.IRON_BOOTS:LEATHER[part],"&f&l"+look.name()+" &8• &7"+PIECES[part],
         "&bSeason 0"+(season+1)+"  &f"+SEASONS[season],"&7&o"+look.line(),"",
         fast?"&b+0.02 &fMovement speed":"&7Cosmetic  &8•  &fUnbreakable",
         "&8"+code+"  /  "+(part+1)+" of 4");
      var meta=item.getItemMeta();
      if(meta instanceof LeatherArmorMeta leather)leather.setColor(Color.fromRGB(look.tint(part)));
      meta.setUnbreakable(true);
      meta.addItemFlags(ItemFlag.HIDE_DYE,ItemFlag.HIDE_ENCHANTS,ItemFlag.HIDE_ATTRIBUTES,ItemFlag.HIDE_UNBREAKABLE);
      if(look.bureau()){
         meta.addEnchant(org.bukkit.enchantments.Enchantment.UNBREAKING,1,true);
         meta.setEnchantmentGlintOverride(true);
      }
      // An explicit modifier list replaces vanilla armor bonuses.
      meta.addAttributeModifier(attribute("armor"),new AttributeModifier(Gear.key("cosmetic_"+part),0,AttributeModifier.Operation.ADD_NUMBER,SLOTS[part]));
      if(fast)meta.addAttributeModifier(attribute("movement_speed"),new AttributeModifier(Gear.key("bureau_speed"),.02,AttributeModifier.Operation.ADD_NUMBER,EquipmentSlotGroup.FEET));
      meta.getPersistentDataContainer().set(Gear.key("gear"),PersistentDataType.STRING,"wear_"+code+"_"+part);
      Gear.unique(meta);
      item.setItemMeta(meta);
      return item;
   }
   private static boolean contains(Inventory inv){
      for(var i:inv.getContents())if(piece(i))return true;
      return false;
   }
   @EventHandler public void craft(PrepareItemCraftEvent e){
      for(var i:e.getInventory().getMatrix())if(piece(i)){e.getInventory().setResult(null);return;}
   }
   @EventHandler public void grind(PrepareGrindstoneEvent e){if(contains(e.getInventory()))e.setResult(null);}
   @EventHandler public void anvil(PrepareAnvilEvent e){if(contains(e.getInventory()))e.setResult(null);}
   @EventHandler public void smith(PrepareSmithingEvent e){if(contains(e.getInventory()))e.setResult(null);}
   @EventHandler public void wash(org.bukkit.event.player.PlayerInteractEvent e){
      if(e.getAction()==org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK && e.getClickedBlock()!=null &&
         e.getClickedBlock().getType()==Material.WATER_CAULDRON && piece(e.getItem()))e.setCancelled(true);
   }
}
