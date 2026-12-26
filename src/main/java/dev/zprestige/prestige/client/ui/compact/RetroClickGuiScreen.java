package dev.zprestige.prestige.client.ui.compact;

import dev.zprestige.prestige.client.Prestige.Companion;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.module.impl.menu.ClickGui;
import dev.zprestige.prestige.client.protection.auth.ConfigStore;
import dev.zprestige.prestige.client.setting.Setting;
import dev.zprestige.prestige.client.setting.impl.BindSetting;
import dev.zprestige.prestige.client.setting.impl.BooleanSetting;
import dev.zprestige.prestige.client.setting.impl.ColorSetting;
import dev.zprestige.prestige.client.setting.impl.DragSetting;
import dev.zprestige.prestige.client.setting.impl.FloatSetting;
import dev.zprestige.prestige.client.setting.impl.IntSetting;
import dev.zprestige.prestige.client.setting.impl.ModeSetting;
import dev.zprestige.prestige.client.setting.impl.MultipleSetting;
import dev.zprestige.prestige.client.setting.impl.StringSetting;
import dev.zprestige.prestige.client.ui.compact.CompactGuiLayout.Bounds;
import dev.zprestige.prestige.client.util.impl.CombatModuleOrder;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.InputUtil.Type;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

public final class RetroClickGuiScreen extends Screen {
   private static final int HEADER = 13;
   private static final int ROW = 13;
   private static final int INK = -16777216;
   private static final int MUTED = -14408668;
   private static final int WHITE = -394500;
   private static final List<RetroClickGuiScreen.Panel> panels = new ArrayList<>();
   private static final Set<Module> expandedModules = new HashSet<>();
   private static final Set<Setting<?>> expandedSettings = new HashSet<>();
   private static int previousWidth;
   private static int previousHeight;
   private final StringSetting configName = new StringSetting("Name", "", "New config");
   private final StringSetting configDescription = new StringSetting("Description", "", "Optional description");
   private final StringSetting search = new StringSetting("Search", "", "Module or option");
   private final Set<String> expandedConfigs = new HashSet<>();
   private List<RetroClickGuiScreen.ConfigEntry> configs = new ArrayList<>();
   private long configsReadAt;
   private String confirmDelete;
   private String status = "";
   private BindSetting listening;
   private StringSetting editing;
   private boolean selectAll;
   private RetroClickGuiScreen.Panel draggingPanel;
   private double dragOffsetX;
   private double dragOffsetY;
   private RetroClickGuiScreen.Row draggingValue;
   private RetroClickGuiScreen.Panel draggingValuePanel;
   private boolean dragSecond;
   private String hoverText;

   public RetroClickGuiScreen() {
      super(Text.literal("Prestige - Retro"));
   }

   protected void init() {
      if (panels.isEmpty()) {
         for (Category category : Category.values()) {
            panels.add(new RetroClickGuiScreen.Panel(category));
         }

         ClickGui selector = ClickGuiController.module();
         if (selector != null) {
            expandedModules.add(selector);
         }
      }

      if (previousWidth != this.width || previousHeight != this.height) {
         Bounds[] layout = CompactGuiLayout.arrange(this.width, this.height, Category.values().length);

         for (RetroClickGuiScreen.Panel panel : panels) {
            Bounds bounds = layout[panel.category.ordinal()];
            panel.x = bounds.x();
            panel.y = bounds.y();
            panel.width = bounds.width();
            panel.maxHeight = bounds.maxHeight();
         }

         previousWidth = this.width;
         previousHeight = this.height;
      }

      this.refreshConfigs();
   }

   private void refreshConfigs() {
      this.configs = new ArrayList<>();

      for (String encoded : ConfigStore.list("Local").split(";")) {
         String[] parts = encoded.split(":", 4);
         if (parts.length >= 3) {
            this.configs.add(new RetroClickGuiScreen.ConfigEntry(parts[0], parts[1]));
         }
      }

      this.configsReadAt = System.currentTimeMillis();
   }

