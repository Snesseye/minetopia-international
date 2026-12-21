package nl.minetopia.model;

import java.util.UUID;

public record Bounds(UUID world, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
   public Bounds(UUID world, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
      if (world != null && minX <= maxX && minY <= maxY && minZ <= maxZ) {
         this.world = world;
         this.minX = minX;
         this.minY = minY;
         this.minZ = minZ;
         this.maxX = maxX;
         this.maxY = maxY;
         this.maxZ = maxZ;
      } else {
         throw new IllegalArgumentException("Invalid region bounds");
      }
   }

   public static Bounds between(UUID world, int x1, int y1, int z1, int x2, int y2, int z2) {
      return new Bounds(world, Math.min(x1, x2), Math.min(y1, y2), Math.min(z1, z2), Math.max(x1, x2), Math.max(y1, y2), Math.max(z1, z2));
   }

   public boolean contains(UUID world, int x, int y, int z) {
      return this.world.equals(world) && x >= this.minX && x <= this.maxX && y >= this.minY && y <= this.maxY && z >= this.minZ && z <= this.maxZ;
   }

   public boolean overlaps(Bounds b) {
      return this.world.equals(b.world)
         && this.minX <= b.maxX
         && this.maxX >= b.minX
         && this.minY <= b.maxY
         && this.maxY >= b.minY
         && this.minZ <= b.maxZ
         && this.maxZ >= b.minZ;
   }

   public long chunks() {
      return ((long)(this.maxX >> 4) - (this.minX >> 4) + 1L) * ((long)(this.maxZ >> 4) - (this.minZ >> 4) + 1L);
   }

   public Bounds vertical(int minimum, int maximumExclusive) {
      return new Bounds(this.world, this.minX, minimum, this.minZ, this.maxX, maximumExclusive - 1, this.maxZ);
   }
}
