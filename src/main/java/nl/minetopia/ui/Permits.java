package nl.minetopia.ui;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import nl.minetopia.*;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerEditBookEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.*;
import org.bukkit.persistence.PersistentDataType;
import static nl.minetopia.ui.Style.*;

/** A physical, issuer-bound book and quill becomes an original transferable permit. */
public final class Permits implements Listener,TabExecutor {
   private static final NamespacedKey FORM=Gear.key("permit-form"), SIGNED=Gear.key("permit-issued");
   private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("dd-MM-uuuu");
   private final MinetopiaPlugin plugin;
   private final Menus ui;
   public Permits(MinetopiaPlugin plugin){this.plugin=plugin;this.ui=plugin.menus();}
   enum Form {
      DRIVING("Driving licence","licensing","Vehicle class","Car, truck or bike","ui_garage","§3"),
      BUSINESS("Business licence","licensing","Business name","Shop or company","ui_bank","§3"),
      PARKING("Parking permit","police","Parking zone","Zone or street","ui_map","§1"),
      FIREARMS("Firearms permit","police","Licence class","Authorised class","ui_lock","§1"),
      EVENT("Event permit","city","Event name","Name and venue","ui_city","§5"),
      BUILDING("Building permit","city","Plot reference","Plot ID or street","ui_property","§5");
      final String title,group,field,hint,icon,ink;
      Form(String title,String group,String field,String hint,String icon,String ink){
         this.title=title;this.group=group;this.field=field;this.hint=hint;this.icon=icon;this.ink=ink;
      }
      String office(){return switch(group){case "licensing"->"Licensing office";case "police"->"Police service";default->"City hall";};}
      boolean allows(Player p){
         return p.hasPermission("minetopia.staff") || p.hasPermission("minetopia.permit."+group)
            || group.equals("police") && p.hasPermission("minetopia.police");
      }
      List<String> template(){
         return List.of(prompt(1,"Holder","Player name"),prompt(2,field,hint),
            prompt(3,"Conditions","Or enter None"),prompt(4,"Valid for","Days from 1 to 365"));
      }
      String prompt(int page,String field,String hint){
         return "CITY FORM    "+page+"/4\n"+title+"\n---------------\n"+field+"\n"+hint+"\n\n> ";
      }
   }
   record Fields(String holder,String scope,String terms,int days){}
   private record Draft(UUID id,UUID issuer,UUID city,Form form){
      String tag(){return id+"|"+issuer+"|"+city+"|"+form.name();}
      static Draft read(String value){
         String[] f=value.split("\\|");
         if(f.length!=4)throw new IllegalArgumentException("Invalid permit draft.");
         return new Draft(UUID.fromString(f[0]),UUID.fromString(f[1]),UUID.fromString(f[2]),Form.valueOf(f[3]));
      }
   }
   static Fields parse(List<String> pages){
      if(pages.size()!=4)throw new IllegalArgumentException("Keep the four template pages. Enter one answer on each.");
      var answers=new ArrayList<String>();
      for(String page:pages){
         String answer=page.substring(page.indexOf('>')+1).strip().replaceAll("\\s+"," ");
         if(answer.isEmpty() || answer.contains("§") || answer.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("Fill in page "+(answers.size()+1)+" after the > mark.");
         answers.add(answer);
      }
      if(!answers.get(0).matches("[a-zA-Z0-9_]{1,16}"))throw new IllegalArgumentException("Page 1 needs a player name.");
      if(answers.get(1).length()>40 || answers.get(2).length()>90)
         throw new IllegalArgumentException("Limit page 2 to 40 characters and page 3 to 90.");
      String days=answers.get(3);
      if(!days.matches("[0-9]{1,3}") || Integer.parseInt(days)<1 || Integer.parseInt(days)>365)
         throw new IllegalArgumentException("Enter 1 to 365 days on page 4.");
      return new Fields(answers.get(0),answers.get(1),answers.get(2),Integer.parseInt(days));
   }
   private LocalDate today(){
      return LocalDate.now(CityClock.zone(plugin.getConfig().getString("clock.timezone","SYSTEM")));
   }
   static String officeKey(UUID world,String group){return world+"/"+group;}
   private boolean allows(Player p,Form form){
      return form.allows(p) || plugin.profile(p).permitOffices.contains(officeKey(p.getWorld().getUID(),form.group));
   }
   private void require(Player p,Form form){
      if(!plugin.getConfig().getBoolean("services.permits-enabled",true) || !plugin.active(p.getWorld())
         || p.getGameMode()==GameMode.SPECTATOR || p.isDead() || plugin.cuffs().held(p))
         throw new IllegalArgumentException("Use the permit desk in a city while on duty.");
      if(form!=null && !allows(p,form))throw new IllegalArgumentException("Your office cannot issue this permit.");
   }
   public void menu(Player p){
      require(p,null);
      var s=ui.screen(p,45,"City / Permit desk",null);
      s.getInventory().setItem(4,Gear.model(item(Material.PAPER,"&b&lPermit desk","&7Select a template and open the book.",
         "&7Answer all four pages after the > mark.","&7Use Sign and enter a short title."),"ui_guide"));
      int[] slots={11,12,14,15,21,23};
      for(var form:Form.values()){
         boolean allowed=allows(p,form);
         var icon=Gear.model(item(Material.PAPER,(allowed?"&b":"&7")+form.title,"&f"+form.office(),"",
            "&7Holder  •  "+form.field,"&7Conditions  •  Validity","",allowed?"&aCollect a book and quill":"&8Office permission required"),
            allowed?form.icon:"ui_lock");
         ui.button(s,slots[form.ordinal()],icon,c->issue(p,form));
      }
      ui.button(s,40,item(Material.BARRIER,"&cClose"),c->p.closeInventory());
      ui.show(p,s);
   }
   private void issue(Player p,Form form){
      require(p,form);
      int slot=p.getInventory().firstEmpty();
      if(slot<0)throw new IllegalArgumentException("Free one inventory slot.");
      var draft=new Draft(UUID.randomUUID(),p.getUniqueId(),p.getWorld().getUID(),form);
      var book=new ItemStack(Material.WRITABLE_BOOK);
      var meta=(WritableBookMeta)book.getItemMeta();
      meta.setDisplayName(color("&b"+form.title+" &8• &7Draft"));
      meta.setLore(List.of(color("&7Prepared for &f"+p.getName()),color("&7Fill four pages, then sign.")));
      meta.setPages(form.template());
      meta.getPersistentDataContainer().set(FORM,PersistentDataType.STRING,draft.tag());
      book.setItemMeta(meta);
      p.closeInventory();
      p.getInventory().setItem(slot,book);
      plugin.tell(p,"&b"+form.title+" &7• Open the book. Type after &f> &7on each page, then use &fSign&7.");
   }
   private static String tag(ItemStack stack,NamespacedKey key){
      if(stack==null || !stack.hasItemMeta())return null;
      return stack.getItemMeta().getPersistentDataContainer().get(key,PersistentDataType.STRING);
   }
   private Draft authorize(Player p,String value){
      var draft=Draft.read(value);
      require(p,draft.form);
      if(!p.getUniqueId().equals(draft.issuer) || !p.getWorld().getUID().equals(draft.city))
         throw new IllegalArgumentException("Only the original issuer can sign this draft in its city.");
      return draft;
   }
   @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
   public void edit(PlayerEditBookEvent e){
      Player p=e.getPlayer();
      int slot=e.getSlot()==-1?40:e.getSlot();
      if(slot<0 || slot>40)return;
      ItemStack current=p.getInventory().getItem(slot);
      String value=tag(current,FORM);
      if(value==null)return;
      try{
         authorize(p,value);
         var edited=e.getNewBookMeta();
         if(!e.isSigning()){
            edited.getPersistentDataContainer().set(FORM,PersistentDataType.STRING,value);
            e.setNewBookMeta(edited);return;
         }
         // The native signing path can replace the metadata. Swap only the very same draft next tick.
         e.setCancelled(true);
         var pages=List.copyOf(edited.getPages());
         String title=edited.getTitle();
         Bukkit.getScheduler().runTask(plugin,()->{
            if(!p.isOnline())return;
            var held=p.getInventory().getItem(slot);
            if(!value.equals(tag(held,FORM)) || held.getType()!=Material.WRITABLE_BOOK)return;
            try{
               var draft=authorize(p,value);
               Fields fields;
               try{fields=parse(pages);}
               catch(IllegalArgumentException incomplete){
                  var draftMeta=(WritableBookMeta)held.getItemMeta();
                  draftMeta.setPages(pages);held.setItemMeta(draftMeta);
                  p.getInventory().setItem(slot,held);throw incomplete;
               }
               sign(p,slot,draft,fields,title);
            }catch(IllegalArgumentException ex){plugin.tell(p,"&c"+ex.getMessage());}
            catch(RuntimeException ex){plugin.report(p,ex);}
         });
      }catch(IllegalArgumentException ex){e.setCancelled(true);plugin.tell(p,"&c"+ex.getMessage());}
   }
   static List<String> pages(Form form,Fields fields,String city,String author,String serial,LocalDate date){
      String ink=form.ink;
      String rule=ink+"──────────────";
      String heading=ink+"§l"+form.title+"\n"+rule+"\n";
      return List.of(heading+"§8"+city+"\n\n"+ink+"Holder\n§0"+fields.holder+"\n\n"+ink+form.field+"\n§0"+fields.scope,
         heading+ink+"Conditions\n§0"+fields.terms,
         ink+"§lOfficial record\n"+rule+"\n§8"+form.office()+"\n\n"+ink+"Issued  §0"+DATE.format(date)+
         "\n"+ink+"Until     §0"+DATE.format(date.plusDays(fields.days-1))+"\n\n"+ink+"Signed by\n§0"+author+"\n\n"+rule+"\n§8No. "+serial);
   }
   private void sign(Player p,int slot,Draft draft,Fields f,String title){
      String city=plugin.store().cities.get(draft.city).name();
      String serial=draft.id.toString().substring(0,8).toUpperCase(Locale.ROOT);
      LocalDate date=today();var last=date.plusDays(f.days-1);
      var book=new ItemStack(Material.WRITTEN_BOOK);
      var meta=(BookMeta)book.getItemMeta();
      meta.setAuthor(p.getName());meta.setTitle(title==null || title.isBlank()?draft.form.title:title);
      meta.setGeneration(BookMeta.Generation.ORIGINAL);
      meta.setPages(pages(draft.form,f,city,p.getName(),serial,date));
      meta.setDisplayName(color("&b"+draft.form.title+" &8• &f"+f.holder));
      meta.setLore(List.of(color("&7"+draft.form.office()+"  &8/ &f"+city),color("&7Signed by &f"+p.getName()),
         color("&7Valid through &f"+DATE.format(last)),color("&8No. "+serial)));
      meta.getPersistentDataContainer().set(SIGNED,PersistentDataType.STRING,draft.tag()+"|"+f.holder+"|"+last);
      book.setItemMeta(meta);
      p.getInventory().setItem(slot,book);
      plugin.tell(p,"&aSigned &f"+draft.form.title+" &7for &f"+f.holder+"&7. Give it to them directly or use a trade.");
   }
   private void check(Player p){
      var book=p.getInventory().getItemInMainHand();
      String data=tag(book,SIGNED);
      if(data==null || book.getType()!=Material.WRITTEN_BOOK || !(book.getItemMeta() instanceof BookMeta meta)
         || meta.getGeneration()!=BookMeta.Generation.ORIGINAL)throw new IllegalArgumentException("Hold an original signed permit.");
      String[] parts=data.split("\\|");
      var expiry=LocalDate.parse(parts[5]);
      plugin.tell(p,(expiry.isBefore(today())?"&cExpired":"&aValid")+" &8• &f"+Form.valueOf(parts[3]).title+" &8• &f"+parts[4]+
         " &7through &f"+DATE.format(expiry)+" &7by &f"+meta.getAuthor()+" &8#"+parts[0].substring(0,8));
   }
   @EventHandler public void copy(PrepareItemCraftEvent e){
      for(var item:e.getInventory().getMatrix())if(tag(item,SIGNED)!=null || tag(item,FORM)!=null){
         e.getInventory().setResult(null);return;
      }
   }
   @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
      if(!(sender instanceof Player p))return true;
      try{
         if(args.length==0)menu(p);
         else if(args[0].equalsIgnoreCase("check"))check(p);
         else if(args[0].equalsIgnoreCase("sign")){
            var book=p.getInventory().getItemInMainHand();
            String data=tag(book,FORM);
            if(data==null || book.getType()!=Material.WRITABLE_BOOK)throw new IllegalArgumentException("Hold your completed draft.");
            var draft=authorize(p,data);
            sign(p,p.getInventory().getHeldItemSlot(),draft,parse(((WritableBookMeta)book.getItemMeta()).getPages()),null);
         }else issue(p,Form.valueOf(args[0].toUpperCase(Locale.ROOT)));
      }catch(IllegalArgumentException ex){plugin.tell(p,"&7"+(ex.getMessage().startsWith("No enum")?"Choose a template with /permit.":ex.getMessage()));}
      catch(RuntimeException ex){plugin.report(p,ex);}
      return true;
   }
   @Override public List<String> onTabComplete(CommandSender sender,Command cmd,String label,String[] args){
      if(!(sender instanceof Player p) || args.length!=1)return List.of();
      var list=new ArrayList<>(List.of("check","sign"));
      for(Form form:Form.values())if(allows(p,form))list.add(form.name().toLowerCase(Locale.ROOT));
      return list.stream().filter(s->s.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
   }
}
