package nl.minetopia.ui;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import nl.minetopia.*;
import nl.minetopia.model.City;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;
import static nl.minetopia.ui.Style.*;
import static org.bukkit.Material.*;

public final class StaffMenu implements Listener {
   private final MinetopiaPlugin plugin;
   private final Commands commands;
   private final Menus ui;
   private final Map<UUID,Consumer<String>> prompts = new ConcurrentHashMap<>();
   private static final String[] GROUPS = {"scoreboard","clock","chat","fitness","hydration","protection","plots","bank","payments","storage","guns","services","items","cars","boards","police","security","vending","trading","lucky-bags","updates"};
   private static final Material[] ICONS = {PAINTING,CLOCK,WRITABLE_BOOK,GOLDEN_APPLE,POTION,SHIELD,OAK_FENCE,ENDER_CHEST,PURPUR_STAIRS,CHEST,IRON_HOE,VILLAGER_SPAWN_EGG,NAME_TAG,MINECART,PAINTING,IRON_BARS,OBSERVER,COOKIE,ENDER_CHEST,PISTON,BOOK};

   public StaffMenu(MinetopiaPlugin plugin, Commands commands) {
      this.plugin = plugin;
      this.commands = commands;
      this.ui = plugin.menus();
   }

   private Menus.Screen page(Player p, String title, Runnable back) {
      if (!p.hasPermission("minetopia.staff")) throw new IllegalArgumentException("Staff only.");
      prompts.remove(p.getUniqueId());
      var s = ui.screen(p,54,"&8Minetopia  /  &3" + title,null);
      s.staff = true;
      if (back != null) s.getInventory().setItem(4,item(NETHER_STAR,"&f&l" + title,"&7Staff  •  &f" + p.getWorld().getName()));
      if (back != null) add(s,45,ARROW,"Back","Return to the previous menu",back);
      add(s,49,BARRIER,"Close","Return to the game",p::closeInventory);
      return s;
   }

   private void add(Menus.Screen s,int slot,Material icon,String name,String hint,Runnable action) {
      ui.button(s,slot,item(icon,"&f&l"+name,"&7"+hint),c -> action.run());
   }

   public void home(Player p) {
      var s = page(p,"Control panel",null);
      add(s,11,BEACON,"Cities","Register worlds, change colors and mayors",() -> worlds(p,0));
      add(s,13,MAP,"Properties","Selections, plots and house keys",() -> properties(p));
      add(s,15,PLAYER_HEAD,"Citizens","Balances, condition, cash and titles",() -> citizens(p));
      add(s,20,MINECART,"Vehicle garage","Cars, performance parts and gasoline",()->garage(p));
      add(s,24,PAINTING,"Image boards","Select two corners • Paste a direct HTTPS image",()->boards(p));
      add(s,22,PLAYER_HEAD,"Service NPCs","Place or remove a mayor or level guide",() -> npcs(p));
      add(s,38,LEATHER_CHESTPLATE,"Wardrobe","Six seasons • Issue outfits or separates",()->wardrobe(p,0));
      add(s,40,WRITABLE_BOOK,"Permit desk","Issue official books in this city",()->plugin.permits().menu(p));
      add(s,42,OBSERVER,"Security","Cameras and access computers",()->devices(p));
      add(s,29,BLAZE_ROD,"Item cabinet","Get tools, devices and currency",() -> cabinet(p));
      add(s,31,COMPARATOR,"Settings","Edit server preferences",() -> settings(p));
      s.getInventory().setItem(33,item(LIME_CONCRETE,"&aBuilding access","&fStaff can edit city streets and all plots."));
      ui.show(p,s);
   }

   void ask(Player p,String prompt,Consumer<String> next) {
      p.closeInventory();
      prompts.put(p.getUniqueId(),next);
      plugin.tell(p,"&b" + prompt + " &7• Type in chat or enter &fcancel&7. Expires in 60s.");
      Bukkit.getScheduler().runTaskLater(plugin,() -> {
         if (prompts.remove(p.getUniqueId(),next) && p.isOnline()) plugin.tell(p,"&7Input expired.");
      },1200);
   }

