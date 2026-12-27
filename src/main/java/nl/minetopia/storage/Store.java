package nl.minetopia.storage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import nl.minetopia.integration.Accounts;
import nl.minetopia.model.Bounds;
import nl.minetopia.model.City;
import nl.minetopia.model.Plot;
import nl.minetopia.model.Profile;
import org.bukkit.ChatColor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

public final class Store implements AutoCloseable {
   public final Map<UUID, City> cities = new LinkedHashMap<>();
   public final Map<String, Plot> plots = new LinkedHashMap<>();
   public final Map<UUID, Profile> profiles = new LinkedHashMap<>();
   private final Path directory;
   private long offlineBank,offlineCash;
   private final Map<UUID,long[]> offline=new LinkedHashMap<>();
   private boolean salePending;
   public record Economy(int players,double supply) {}
   public Economy economy(long openingCash) {
      double bank=offlineBank,cash=openingCash+(double)offlineCash;
      for(var p:profiles.values()){bank+=p.balance;cash+=p.netCashIssued;}
      return new Economy(offline.size()+profiles.size(),bank+Math.max(0,cash));
   }
   public Accounts accounts;

   public void prepare(ConfigurationSection record,String key,Profile profile,long next){
      if(accounts!=null)accounts.plan(record,key,profile,next);
   }
   public void apply(ConfigurationSection record,String key,UUID id){
      if(record.contains(key+"-before")!=(accounts!=null))
         throw new IllegalStateException("Recover this journal with the original economy provider.");
      if(accounts!=null)accounts.apply(record,key,id,false);
   }
   public void refreshBalance(Profile profile){
      if(accounts!=null)accounts.refresh(profile);
   }
   // Changes which only affect one profile (staff balance edit and level upgrades).
   public void saveWithBalance(Profile p,long previous,boolean absolute){
      if(accounts==null){saveProfile(p);return;}
      var before=p.exact;
      var next=java.math.BigDecimal.valueOf(p.balance);
      if(!absolute)next=before.add(next.subtract(java.math.BigDecimal.valueOf(previous)));
      accounts.move(p.id,before,next);
      try{accounts.refresh(p);saveProfile(p);}
      catch(RuntimeException failure){
         accounts.move(p.id,next,before);accounts.refresh(p);throw failure;
      }
   }
   public double start;
   private final Consumer<String> errors;
   private final ExecutorService writer = Executors.newSingleThreadExecutor(r -> new Thread(r, "Minetopia-storage"));

   public Store(Path directory, double start, Consumer<String> errors) {
      this.directory = directory;
      this.start = start;
      this.errors = errors;
   }

   public void load() throws Exception {
      Files.createDirectories(this.directory.resolve("players"));
      try(var accountFiles=Files.newDirectoryStream(directory.resolve("players"),"*.yml")){
         for(Path path:accountFiles){
            UUID id;
            try{id=UUID.fromString(path.getFileName().toString().replace(".yml",""));}
            catch(IllegalArgumentException ex){continue;}
            var record=read(path);
            long balance=record.getLong(accounts==null?"balance":"essentials-snapshot",0), cash=record.getLong("net-cash-issued",0);
            offline.put(id,new long[]{balance,cash});
            offlineBank=Math.addExact(offlineBank,balance);
            offlineCash=Math.addExact(offlineCash,cash);
         }
      }
      recoverTransfer();
      YamlConfiguration y = read(this.directory.resolve("worlds.yml"));
      ConfigurationSection cs = y.getConfigurationSection("cities");
      if (cs != null) {
         for (String id : cs.getKeys(false)) {
            String b = "cities." + id + ".";
            if (y.getString(b + "world", "").isBlank() || y.getString(b + "name", "").isBlank() || !ChatColor.valueOf(y.getString(b + "color", "")).isColor()) {
               throw new IllegalStateException("Invalid city: " + id);
            }

            this.cities
               .put(
                  UUID.fromString(id),
                  new City(UUID.fromString(id), y.getString(b + "world"), y.getString(b + "name"), y.getString(b + "color"), uuid(y.getString(b + "mayor")))
               );
         }
      }

      ConfigurationSection ps = y.getConfigurationSection("plots");
      if (ps != null) {
         for (String id : ps.getKeys(false)) {
            if (!id.matches("[a-z0-9_-]{1,32}")) {
               throw new IllegalStateException("Invalid plot id: " + id);
            }

            String b = "plots." + id + ".";
            List<Integer> c = y.getIntegerList(b + "bounds");
            if (c.size() != 6) {
               throw new IllegalStateException("Invalid bounds: " + id);
            }

            Plot p = new Plot(id, new Bounds(UUID.fromString(y.getString(b + "world")), c.get(0), c.get(1), c.get(2), c.get(3), c.get(4), c.get(5)));
            var marker=y.getIntegerList(b+"marker");
            if(marker.size()==3)p.marker=new Plot.Marker(marker.get(0),marker.get(1),marker.get(2));
            p.civic=y.getBoolean(b+"civic",false);
            y.getStringList(b + "owners").forEach(s -> p.owners.add(UUID.fromString(s)));
            y.getStringList(b + "members").forEach(s -> p.members.add(UUID.fromString(s)));
            this.plots.put(id, p);
         }
      }
      recoverSale();
   }

