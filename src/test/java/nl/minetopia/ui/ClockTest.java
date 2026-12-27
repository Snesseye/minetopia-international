package nl.minetopia.ui;
import java.time.*;
import org.bukkit.ChatColor;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ClockTest {
   @Test void timezoneAndCalendarYear() {
      var now=Instant.parse("2025-12-31T23:07:00Z").atZone(CityClock.zone("Europe/Amsterdam"));
      String bar=CityClock.display(now,"&6");
      assertEquals("Date: 01-01-2026     Time: 00:07",ChatColor.stripColor(bar));
      assertEquals(Style.color("&6Date: &f01-01-2026     &6Time: &f00:07"),bar);
      assertEquals(ZoneId.systemDefault(),CityClock.zone("SYSTEM"));
      assertThrows(IllegalArgumentException.class,()-> CityClock.zone("Nonsense"));
   }
   @Test void freshWorldBeforeDawn(){
      assertEquals(23172,CityClock.nearest(0,0,23172));
      assertEquals(23172,CityClock.nearest(24003,3,23172));
      assertEquals(24002,CityClock.nearest(23999,23999,2));
   }
   @Test void daylight() {
      assertEquals(0,CityClock.ticks(LocalTime.of(6,0)));
      assertEquals(6000,CityClock.ticks(LocalTime.NOON));
      assertEquals(12000,CityClock.ticks(LocalTime.of(18,0)));
      assertEquals(18000,CityClock.ticks(LocalTime.MIDNIGHT));
   }
}
