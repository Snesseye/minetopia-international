package nl.minetopia.model;

public final class Progression {
   private Progression() {
   }

   public static int level(double fitness, long balance, int prefixes, int plots) {
      double condition = Math.clamp((fitness - 40.0) / 210.0, 0.0, 1.0) * 45.0;
      double wealth = Math.clamp(Math.log10(1.0 + Math.max(0L, balance)) / 7.0, 0.0, 1.0) * 30.0;
      return 1 + (int)Math.floor(condition + wealth + Math.clamp((long)prefixes, 0, 12) + Math.clamp((long)plots, 0, 12));
   }

   public static long credit(long balance, long amount, long maximum) {
      if (amount > 0L && balance >= 0L && balance <= maximum && amount <= maximum - balance) {
         return balance + amount;
      } else {
         throw new IllegalArgumentException("This would exceed the bank limit.");
      }
   }

   public static long debit(long balance, long amount) {
      if (amount > 0L && amount <= balance) {
         return balance - amount;
      } else {
         throw new IllegalArgumentException("Insufficient bank balance.");
      }
   }
}