   @EventHandler(priority=EventPriority.LOWEST,ignoreCancelled=true)
   public void input(AsyncPlayerChatEvent e) {
      Player p = e.getPlayer();
      Consumer<String> next = prompts.remove(p.getUniqueId());
      if (next == null) return;
      e.setCancelled(true);
      String text = e.getMessage().strip();
      Bukkit.getScheduler().runTask(plugin,() -> {
         if (!p.isOnline() || !p.hasPermission("minetopia.staff")) return;
         try {
            if (text.isEmpty() || text.equalsIgnoreCase("cancel")) home(p);
            else next.accept(text);
         } catch (IllegalArgumentException ex) {
            plugin.tell(p,"&c" + ex.getMessage());
            home(p);
         } catch (RuntimeException ex) { plugin.report(p,ex); }
      });
   }

   @EventHandler
   public void leave(PlayerQuitEvent e) {
      prompts.remove(e.getPlayer().getUniqueId());
   }

   private void confirm(Player p,String title,String detail,Runnable action,Runnable back) {
      var s = page(p,"Review",back);
      s.getInventory().setItem(13,item(PAPER,"&e"+title,"&f"+detail));
      add(s,29,RED_CONCRETE,"Cancel","Keep current settings",back);
      add(s,33,LIME_CONCRETE,"Confirm","Apply this change",() -> {action.run(); back.run();});
      ui.show(p,s);
   }

   private void worlds(Player p,int page) {
      var s = page(p,"Cities",() -> home(p));
      List<World> all = Bukkit.getWorlds();
      for(int i=0;i<28 && page*28+i<all.size();i++) {
         World w = all.get(page*28+i);
         City city = plugin.store().cities.get(w.getUID());
         String name = w.getName();
         add(s,10+i+2*(i/7),city == null ? GRASS_BLOCK : BEACON,name, city == null ? "Register this world" : plugin.cityColor(city)+city.name(),() -> {
            if (city == null) ask(p,"Enter a city name for " + name, value ->
               confirm(p,"Protect " + name,value,() -> commands.manage(p,"city","add",name,value),() -> worlds(p,page)));
            else city(p,w);
         });
      }
      if (page>0) add(s,47,ARROW,"Previous","Worlds",() -> worlds(p,page-1));
      if ((page+1)*28<all.size()) add(s,51,ARROW,"Next","Worlds",() -> worlds(p,page+1));
      ui.show(p,s);
   }

   private void city(Player p,World world) {
      var s = page(p,"City settings",() -> worlds(p,0));
      String name = world.getName();
      City city = plugin.store().cities.get(world.getUID());
      if (city == null) { worlds(p,0); return; }
      add(s,11,PLAYER_HEAD,"Mayor",city.mayor()==null ? "Assign a mayor" : plugin.playerName(city.mayor()),() ->
         ask(p,"New mayor's player name",value -> { commands.manage(p,"city","mayor",name,value); city(p,world); }));
      add(s,13,BEACON,city.name(),"Choose a city color below",() -> city(p,world));
      add(s,15,REDSTONE_BLOCK,"Disable city","Stops protection in this world",() ->
         confirm(p,"Disable " + city.name(),"Plots will be inactive",() -> commands.manage(p,"city","remove",name,"confirm"),() -> worlds(p,0)));
      Material[] dyes = {BLACK_DYE,BLUE_DYE,GREEN_DYE,CYAN_DYE,RED_DYE,PURPLE_DYE,ORANGE_DYE,LIGHT_GRAY_DYE,
         GRAY_DYE,LAPIS_LAZULI,LIME_DYE,LIGHT_BLUE_DYE,RED_TULIP,PINK_DYE,YELLOW_DYE,WHITE_DYE};
      int i=0;
      for (ChatColor color : ChatColor.values()) if (color.isColor()) {
         add(s,27+i+(i>=8 ? 1:0),dyes[i],color+color.name(),"Set label and chat color",() -> {
            commands.manage(p,"city","color",name,color.name()); city(p,world);
         });
         i++;
      }
      ui.show(p,s);
   }

