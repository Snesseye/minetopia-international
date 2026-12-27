package nl.minetopia.model;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

public final class Profile {
   public final UUID id;
   public String name;
   public long balance;
   public long localBalance;
   public java.math.BigDecimal exact;
   public long netCashIssued;
   public int level;
   public double fitness;
   public long lastDrink;
   public long thirstySeconds;
   public UUID city;
   public final Set<String> permitOffices = new LinkedHashSet<>();
   public final Set<String> prefixes = new LinkedHashSet<>();
   public String selectedPrefix = "";
   public final Set<String> colors=new LinkedHashSet<>();
   public final java.util.Map<String,String> selectedColors=new java.util.LinkedHashMap<>();
   public int vitamin;
   public long vitaminUntil;
   public int dose(long now){return now<vitaminUntil && vitamin>=1 && vitamin<=5?vitamin:0;}
   public double condition(double maximum,long now){return Math.min(maximum,fitness+dose(now)*10);}
   public boolean takeVitamin(int tier,long now){
      if(tier<1 || tier>5 || dose(now)>0)return false;
      vitamin=tier;vitaminUntil=now+900_000L;dirty=true;return true;
   }
   public boolean dirty;

   public Profile(UUID id, String name, double fitness) {
      this.id = id;
      this.name = name;
      this.fitness = fitness;
   }

   public String account() {
      return "MT-" + this.id.toString().replace("-", "").toUpperCase(Locale.ROOT);
   }
}
