package nl.minetopia.plot;

import java.util.*;
import java.nio.file.*;
import nl.minetopia.MinetopiaPlugin;
import nl.minetopia.model.*;
import org.bukkit.World;

/** Import only a reviewed, local survey. Never infer ownership from a mailbox. */
public final class Districts {
   private Districts(){}
   static Map<String,Plot> parse(List<String> rows,UUID world,Map<String,Plot> existing){
      if(rows.isEmpty() || !rows.getFirst().equals("id,minX,minY,minZ,maxX,maxY,maxZ,markerX,markerY,markerZ,kind"))
         throw new IllegalArgumentException("Invalid plot survey header.");
      var result=new LinkedHashMap<String,Plot>();
      var all=new ArrayList<>(existing.values());
      for(String row:rows.subList(1,rows.size())){
         var f=row.split(",",-1);
         if(f.length!=11 || !f[0].matches("[a-z0-9_-]{1,32}") || !Set.of("home","civic").contains(f[10]))
            throw new IllegalArgumentException("Invalid survey row.");
         int[] v=Arrays.stream(f,1,10).mapToInt(Integer::parseInt).toArray();
         var p=new Plot(f[0],new Bounds(world,v[0],v[1],v[2],v[3],v[4],v[5]));
         p.marker=new Plot.Marker(v[6],v[7],v[8]);p.civic=f[10].equals("civic");
         if(v[6]<v[0]-3||v[6]>v[3]+3||v[8]<v[2]-3||v[8]>v[5]+3||v[7]<v[1]||v[7]>v[4])
            throw new IllegalArgumentException("Marker outside "+p.id);
         if(existing.containsKey(p.id)){
            var old=existing.get(p.id);
            if(old.bounds.equals(p.bounds)&&Objects.equals(old.marker,p.marker)&&old.civic==p.civic)continue;
            throw new IllegalArgumentException("Existing plot "+p.id+" differs.");
         }
         if(result.containsKey(p.id))throw new IllegalArgumentException("Duplicate plot "+p.id);
         for(var other:all)if(other.bounds.overlaps(p.bounds))
            throw new IllegalArgumentException("Overlap between "+p.id+" and "+other.id);
         result.put(p.id,p);all.add(p);
      }
      return result;
   }
   public static String load(MinetopiaPlugin plugin,World w,boolean apply){
      var path=plugin.getDataFolder().toPath().resolve("survey-"+w.getUID()+".csv");
      List<String> rows;
      try{rows=Files.readAllLines(path);}catch(java.io.IOException ex){throw new IllegalArgumentException("Missing local survey "+path.getFileName());}
      var current=plugin.store().plots;
      var added=parse(rows,w.getUID(),current);
      for(var p:added.values()){
         plugin.plots().validateSize(p.bounds);
         if(p.bounds.minY()<w.getMinHeight()||p.bounds.maxY()>=w.getMaxHeight())throw new IllegalArgumentException("Invalid height "+p.id);
      }
      if(apply&&!added.isEmpty()){
         current.putAll(added);
         try{plugin.plots().rebuild();plugin.store().saveWorlds();}
         catch(RuntimeException failure){
            added.keySet().forEach(current::remove);plugin.plots().rebuild();throw failure;
         }
      }
      long publicSites=added.values().stream().filter(p->p.civic).count();
      return "Survey "+(apply?"applied":"checked")+" • "+(added.size()-publicSites)+" homes, "+publicSites+" civic, "+current.size()+" registered.";
   }
}