   private void properties(Player p) {
      var s = page(p,"Properties",() -> home(p));
      add(s,10,BLAZE_ROD,"Plot wand","Select opposite corners",() -> give(p,plugin.wand()));
      add(s,12,WOODEN_AXE,"Import","Use your WorldEdit selection",() -> commands.manage(p,"plot","import"));
      add(s,14,GRASS_BLOCK,"Create","Only the plot ID is required",() ->
         ask(p,"Use shop1 for a vacant plot, or shop1 Alex vert",text -> {
            String[] parts = text.split("\\s+");
            if (parts.length>3) throw new IllegalArgumentException("Enter ID, optional owner and optional vert.");
            if(parts.length==1)commands.manage(p,"plot","create",parts[0]);
            else if (parts.length==2) commands.manage(p,"plot","create",parts[0],parts[1]);
            else commands.manage(p,"plot","create",parts[0],parts[1],parts[2]);
            properties(p);
         }));
      add(s,28,EMERALD,"Market settings","Supply, standard price and price limits",()->group(p,"plots"));
      add(s,16,MAP,"Inspect","See owners and key holders here",() -> {
         var plot = plugin.plots().standing(p);
         if (plot == null) throw new IllegalArgumentException("Stand inside a property.");
         ui.plot(p,plot,0,0);
      });
      int i=0;
      for (String role : List.of("member","owner")) for (String action : List.of("add","remove")) {
         String title = label(action)+" "+role;
         add(s,19+i++*2,action.equals("add")?TRIPWIRE_HOOK:IRON_DOOR,title,"Player name and optional plot ID",() ->
            ask(p,"Player name and optional plot ID",text -> {
               String[] parts = text.split("\\s+");
               if (parts.length>2) throw new IllegalArgumentException("Enter player and optional plot ID.");
               var here = plugin.plots().standing(p);
               String id = parts.length==2 ? parts[1] : here == null ? "" : here.id;
               if (id.isEmpty()) throw new IllegalArgumentException("Enter a plot ID or stand inside a plot.");
               confirm(p,title,parts[0]+" • "+id,() -> commands.manage(p,"plot",role,action,parts[0],id),() -> properties(p));
            }));
      }
      for (String action : List.of("expand","delete")) {
         boolean expand = action.equals("expand");
         add(s,expand?30:32,expand?SCAFFOLDING:TNT,label(action),expand?"Extend to full height":"Remove a property",() ->
            ask(p,"Plot ID",id -> confirm(p,label(action)+" plot",id,() ->
               commands.manage(p,"plot",action,id,expand?"vert":"confirm"),() -> properties(p))));
      }
      ui.show(p,s);
   }

   private void citizens(Player p) {
      var s = page(p,"Citizens",() -> home(p));
      add(s,22,WRITABLE_BOOK,"Permit offices","Assign or revoke a local issuer",()->
         ask(p,"Enter the employee’s player name",name->offices(p,commands.known(name))));
      String[] actions = {"balance","fitness","mint","grant","revoke"};
      String[] hints = {"Set balance • player amount","Set condition • player 0–"+(int)plugin.maximumFitness()+"","Issue cash • player material count",
         "Grant title • player title","Remove title • player title"};
      Material[] icons = {GOLD_INGOT,APPLE,EMERALD_BLOCK,NAME_TAG,SHEARS};
      for (int i=0;i<actions.length;i++) {
         String action = actions[i], hint = hints[i];
         add(s,new int[]{11,13,15,30,32}[i],icons[i],label(action),hint,() ->
            ask(p,hint,text -> {
               String[] fields = text.split("\\s+",action.equals("mint")?3:2);
               if (fields.length<2) throw new IllegalArgumentException(hint);
               confirm(p,label(action),text,() -> {
                  if (action.equals("mint")) {
                     if (fields.length!=3) throw new IllegalArgumentException(hint);
                     commands.manage(p,"mt",action,fields[0],fields[1],fields[2]);
                  } else commands.manage(p,action.equals("grant") || action.equals("revoke") ? "prefix":"mt",action,fields[0],fields[1]);
               },() -> citizens(p));
            }));
      }
      ui.show(p,s);
   }

