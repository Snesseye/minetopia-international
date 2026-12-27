package nl.minetopia.model;

public final class Progression {
   private Progression() {
   }

   public static int level(double fitness, long balance, int prefixes, int plots) {
      double condition = Math.clamp((fitness - 40.0) / 210.0, 0.0, 1.0) * 45.0;
      double wealth = Math.clamp(Math.log10(1.0 + Math.max(0L, balance)) / 7.0, 0.0, 1.0) * 30.0;
      return 1 + (int)Math.floor(condition + wealth + Math.clamp((long)prefixes, 0, 12) + Math.clamp((long)plots, 0, 12));
   }

   public record Plan(int max,int firstPaid,long base,long increment) {
      public Plan {
         if(max<1 || max>100 || firstPaid<2 || firstPaid>101 || base<1 || base>1000000000L || increment<1 || increment>1000000000L)
            throw new IllegalArgumentException("Use a maximum level of 1–100, a first paid level of 2–101 and positive prices up to one billion.");
      }
      public static Plan from(org.bukkit.configuration.ConfigurationSection cfg){
         return new Plan(cfg.getInt("services.maximum-level",100),cfg.getInt("services.first-paid-level",6),
             cfg.getLong("services.first-level-price",100),cfg.getLong("services.level-price-increase",50));
      }
      public long price(int target){return target<firstPaid?0:base+(target-firstPaid)*increment;}
      public int count(int current,double fitness,long balance,int titles,int plots){
         int next=current;
         // Bank balance also contributes to qualification. Re-evaluate after each projected debit.
         while(next<max && next<level(fitness,balance,titles,plots)){
            long cost=price(next+1);
            if(cost>balance)break;
            balance-=cost;
            next++;
         }
         return next-current;
      }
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