   private List<Module> modules(Category category) {
      List<Module> result = new ArrayList<>();
      String query = ((String)this.search.getObject()).toLowerCase(Locale.ROOT);

      for (Module module : Companion.getModuleManager().getModules()) {
         if (module.getCategory() == category
            && (
               category == Category.Menu
                  || query.isBlank()
                  || module.getName().toLowerCase(Locale.ROOT).contains(query)
                  || !module.getSettings().stream().noneMatch(setting -> setting.getName().toLowerCase(Locale.ROOT).contains(query))
            )) {
            result.add(module);
         }
      }

      if (category == Category.Combat) {
         result.sort(Comparator.comparingInt(module -> CombatModuleOrder.rank(module.getName())));
      }

      if (category == Category.Misc) {
         Module anchor = result.stream().filter(module -> module.getName().equals("Anchor Optimizer")).findFirst().orElse(null);
         if (anchor != null) {
            result.remove(anchor);
            int index = 0;

            for (int i = 0; i < result.size(); i++) {
               if (result.get(i).getName().equals("Crystal Optimizer")) {
                  index = i + 1;
               }
            }

            result.add(index, anchor);
         }
      }

      return result;
   }

   private RetroClickGuiScreen.Row action(String label, Runnable action) {
      return new RetroClickGuiScreen.Row(RetroClickGuiScreen.Kind.ACTION, null, null, 0, label, action, 13);
   }

   private void addModule(List<RetroClickGuiScreen.Row> rows, Module module, int available) {
      rows.add(new RetroClickGuiScreen.Row(RetroClickGuiScreen.Kind.MODULE, module, null, 0, module.getName(), null, 13));
      if (expandedModules.contains(module)) {
         this.addSetting(rows, module.getKeybind(), available);

         for (Setting<?> setting : module.getSettings()) {
            if (setting.visible()) {
               this.addSetting(rows, setting, available);
            }
         }
      }
   }

   private boolean slider(Setting<?> setting) {
      return setting instanceof IntSetting || setting instanceof FloatSetting || setting instanceof DragSetting;
   }

   private String number(float value) {
      return value == Math.round(value) ? Integer.toString(Math.round(value)) : String.format(Locale.ROOT, "%.1f", value);
   }

   private String value(Setting<?> setting) {
      if (setting instanceof DragSetting range) {
         return this.number(range.getFirst()) + " - " + this.number(range.getSecond());
      } else if (setting instanceof BindSetting bind) {
         if (this.listening == bind) {
            return "Press key...";
         }

         if ((Integer)bind.getObject() == -1) {
            return "Unbound";
         }

         String name = switch (bind.getObject()) {
            case 9997 -> "MMB";
            case 9998 -> "RMB";
            case 9999 -> "LMB";
            default -> Type.KEYSYM.createFromCode((Integer)bind.getObject()).getLocalizedText().getString();
         };
         return name + (bind.isListening() ? " (Hold)" : "");
      } else if (setting instanceof ColorSetting color) {
         Color c = (Color)color.getObject();
         return String.format("#%02X%02X%02X%02X", c.getRed(), c.getGreen(), c.getBlue(), c.getAlpha());
      } else {
         return setting instanceof FloatSetting number ? this.number((Float)number.getObject()) : String.valueOf(setting.getObject());
      }
   }

   private void addSetting(List<RetroClickGuiScreen.Row> rows, Setting<?> setting, int available) {
      int rowHeight = 13;
      if (this.slider(setting)) {
         rowHeight = this.textRenderer.getWidth(setting.getName()) + this.textRenderer.getWidth(this.value(setting)) + 10 > available ? 32 : 22;
      } else if (setting instanceof StringSetting) {
         rowHeight = 26;
      } else if (setting instanceof ModeSetting || setting instanceof BindSetting) {
         rowHeight = this.textRenderer.getWidth(setting.getName()) + this.textRenderer.getWidth(this.value(setting)) + 12 > available ? 26 : 13;
      }

      rows.add(new RetroClickGuiScreen.Row(RetroClickGuiScreen.Kind.SETTING, null, setting, 0, setting.getName(), null, rowHeight));
      if (expandedSettings.contains(setting)) {
         if (setting instanceof ModeSetting mode) {
            String[] choices = mode.getValues();

            for (int i = 0; i < choices.length; i++) {
               rows.add(new RetroClickGuiScreen.Row(RetroClickGuiScreen.Kind.CHOICE, null, setting, i, choices[i], null, 13));
            }
         } else if (setting instanceof MultipleSetting multi) {
            for (int i = 0; i < multi.getOptions().length; i++) {
               rows.add(new RetroClickGuiScreen.Row(RetroClickGuiScreen.Kind.MULTI_OPTION, null, setting, i, multi.getOptions()[i], null, 13));
            }
         } else if (setting instanceof ColorSetting) {
            String[] channels = new String[]{"Hue", "Saturation", "Brightness", "Opacity"};

            for (int i = 0; i < 4; i++) {
               rows.add(new RetroClickGuiScreen.Row(RetroClickGuiScreen.Kind.COLOR_CHANNEL, null, setting, i, channels[i], null, 22));
            }
         }
      }
   }

