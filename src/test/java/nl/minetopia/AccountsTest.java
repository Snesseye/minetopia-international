package nl.minetopia;
import java.math.BigDecimal;
import java.util.*;
import java.nio.file.*;
import nl.minetopia.integration.Accounts;
import nl.minetopia.storage.Store;
import nl.minetopia.ui.Style;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class AccountsTest {
   @TempDir Path path;
   UUID a=UUID.randomUUID(),b=UUID.randomUUID();
   Map<UUID,BigDecimal> funds=new HashMap<>();
   UUID deny;
   Accounts bank=new Accounts(){
      public BigDecimal get(UUID id){return funds.getOrDefault(id,BigDecimal.ZERO);}
      public void set(UUID id,BigDecimal value){if(!id.equals(deny))funds.put(id,value);}
   };
   @Test void externalEditsCardPaymentsAndInternalFallback()throws Exception{
      try(var local=new Store(path,40,s->fail(s))){
         local.load();local.profile(a,"Ann").balance=66;
      }
      try(var store=new Store(path,40,s->fail(s))){
         store.accounts=bank;store.load();
         var p=store.profile(a,"Ann");var q=store.profile(b,"Bob");
         assertEquals(0,p.balance);
         funds.put(a,new BigDecimal("1250.37"));
         assertEquals("$1,250.37",Style.balance(store.profile(a,"Ann")));
         store.transfer(p,q,250,10000);
         assertEquals(new BigDecimal("1000.37"),funds.get(a));
         assertEquals(250,funds.get(b).intValue());
         deny=b;
         assertThrows(Accounts.Refused.class,()->store.transfer(p,q,300,10000));
         assertEquals(new BigDecimal("1000.37"),funds.get(a));
         assertFalse(store.transferPending(a));
         assertFalse(Files.exists(path.resolve("transfer.yml")));
         p.balance=955;store.saveWithBalance(p,1000,false);
         assertEquals(new BigDecimal("955.37"),funds.get(a));
         p.balance=125;store.saveWithBalance(p,955,true);
         assertEquals(new BigDecimal("125"),funds.get(a));
      }
      try(var local=new Store(path,40,s->fail(s))){
         local.load();assertEquals(66,local.profile(a,"Ann").balance);
      }
   }
   @Test void journalReplayPreservesCentsAndDetectsConflicts()throws Exception{
      try(var store=new Store(path,40,s->fail(s))){
         store.accounts=bank;store.load();
         funds.put(a,new BigDecimal("85.07"));
         var p=store.profile(a,"Ann");var y=new YamlConfiguration();
         store.prepare(y,"bank",p,35);
         store.apply(y,"bank",a);store.apply(y,"bank",a);
         assertEquals(new BigDecimal("35.07"),funds.get(a));
         funds.put(a,new BigDecimal("15.00"));
         assertThrows(IllegalStateException.class,()->store.apply(y,"bank",a));
         assertEquals(new BigDecimal("15.00"),funds.get(a));
      }
   }
}
