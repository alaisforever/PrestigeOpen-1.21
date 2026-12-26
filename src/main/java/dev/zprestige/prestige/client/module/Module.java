package dev.zprestige.prestige.client.module;

import dev.zprestige.prestige.client.Prestige.Companion;
import dev.zprestige.prestige.client.managers.SettingManager;
import dev.zprestige.prestige.client.setting.Setting;
import dev.zprestige.prestige.client.setting.impl.BindSetting;
import dev.zprestige.prestige.client.setting.impl.BooleanSetting;
import dev.zprestige.prestige.client.util.MC;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.stream.Stream;
import net.minecraft.client.MinecraftClient;

public class Module extends SettingManager implements MC {
   private String name;
   private String description;
   private Category category;
   private ArrayList<Setting<?>> moduleSettings;
   private final BooleanSetting enabled;
   private final BindSetting keybind;

   public Module(String name, Category category, String description) {
      this.name = name;
      this.category = category;
      this.description = description;
      this.moduleSettings = new ArrayList<>();
      this.enabled = new BooleanSetting("Enabled", false);
      this.keybind = new BindSetting("Bind", -1).description("Keybind for " + this.name);
      this.moduleSettings.addAll(Arrays.asList(this.enabled, this.keybind));
   }

   public void onEnable() {
   }

   public void onDisable() {
   }

   public void toggle() {
      this.enabled.invokeValue(!this.isEnabled());
      if (this.isEnabled()) {
         Companion.getEventBus().registerListener(this);
         this.onEnable();
      } else {
         Companion.getEventBus().unregisterListener(this);
         this.onDisable();
      }
   }

   public void clear() {
      this.name = null;
      this.description = null;

      for (Setting<?> setting : Stream.concat(this.getSettings().stream(), this.settings.stream()).toList()) {
         setting.setName(null);
         setting.description(null);
         setting.invokeValue(null);
      }
   }

   public MinecraftClient getMc() {
      return MinecraftClient.getInstance();
   }

   public String getName() {
      return this.name;
   }

   public String getDescription() {
      return this.description;
   }

   public Category getCategory() {
      return this.category;
   }

   public ArrayList<Setting<?>> getSettings() {
      return this.settings;
   }

   public ArrayList<Setting<?>> getModuleSettings() {
      return this.moduleSettings;
   }

   public boolean isEnabled() {
      return (Boolean)this.enabled.getObject();
   }

   public BooleanSetting getEnabled() {
      return this.enabled;
   }

   public int getKey() {
      return (Integer)this.keybind.getObject();
   }

   public BindSetting getKeybind() {
      return this.keybind;
   }

   public String method224() {
      return "";
   }

   public float getStringWidthFull() {
      return Companion.getFontManager().getFontRenderer().getStringWidth(this.name + " " + this.method224())
         + (!this.method224().equals("") ? Companion.getFontManager().getFontRenderer().getStringWidth(" ") : 0.0F);
   }
}