   private void buildRows(RetroClickGuiScreen.Panel panel) {
      List<RetroClickGuiScreen.Row> rows = new ArrayList<>();
      int available = panel.width - 12;
      if (panel.category == Category.Menu) {
         this.addSetting(rows, this.search, available);

         for (Module module : this.modules(Category.Menu)) {
            this.addModule(rows, module, available);
         }

         for (Setting<?> setting : Companion.getModuleManager().getMenu().getSettings()) {
            if (setting.visible()) {
               this.addSetting(rows, setting, available);
            }
         }
      } else if (panel.category == Category.Configs) {
         this.addSetting(rows, this.configName, available);
         this.addSetting(rows, this.configDescription, available);
         rows.add(this.action("Save current config", () -> {
            String name = ((String)this.configName.getObject()).trim();
            if (name.isEmpty()) {
               this.status = "Enter a config name";
            } else {
               this.status = ConfigStore.create(name, (String)this.configDescription.getObject(), Companion.getConfigManager().getSettings(), 0);
               this.refreshConfigs();
            }
         }));
         rows.add(this.action("Refresh", this::refreshConfigs));

         for (RetroClickGuiScreen.ConfigEntry config : this.configs) {
            rows.add(this.action((this.expandedConfigs.contains(config.name()) ? "- " : "+ ") + config.name(), () -> {
               if (!this.expandedConfigs.add(config.name())) {
                  this.expandedConfigs.remove(config.name());
               }
            }));
            if (this.expandedConfigs.contains(config.name())) {
               rows.add(this.action("  Load", () -> {
                  String data = ConfigStore.data(config.name());
                  if (!data.equals("Invalid config.") && !data.startsWith("Internal error")) {
                     Companion.getConfigManager().load(data);
                     this.status = "Loaded " + config.name();
                  } else {
                     this.status = data;
                  }
               }));
               if (config.name().equals(this.confirmDelete)) {
                  rows.add(this.action("  Confirm delete", () -> {
                     this.status = ConfigStore.delete(config.name());
                     this.confirmDelete = null;
                     this.refreshConfigs();
                  }));
                  rows.add(this.action("  Cancel", () -> this.confirmDelete = null));
               } else {
                  rows.add(this.action("  Delete...", () -> this.confirmDelete = config.name()));
               }
            }
         }
      } else {
         for (Module module : this.modules(panel.category)) {
            this.addModule(rows, module, available);
         }
      }

      panel.rows = rows;
      panel.contentHeight = rows.stream().mapToInt(rowx -> rowx.height).sum() + 4;
      panel.bodyHeight = Math.min(panel.contentHeight, Math.max(20, Math.min(panel.maxHeight - 13, this.height - panel.y - 13 - 20)));
      panel.scroll = MathHelper.clamp(panel.scroll, 0, Math.max(0, panel.contentHeight - panel.bodyHeight));
      int y = panel.y + 13 + 2 - panel.scroll;

      for (RetroClickGuiScreen.Row row : rows) {
         row.y = y;
         y += row.height;
      }
   }

   private boolean rowHovered(RetroClickGuiScreen.Panel panel, RetroClickGuiScreen.Row row, int mx, int my) {
      return mx >= panel.x + 2
         && mx < panel.x + panel.width - 3
         && my >= row.y
         && my < row.y + row.height
         && my >= panel.y + 13
         && my < panel.y + 13 + panel.bodyHeight;
   }

   private void text(DrawContext context, String label, int x, int y, int maxWidth, int color) {
      context.drawText(this.textRenderer, this.textRenderer.trimToWidth(label, Math.max(0, maxWidth)), x, y, color, false);
   }

