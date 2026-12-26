package nl.minetopia.ui;

import java.util.*;
import org.bukkit.map.MapPalette;
import org.bukkit.map.MinecraftFont;

/** A pinhole camera in Minecraft coordinates. Background rays and actor triangles
 * share camera-space depth, so a wall can hide all or part of a moving person. */
final class Lens {
   interface Blocks { int color(int x,int y,int z); } // -1 is air
   record Person(String name,double x,double y,double z,float yaw,double height,double stride,
                 int hat,int coat,int legs,int boots) {}
   record Frame(byte[] pixels,List<String> names){}
   private static final int SIZE=128,F=72;
   private static final byte[] palette=new byte[65536];
   private final double ox,oy,oz,s,c,sp,cp;
   private final int range;
   private final byte[] background=new byte[16384];
   private final float[] depth=new float[16384];
   private final float[] buffer=new float[16384];
   private byte[] image;
   private int count;
   private int[] cells;
   private final int side;
   private final int mx,my,mz;

   Lens(double x,double y,double z,float yaw,float pitch,int range) {
      ox=x;oy=y;oz=z;
      s=Math.sin(Math.toRadians(yaw));c=Math.cos(Math.toRadians(yaw));
      sp=Math.sin(Math.toRadians(pitch));cp=Math.cos(Math.toRadians(pitch));
      this.range=range;
      side=2*range+3;
      mx=(int)Math.floor(x)-range-1;my=(int)Math.floor(y)-range-1;mz=(int)Math.floor(z)-range-1;
   }
   static byte color(int rgb){
      int key=((rgb>>8)&0xf800)|((rgb>>5)&0x7e0)|((rgb>>3)&31);
      if(palette[key]==0)palette[key]=MapPalette.matchColor((rgb>>16)&255,(rgb>>8)&255,rgb&255);
      return palette[key];
   }
   private static byte tone(int rgb,double amount){
      return color(((int)(((rgb>>16)&255)*amount)<<16)|((int)(((rgb>>8)&255)*amount)<<8)|(int)((rgb&255)*amount));
   }
   void expose(Blocks blocks,int sky) {
      cells=new int[side*side*side];
      for(int y=0;y<SIZE;y++)for(int x=0;x<SIZE;x++){
         int i=y*128+x;
         double u=(x-63.5)/F,v=(63.5-y)/F;
         double h=cp+sp*v;
         double dx=-s*h-c*u,dy=-sp+cp*v,dz=c*h-s*u;
         double far=range/Math.sqrt(1+u*u+v*v);
         double ix=1/Math.max(1e-10,Math.abs(dx)),iy=1/Math.max(1e-10,Math.abs(dy)),iz=1/Math.max(1e-10,Math.abs(dz));
         int bx=(int)Math.floor(ox),by=(int)Math.floor(oy),bz=(int)Math.floor(oz);
         int sx=dx<0?-1:1,sy=dy<0?-1:1,sz=dz<0?-1:1;
         double tx=(sx==1?bx+1-ox:ox-bx)*ix,ty=(sy==1?by+1-oy:oy-by)*iy,tz=(sz==1?bz+1-oz:oz-bz)*iz;
         double t=0,light=1;
         background[i]=tone(sky,.84+.15*y/128);
         depth[i]=(float)far;
         while(t<far){
            if(tx<ty && tx<tz){t=tx;tx+=ix;bx+=sx;light=.74;}
            else if(ty<tz){t=ty;ty+=iy;by+=sy;light=sy>0?.58:1;}
            else{t=tz;tz+=iz;bz+=sz;light=.87;}
            if(t>far)break;
            int k=((by-my)*side+bz-mz)*side+bx-mx;
            if(cells[k]==0)cells[k]=blocks.color(bx,by,bz)+2;
            if(cells[k]==1)continue;
            double shading=light*(.99-.23*t/range)*(((bx+by+bz)&1)==0?1:.93);
            background[i]=tone(cells[k]-2,shading);
            depth[i]=(float)t;
            break;
         }
      }
      cells=null;
   }
   private record Point(double x,double y,double depth){}
   private Point project(double x,double y,double z){
      x-=ox;y-=oy;z-=oz;
      double h=-s*x+c*z,d=cp*h-sp*y;
      return new Point(64+F*(-c*x-s*z)/d,64-F*(sp*h+cp*y)/d,d);
   }
   boolean inView(double x,double y,double z){
      double a=x-ox,b=y-oy,d=z-oz;
      if(a*a+b*b+d*d>range*range)return false;
      var p=project(x,y,z);
      return p.depth>.05 && Math.abs(p.x-64)<64+F*.6/p.depth && Math.abs(p.y-64)<64+F*1.1/p.depth;
   }
   Frame photograph(List<Person> people) {
      image=background.clone();
      System.arraycopy(depth,0,buffer,0,depth.length);
      var visible=new ArrayList<String>();
      var labels=new ArrayList<Point>();
      for(var p:people){
         if(!inView(p.x,p.y+p.height*.5,p.z))continue;
         count=0;
         double angle=Math.toRadians(p.yaw),sn=Math.sin(angle),cs=Math.cos(angle);
         double head=p.height-.26;
         for(int sign:new int[]{-1,1}){
            double step=p.stride*sign;
            cube(p,sn,cs,sign*.127,.43,step*.15,.238,.57,.23,p.legs);
            cube(p,sn,cs,sign*.127,.105,step*.30,.25,.21,.29,p.boots);
            cube(p,sn,cs,sign*.35,head-.63,-step*.17,.19,.61,.23,p.coat);
            cube(p,sn,cs,sign*.35,head-.95,-step*.21,.19,.15,.23,0xd69264);
         }
         cube(p,sn,cs,0,(head+.42)/2,0,.49,head-.91,.29,p.coat);
         cube(p,sn,cs,0,head,0,.49,.48,.49,0xd99f74);
         cube(p,sn,cs,0,head+.16,0,.53,.2,.53,p.hat);
         cube(p,sn,cs,0,head,-.22,.5,.38,.09,p.hat);
         for(int sign:new int[]{-1,1})cube(p,sn,cs,sign*.117,head,.247,.068,.07,.017,0x151b28);
         if(count>0){visible.add(p.name);labels.add(project(p.x,p.y+p.height+.06,p.z));}
      }
      for(int j=0;j<labels.size();j++){
         var label=labels.get(j);
         String name=visible.get(j);
         if(!MinecraftFont.Font.isValid(name))continue;
         int w=MinecraftFont.Font.getWidth(name);
         int x=Math.clamp((int)label.x-w/2,2,Math.max(2,126-w)),y=Math.clamp((int)label.y-10,11,106);
         rect(image,x-2,y-1,w+4,10,0x101924);
         text(image,x,y,name,0xd7fff3);
      }
      return new Frame(image,List.copyOf(visible));
   }
   private static final int[][] SIDES={{0,1,3,2},{4,5,7,6},{0,2,6,4},{1,3,7,5},{2,3,7,6},{0,1,5,4}};
   private static final double[] LIGHT={.75,1,.85,.77,1,.6};
   private void cube(Person p,double sn,double cs,double x,double y,double z,double w,double h,double d,int rgb){
      Point[] v=new Point[8];
      for(int i=0;i<8;i++){
         double a=x+((i&1)==0?-.5:.5)*w,b=z+((i&4)==0?-.5:.5)*d;
         v[i]=project(p.x+a*cs-b*sn,p.y+y+((i&2)==0?-.5:.5)*h,p.z+a*sn+b*cs);
         if(v[i].depth<.04)return;
      }
      for(int i=0;i<SIDES.length;i++){
         int[] f=SIDES[i];byte ink=tone(rgb,LIGHT[i]);
         triangle(v[f[0]],v[f[1]],v[f[2]],ink);triangle(v[f[2]],v[f[3]],v[f[0]],ink);
      }
   }
   private void triangle(Point a,Point b,Point c,byte ink){
      double det=(b.y-c.y)*(a.x-c.x)+(c.x-b.x)*(a.y-c.y);
      if(Math.abs(det)<.001)return;
      int left=Math.max(0,(int)Math.min(a.x,Math.min(b.x,c.x))),right=Math.min(127,(int)Math.max(a.x,Math.max(b.x,c.x)));
      int top=Math.max(0,(int)Math.min(a.y,Math.min(b.y,c.y))),bottom=Math.min(127,(int)Math.max(a.y,Math.max(b.y,c.y)));
      for(int y=top;y<=bottom;y++)for(int x=left;x<=right;x++){
         double u=((b.y-c.y)*(x+.5-c.x)+(c.x-b.x)*(y+.5-c.y))/det;
         double v=((c.y-a.y)*(x+.5-c.x)+(a.x-c.x)*(y+.5-c.y))/det;
         if(u<0 || v<0 || u+v>1)continue;
         float z=(float)(1/(u/a.depth+v/b.depth+(1-u-v)/c.depth));
         int k=y*128+x;
         if(z<buffer[k]){buffer[k]=z;image[k]=ink;count++;}
      }
   }
   static void rect(byte[] data,int x,int y,int w,int h,int rgb){
      for(int row=Math.max(0,y);row<Math.min(y+h,128);row++)
         Arrays.fill(data,row*128+Math.clamp(x,0,128),row*128+Math.clamp(x+w,0,128),color(rgb));
   }
   static void text(byte[] data,int x,int y,String line,int rgb){
      var font=MinecraftFont.Font;
      for(char ch:line.toCharArray()){
         var glyph=font.getChar(ch);
         if(glyph==null)continue;
         for(int j=0;j<glyph.getHeight();j++)for(int i=0;i<glyph.getWidth();i++)
            if(x+i>=0 && x+i<128 && y+j>=0 && y+j<128 && glyph.get(j,i))data[(y+j)*128+x+i]=color(rgb);
         x+=glyph.getWidth()+1;
      }
   }
}