   private void offices(Player p,OfflinePlayer worker){
      var id=p.getWorld().getUID();
      var city=plugin.store().cities.get(id);
      if(city==null)throw new IllegalArgumentException("Visit the city where this person works first.");
      var profile=plugin.store().profile(worker.getUniqueId(),worker.getName());
      var s=page(p,"Permit offices",()->citizens(p));
      s.getInventory().setItem(13,ui.head(profile.id,"&f"+profile.name,"&7Local appointments in &f"+city.name(),
         "&7Separate permission grants still apply."));
      int slot=29;
      for(var form:List.of(Permits.Form.DRIVING,Permits.Form.PARKING,Permits.Form.EVENT)){
         String key=Permits.officeKey(id,form.group);
         boolean assigned=profile.permitOffices.contains(key);
         var templates=Arrays.stream(Permits.Form.values()).filter(f->f.group.equals(form.group)).map(f->f.title).toList();
         var icon=Gear.model(item(PAPER,"&f"+form.office(),"&7"+String.join(" • ",templates),
            assigned?"&aAppointed &7• Click to revoke":"&7Click to appoint"),assigned?"ui_check":form.icon);
         ui.button(s,slot,icon,c->confirm(p,(assigned?"Revoke ":"Assign ")+form.office(),profile.name+" • "+city.name(),()->{
            if(!p.getWorld().getUID().equals(id) || profile.permitOffices.contains(key)!=assigned)
               throw new IllegalArgumentException("Reopen the appointment before making this change.");
            if(assigned)profile.permitOffices.remove(key);else profile.permitOffices.add(key);
            try{plugin.store().saveProfile(profile);}
            catch(RuntimeException failure){
               if(assigned)profile.permitOffices.add(key);else profile.permitOffices.remove(key);
               throw failure;
            }
         },()->offices(p,worker)));
         slot+=2;
      }
      ui.show(p,s);
   }

   private void give(Player p,ItemStack stack) {
      if (p.getInventory().firstEmpty()<0 || !p.getInventory().addItem(stack.clone()).isEmpty()) throw new IllegalArgumentException("Free an inventory slot first.");
      plugin.tell(p,"&aAdded to inventory.");
   }

   private void boards(Player p){
      var s=page(p,"Image boards",()->home(p));
      ui.button(s,20,plugin.boards().tool(),click->give(p,plugin.boards().tool()));
      s.getInventory().setItem(22,item(PAINTING,"&fCreate a board","&71  Build a solid wall in a city.",
         "&72  Right-click two opposite corners.","&73  Paste a direct HTTPS image in chat.","","&bSneak-click a board to edit it."));
      add(s,24,COMPARATOR,"Settings","Download size and frame glow",()->group(p,"boards"));
      ui.show(p,s);
   }
   public void posterPrompt(Player p,int width,int height,Consumer<String> publish){
      ask(p,width+" × "+height+" frames • Paste a direct HTTPS link to a PNG, JPEG, WebP or GIF",publish);
   }
   public void posterMenu(Player p,int width,int height,Consumer<String> publish,Runnable remove){
      var s=page(p,"Image board",()->boards(p));
      add(s,20,MAP,"Replace image",width+" × "+height+" frames",()->posterPrompt(p,width,height,publish));
      add(s,24,RED_CONCRETE,"Remove board","Leave the wall intact",()->confirm(p,"Remove image and frames?",width+" × "+height,remove,()->boards(p)));
      ui.show(p,s);
   }

