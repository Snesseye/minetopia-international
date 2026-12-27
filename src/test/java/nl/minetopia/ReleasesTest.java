package nl.minetopia;
import static org.junit.jupiter.api.Assertions.*;
import com.google.gson.JsonParser;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class ReleasesTest {
   @Test void commandHiderHandlesAliases(){
      for(var s:List.of("/pl","/plugins","/bukkit:VERSION Vault","/about","/paper:plugins"))assertTrue(Releases.hidden(s));
      for(var s:List.of("/plot","/plottp","/mt","/namecolor"))assertFalse(Releases.hidden(s));
   }
   @Test void stableTagsOnly(){
      assertTrue(Releases.newer("1.10.0","1.9.9"));
      for(var s:List.of("1.9.1","1.9.2","1.9.3-rc1","1.9.9/other","1.9.3.zip"))assertFalse(Releases.newer(s,"1.9.2"));
   }
   @Test void pinnedReleaseAndDigest(@TempDir Path temp)throws Exception{
      String hash="1234".repeat(16);
      String json="""
         {"tag_name":"v1.9.3","draft":false,"prerelease":false,"assets":[{"size":12,"digest":"sha256:%s",
          "name":"Minetopia-1.9.3.jar","browser_download_url":"%s/releases/download/v1.9.3/Minetopia-1.9.3.jar"}]}
         """.formatted(hash,Releases.URL);
      var entry=JsonParser.parseString(json).getAsJsonObject();
      assertNull(Releases.asset(entry,"1.9.3"));
      var candidate=Releases.asset(entry,"1.9.2");
      assertEquals(hash,candidate.hash());
      assertThrows(java.io.IOException.class,()->Releases.stage(candidate,new byte[12],temp));
      assertFalse(Files.exists(temp.resolve(candidate.name())));
      assertThrows(java.io.IOException.class,()->Releases.asset(JsonParser.parseString(json.replace("github.com","example.org")).getAsJsonObject(),"1.9.2"));
   }
   @Test void validatedJarStagedOnce(@TempDir Path temp)throws Exception{
      var bytes=new java.io.ByteArrayOutputStream();
      try(var z=new java.util.jar.JarOutputStream(bytes)){
         z.putNextEntry(new java.util.jar.JarEntry("plugin.yml"));
         z.write("name: Minetopia\nversion: 1.9.4\nmain: nl.minetopia.MinetopiaPlugin\n".getBytes());
         z.putNextEntry(new java.util.jar.JarEntry("nl/minetopia/MinetopiaPlugin.class"));z.write(1);
      }
      byte[] jar=bytes.toByteArray();
      var a=new Releases.Asset("1.9.4","Minetopia-1.9.4.jar",jar.length,HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(jar)),"");
      assertTrue(Releases.stage(a,jar,temp).startsWith("Staged"));
      assertTrue(Releases.stage(a,jar,temp).contains("already"));
      assertArrayEquals(jar,Files.readAllBytes(temp.resolve(a.name())));
   }
}
