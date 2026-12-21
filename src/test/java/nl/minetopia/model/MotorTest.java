package nl.minetopia.model;
import java.util.UUID;
import nl.minetopia.model.Motor.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static nl.minetopia.model.Motor.LITRE;

class MotorTest {
   YamlConfiguration cfg=new YamlConfiguration();
   Motor car=new Motor(Model.MUSTANG,UUID.randomUUID(),5*LITRE,0);
   @BeforeEach void config() throws Exception {
      cfg.load(new java.io.InputStreamReader(getClass().getResourceAsStream("/config.yml"),java.nio.charset.StandardCharsets.UTF_8));
      Motor.validate(cfg);
   }
   @Test void partialFillConservesEveryMicrolitre() {
      Motor nearlyFull=car.fill(34*LITRE+123456,cfg).state();
      var f=nearlyFull.fill(10*LITRE,cfg);
      assertEquals(40*LITRE,f.state().fuel());
      assertEquals(9*LITRE+123456,f.remaining());
      assertThrows(IllegalArgumentException.class,()->f.state().fill(1,cfg));
      assertThrows(IllegalArgumentException.class,()->car.fill(-1,cfg));
   }
   @Test void largerTankCannotBeRemovedWhenFull() {
      Motor upgraded=car.fit(Part.TANK,true,cfg);
      assertEquals(60*LITRE,upgraded.capacity(cfg));
      Motor full=upgraded.fill(55*LITRE,cfg).state();
      assertThrows(IllegalArgumentException.class,()->full.fit(Part.TANK,false,cfg));
      assertThrows(IllegalArgumentException.class,()->full.fit(Part.TANK,true,cfg));
      assertEquals(car,upgraded.fit(Part.TANK,false,cfg));
   }
   @Test void drivingUsesDistanceAndIdleIsFree() {
      assertSame(car,car.travel(0,car.specs(cfg)));
      assertEquals(4*LITRE,car.travel(250,car.specs(cfg)).fuel());
      var empty=car.travel(40000,car.specs(cfg));
      assertEquals(0,empty.fuel());
      assertEquals(0,empty.next(13,0,new Input(1,1,false),car.specs(cfg)).speed());
      var last=new Motor(Model.RAM,car.serial(),1,0);
      assertEquals(.005,last.next(13,0,new Input(1,0,false),car.specs(cfg)).speed(),1e-10);
   }
   @Test void everyUpgradeAndCarPersistsInAnItem() {
      for(Model m:Model.values()) {
         var raw=new Motor(m,UUID.randomUUID(),3621181,0);
         var mod=raw;
         for(Part part:Part.values())mod=mod.fit(part,true,cfg);
         assertEquals(mod,Motor.decode(mod.encode()));
         assertEquals(m,Model.of(mod.displayId()));
         assertTrue(mod.displayId().endsWith("_sport"));
         var a=raw.specs(cfg);var b=mod.specs(cfg);
         assertTrue(b.speed()>a.speed() && b.acceleration()>a.acceleration());
         assertTrue(b.braking()>a.braking() && b.steering()>a.steering());
         assertTrue(b.economy()>a.economy() && mod.capacity(cfg)>raw.capacity(cfg));
         for(Part part:Part.values())mod=mod.fit(part,false,cfg);
         assertEquals(raw,mod);
      }
   }
   @Test void steeringBrakingReverseAndSpeedLimit() {
      var spec=car.specs(cfg);
      var right=car.next(10,0,new Input(1,1,false),spec);
      assertTrue(right.yaw()>0 && right.speed()>10);
      assertEquals(9.5,car.next(10,0,new Input(-1,0,false),spec).speed());
      assertEquals(0,car.next(.1,0,new Input(1,0,true),spec).speed());
      assertTrue(car.next(0,0,new Input(-1,1,false),spec).yaw()<0);
      assertEquals(16,car.next(16,0,new Input(1,0,false),spec).speed());
      assertEquals(0,car.next(0,0,new Input(0,1,false),spec).yaw());
   }
   @Test void rejectBadData() {
      assertThrows(IllegalArgumentException.class,()->Motor.decode("bogus"));
      assertThrows(IllegalArgumentException.class,()->new Motor(Model.RAM,UUID.randomUUID(),-1,0));
      cfg.set("cars.blocks-per-litre",0);
      assertThrows(IllegalArgumentException.class,()->Motor.validate(cfg));
   }
}