   private void box(DrawContext context, int x, int y, boolean checked) {
      context.fill(x, y, x + 7, y + 7, -9999241);
      context.fill(x + 1, y + 1, x + 6, y + 6, -1644306);
      if (checked) {
         context.fill(x + 2, y + 3, x + 4, y + 5, -14273467);
         context.fill(x + 4, y + 1, x + 6, y + 4, -14273467);
      }
   }

   public void render(DrawContext context, int mouseX, int mouseY, float delta) {
      if (Companion.getSelfDestructed()) {
         this.close();
      } else {
         if (System.currentTimeMillis() - this.configsReadAt > 2000L) {
            this.refreshConfigs();
         }

         this.hoverText = null;

         for (RetroClickGuiScreen.Panel panel : panels) {
            this.buildRows(panel);
            int bottom = panel.y + 13 + (panel.collapsed ? 0 : panel.bodyHeight);
            context.fill(panel.x + panel.width, panel.y + 2, panel.x + panel.width + 2, bottom + 2, 369098752);
            context.fill(panel.x + 2, bottom, panel.x + panel.width, bottom + 2, 369098752);
            context.fill(panel.x, panel.y, panel.x + panel.width, panel.y + 13, -16250872);
            context.fill(panel.x + 1, panel.y + 1, panel.x + panel.width - 1, panel.y + 13, -15658735);
            this.text(context, panel.category.name(), panel.x + 4, panel.y + 3, panel.width - 22, -394500);
            context.fill(panel.x + panel.width - 13, panel.y + 2, panel.x + panel.width - 2, panel.y + 11, -1162679);
            this.text(context, panel.collapsed ? "+" : "-", panel.x + panel.width - 11, panel.y + 2, 8, -394500);
            if (!panel.collapsed) {
               context.fill(panel.x, panel.y + 13, panel.x + 1, bottom, 855638016);
               context.fill(panel.x + panel.width - 1, panel.y + 13, panel.x + panel.width, bottom, 855638016);
               context.fill(panel.x, bottom - 1, panel.x + panel.width, bottom, 855638016);
               context.fill(panel.x + 1, panel.y + 13, panel.x + panel.width - 1, bottom - 1, 285212671);
               context.fill(panel.x + 1, panel.y + 13, panel.x + panel.width - 1, panel.y + 13 + 1, 553648127);
               context.enableScissor(panel.x + 1, panel.y + 13, panel.x + panel.width - 1, bottom - 1);

               for (RetroClickGuiScreen.Row row : panel.rows) {
                  if (row.y + row.height >= panel.y + 13 && row.y < bottom) {
                     boolean hover = this.rowHovered(panel, row, mouseX, mouseY);
                     if (hover) {
                        context.fill(panel.x + 2, row.y, panel.x + panel.width - 3, row.y + row.height, 1358954495);
                        this.hoverText = row.setting != null
                           ? row.setting.getName() + ": " + Objects.toString(row.setting.getDescription(), "")
                           : (row.module != null ? row.module.getDescription() : row.label);
                     }

                     this.drawRow(context, panel, row);
                  }
               }

               context.disableScissor();
               if (panel.contentHeight > panel.bodyHeight) {
                  int track = panel.bodyHeight - 4;
                  int thumb = Math.max(8, track * panel.bodyHeight / panel.contentHeight);
                  int offset = (track - thumb) * panel.scroll / Math.max(1, panel.contentHeight - panel.bodyHeight);
                  context.fill(panel.x + panel.width - 3, panel.y + 13 + 2, panel.x + panel.width - 2, bottom - 2, 1715948631);
                  context.fill(panel.x + panel.width - 3, panel.y + 13 + 2 + offset, panel.x + panel.width - 2, panel.y + 13 + 2 + offset + thumb, -11115654);
               }
            }
         }

         boolean mouseDescriptions = ((String)Companion.getModuleManager().getMenu().getMode().getObject()).equals("Mouse");
         String footer = !this.status.isEmpty()
            ? this.status
            : (
               !mouseDescriptions && this.hoverText != null && !this.hoverText.isBlank()
                  ? this.hoverText
                  : "Left: toggle  |  Right: options  |  Drag: move  |  Wheel: scroll"
            );
         int footerWidth = Math.min(this.width - 12, this.textRenderer.getWidth(footer) + 8);
         context.fill(5, this.height - 17, 5 + footerWidth, this.height - 3, -572267029);
         this.text(context, footer, 9, this.height - 14, footerWidth - 8, -16777216);
         if (mouseDescriptions && this.hoverText != null && !this.hoverText.isBlank()) {
            int tooltipWidth = Math.min(Math.min(360, this.width - 12), this.textRenderer.getWidth(this.hoverText) + 8);
            int x = MathHelper.clamp(mouseX + 10, 4, Math.max(4, this.width - tooltipWidth - 4));
            int y = MathHelper.clamp(mouseY + 12, 4, Math.max(4, this.height - 34));
            context.fill(x, y, x + tooltipWidth, y + 15, -13288891);
            context.fill(x + 1, y + 1, x + tooltipWidth - 1, y + 14, -1512720);
            this.text(context, this.hoverText, x + 4, y + 3, tooltipWidth - 8, -16777216);
         }

         super.render(context, mouseX, mouseY, delta);
      }
   }

