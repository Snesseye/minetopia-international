package nl.minetopia.model;

import java.util.*;
import org.bukkit.configuration.ConfigurationSection;

/** Immutable car state. Fuel is counted in microlitres, distances in blocks. */
public record Motor(Model model,UUID serial,long fuel,int installed) {
   public static final long LITRE=1000000L;
   public enum Model {
      MUSTANG("Mustang",4.48,1.86,27,1.540,1.259,.3049,2.94f), CORVETTE("Corvette",4.36,1.82,18,1.404,1.185,.365,2.72f),
      RAM("Ram pickup",4.85,2.1,54,1.671,1.455,.3903,2.4f), COMPACT("City compact",3.46,1.78,9,1.027,1.247,.3184,2.4f),
      ATLAS("Atlas SUV",4.98,2.28,45,1.51764,1.51735,.39001,2.76f), SUMMIT("Summit SUV",4.98,2.28,36,1.51764,1.51735,.39001,2.76f),
      FORMULA("Formula 1",5.80,2.20,9,1.5939,2.1861,.36414,2.4f),
      CHARGER("Charger 70",5.04,1.79,27,1.60125,1.28625,.328125,2.83f),
      ROYAL("Rolls-Royce",5.35,2.16,36,1.55318,1.83983,.38233,2.52f),
      GTO("250 GTO",4.55,1.95,18,1.524,1.04775,.34493,3.06f),
      FALCON("Falcon helicopter",5.7,2.1,18,1.5,1.5,.36,2.4f), RESCUE("Rescue helicopter",5.7,2.1,27,1.5,1.5,.36,2.4f),
      RIVIERA("Riviera scooter",2.14,.86,9,.7095,.6225,.285,2.4f),
      SPRINT("Sprint scooter",2.14,.86,9,.7095,.6225,.285,2.4f);
      public boolean scooter(){return this==RIVIERA||this==SPRINT;}
      public boolean aircraft(){return this==FALCON || this==RESCUE;}
      public int seats(){return this==ATLAS || this==SUMMIT?4:1;}
      public final String title;
      public final double length,width,front,rear,radius;
      public final float scaleY;
      public final int slots;
      Model(String title,double length,double width,int slots,double front,double rear,double radius,float scaleY) {
         this.title=title;this.length=length;this.width=width;this.slots=slots;
         this.front=front;this.rear=rear;this.radius=radius;this.scaleY=scaleY;
      }
      public String id() { return name().toLowerCase(Locale.ROOT); }
      public static Model of(String id) {
         for (Model m:values()) if (id.equals(m.id()) || id.equals(m.id()+"_sport")) return m;
         return null;
      }
   }

   public enum Part {
      V8("V8 engine","Faster acceleration"),
      TRANSMISSION("Sport transmission","Higher top speed"),
      BRAKES("Performance brakes","Shorter stops"),
      INJECTION("Fuel injection","More distance per litre"),
      TANK("Auxiliary fuel tank","More fuel capacity"),
      SPOILER("Rear spoiler","Sharper cornering and a visible wing");
      public final String title,effect;
      Part(String title,String effect) { this.title=title;this.effect=effect; }
      public String id() {return name().toLowerCase(Locale.ROOT);}
      public static Part of(String id) {
         for(Part p:values()) if(p.id().equals(id)) return p;
         return null;
      }
      int bit() { return 1<<ordinal(); }
   }

   public Motor {
      if(model==null || serial==null || fuel<0 || fuel>2000*LITRE || installed<0 || installed>=(1<<Part.values().length))
         throw new IllegalArgumentException("Invalid vehicle data.");
   }
   public boolean has(Part p) { return (installed&p.bit())!=0; }
   public String displayId() { return model.id()+(has(Part.SPOILER)?"_sport":""); }
   public String encode() { return model.id()+":"+serial+":"+fuel+":"+installed; }
   public static Motor decode(String text) {
      String[] f=text.split(":");
      if(f.length!=4) throw new IllegalArgumentException("Invalid vehicle data.");
      return new Motor(Model.of(f[0]),UUID.fromString(f[1]),Long.parseLong(f[2]),Integer.parseInt(f[3]));
   }

   public static String litres(long value) {
      if(value>0 && value<5000) return "<0.01 L";
      return String.format(Locale.ROOT,"%.2f L",value/(double)LITRE);
   }

