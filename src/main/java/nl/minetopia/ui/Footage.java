package nl.minetopia.ui;

import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.*;
import java.nio.file.*;
import java.util.function.Consumer;
import nl.minetopia.storage.AtomicFiles;

/** Motion archive. Each clip is self-contained, including the original scene. */
final class Footage implements AutoCloseable {
   static final int FPS=5;
   record Entry(UUID camera,long start,int length,String names,boolean spatial){}
   record Clip(Entry entry,List<byte[]> frames,Scene scene,List<List<Scene.Actor>> motion){}
   static final class Recorder {
      private long start;
      private int quiet;
      private Scene scene;
      private final List<List<Scene.Actor>> motion=new ArrayList<>();
      private final List<byte[]> frames=new ArrayList<>();
      private final Set<String> names=new LinkedHashSet<>();
      boolean active(){return !frames.isEmpty();}
      Clip sample(UUID camera,long now,Lens.Frame frame,int seconds){
         return sample(camera,now,frame,seconds,null,List.of());
      }
      Clip sample(UUID camera,long now,Lens.Frame frame,int seconds,Scene initial,List<Scene.Actor> people){
         if(frame.names().isEmpty() && !active())return null;
         if(!active())scene=initial;
         if(scene!=null)motion.add(List.copyOf(people.subList(0,Math.min(people.size(),Scene.MAX_ACTORS))));
         if(!active())start=now;
         frames.add(frame.pixels());
         names.addAll(frame.names());
         quiet=frame.names().isEmpty()?quiet+1:0;
         return quiet>=FPS*2 || frames.size()>=seconds*FPS?finish(camera):null;
      }
      Clip snapshot(UUID id){
         if(!active())return null;
         return new Clip(new Entry(id,start,frames.size(),String.join(", ",names.stream().limit(8).toList()),scene!=null),List.copyOf(frames),scene,List.copyOf(motion));
      }
      Clip finish(UUID id){
         var clip=snapshot(id);
         frames.clear();motion.clear();scene=null;names.clear();quiet=0;
         return clip;
      }
   }
   private final Path folder;
   private final Consumer<String> warn;
   private final ThreadPoolExecutor disk=new ThreadPoolExecutor(1,1,0,TimeUnit.SECONDS,new ArrayBlockingQueue<>(64),
         Thread.ofPlatform().daemon().name("Minetopia recorder").factory());
   Footage(Path folder,Consumer<String> warn){this.folder=folder;this.warn=warn;}
   static String header(Entry e){return (e.spatial?"MTV2 ":"MTV1 ")+e.camera+" "+e.start+" "+e.length+" "+e.names;}
   private Path file(Entry e){return folder.resolve(e.camera.toString()).resolve(e.start+".mtcam");}
   List<Entry> list(UUID camera){
      List<Entry> entries=new ArrayList<>();
      Path dir=folder.resolve(camera.toString());
      if(Files.isDirectory(dir))try(var paths=Files.newDirectoryStream(dir,"*.mtcam")){
         for(var path:paths)try(var input=Files.newBufferedReader(path)){
            var line=input.readLine().split(" ",5);
            var e=new Entry(camera,Long.parseLong(line[2]),Integer.parseInt(line[3]),line[4],line[0].equals("MTV2"));
            if((line[0].equals("MTV1") || e.spatial) && line[1].equals(camera.toString()) && file(e).equals(path) && e.length>=1 && e.length<=150)entries.add(e);
         }catch(Exception ex){warn.accept("Unreadable camera clip "+path);}
      }catch(IOException ex){warn.accept("Camera archive unavailable for "+camera);}
      entries.sort(Comparator.comparingLong(Entry::start).reversed());
      return entries;
   }
   Clip read(Entry e)throws IOException{
      if(e.length<1 || e.length>150 || Files.size(file(e))>8500000)throw new IOException("Invalid clip length");
      var lines=Files.readAllLines(file(e));
      if(lines.size()!=2 || !header(e).equals(lines.getFirst()))throw new IOException("Invalid clip header");
      var frames=new ArrayList<byte[]>();
      var motion=new ArrayList<List<Scene.Actor>>();
      Scene scene;
      try(var data=new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(lines.get(1)))))){
         for(int i=0;i<e.length;i++){byte[] frame=new byte[16384];data.readFully(frame);frames.add(frame);}
         if(e.spatial)scene=Scene.read(data,e.length,motion);else scene=null;
         if(data.read()!=-1)throw new IOException("Invalid clip data");
      }
      return new Clip(e,List.copyOf(frames),scene,List.copyOf(motion));
   }
   void save(Clip clip,int keep){
      if(clip==null)return;
      try{
         disk.execute(()->{
            try{
               var buf=new ByteArrayOutputStream();
               try(var out=new DeflaterOutputStream(buf)){
                  for(byte[] frame:clip.frames)out.write(frame);
                  if(clip.scene!=null)clip.scene.write(new DataOutputStream(out),clip.motion);
               }
               AtomicFiles.write(file(clip.entry),header(clip.entry)+"\n"+Base64.getEncoder().encodeToString(buf.toByteArray()));
               var entries=list(clip.entry.camera);
               for(int i=keep;i<entries.size();i++)Files.deleteIfExists(file(entries.get(i)));
            }catch(Exception ex){warn.accept("Recording failed for "+clip.entry.camera+" • "+ex.getMessage());}
         });
      }catch(RejectedExecutionException ex){warn.accept("Recording queue full. Check disk performance.");}
   }
   void erase(UUID camera){
      disk.execute(()->{
         for(var e:list(camera))try{Files.deleteIfExists(file(e));}catch(IOException ex){warn.accept("Could not erase "+file(e));}
      });
   }
   public void close(){
      disk.shutdown();
      try{if(!disk.awaitTermination(15,TimeUnit.SECONDS))warn.accept("Camera storage is still flushing.");}
      catch(InterruptedException ex){Thread.currentThread().interrupt();}
   }
}