   private void drawRow(DrawContext context, RetroClickGuiScreen.Panel panel, RetroClickGuiScreen.Row row) {
      int x = panel.x + 7;
      int y = row.y + 3;
      int available = panel.width - 14;
      if (row.kind == RetroClickGuiScreen.Kind.MODULE) {
         boolean enabled = row.module.isEnabled();
         if (enabled) {
            context.fill(panel.x + 2, row.y + 2, panel.x + 4, row.y + row.height - 2, -11141291);
         }

         context.drawText(
            this.textRenderer, this.textRenderer.trimToWidth(row.label, panel.width - 20), panel.x + 7, y, enabled ? -11141291 : -14408668, enabled
         );
         this.text(context, expandedModules.contains(row.module) ? "-" : "+", panel.x + panel.width - 11, y, 7, -16777216);
      } else if (row.kind == RetroClickGuiScreen.Kind.ACTION) {
         this.text(context, row.label, x, y, available, -16777216);
      } else if (row.kind == RetroClickGuiScreen.Kind.CHOICE) {
         boolean selected = ((String)((ModeSetting)row.setting).getObject()).equals(row.label);
         this.text(context, (selected ? "* " : "  ") + row.label, x + 3, y, available - 3, selected ? -16777216 : -14408668);
      } else if (row.kind == RetroClickGuiScreen.Kind.MULTI_OPTION) {
         boolean selected = ((MultipleSetting)row.setting).getValue(row.label);
         this.box(context, x + 3, y, selected);
         this.text(context, row.label, x + 14, y, available - 14, selected ? -16777216 : -14408668);
      } else if (row.kind == RetroClickGuiScreen.Kind.COLOR_CHANNEL) {
         float v = this.channel((ColorSetting)row.setting, row.index);
         this.text(context, row.label, x, y, available - 28, -16777216);
         this.text(context, Integer.toString(Math.round(v * 100.0F)), panel.x + panel.width - 28, y, 22, -14408668);
         this.drawTrack(context, panel, row, v, v, false);
      } else {
         Setting<?> setting = row.setting;
         if (setting instanceof BooleanSetting toggle) {
            this.text(context, setting.getName(), x, y, available - 12, toggle.getObject() ? -16777216 : -14408668);
            this.box(context, panel.x + panel.width - 15, y, (Boolean)toggle.getObject());
         } else if (setting instanceof MultipleSetting) {
            this.text(context, setting.getName(), x, y, available - 10, -16777216);
            this.text(context, expandedSettings.contains(setting) ? "-" : "+", panel.x + panel.width - 11, y, 7, -16777216);
         } else if (this.slider(setting)) {
            String number = this.value(setting);
            this.text(
               context, setting.getName(), x, y, row.height > 22 ? available : Math.max(10, available - this.textRenderer.getWidth(number) - 5), -16777216
            );
            this.text(context, number, panel.x + panel.width - 7 - this.textRenderer.getWidth(number), row.height > 22 ? y + 10 : y, available, -14408668);
            float min;
            float max;
            float first;
            float second;
            if (setting instanceof DragSetting range) {
               min = range.getMin();
               max = range.getMax();
               first = range.getFirst();
               second = range.getSecond();
            } else if (setting instanceof IntSetting integer) {
               min = integer.getMin();
               max = integer.getMax();
               first = second = ((Integer)integer.getObject()).intValue();
            } else {
               FloatSetting decimal = (FloatSetting)setting;
               min = decimal.getMin();
               max = decimal.getMax();
               first = second = (Float)decimal.getObject();
            }

            float span = Math.max(1.0E-4F, max - min);
            this.drawTrack(context, panel, row, (first - min) / span, (second - min) / span, setting instanceof DragSetting);
         } else if (setting instanceof ColorSetting color) {
            this.text(context, setting.getName(), x, y, available - 20, -16777216);
            context.fill(panel.x + panel.width - 20, y - 1, panel.x + panel.width - 6, y + 8, -12564911);
            context.fill(panel.x + panel.width - 19, y, panel.x + panel.width - 7, y + 7, ((Color)color.getObject()).getRGB());
         } else if (setting instanceof StringSetting string) {
            this.text(context, string.getName(), x, y, available, -14408668);
            context.fill(x - 1, y + 10, panel.x + panel.width - 5, y + 21, -973933578);
            String content = (String)string.getObject() + (this.editing == string && System.currentTimeMillis() % 1000L < 500L ? "_" : "");
            if (content.isEmpty()) {
               content = string.getValue();
            }

            this.text(context, content, x + 1, y + 11, available - 3, -16777216);
         } else {
            String current = this.value(setting);
            boolean two = row.height > 13;
            this.text(context, setting.getName() + ":", x, y, two ? available : Math.max(10, available - this.textRenderer.getWidth(current) - 7), -16777216);
            this.text(context, current, panel.x + panel.width - 8 - this.textRenderer.getWidth(current), two ? y + 12 : y, available - 2, -14408668);
         }
      }
   }