   public long capacity(ConfigurationSection c) {
      long tank=c.getLong("cars.tank-litres",40),extra=c.getLong("cars.extra-tank-litres",20);
      if(model.scooter()){tank=Math.min(tank,6);extra=Math.min(extra,3);}
      return (tank+(has(Part.TANK)?extra:0))*LITRE;
   }
   public Motor fit(Part part,boolean install,ConfigurationSection c) {
      if(has(part)==install) throw new IllegalArgumentException(install?"Already fitted.":"This part is not fitted.");
      Motor changed=new Motor(model,serial,fuel,installed^part.bit());
      if(part==Part.TANK && !install && fuel>changed.capacity(c))
         throw new IllegalArgumentException("Use the extra fuel before removing the tank.");
      return changed;
   }
   public record Fill(Motor state,long remaining) {}
   public Fill fill(long available,ConfigurationSection c) {
      if (available<=0 || available>100*LITRE) throw new IllegalArgumentException("Use a gasoline can.");
      long take=Math.min(available,capacity(c)-fuel);
      if(take<=0) throw new IllegalArgumentException("The tank is full.");
      return new Fill(new Motor(model,serial,fuel+take,installed),available-take);
   }
   public record Specs(double speed,double acceleration,double braking,double steering,double economy) {}
   public Specs specs(ConfigurationSection c) {
      return new Specs(
         c.getDouble("cars."+model.id()+"-speed")*(has(Part.TRANSMISSION)?c.getDouble("cars.gearbox-multiplier"):1),
         c.getDouble("cars.acceleration")*(has(Part.V8)?c.getDouble("cars.engine-multiplier"):1),
         c.getDouble("cars.braking")*(has(Part.BRAKES)?c.getDouble("cars.brake-multiplier"):1),
         c.getDouble("cars.steering-degrees")*(has(Part.SPOILER)?c.getDouble("cars.spoiler-multiplier"):1),
         c.getDouble("cars.blocks-per-litre")*(model.scooter()?1.8:1)*(has(Part.INJECTION)?c.getDouble("cars.efficiency-multiplier"):1));
   }
   public Motor travel(double distance,Specs specs) {
      if(distance<=0 || fuel==0) return this;
      long used=Math.max(1,Math.round(distance*LITRE/specs.economy));
      return new Motor(model,serial,Math.max(0,fuel-used),installed);
   }

   public record Input(int throttle,double steering,boolean stop) {}
   public record Motion(double speed,float yaw) {}
   public Motion next(double speed,float yaw,Input keys,Specs specs) {
      if(fuel==0) return new Motion(0,yaw);
      double target=keys.stop?0:keys.throttle*specs.speed*(keys.throttle<0?.35:1);
      boolean braking=keys.stop || speed*target<0;
      double delta=(braking?specs.braking:target==0?2.3:specs.acceleration)/20;
      if(braking) target=0;
      double next=speed+Math.clamp(target-speed,-delta,delta);
      double cap=Math.min(specs.speed,fuel*specs.economy*20/LITRE);
      next=Math.clamp(next,-cap,cap);
      double turn=keys.steering*specs.steering/20*Math.clamp(next/3,-1,1);
      return new Motion(next,(float)((yaw+turn)%360));
   }

   public static void validate(ConfigurationSection c) {
      for(Model m:Model.values()) limit(c,m.id()+"-speed",1,22);
      for(String key:List.of("tank-litres","extra-tank-litres")) limit(c,key,1,1000);
      limit(c,"starting-litres",0,c.getDouble("cars.tank-litres"));
      limit(c,"blocks-per-litre",1,10000);
      if(c.contains("cars.engine-volume"))limit(c,"engine-volume",0,1);
      limit(c,"acceleration",1,25);
      limit(c,"braking",1,50);
      limit(c,"steering-degrees",15,160);
      limit(c,"model-yaw-offset",0,360);
      for(String part:List.of("engine","gearbox","brake","efficiency","spoiler"))
         limit(c,part+"-multiplier",1,part.equals("gearbox")?1.5:3);
   }
   private static void limit(ConfigurationSection c,String key,double min,double max) {
      double value=c.getDouble("cars."+key,Double.NaN);
      if(!Double.isFinite(value)||value<min||value>max || (key.endsWith("litres")&&value!=Math.rint(value)))
         throw new IllegalArgumentException(key+" must be "+min+"–"+max);
   }
}