   private void npcs(Player p) {
      var s=page(p,"Service NPCs",()->home(p));
      add(s,20,EXPERIENCE_BOTTLE,"Level check","Spawn at your feet",()->plugin.citizens().spawn(p,"level"));
      add(s,22,WRITABLE_BOOK,"Mayor","Spawn at your feet",()->plugin.citizens().spawn(p,"mayor"));
      add(s,24,BARRIER,"Remove nearest NPC","Within five blocks",()->{
         var npc=plugin.citizens().closest(p);
         confirm(p,"Remove nearest NPC",npc.getCustomName()+" • "+npc.getLocation().getBlockX()+", "+npc.getLocation().getBlockZ(),
            ()->plugin.citizens().remove(p,npc),()->npcs(p));
      });
      ui.show(p,s);
   }

   private void garage(Player p) {
      var s=page(p,"Vehicle garage",()->home(p));
      var cars=plugin.cars();
      var models=nl.minetopia.model.Motor.Model.values();
      for(int i=0;i<models.length;i++){
         var model=models[i];
         ui.button(s,10+i+2*(i/7),cars.newCar(model),c -> give(p,cars.newCar(model)));
      }
      add(s,30,COMPARATOR,"Tuning & fuel","Parts and gasoline cans",()->parts(p));
      add(s,32,COMPARATOR,"Driving settings","Fuel, handling and performance",()->group(p,"cars"));
      ui.show(p,s);
   }
   private void parts(Player p){
      var s=page(p,"Tuning & fuel",()->garage(p));
      var cars=plugin.cars();
      int slot=10;
      for(var part:nl.minetopia.model.Motor.Part.values()){
         ui.button(s,slot,cars.part(part),c->give(p,cars.part(part)));
         slot+=slot==12?2:1;
      }
      slot=29;
      for(int litres:new int[]{5,10,20}){
         ui.button(s,slot,cars.gasoline(litres*1000000L),c->give(p,cars.gasoline(litres*1000000L)));
         slot+=2;
      }
      ui.show(p,s);
   }

   private void devices(Player p) {
      var s=page(p,"Security",()->home(p));
      ui.button(s,20,Security.item(true),click->give(p,Security.item(true)));
      ui.button(s,24,Security.item(false),click->give(p,Security.item(false)));
      add(s,31,COMPARATOR,"Settings","Recording time, distance and storage",()->group(p,"security"));
      ui.show(p,s);
   }

   private void wardrobe(Player p,int season) {
      var s=page(p,"Wardrobe  /  "+Wardrobe.SEASONS[season],()->home(p));
      s.actions.remove(49);
      for(int i=0;i<Wardrobe.SEASONS.length;i++){
         int index=i;
         ui.button(s,2+i,Gear.model(item(PAPER,(i==season?"&a":"&f")+"S0"+(i+1)+"  "+Wardrobe.SEASONS[i],
            "&7Five looks • Click to browse"),i==season?"ui_check":List.of("ui_heart","ui_time","ui_record","ui_level","ui_city","ui_lock").get(i)),c->wardrobe(p,index));
      }
      for(int row=0;row<5;row++){
         var outfit=Wardrobe.LOOKS.get(season*5+row);
         int slot=9+9*row;
         for(int part=0;part<4;part++){
            int index=part;
            ui.button(s,slot+2+part,Wardrobe.make(outfit,part),click->give(p,Wardrobe.make(outfit,index)));
         }
         ui.button(s,slot+6,item(CHEST,"&aComplete set &8• &f"+outfit.name(),"&7Give all four pieces"),click->{
            if(Arrays.stream(p.getInventory().getStorageContents()).filter(v->v==null || v.getType()==AIR).count()<4)
               throw new IllegalArgumentException("Free four slots for the full outfit.");
            var pieces=new ItemStack[4];
            for(int j=0;j<4;j++)pieces[j]=Wardrobe.make(outfit,j);
            p.getInventory().addItem(pieces);
            plugin.tell(p,"&aIssued &f"+outfit.name()+" &7• All four pieces");
         });
      }
      add(s,53,BARRIER,"Close","Return to the game",p::closeInventory);
      ui.show(p,s);
   }

