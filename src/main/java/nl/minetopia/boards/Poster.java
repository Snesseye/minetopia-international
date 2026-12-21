package nl.minetopia.boards;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.*;
import java.util.*;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.apache.hc.client5.http.DnsResolver;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.core5.util.Timeout;
import org.bukkit.map.MapPalette;

/** All network, decoding, resizing and palette work runs off the server tick. */
final class Poster {
   static URI url(String text) {
      URI uri;
      try{uri=URI.create(text);}catch(IllegalArgumentException ex){throw new IllegalArgumentException("Invalid image link.");}
      String host=uri.getHost();
      if(!"https".equalsIgnoreCase(uri.getScheme()) || host==null || uri.getRawUserInfo()!=null ||
            (uri.getPort()!=-1 && uri.getPort()!=443) || uri.getRawFragment()!=null ||
            !host.matches("[A-Za-z0-9.-]+[.][A-Za-z]{2,63}") || text.length()>2048)
         throw new IllegalArgumentException("Use a direct public HTTPS image link.");
      return uri;
   }
   static boolean external(InetAddress addr) {
      if(addr.isAnyLocalAddress()||addr.isLinkLocalAddress()||addr.isLoopbackAddress()||
            addr.isMulticastAddress()||addr.isSiteLocalAddress())return false;
      byte[] b=addr.getAddress();
      int a=b[0]&255,n=b[1]&255,t=b[2]&255;
      if(b.length==16) return (a&0xe0)==0x20 && !(a==32 && (n==2 || n==1 && (t==0 || t==13)));
      return a!=0 && a<224 && !(a==100 && n>=64 && n<128) && !(a==192 && (n==0||n==88&&t==99))
         && !(a==198 && (n==18||n==19||n==51&&t==100)) && !(a==203&&n==0&&t==113)
         && !(a==168&&n==63&&t==129&&(b[3]&255)==16);
   }
   // The resolver supplies the checked addresses directly to the connection manager.
   private static final DnsResolver PUBLIC=new DnsResolver(){
      public InetAddress[] resolve(String host)throws UnknownHostException {
         var addrs=InetAddress.getAllByName(host);
         for(var addr:addrs)if(!external(addr))throw new UnknownHostException("Private address");
         return addrs;
      }
      public String resolveCanonicalHostname(String host){return host;}
   };
   static byte[] download(URI uri,int max)throws IOException {
      var cfg=ConnectionConfig.custom().setConnectTimeout(Timeout.ofSeconds(5)).setSocketTimeout(Timeout.ofSeconds(7)).build();
      var manager=PoolingHttpClientConnectionManagerBuilder.create().setDnsResolver(PUBLIC).setDefaultConnectionConfig(cfg).build();
      try(var client=HttpClients.custom().setConnectionManager(manager).disableAutomaticRetries().disableCookieManagement()
               .disableContentCompression().disableRedirectHandling().setUserAgent("Minetopia-Boards/1.6").build()){
         HttpGet request=new HttpGet(url(uri.toASCIIString()));
         request.setHeader("Accept","image/webp,image/png,image/jpeg,image/gif");
         var cancel=java.util.concurrent.CompletableFuture.delayedExecutor(18,java.util.concurrent.TimeUnit.SECONDS);
         cancel.execute(request::cancel);
         return client.execute(request,response->{
            var entity=response.getEntity();
            if(response.getCode()!=200 || entity==null || entity.getContentLength()>max) {
               request.cancel();
               throw new IOException("Direct image required");
            }
            var bytes=entity.getContent().readNBytes(max+1);
            if(bytes.length>max){request.cancel();throw new IOException("Image too large");}
            return bytes;
         });
      }
   }
   private static BufferedImage decode(byte[] bytes,int width,int height)throws IOException {
      try(var in=new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))){
         javax.imageio.ImageReader reader;
         if(bytes.length>=12 && in.readInt()==0x52494646 && in.skipBytes(4)==4 && in.readInt()==0x57454250){
            // Load explicitly in the plugin classloader, without registering a global SPI.
            reader=new com.twelvemonkeys.imageio.plugins.webp.WebPImageReaderSpi().createReaderInstance();
         }else{
            in.seek(0);
            var iter=ImageIO.getImageReaders(in);
            if(!iter.hasNext())throw new IOException("Not an image");
            reader=iter.next();
         }
         try {
            if(!Set.of("png","jpeg","gif","webp").contains(reader.getFormatName().toLowerCase(Locale.ROOT)))throw new IOException("Use PNG, JPEG, WebP or GIF.");
            in.seek(0);
            reader.setInput(in,true,true);
            int w=reader.getWidth(0),h=reader.getHeight(0);
            if(w<1 || h<1 || w>8192 || h>8192 || (long)w*h>16000000)throw new IOException("Image dimensions too large");
            var param=reader.getDefaultReadParam();
            int step=Math.max(1,Math.min(w/width,h/height)/2);
            param.setSourceSubsampling(step,step,0,0);
            return reader.read(0,param);
         }finally{reader.dispose();}
      }
   }
   // The transform is shared across every tile. Only one 128x128 RGB image
   // is needed, even for walls spanning many chunks.
   static byte[][] render(byte[] bytes,Wall wall)throws IOException {
      wall.checkMemory();
      double width=128d*wall.width(),height=128d*wall.height();
      var src=decode(bytes,(int)width,(int)height);
      double scale=Math.min(width/src.getWidth(),height/src.getHeight());
      double w=Math.max(1,Math.round(src.getWidth()*scale)),h=Math.max(1,Math.round(src.getHeight()*scale));
      double left=Math.floor((width-w)/2),top=Math.floor((height-h)/2);
      var dst=new BufferedImage(128,128,BufferedImage.TYPE_INT_RGB);
      var g=dst.createGraphics();
      var cache=new byte[65536];
      byte[][] pixels=new byte[wall.size()][];
      try{
         g.setColor(new Color(22,28,37));
         g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
         for(int i=0;i<pixels.length;i++){
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            double x=left-128d*(i%wall.width()),y=top-128d*(i/wall.width());
            g.fillRect(0,0,128,128);
            if(x<128 && y<128 && x+w>0 && y+h>0)
               g.drawImage(src,new java.awt.geom.AffineTransform(w/src.getWidth(),0,0,h/src.getHeight(),x,y),null);
            pixels[i]=palette(dst,cache);
         }
      }finally{g.dispose();src.flush();dst.flush();}
      return pixels;
   }
   private static byte[] palette(BufferedImage image,byte[] cache) {
      byte[] tile=new byte[16384];
      for(int y=0;y<128;y++)for(int x=0;x<128;x++){
         int rgb=image.getRGB(x,y);
         int index=((rgb>>8)&0xf800)|((rgb>>5)&0x7e0)|((rgb>>3)&31);
         if(cache[index]==0)cache[index]=MapPalette.matchColor((rgb>>16)&255,(rgb>>8)&255,rgb&255);
         tile[y*128+x]=cache[index];
      }
      return tile;
   }
}
