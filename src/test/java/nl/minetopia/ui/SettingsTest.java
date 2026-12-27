package nl.minetopia.ui;
import java.nio.file.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.PluginDescriptionFile;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class SettingsTest {
   @Test void configUpgradeAndManifest() throws Exception {
      var cfg=new YamlConfiguration();
      cfg.loadFromString("fitness:\n  start: 72.5\nscoreboard:\n  enabled: false\n");
      var defaults=new YamlConfiguration();
      try(var stream=getClass().getResourceAsStream("/config.yml")) {
         defaults.load(new java.io.InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8));
      }
      cfg.setDefaults(defaults);
      cfg.options().copyDefaults(true);
      var saved=new YamlConfiguration();
      saved.loadFromString(cfg.saveToString());
      assertEquals(72.5,saved.getDouble("fitness.start"));
      assertFalse(saved.getBoolean("scoreboard.enabled"));
      assertEquals(300,saved.getInt("hydration.cooldown-seconds"));
      assertEquals(10,saved.getInt("payments.radius"));
      assertEquals("SYSTEM",saved.getString("clock.timezone"));
      assertEquals("play.example.net",saved.getString("scoreboard.footer"));
      try(var stream=getClass().getResourceAsStream("/plugin.yml")) {
         var manifest=new PluginDescriptionFile(stream);
         assertEquals("1.9.1",manifest.getVersion());
         assertTrue(manifest.getCommands().containsKey("payment"));
         assertTrue(manifest.getCommands().containsKey("mthelp"));
         assertFalse(manifest.getCommands().get("mthelp").containsKey("permission"));
      }
   }
   @Test void settingsRejectBadInput() {
      assertThrows(IllegalArgumentException.class,()->StaffMenu.parse("hydration.drink-points",0.5,"NaN"));
      assertThrows(IllegalArgumentException.class,()->StaffMenu.parse("payments.radius",10,"3.5"));
      assertEquals(42L,StaffMenu.parse("payments.radius",10,"42"));
      assertEquals(0.25,StaffMenu.parse("chat.radius",0,"0.25"));
   }
}