   private void cabinet(Player p) {
      var s = page(p,"Item cabinet",() -> home(p));
      add(s,11,CHEST,"City supplies","Tools, storage and water",()->supplies(p));
      add(s,13,EMERALD,"Street machines","Banking, vending and Lucky Bags",()->machines(p));
      add(s,15,GOLD_INGOT,"Currency","Issue marked cash",()->currency(p));
      add(s,20,IRON_SWORD,"Equipment","Weapons, tools and ammunition",()->equipment(p));
      add(s,22,MINECART,"Vehicle garage","Cars, helicopters, tuning and fuel",()->garage(p));
      add(s,24,LEATHER_CHESTPLATE,"Wardrobe","Browse seasonal collections",()->wardrobe(p,0));
      add(s,31,CAMPFIRE,"Street items","Vapes and fictional drugs",()->street(p));
      add(s,30,OBSERVER,"Security","Cameras and computers",()->devices(p));
      add(s,40,HONEY_BOTTLE,"Vitamins & colors","Issue training items and color vouchers",()->rewards(p));
      add(s,32,PAINTING,"City guides","Aim at the floor before opening",()->guides(p));
      ui.show(p,s);
   }
   private void issue(Menus.Screen s,int slot,Player p,java.util.function.Supplier<ItemStack> make){
      ui.button(s,slot,make.get(),c->give(p,make.get()));
   }
   private void street(Player p){
      var s=page(p,"Street items",()->cabinet(p));
      int slot=19;
      for(var id:List.of("vape_mint","vape_berry","haze","flux")){
         issue(s,slot,p,()->StreetItems.make(id));slot+=2;
      }
      ui.show(p,s);
   }
   private void rewards(Player p){
      var s=page(p,"Vitamins & colors",()->cabinet(p));
      for(int n=1;n<=5;n++){
         int tier=n;
         issue(s,10+n,p,()->Rewards.vitamin(tier));
      }
      int slot=28;
      for(String id:Rewards.CHANNELS){
         ui.button(s,slot,Rewards.ticket(id,ChatColor.AQUA),click->vouchers(p,id));
         slot+=2;
      }
      ui.show(p,s);
   }
   private void vouchers(Player p,String id){
      var s=page(p,"Vouchers / "+id,()->rewards(p));
      int i=0;
      for(var c:Rewards.PALETTE){
         issue(s,10+i%7+9*(i/7)+(i>=14?2:0),p,()->Rewards.ticket(id,c));i++;
      }
      ui.show(p,s);
   }
   private void guides(Player p){
      var s=page(p,"City guides",()->cabinet(p));
      int i=0;
      for(var site:CityGuides.Site.values()){
         int slot=10+2*(i%4)+18*(i/4);i++;
         ui.button(s,slot,Gear.model(item(PAPER,"&f"+site.title,"&fChoose board, guide or both"),site.art),click->placement(p,site));
      }
      add(s,40,BARRIER,"Remove displays","Aim at the floor below them",()->{p.closeInventory();p.performCommand("cityguide remove");});
      ui.show(p,s);
   }
   private void placement(Player p,CityGuides.Site site){
      var s=page(p,site.title,()->guides(p));
      int slot=20;
      for(var type:List.of("board","both","guide")){
         String label=switch(type){case "board"->"Illustrated board";case "both"->"Board and guide";default->"Floating guide";};
         var icon=item(type.equals("guide")?BOOK:PAPER,"&a"+label,"&fPlace above the targeted floor");
         if(!type.equals("guide"))Gear.model(icon,site.art);
         ui.button(s,slot,icon,click->{p.closeInventory();p.performCommand("cityguide "+site.id()+" "+type);});
         slot+=2;
      }
      ui.show(p,s);
   }
   private void supplies(Player p){
      var s=page(p,"City supplies",()->cabinet(p));
      issue(s,11,p,plugin::wand);
      add(s,13,BRICKS,"Board selector","Click two wall corners",()->give(p,plugin.boards().tool()));
      issue(s,15,p,()->plugin.luggage().suitcase());
      issue(s,29,p,()->plugin.payments().pass());
      issue(s,31,p,()->{
         var water=new ItemStack(POTION);
         PotionMeta m=(PotionMeta)water.getItemMeta();
         m.setBasePotionType(PotionType.WATER);water.setItemMeta(m);return water;
      });
      issue(s,33,p,()->plugin.cuffs().item());
      ui.show(p,s);
   }
   private void machines(Player p){
      var s=page(p,"Street machines",()->cabinet(p));
      add(s,11,RED_SANDSTONE_STAIRS,"Cash machine","ATM • Access bank accounts",()->give(p,new ItemStack(RED_SANDSTONE_STAIRS)));
      add(s,13,PURPUR_STAIRS,"PIN reader","Request card payments",()->give(p,new ItemStack(PURPUR_STAIRS)));
      issue(s,15,p,Vending::item);
      issue(s,29,p,LuckyBags::kit);
      issue(s,31,p,LuckyBags::bag);
      issue(s,33,p,()->new ItemStack(DROPPER));
      ui.show(p,s);
   }
   private void equipment(Player p){
      var s=page(p,"Equipment",()->cabinet(p));
      int slot=10;
      for(String id:Guns.TYPES){
         issue(s,slot,p,()->plugin.guns().issue(id));slot+=2;
      }
      slot=20;
      for(String id:Guns.ROUNDS){
         issue(s,slot,p,()->plugin.guns().ammo(id));slot+=2;
      }
      issue(s,28,p,()->Guns.melee(false));
      issue(s,30,p,Guns::combatKnife);
      issue(s,32,p,()->plugin.guns().kit());
      issue(s,34,p,()->Guns.melee(true));
      issue(s,40,p,()->StreetItems.make("taser"));
      ui.show(p,s);
   }
   private void currency(Player p){
      var s=page(p,"Currency",()->cabinet(p));
      int slot=19;
      for (var entry : plugin.cash().values().entrySet()) {
         Material material = entry.getKey();
         ui.button(s,slot++,nl.minetopia.bank.Cash.art(item(material,"&a"+money(entry.getValue()),"&7Mint one • Shift for 64"),entry.getValue()),click -> {
            String count = click.isShiftClick()?"64":"1";
            confirm(p,"Issue marked cash",count + " × " + money(entry.getValue()),() ->
               commands.manage(p,"mt","mint",p.getName(),material.name(),count),() -> cabinet(p));
         });
      }
      ui.show(p,s);
   }

