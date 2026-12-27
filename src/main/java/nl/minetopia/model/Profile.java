package nl.minetopia.model;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

public final class Profile {
   public final UUID id;
   public String name;
   public long balance;
   public long netCashIssued;
   public int level;
   public double fitness;
   public long lastDrink;
   public long thirstySeconds;
   public UUID city;
   public final Set<String> permitOffices = new LinkedHashSet<>();
   public final Set<String> prefixes = new LinkedHashSet<>();
   public String selectedPrefix = "";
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
