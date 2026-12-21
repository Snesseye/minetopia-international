package nl.minetopia.boards;
import java.util.*;
import java.io.*;
import java.util.zip.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;

record Wall(UUID world,BlockFace face,int x,int y,int z,int width,int height) {
   record Corner(UUID world,BlockFace face,int x,int y,int z) {
      static Corner of(Block block,BlockFace face) {
         return new Corner(block.getWorld().getUID(),face,block.getX(),block.getY(),block.getZ());
      }
   }
   Wall {
      if(!EnumSet.of(BlockFace.NORTH,BlockFace.SOUTH,BlockFace.EAST,BlockFace.WEST).contains(face)
         || width<1||height<1||(long)width*height>Integer.MAX_VALUE)
         throw new IllegalArgumentException("Choose a valid vertical wall.");
   }
   static Wall between(Corner a,Corner b){
      BlockFace f=a.face;
      if(!a.world.equals(b.world)||f!=b.face||(a.x-b.x)*f.getModX()+(a.z-b.z)*f.getModZ()!=0)
         throw new IllegalArgumentException("Select the same side of one flat wall.");
      int along=(b.x-a.x)*f.getModZ()-(b.z-a.z)*f.getModX();
      Corner left=along<0?b:a;
      var wall=new Wall(a.world,f,left.x,Math.max(a.y,b.y),left.z,Math.abs(along)+1,Math.abs(a.y-b.y)+1);
      return wall;
   }
   int size(){return width*height;}
   boolean contains(int bx,int by,int bz){
      int dx=bx-x,dz=bz-z;
      int col=dx*face.getModZ()-dz*face.getModX();
      return by<=y && by>y-height && col>=0 && col<width && dx*face.getModX()+dz*face.getModZ()==0;
   }
   void checkMemory()throws IOException {
      Runtime vm=Runtime.getRuntime();
      long available=vm.maxMemory()-vm.totalMemory()+vm.freeMemory();
      // Pixel cache, Bukkit maps and workspace for transient compression.
      if((long)size()*65536>available)throw new IOException("Not enough free server memory for this board.");
   }
   Corner tile(int index){
      return new Corner(world,face,x+face.getModZ()*(index%width),y-index/width,z-face.getModX()*(index%width));
   }
   record Board(UUID id,Wall wall,int[] maps,byte[][] pixels) {
      String encode()throws IOException {
         var buf=new ByteArrayOutputStream();
         try(var out=new DataOutputStream(new DeflaterOutputStream(buf))){
            out.writeUTF("MT1");out.writeUTF(id.toString());out.writeUTF(wall.world.toString());out.writeUTF(wall.face.name());
            out.writeInt(wall.x);out.writeInt(wall.y);out.writeInt(wall.z);out.writeInt(wall.width);out.writeInt(wall.height);
            for(int i=0;i<wall.size();i++){out.writeInt(maps[i]);out.write(pixels[i]);}
         }
         return Base64.getEncoder().encodeToString(buf.toByteArray());
      }
      static Board decode(String data)throws IOException {
         try(var in=new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(data))))){
            if(!in.readUTF().equals("MT1"))throw new IOException("Invalid board format");
            UUID id=UUID.fromString(in.readUTF());
            var wall=new Wall(UUID.fromString(in.readUTF()),BlockFace.valueOf(in.readUTF()),in.readInt(),in.readInt(),in.readInt(),in.readInt(),in.readInt());
            wall.checkMemory();
            byte[][] pixels=new byte[wall.size()][];int[] maps=new int[wall.size()];
            for(int i=0;i<wall.size();i++){maps[i]=in.readInt();in.readFully(pixels[i]=new byte[16384]);}
            if(in.read()!=-1)throw new IOException("Trailing board data");
            return new Board(id,wall,maps,pixels);
         }
      }
   }
}