   private static String label(String key) {
      return Character.toUpperCase(key.charAt(0))+key.substring(1).replace('-',' ');
   }

   private void settings(Player p) {
      var s = page(p,"Settings",() -> home(p));
      for(int i=0;i<GROUPS.length;i++) {
         String group = GROUPS[i];
         add(s,10+i%7+i/7*9,ICONS[i],label(group),"View and edit preferences",() -> group(p,group));
      }
      ui.show(p,s);
   }

   private void group(Player p,String group) {
      var s = page(p,label(group),() -> settings(p));
      var cfg = plugin.getConfig();
      int i=0;
      for (String key : cfg.getDefaults().getConfigurationSection(group).getKeys(false)) {
         String path = group+"."+key;
         Object value = cfg.get(path);
         int slot = group.equals("cars") ? 9+i : 10 + i + 2*(i/7);
         i++;
         if (key.equals("denominations")) {
            int moneySlot = 28;
            for (var en : plugin.cash().values().entrySet()) {
               String cashPath = path+"."+en.getKey().name();
               ui.button(s,moneySlot++,nl.minetopia.bank.Cash.art(item(en.getKey(),"&a"+money(en.getValue()),"&7Left click to edit • Right click to remove",
                     "&eChanging a value invalidates old notes."),en.getValue()),click -> {
                  if (!click.isRightClick()) edit(p,group,cashPath,en.getValue());
                  else confirm(p,"Remove "+en.getKey().name(),"Old notes will no longer be accepted",
                     () -> plugin.changeSetting(cashPath,null),() -> group(p,group));
               });
            }
            if (plugin.cash().values().size()<8)
               add(s,slot,GOLD_NUGGET,"New denomination","Add a block and whole dollar value",() ->
                  ask(p,"Enter a block and value, e.g. COPPER_BLOCK 20",text -> {
                     String[] parts = text.split("\\s+");
                     Material m = Material.matchMaterial(parts[0]);
                     if (parts.length!=2 || m==null || !m.isItem() || !m.isBlock() || plugin.cash().values().containsKey(m))
                        throw new IllegalArgumentException("Use an unused block and a positive value.");
                     long price=Long.parseLong(parts[1]);
                     confirm(p,"Add "+m.name(),money(price),() -> plugin.changeSetting(path+"."+m.name(),price),() -> group(p,group));
                  }));
            continue;
         }
         boolean toggle = value instanceof Boolean;
         String hint = toggle ? "Click to toggle" : "Click to edit";
         if (key.equals("maximum")) hint = "41–10000 • Existing scores are retained";
         if(key.equals("opening-cash"))hint="Cash already in circulation at upgrade";
         if(key.equals("standard-share-percent"))hint="Standard lot as % of average wealth";
         if(key.equals("maximum-seconds"))hint="0 keeps escorts active until release";
         if(key.startsWith("jump-"))hint="Percentage of maximum condition";
         if (key.equals("timezone")) hint = "SYSTEM or e.g. Europe/Amsterdam";
         if (key.equals("register-vault-provider")) hint = "Toggle • restart required";
         if (key.equals("healthy-foods")) hint = "Comma-separated foods";
         ItemStack icon = item(toggle ? (Boolean.TRUE.equals(value)?LIME_DYE:GRAY_DYE) : PAPER,
            "&f&l"+label(key),"&b"+value,"&7"+hint);
         ui.button(s,slot,icon,click -> {
            if (!Objects.equals(value,cfg.get(path))) { group(p,group); return; }
            if (toggle) {
               plugin.changeSetting(path,!((Boolean)value));
               group(p,group);
            } else edit(p,group,path,value);
         });
      }
      ui.show(p,s);
   }

