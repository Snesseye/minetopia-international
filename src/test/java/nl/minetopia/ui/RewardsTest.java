package nl.minetopia.ui;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import nl.minetopia.model.*;
import org.bukkit.ChatColor;
import org.junit.jupiter.api.Test;

class RewardsTest {
   @Test void independentChannelUnlocks(){
      var data=new Profile(UUID.randomUUID(),"Player",60);
      data.colors.add("chat:aqua");
      Rewards.choose(data,"chat","aqua");
      assertEquals(ChatColor.AQUA.toString(),Rewards.color(data,"chat","fallback"));
      assertThrows(IllegalArgumentException.class,()->Rewards.choose(data,"prefix","aqua"));
      assertThrows(IllegalArgumentException.class,()->Rewards.choose(data,"chat","bold"));
      Rewards.choose(data,"chat","reset");
      assertEquals("fallback",Rewards.color(data,"chat","fallback"));
      assertTrue(data.colors.contains("chat:aqua"));
   }
   @Test void noVitaminStackOrTimerRefresh(){
      for(int tier=1;tier<=5;tier++){
         var data=new Profile(UUID.randomUUID(),"Player",60);
         assertTrue(data.takeVitamin(tier,1000));
         assertEquals(60+tier*10,data.condition(250,1100));
         assertEquals(66,data.condition(66,1100));
         assertFalse(data.takeVitamin(5,900999));
         assertEquals(60,data.condition(250,901000));
         assertTrue(data.takeVitamin(3,901000));
      }
   }
   @Test void frontHubsStayFixedWhileSteering(){
      for(var m:Motor.Model.values())if(!m.aircraft()){
         for(int part:new int[]{1,3}){
            var straight=Cars.steeringPose(m,part,53,.3,1,.1,0);
            var turn=Cars.steeringPose(m,part,53,.3,1,.1,.4);
            assertEquals(straight.getTranslation(),turn.getTranslation());
            assertEquals(straight.getRightRotation(),turn.getRightRotation());
            assertNotEquals(straight.getLeftRotation(),turn.getLeftRotation());
         }
      }
   }
}