   private void drawTrack(DrawContext context, RetroClickGuiScreen.Panel panel, RetroClickGuiScreen.Row row, float first, float second, boolean range) {
      int left = panel.x + 8;
      int right = panel.x + panel.width - 9;
      int y = row.y + row.height - 5;
      first = MathHelper.clamp(first, 0.0F, 1.0F);
      second = MathHelper.clamp(second, 0.0F, 1.0F);
      int a = left + Math.round((right - left) * first);
      int b = left + Math.round((right - left) * second);
      context.fill(left, y, right + 1, y + 2, -9145228);
      context.fill(range ? Math.min(a, b) : left, y, Math.max(a, b) + 1, y + 2, -13355980);
      if (range) {
         context.fill(a - 2, y - 2, a + 3, y + 4, -15329770);
      }

      context.fill(b - 2, y - 2, b + 3, y + 4, -15329770);
   }

   private float channel(ColorSetting setting, int index) {
      Color c = (Color)setting.getObject();
      float[] hsv = Color.RGBtoHSB(c.getRed(), c.getGreen(), c.getBlue(), null);
      return index == 3 ? c.getAlpha() / 255.0F : hsv[index];
   }

   private void updateSlider(RetroClickGuiScreen.Panel panel, RetroClickGuiScreen.Row row, double mx) {
      float fraction = (float)MathHelper.clamp((mx - panel.x - 8.0) / Math.max(1, panel.width - 17), 0.0, 1.0);
      Setting<?> setting = row.setting;
      if (row.kind == RetroClickGuiScreen.Kind.COLOR_CHANNEL) {
         ColorSetting color = (ColorSetting)setting;
         Color c = (Color)color.getObject();
         float[] hsv = Color.RGBtoHSB(c.getRed(), c.getGreen(), c.getBlue(), null);
         int alpha = c.getAlpha();
         if (row.index == 3) {
            alpha = Math.round(fraction * 255.0F);
         } else {
            hsv[row.index] = fraction;
         }

         Color rgb = Color.getHSBColor(hsv[0], hsv[1], hsv[2]);
         color.invokeValue(new Color(rgb.getRed(), rgb.getGreen(), rgb.getBlue(), alpha));
      } else if (setting instanceof IntSetting integer) {
         integer.invokeValue(Math.round(integer.getMin() + (integer.getMax() - integer.getMin()) * fraction));
      } else if (setting instanceof FloatSetting decimal) {
         decimal.invokeValue(Math.round((decimal.getMin() + (decimal.getMax() - decimal.getMin()) * fraction) * 10.0F) / 10.0F);
      } else if (setting instanceof DragSetting range) {
         float number = Math.round((range.getMin() + (range.getMax() - range.getMin()) * fraction) * 10.0F) / 10.0F;
         if (this.dragSecond) {
            range.setSecond(number);
            if (range.getFirst() > number) {
               range.setFirst(number);
            }
         } else {
            range.setFirst(number);
            if (range.getSecond() < number) {
               range.setSecond(number);
            }
         }
      }
   }