   private static UUID uuid(String text) {
      return text != null && !text.isBlank() ? UUID.fromString(text) : null;
   }

   private static YamlConfiguration read(Path path) throws Exception {
      YamlConfiguration y = new YamlConfiguration();
      if (Files.exists(path)) {
         y.load(path.toFile());
      }

      return y;
   }

   public Profile profile(UUID id, String name) {
      Profile cached = this.profiles.get(id);
      if (cached != null) {
         if (name != null && !name.equals(cached.name)) {
            cached.name = name;
            cached.dirty = true;
         }

         refreshBalance(cached);
         return cached;
      } else {
         try {
            YamlConfiguration y = read(this.directory.resolve("players/" + id + ".yml"));
            Object balance = y.get("balance");
            Object condition = y.get("fitness");
            if (balance != null && !(balance instanceof Integer) && !(balance instanceof Long)) {
               throw new IllegalStateException("Invalid stored balance");
            } else if (condition != null && !(condition instanceof Number)) {
               throw new IllegalStateException("Invalid stored fitness");
            } else {
               Profile p = new Profile(id, name == null ? y.getString("name", id.toString()) : name, y.getDouble("fitness", this.start));
               p.level = Math.clamp(y.getInt("level",0),0,100);
               p.lastDrink = y.getLong("last-drink", 0);
               p.thirstySeconds = y.getLong("thirst-seconds", 0);
               p.netCashIssued=y.getLong("net-cash-issued",0L);
               p.balance = y.getLong("balance", 0L);
               if (p.balance >= 0L && Double.isFinite(p.fitness) && !(p.fitness < 0.0) && !(p.fitness > 10000.0)) {
                  p.city = uuid(y.getString("city"));
                  p.colors.addAll(y.getStringList("color-unlocks"));
                  for(String key:y.getStringList("active-colors")){
                     int colon=key.indexOf(':');
                     if(colon>0 && p.colors.contains(key))p.selectedColors.put(key.substring(0,colon),key.substring(colon+1));
                  }
                  p.vitamin=y.getInt("vitamin");
                  p.vitaminUntil=y.getLong("vitamin-until");
                  p.prefixes.addAll(y.getStringList("prefixes"));
               p.permitOffices.addAll(y.getStringList("permit-offices"));
                  p.selectedPrefix = y.getString("selected-prefix", "");
                  if (!p.prefixes.contains(p.selectedPrefix)) {
                     p.selectedPrefix = "";
                  }

                  p.localBalance=p.balance;
                  refreshBalance(p);
                  p.dirty = true;
                  long[] prior=offline.remove(id);
                  if(prior!=null){offlineBank-=prior[0];offlineCash-=prior[1];}
                  this.profiles.put(id, p);
                  return p;
               } else {
                  throw new IllegalStateException("Invalid balance or fitness");
               }
            }
         } catch (Exception var8) {
            throw new IllegalStateException("Cannot read account " + id + "; its file was not changed.", var8);
         }
      }
   }

   public String profileData(Profile p) {
      YamlConfiguration y = new YamlConfiguration();
      y.set("name", p.name);
      y.set("balance", accounts==null?p.balance:p.localBalance);
      if(accounts!=null)y.set("essentials-snapshot",p.balance);
      y.set("net-cash-issued",p.netCashIssued);
      y.set("fitness", p.fitness);
      y.set("level",p.level);
      y.set("last-drink", p.lastDrink);
      y.set("thirst-seconds", p.thirstySeconds);
      y.set("city", p.city == null ? null : p.city.toString());
      y.set("color-unlocks",new ArrayList<>(p.colors));
      y.set("active-colors",p.selectedColors.entrySet().stream().map(e->e.getKey()+":"+e.getValue()).toList());
      y.set("vitamin",p.vitamin);y.set("vitamin-until",p.vitaminUntil);
      y.set("prefixes", new ArrayList<>(p.prefixes));
      y.set("permit-offices",new ArrayList<>(p.permitOffices));
      y.set("selected-prefix", p.selectedPrefix);
      return y.saveToString();
   }

