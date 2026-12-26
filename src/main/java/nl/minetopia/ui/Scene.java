package nl.minetopia.ui;

import java.io.*;
import java.util.*;
import org.bukkit.Location;
import org.bukkit.World;

/** Clip-local pose and sampled block states. Offsets are relative to the camera block. */
record Scene(float yaw,float pitch,long time,boolean rain,Map<Integer,String> blocks) {
   static final int MAX_ACTORS=64;
   Scene {
      if(!Float.isFinite(yaw) || !Float.isFinite(pitch) || pitch < -90 || pitch > 90 || time<0 || time>=24000)
         throw new IllegalArgumentException("Invalid camera orientation or time");
      blocks=Map.copyOf(blocks);
   }
   static int key(int x,int y,int z){return ((x+32)<<12)|((y+32)<<6)|(z+32);}
   static int dx(int k){return (k>>12)-32;}
   static int dy(int k){return ((k>>6)&63)-32;}
   static int dz(int k){return (k&63)-32;}
   static Location eye(Security.Device camera,World world,float yaw,float pitch){
      var at=camera.center(world);at.setYaw(yaw);at.setPitch(pitch);
      return at.add(at.getDirection().multiply(.36));
   }
   record Actor(UUID id,String name,double x,double y,double z,float yaw,float pitch,float stride,int coat,int legs,int boots) {
      Actor {
         if(name.length()>64 || !Double.isFinite(x+y+z) || !Float.isFinite(yaw+pitch+stride)
            || Math.abs(x)>26 || Math.abs(y)>28 || Math.abs(z)>26)throw new IllegalArgumentException("Invalid recorded pose");
      }
      Actor blend(Actor b,double t){
         if(b==null || !id.equals(b.id) || Math.abs(x-b.x)+Math.abs(y-b.y)+Math.abs(z-b.z)>4)return this;
         return new Actor(id,name,x+(b.x-x)*t,y+(b.y-y)*t,z+(b.z-z)*t,
            (float)(yaw+Math.IEEEremainder(b.yaw-yaw,360)*t),(float)(pitch+(b.pitch-pitch)*t),
            (float)(stride+(b.stride-stride)*t),coat,legs,boots);
      }
   }
   void write(DataOutputStream out,List<List<Actor>> motion)throws IOException{
      out.writeFloat(yaw);out.writeFloat(pitch);out.writeInt((int)time);out.writeBoolean(rain);
      var palette=new LinkedHashMap<String,Integer>();
      for(String state:blocks.values())palette.computeIfAbsent(state,k->palette.size());
      out.writeInt(palette.size());
      for(String state:palette.keySet())out.writeUTF(state);
      out.writeInt(blocks.size());
      for(var entry:blocks.entrySet()){
         out.writeInt(entry.getKey());out.writeInt(palette.get(entry.getValue()));
      }
      for(var frame:motion){
         out.writeByte(frame.size());
         for(Actor a:frame){
            out.writeLong(a.id.getMostSignificantBits());out.writeLong(a.id.getLeastSignificantBits());
            out.writeUTF(a.name);out.writeDouble(a.x);out.writeDouble(a.y);out.writeDouble(a.z);
            out.writeFloat(a.yaw);out.writeFloat(a.pitch);out.writeFloat(a.stride);
            out.writeInt(a.coat);out.writeInt(a.legs);out.writeInt(a.boots);
         }
      }
   }
   static Scene read(DataInputStream data,int length,List<List<Actor>> motion)throws IOException{
      float yaw=data.readFloat(),pitch=data.readFloat();int time=data.readInt();boolean rain=data.readBoolean();
      int size=data.readInt();
      if(size<0 || size>65536)throw new IOException("Invalid palette");
      var palette=new String[size];
      for(int i=0;i<size;i++){
         palette[i]=data.readUTF();
         if(palette[i].length()>1024)throw new IOException("Invalid block");
      }
      int count=data.readInt();
      if(count<0 || count>125000)throw new IOException("Invalid scene size");
      var blocks=new HashMap<Integer,String>();
      for(int i=0;i<count;i++){
         int k=data.readInt(),v=data.readInt();
         if(k<0 || k>=262144 || v<0 || v>=size)throw new IOException("Invalid scene");
         blocks.put(k,palette[v]);
      }
      for(int i=0;i<length;i++){
         int n=data.readUnsignedByte();
         if(n>MAX_ACTORS)throw new IOException("Invalid cast");
         var frame=new ArrayList<Actor>();
         for(int j=0;j<n;j++){
            var id=new UUID(data.readLong(),data.readLong());
            frame.add(new Actor(id,data.readUTF(),data.readDouble(),data.readDouble(),data.readDouble(),
               data.readFloat(),data.readFloat(),data.readFloat(),data.readInt(),data.readInt(),data.readInt()));
         }
         motion.add(List.copyOf(frame));
      }
      return new Scene(yaw,pitch,time,rain,blocks);
   }
}
