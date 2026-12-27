package nl.minetopia.integration;

import java.math.BigDecimal;
import java.util.UUID;
import nl.minetopia.model.Profile;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.Plugin;

/** Only accessed on the server thread. No Vault registration or direct userdata file edits. */
public interface Accounts {
   BigDecimal get(UUID id);
   void set(UUID id, BigDecimal value);

   static Accounts essentials(Plugin plugin) throws ReflectiveOperationException {
      var user = plugin.getClass().getMethod("getUser", UUID.class);
      var read = user.getReturnType().getMethod("getMoney");
      var write = user.getReturnType().getMethod("setMoney", BigDecimal.class);
      return new Accounts() {
         private Object account(UUID id) throws ReflectiveOperationException {
            if(!plugin.isEnabled())throw new IllegalStateException("Essentials is unavailable.");
            Object account=user.invoke(plugin,id);
            if(account==null)throw new IllegalArgumentException("No Essentials account found. Join the server first.");
            return account;
         }
         public BigDecimal get(UUID id) {
            try{return (BigDecimal)read.invoke(account(id));}
            catch(ReflectiveOperationException ex){throw new IllegalStateException("Essentials balance unavailable.",ex);}
         }
         public void set(UUID id,BigDecimal value) {
            try{write.invoke(account(id),value);}
            catch(ReflectiveOperationException ex){throw new IllegalStateException("Essentials refused the balance change.",ex);}
         }
      };
   }
   default void refresh(Profile p){
      var exact=get(p.id);
      if(exact.signum()>0 && exact.compareTo(BigDecimal.valueOf(Long.MAX_VALUE))>0)
         throw new IllegalStateException("Balance too large for Minetopia.");
      p.exact=exact;
      p.balance=Math.max(0,exact.longValue());
   }
   // Minetopia prices are whole dollars. Apply the difference, preserving cents and existing debt.
   default void plan(ConfigurationSection journal,String key,Profile p,long next){
      var before=p.exact;
      if(before==null||before.compareTo(get(p.id))!=0)throw new IllegalArgumentException("Your balance changed. Try again.");
      var after=before.add(BigDecimal.valueOf(next-p.balance));
      journal.set(key+"-before",before.toPlainString());
      journal.set(key+"-after",after.toPlainString());
   }
   final class Refused extends IllegalArgumentException {
      Refused(){super("Essentials did not approve the transaction.");}
   }
   default void move(UUID id,BigDecimal before,BigDecimal after){
      var now=get(id);
      if(now.compareTo(after)==0)return;
      if(now.compareTo(before)!=0)throw new IllegalStateException("Essentials balance changed during recovery. Check the transaction journal.");
      try{set(id,after);}
      catch(RuntimeException failure){
         if(get(id).compareTo(before)==0)throw new Refused();
         throw failure;
      }
      var result=get(id);
      if(result.compareTo(before)==0)throw new Refused();
      if(result.compareTo(after)!=0)throw new IllegalStateException("Unexpected balance after Essentials update.");
   }
   default void apply(ConfigurationSection journal,String key,UUID id,boolean undo){
      var before=new BigDecimal(journal.getString(key+"-before"));
      var after=new BigDecimal(journal.getString(key+"-after"));
      move(id,undo?after:before,undo?before:after);
   }
}