   private final java.util.Set<UUID> locked = new java.util.HashSet<>();

   public boolean transferPending(UUID id) { return locked.contains(id); }

   // Commit both final balances before touching either profile. Replay is idempotent.
   private void recoverTransfer() throws Exception {
      Path file = directory.resolve("transfer.yml");
      if (!Files.exists(file)) return;
      var data = read(file);
      for (String key : List.of("payer", "recipient")) {
         UUID id = UUID.fromString(data.getString(key));
         long amount = data.getLong(key + "-balance", -1);
         if (amount < 0) throw new IllegalStateException("Invalid bank transfer record.");
         Profile p = profile(id, null);
         apply(data,key,id);
         p.balance = amount;
         refreshBalance(p);
         saveProfile(p);
      }
      Files.delete(file);
   }

   public void transfer(Profile payer, Profile recipient, long amount, long maximum) {
      if (payer.id.equals(recipient.id)) throw new IllegalArgumentException("Select another player.");
      if (!locked.isEmpty()) throw new IllegalArgumentException("Transfers are awaiting storage recovery.");
      refreshBalance(payer);refreshBalance(recipient);
      long debit = nl.minetopia.model.Progression.debit(payer.balance, amount);
      long credit = nl.minetopia.model.Progression.credit(recipient.balance, amount, maximum);
      Path file = directory.resolve("transfer.yml");
      var data = new YamlConfiguration();
      data.set("payer", payer.id.toString());
      data.set("recipient", recipient.id.toString());
      data.set("payer-balance", debit);
      data.set("recipient-balance", credit);
      prepare(data,"payer",payer,debit);
      prepare(data,"recipient",recipient,credit);
      writeSync(file, data.saveToString());
      locked.add(payer.id);
      locked.add(recipient.id);
      boolean paid=false;
      try{
         apply(data,"payer",payer.id);paid=true;
         apply(data,"recipient",recipient.id);
      }catch(Accounts.Refused ex){
         if(paid)accounts.apply(data,"payer",payer.id,true);
         clearRejected(file);
         locked.clear();throw ex;
      }
      payer.balance = debit;
      recipient.balance = credit;
      refreshBalance(payer);refreshBalance(recipient);
      payer.dirty = recipient.dirty = true;
      try {
         saveProfile(payer);
         saveProfile(recipient);
         Files.delete(file);
         locked.clear();
      } catch (Exception ex) {
         throw new IllegalStateException("Transfer committed. Repair storage and restart to unlock accounts.", ex);
      }
   }

   private void clearRejected(Path file){
      try{Files.delete(file);}catch(Exception failure){throw new IllegalStateException("Cannot clear rejected transaction.",failure);}
   }

   public void unload(Profile p) {
      if(profiles.get(p.id)!=p)return;
      saveProfile(p);
      long nextBank=Math.addExact(offlineBank,p.balance), nextCash=Math.addExact(offlineCash,p.netCashIssued);
      profiles.remove(p.id);
      offline.put(p.id,new long[]{p.balance,p.netCashIssued});
      offlineBank=nextBank;
      offlineCash=nextCash;
   }

   public void saveProfile(Profile p) {
      this.writeSync(this.directory.resolve("players/" + p.id + ".yml"), this.profileData(p));
      p.dirty = false;
   }

   public void flushAsync() {
      for (Profile p : this.profiles.values()) {
         if (p.dirty) {
            String data = this.profileData(p);
            Path path = this.directory.resolve("players/" + p.id + ".yml");
            this.writer.submit(() -> {
               try {
                  AtomicFiles.write(path, data);
               } catch (Exception var4x) {
                  this.errors.accept("Autosave failed: " + var4x.getMessage());
               }
            });
         }
      }
   }