   private void edit(Player p,String group,String path,Object old) {
      ask(p,path+" &7(currently "+old+")",text -> {
         Object next = parse(path,old,text);
         confirm(p,path,old+" → "+next,() -> {
            if (!String.valueOf(plugin.getConfig().get(path)).equals(String.valueOf(old))) throw new IllegalArgumentException("Setting changed. Reopen this menu.");
            plugin.changeSetting(path,next);
            plugin.getLogger().info("CONFIG "+p.getName()+" "+path+" = "+next);
         },() -> group(p,group));
      });
   }

   static Object parse(String path,Object old,String text) {
      if (old instanceof List<?>) {
         var names = Arrays.stream(text.toUpperCase(Locale.ROOT).split(",")).map(String::strip).distinct().toList();
         if (names.isEmpty() || names.stream().anyMatch(name -> Material.getMaterial(name)==null || !Material.getMaterial(name).isEdible()))
            throw new IllegalArgumentException("Choose edible material names separated by commas.");
         return names;
      }
      if (old instanceof Number) {
         if (old instanceof Double || path.endsWith("-power") || path.endsWith("-speed") || path.equals("chat.radius") || path.startsWith("fitness.") && !path.endsWith("seconds")
               || path.equals("hydration.loss-per-minute") || path.equals("hydration.drink-points")) {
            double value = Double.parseDouble(text);
            if (!Double.isFinite(value) || value<0) throw new IllegalArgumentException("Enter a nonnegative number.");
            return value;
         }
         return Long.parseLong(text);
      }
      return text;
   }
}
