package nl.minetopia.storage;

import java.nio.file.*;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class StoreTest {
   @TempDir Path directory;
   private final UUID a=UUID.randomUUID(), b=UUID.randomUUID();
   Store open() throws Exception {
      Store store = new Store(directory,40,s -> fail(s));
      store.load();
      return store;
   }

   @Test void transferSurvivesAutosaveAndReload() throws Exception {
      try(var store=open()) {
         var from=store.profile(a,"Alex");
         var to=store.profile(b,"Morgan");
         from.balance=100;
         from.lastDrink=12345678;
         from.level=14;
         from.thirstySeconds=337;
         from.prefixes.add("Mayor");
         store.flushAsync();
         store.transfer(from,to,35,1000);
         assertFalse(store.transferPending(a));
         assertFalse(Files.exists(directory.resolve("transfer.yml")));
      }
      try(var store=open()) {
         var from=store.profile(a,null);
         assertEquals(65,from.balance);
         assertEquals(14,from.level);
         assertEquals(35,store.profile(b,null).balance);
         assertEquals(12345678,from.lastDrink);
         assertEquals(337,from.thirstySeconds);
         assertTrue(from.prefixes.contains("Mayor"));
      }
   }

   @Test void localPermitAppointmentsPersistUntilRevoked() throws Exception {
      String role=UUID.randomUUID()+"/police";
      try(var store=open()){
         var employee=store.profile(a,"Alex");employee.permitOffices.add(role);store.saveProfile(employee);
      }
      try(var store=open()){
         var employee=store.profile(a,null);assertTrue(employee.permitOffices.remove(role));store.saveProfile(employee);
      }
      try(var store=open()){assertTrue(store.profile(a,null).permitOffices.isEmpty());}
   }

   @Test void interruptedTransferReplaysOnce() throws Exception {
      try(var store=open()) {
         var from=store.profile(a,"A");
         var to=store.profile(b,"B");
         from.balance=65;
         to.balance=5;
      }
      Files.writeString(directory.resolve("transfer.yml"),"payer: "+a+"\nrecipient: "+b+"\npayer-balance: 65\nrecipient-balance: 40\n");
      for(int i=0;i<2;i++) try(var store=open()) {
         assertEquals(65,store.profile(a,null).balance);
         assertEquals(40,store.profile(b,null).balance);
         assertEquals("B",store.profile(b,null).name);
      }
   }

   @Test void rejectsBadTransfersBeforeDebit() throws Exception {
      try(var store=open()) {
         var from=store.profile(a,"A");
         var to=store.profile(b,"B");
         from.balance=50; to.balance=99;
         for(long invalid : new long[]{0,-1,2,51,Long.MAX_VALUE})
            assertThrows(IllegalArgumentException.class,() -> store.transfer(from,to,invalid,100));
         assertThrows(IllegalArgumentException.class,() -> store.transfer(from,from,1,100));
         assertEquals(50,from.balance);
         assertEquals(99,to.balance);
      }
   }

   @Test void oldAccountLoadsWithoutHydrationFields() throws Exception {
      try(var store=open()) {
         Files.writeString(directory.resolve("players/"+a+".yml"),"name: Alex\nbalance: 5200\nfitness: 71.4\n");
         var p=store.profile(a,null);
         assertEquals(5200,p.balance);
         assertEquals(71.4,p.fitness);
         assertEquals(0,p.lastDrink);
         assertEquals(0,p.thirstySeconds);
      }
   }

   private nl.minetopia.model.Plot site(){
      return new nl.minetopia.model.Plot("lot",new nl.minetopia.model.Bounds(a,0,60,0,9,64,9));
   }
   @Test void vacantSaleCannotChargeTwiceAndSurvivesRestart()throws Exception{
      try(var store=open()){
         store.plots.put("lot",site());
         store.saveWorlds();
         store.profile(a,"Alex").balance=600;
         store.profile(b,"Morgan").balance=750;
      }
      try(var store=open()){
         var lot=store.plots.get("lot");
         assertTrue(lot.vacant());
         var first=store.profile(a,null);var second=store.profile(b,null);
         assertThrows(IllegalArgumentException.class,()->store.purchase(lot,first,601));
         assertTrue(lot.vacant());
         lot.members.add(b);
         assertThrows(IllegalArgumentException.class,()->store.purchase(lot,first,200));
         lot.members.clear();
         store.flushAsync();
         store.purchase(lot,first,200);
         assertThrows(IllegalArgumentException.class,()->store.purchase(lot,second,200));
         assertThrows(IllegalArgumentException.class,()->store.purchase(lot,first,200));
         assertEquals(400,first.balance);
         assertEquals(750,second.balance);
      }
      try(var store=open()){
         assertEquals(java.util.Set.of(a),store.plots.get("lot").owners);
         assertEquals(400,store.profile(a,null).balance);
         assertFalse(Files.exists(directory.resolve("property-sale.yml")));
      }
   }
   @Test void interruptedPropertyPurchaseReplaysExactlyOnce()throws Exception{
      var lot=site();
      try(var store=open()){
         store.plots.put("lot",lot);store.saveWorlds();
         store.profile(a,"Alex").balance=1000;
      }
      Files.writeString(directory.resolve("property-sale.yml"),"plot: lot\nbuyer: "+a+"\nbalance: 350\nregion: '"+lot.bounds+"'\n");
      for(int i=0;i<2;i++)try(var store=open()){
         assertEquals(350,store.profile(a,null).balance);
         assertEquals(java.util.Set.of(a),store.plots.get("lot").owners);
         assertFalse(store.transferPending(a));
      }
   }
   @Test void offlineAndLiveBalancesAndCashAreCountedOnce()throws Exception{
      try(var store=open()){
         var alex=store.profile(a,"Alex");
         var other=store.profile(b,"Morgan");
         alex.balance=500;alex.netCashIssued=120;
         other.balance=100;other.netCashIssued=-20;
      }
      try(var store=open()){
         var expected=new nl.minetopia.storage.Store.Economy(2,800);
         assertEquals(expected,store.economy(100));
         var alex=store.profile(a,null);
         assertEquals(expected,store.economy(100));
         alex.balance-=100;alex.netCashIssued+=100;
         assertEquals(expected,store.economy(100));
         store.profile(b,null).balance+=150;
         assertEquals(950,store.economy(100).supply());
      }
   }

   @Test void reconnectingDoesNotChangeLocalPrices() throws Exception{
      try(var store=open()){
         var alex=store.profile(a,"Alex");
         var other=store.profile(b,"Morgan");
         alex.balance=10000;
         other.netCashIssued=270;
         var before=store.economy(0);
         store.unload(alex);
         store.unload(other);
         assertTrue(store.profiles.isEmpty());
         assertEquals(before,store.economy(0));
         for(int i=0;i<4;i++){
            var live=store.profile(a,null);
            assertEquals(before,store.economy(0));
            store.unload(live);
            assertEquals(before,store.economy(0));
         }
      }
   }
}