   // The journal is the commit point. Recovery writes the same final balance
   // and owner, even if either of the two destination files was already saved.
   public void purchase(Plot plot,Profile buyer,long price){
      if(!locked.isEmpty() || salePending)throw new IllegalArgumentException("Bank storage needs recovery.");
      if(plots.get(plot.id)!=plot || !plot.vacant() || profiles.get(buyer.id)!=buyer)
         throw new IllegalArgumentException("This property is no longer available.");
      refreshBalance(buyer);
      long balance=nl.minetopia.model.Progression.debit(buyer.balance,price);
      var record=new YamlConfiguration();
      record.set("plot",plot.id);
      record.set("region",plot.bounds.toString());
      record.set("buyer",buyer.id.toString());
      record.set("balance",balance);
      prepare(record,"buyer",buyer,balance);
      Path sale=directory.resolve("property-sale.yml");
      writeSync(sale,record.saveToString());
      salePending=true;locked.add(buyer.id);
      try{apply(record,"buyer",buyer.id);}
      catch(Accounts.Refused ex){clearRejected(sale);locked.remove(buyer.id);salePending=false;throw ex;}
      finishSale(plot,buyer,balance);
   }

   private void recoverSale()throws Exception{
      Path file=directory.resolve("property-sale.yml");
      if(!Files.exists(file))return;
      var record=read(file);
      Plot plot=plots.get(record.getString("plot"));
      UUID buyer=UUID.fromString(record.getString("buyer"));
      long balance=record.getLong("balance",-1);
      if(plot==null||!plot.bounds.toString().equals(record.getString("region"))||balance<0||
         !plot.members.isEmpty()||!plot.owners.isEmpty()&&!plot.owners.equals(java.util.Set.of(buyer)))
         throw new IllegalStateException("Conflicting property sale. Preserve the journal and restore matching world data.");
      apply(record,"buyer",buyer);
      finishSale(plot,profile(buyer,null),balance);
   }

   private void finishSale(Plot plot,Profile buyer,long balance) {
      salePending=true;
      locked.add(buyer.id);
      buyer.balance=balance;
      refreshBalance(buyer);
      buyer.dirty=true;
      plot.owners.add(buyer.id);
      try {
         saveProfile(buyer);
         persistWorlds();
         Files.delete(directory.resolve("property-sale.yml"));
         locked.remove(buyer.id);
         salePending=false;
      }catch(Exception e){throw new IllegalStateException("Sale committed. Repair storage and restart to recover.",e);}
   }
   public void saveWorlds() {
      if(salePending)throw new IllegalStateException("A committed property purchase needs recovery.");
      persistWorlds();
   }
   private void persistWorlds() {
      YamlConfiguration y = new YamlConfiguration();

      for (City c : this.cities.values()) {
         String b = "cities." + c.world() + ".";
         y.set(b + "world", c.worldName());
         y.set(b + "name", c.name());
         y.set(b + "color", c.color());
         y.set(b + "mayor", c.mayor() == null ? null : c.mayor().toString());
      }

      for (Plot p : this.plots.values()) {
         String b = "plots." + p.id + ".";
         Bounds v = p.bounds;
         y.set(b + "world", v.world().toString());
         if(p.marker!=null)y.set(b+"marker",List.of(p.marker.x(),p.marker.y(),p.marker.z()));
         if(p.civic)y.set(b+"civic",true);
         y.set(b + "bounds", List.of(v.minX(), v.minY(), v.minZ(), v.maxX(), v.maxY(), v.maxZ()));
         y.set(b + "owners", p.owners.stream().map(UUID::toString).toList());
         y.set(b + "members", p.members.stream().map(UUID::toString).toList());
      }

      this.writeSync(this.directory.resolve("worlds.yml"), y.saveToString());
   }

   private void writeSync(Path path, String data) {
      try {
         this.writer.submit(() -> {
            AtomicFiles.write(path, data);
            return null;
         }).get();
      } catch (InterruptedException var4) {
         Thread.currentThread().interrupt();
         throw new IllegalStateException("Save interrupted", var4);
      } catch (ExecutionException var5) {
         throw new IllegalStateException("Save failed. Check disk space and permissions.", var5.getCause());
      }
   }

   @Override
   public void close() {
      try {
         for (Profile p : this.profiles.values()) {
            if (p.dirty) {
               this.saveProfile(p);
            }
         }
      } finally {
         this.writer.shutdown();

         try {
            if (!this.writer.awaitTermination(15L, TimeUnit.SECONDS)) {
               this.errors.accept("Storage is still draining queued saves.");
            }
         } catch (InterruptedException var8) {
            Thread.currentThread().interrupt();
         }
      }
   }
}
