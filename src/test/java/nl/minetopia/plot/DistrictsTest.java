package nl.minetopia.plot;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;
class DistrictsTest {
   @Test void civicAndOverlap(){
      UUID world=UUID.randomUUID();
      String header="id,minX,minY,minZ,maxX,maxY,maxZ,markerX,markerY,markerZ,kind";
      String civic="hall,0,1,1,20,40,40,3,4,5,civic";
      String home="123,21,1,1,30,40,40,22,4,5,home";
      var rows=List.of(header,civic,home);
      var plots=Districts.parse(rows,world,Map.of());
      assertFalse(plots.get("hall").vacant());assertTrue(plots.get("123").vacant());
      assertTrue(Districts.parse(rows,world,plots).isEmpty());
      assertThrows(IllegalArgumentException.class,()->Districts.parse(List.of(header,civic,home.replace(",21,",",20,")),world,Map.of()));
   }
}
