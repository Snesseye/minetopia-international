package nl.minetopia.model;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

public final class Plot {
   public final String id;
   public final Bounds bounds;
   public final Set<UUID> owners = new LinkedHashSet<>();
   public final Set<UUID> members = new LinkedHashSet<>();

   public Plot(String id, Bounds bounds) {
      this.id = id;
      this.bounds = bounds;
   }

   public record Marker(int x,int y,int z){}
   public Marker marker;
   public boolean civic;
   public boolean vacant() { return !civic && owners.isEmpty() && members.isEmpty(); }

   public boolean allows(UUID player) {
      return this.owners.contains(player) || this.members.contains(player);
   }
}