   private void expand(Setting<?> setting) {
      if (!expandedSettings.add(setting)) {
         expandedSettings.remove(setting);
      }
   }

   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (this.listening != null) {
         if (button <= 2) {
            this.listening.invokeValue(9999 - button);
            if (button == 2) {
               this.listening.setListening(false);
            }
         }

         this.listening = null;
         return true;
      } else {
         this.editing = null;

         for (int i = panels.size() - 1; i >= 0; i--) {
            RetroClickGuiScreen.Panel panel = panels.get(i);
            if (panel.contains(mouseX, mouseY)) {
               panels.remove(i);
               panels.add(panel);
               if (mouseY < panel.y + 13) {
                  if (mouseX >= panel.x + panel.width - 15 || button == 1) {
                     panel.collapsed = !panel.collapsed;
                  } else if (button == 0) {
                     this.draggingPanel = panel;
                     this.dragOffsetX = mouseX - panel.x;
                     this.dragOffsetY = mouseY - panel.y;
                  }

                  return true;
               }

               for (RetroClickGuiScreen.Row row : panel.rows) {
                  if (this.rowHovered(panel, row, (int)mouseX, (int)mouseY)) {
                     if (row.kind == RetroClickGuiScreen.Kind.MODULE) {
                        if (button == 1) {
                           if (!expandedModules.add(row.module)) {
                              expandedModules.remove(row.module);
                           }
                        } else if (button == 0) {
                           row.module.toggle();
                        }
                     } else if (row.kind == RetroClickGuiScreen.Kind.ACTION && button == 0) {
                        row.action.run();
                     } else if (row.kind == RetroClickGuiScreen.Kind.CHOICE && button == 0) {
                        ((ModeSetting)row.setting).invokeValue(row.label);
                        expandedSettings.remove(row.setting);
                     } else if (row.kind == RetroClickGuiScreen.Kind.MULTI_OPTION && button == 0) {
                        MultipleSetting multi = (MultipleSetting)row.setting;
                        multi.invokeValue(row.label, !multi.getValue(row.label));
                     } else if (row.kind != RetroClickGuiScreen.Kind.COLOR_CHANNEL && !this.slider(row.setting)) {
                        if (row.setting instanceof BooleanSetting toggle && button == 0) {
                           toggle.invokeValue(!(Boolean)toggle.getObject());
                        } else if (row.setting instanceof ModeSetting mode) {
                           if (button == 1) {
                              this.expand(mode);
                           } else if (button == 0) {
                              String[] choices = mode.getValues();
                              int index = Arrays.asList(choices).indexOf(mode.getObject());
                              mode.invokeValue(choices[(index + 1) % choices.length]);
                           }
                        } else if (row.setting instanceof BindSetting bind) {
                           if (button == 0) {
                              this.listening = bind;
                           } else if (button == 1 && (Integer)bind.getObject() != 9997) {
                              bind.setListening(!bind.isListening());
                           }
                        } else if (row.setting instanceof StringSetting string && button == 0) {
                           this.editing = string;
                           this.selectAll = true;
                        } else if (row.setting instanceof ColorSetting || row.setting instanceof MultipleSetting) {
                           this.expand(row.setting);
                        }
                     } else if (button == 0 || button == 1) {
                        this.draggingValue = row;
                        this.draggingValuePanel = panel;
                        this.dragSecond = button == 1;
                        if (row.setting instanceof DragSetting range && button == 0) {
                           double fraction = (mouseX - panel.x - 8.0) / Math.max(1, panel.width - 17);
                           double first = (range.getFirst() - range.getMin()) / Math.max(1.0E-4F, range.getMax() - range.getMin());
                           double second = (range.getSecond() - range.getMin()) / Math.max(1.0E-4F, range.getMax() - range.getMin());
                           this.dragSecond = Math.abs(fraction - second) < Math.abs(fraction - first);
                        }

                        this.updateSlider(panel, row, mouseX);
                     }

                     return true;
                  }
               }

               return true;
            }
         }

         return super.mouseClicked(mouseX, mouseY, button);
      }
   }

   public boolean mouseReleased(double mouseX, double mouseY, int button) {
      this.draggingPanel = null;
      this.draggingValue = null;
      this.draggingValuePanel = null;
      return true;
   }

   public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
      if (this.draggingPanel != null) {
         this.draggingPanel.x = MathHelper.clamp((int)(mouseX - this.dragOffsetX), 0, Math.max(0, this.width - this.draggingPanel.width));
         this.draggingPanel.y = MathHelper.clamp((int)(mouseY - this.dragOffsetY), 0, Math.max(0, this.height - 13 - 22));
         return true;
      } else if (this.draggingValue != null) {
         this.updateSlider(this.draggingValuePanel, this.draggingValue, mouseX);
         return true;
      } else {
         return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      for (int i = panels.size() - 1; i >= 0; i--) {
         RetroClickGuiScreen.Panel panel = panels.get(i);
         if (!panel.collapsed && panel.contains(mouseX, mouseY)) {
            panel.scroll = MathHelper.clamp(panel.scroll - (int)Math.round(verticalAmount * 26.0), 0, Math.max(0, panel.contentHeight - panel.bodyHeight));
            return true;
         }
      }

      return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
   }

   public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
      if (this.listening == null) {
         if (this.editing != null) {
            if (keyCode == 256 || keyCode == 257) {
               this.editing = null;
               return true;
            } else if (keyCode == 65 && (modifiers & 2) != 0) {
               this.selectAll = true;
               return true;
            } else if (keyCode == 259) {
               String value = (String)this.editing.getObject();
               this.editing.invokeValue(this.selectAll ? "" : (value.isEmpty() ? value : value.substring(0, value.offsetByCodePoints(value.length(), -1))));
               this.selectAll = false;
               return true;
            } else {
               return true;
            }
         } else if (keyCode == (Integer)Companion.getModuleManager().getMenu().getBind().getObject()) {
            this.close();
            return true;
         } else {
            return super.keyPressed(keyCode, scanCode, modifiers);
         }
      } else {
         this.listening.invokeValue(keyCode != 256 && keyCode != 261 && keyCode != 259 ? keyCode : -1);
         this.listening = null;
         return true;
      }
   }

   public boolean charTyped(char chr, int modifiers) {
      if (this.editing != null && chr >= ' ' && chr != 127 && chr != 167) {
         String current = this.selectAll ? "" : (String)this.editing.getObject();
         if (current.length() < 128) {
            this.editing.invokeValue(current + chr);
         }

         this.selectAll = false;
         return true;
      } else {
         return super.charTyped(chr, modifiers);
      }
   }

   public boolean shouldPause() {
      return false;
   }

   public void resize(MinecraftClient client, int width, int height) {
      client.getWindow().setScaleFactor(2.0);
      super.resize(client, client.getWindow().getScaledWidth(), client.getWindow().getScaledHeight());
   }

   public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
   }

   public void close() {
      if (!Companion.getSelfDestructed()) {
         ConfigStore.saveAutoSave(Companion.getConfigManager().getSettings());
      }

      this.draggingPanel = null;
      this.draggingValue = null;
      this.listening = null;
      this.editing = null;
      super.close();
      ClickGuiController.restoreScale();
   }

   private record ConfigEntry(String name, String description) {
   }

   private enum Kind {
      MODULE,
      SETTING,
      CHOICE,
      MULTI_OPTION,
      COLOR_CHANNEL,
      ACTION;
   }

   private static final class Panel {
      final Category category;
      int x;
      int y;
      int width;
      int maxHeight;
      int bodyHeight;
      int contentHeight;
      int scroll;
      boolean collapsed;
      List<RetroClickGuiScreen.Row> rows = new ArrayList<>();

      Panel(Category category) {
         this.category = category;
      }

      boolean contains(double mx, double my) {
         return mx >= this.x && mx < this.x + this.width && my >= this.y && my < this.y + 13 + (this.collapsed ? 0 : this.bodyHeight);
      }
   }

   private static final class Row {
      final RetroClickGuiScreen.Kind kind;
      final Module module;
      final Setting<?> setting;
      final int index;
      final String label;
      final Runnable action;
      final int height;
      int y;

      Row(RetroClickGuiScreen.Kind kind, Module module, Setting<?> setting, int index, String label, Runnable action, int height) {
         this.kind = kind;
         this.module = module;
         this.setting = setting;
         this.index = index;
         this.label = label;
         this.action = action;
         this.height = height;
      }
   }
}
