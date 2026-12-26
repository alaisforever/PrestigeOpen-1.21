package dev.zprestige.prestige.client.ui;

import dev.zprestige.prestige.client.Prestige.Companion;
import dev.zprestige.prestige.client.handler.impl.KeybindHanlder;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.protection.auth.ConfigStore;
import dev.zprestige.prestige.client.ui.drawables.Drawable;
import dev.zprestige.prestige.client.ui.drawables.gui.screens.DrawableScreen;
import dev.zprestige.prestige.client.ui.drawables.gui.tab.TabCategory;
import dev.zprestige.prestige.client.ui.drawables.gui.tab.TabConfig;
import dev.zprestige.prestige.client.ui.drawables.gui.tab.TabItem;
import dev.zprestige.prestige.client.ui.drawables.gui.tab.TabSocial;
import dev.zprestige.prestige.client.ui.font.FontRenderer;
import dev.zprestige.prestige.client.util.MC;
import dev.zprestige.prestige.client.util.impl.MathUtil;
import dev.zprestige.prestige.client.util.impl.RenderHelper;
import dev.zprestige.prestige.client.util.impl.RenderUtil;
import java.awt.Color;
import java.util.ArrayList;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.lwjgl.opengl.GL11;

public class Interface extends DrawableScreen implements MC {
   public ArrayList<Drawable> tabs = new ArrayList<>();
   public Identifier socialImage = Identifier.of("prestige", "icons/other/social.png");
   public Identifier searchImage = Identifier.of("prestige", "icons/search.png");
   public TabSocial field842;
   public static String search = "";
   public boolean notLoaded = true;
   public boolean isSocial;
   public boolean inSearch;
   public static long time;
   public static long deltaTime;
   public long animation;
   public boolean setPos;
   public static Drawable drawable;
   public float scroll;
   public float y;
   public float idk;

   public Interface() {
      this.field842 = new TabSocial(0.0F, 0.0F, 150.0F, 200.0F);
   }

   public MinecraftClient getMc() {
      return MinecraftClient.getInstance();
   }

   public void render(DrawContext context, int mouseX, int mouseY, float delta) {
      float f2 = this.getMc().getWindow().getScaledWidth() / 2.0F - Category.values().length * 65.0F + 5.0F;
      if (this.notLoaded) {
         for (Category category : Category.values()) {
            switch (category) {
               case Menu:
                  this.tabs.add(new TabItem(category, f2, 5.0F, 120.0F, 20.0F));
                  break;
               case Configs:
                  this.tabs.add(new TabConfig(category, f2, 5.0F, 120.0F, 20.0F));
                  break;
               default:
                  this.tabs.add(new TabCategory(category, f2, 5.0F, 120.0F, 20.0F));
            }

            f2 += 130.0F;
         }

         this.notLoaded = false;
      }

      if (this.setPos) {
         f2 = this.getMc().getWindow().getScaledWidth() / 2.0F - Category.values().length * 65.0F + 5.0F;

         for (Drawable drawable : this.tabs) {
            drawable.setX(f2);
            drawable.setY(5.0F);
            drawable.setWidth(120.0F);
            f2 += 130.0F;
         }

         this.setPos = false;
      }

      Companion.getFontManager().setMatrixStack(context.getMatrices());
      FontRenderer font = Companion.getFontManager().getFontRenderer();
      RenderHelper.setMatrixStack(context.getMatrices());
      deltaTime = System.currentTimeMillis() - time;
      time = System.currentTimeMillis();
      if (!((float)getDeltaTime() * 0.005F > 1.0F)) {
         this.idk = MathUtil.interpolate(this.idk, 1.0F, (float)getDeltaTime() * 0.005F);
         this.y = MathUtil.interpolate(this.y, this.scroll, (float)getDeltaTime() * 0.005F * 2.0F);
         RenderUtil.renderRoundedRect(
            this.width / 2.0F - 100.0F, this.height - 30.0F, this.width / 2.0F + 100.0F, this.height - 10.0F, RenderUtil.getColor(0, this.idk), 7.0F
         );
         RenderUtil.renderRoundedRectOutline(
            this.width / 2.0F - 100.0F, this.height - 30.0F, this.width / 2.0F + 100.0F, this.height - 10.0F, RenderUtil.getColor(-3, this.idk), 7.0F
         );
         Color themeColor = (Color)Companion.getModuleManager().getMenu().getColor().getObject();
         RenderUtil.renderColoredRoundedRect(
            this.width / 2.0F + 80.0F,
            this.height - 27.5F,
            this.width / 2.0F + 95.0F,
            this.height - 12.5F,
            4.0F,
            RenderUtil.getColor(themeColor, this.idk),
            RenderUtil.getColor(themeColor.darker(), this.idk),
            RenderUtil.getColor(themeColor.darker(), this.idk),
            RenderUtil.getColor(themeColor.darker().darker(), this.idk)
         );
         RenderUtil.renderTexturedRect(
            this.width / 2.0F + 82.5F, this.height - 25.0F, 10.0F, 10.0F, this.searchImage, RenderUtil.getColor(Color.WHITE, this.idk)
         );
         RenderUtil.setScissorRegion(this.width / 2.0F - 100.0F, this.height - 30.0F, this.width / 2.0F + 77.5F, this.height - 10.0F);
         String string;
         if (search.isEmpty()) {
            string = "Search";
         } else {
            string = search;
         }

         float f9 = 0.9F;
         MatrixStack matrixStack = RenderHelper.getMatrixStack();
         matrixStack.push();
         matrixStack.scale(f9, f9, f9);
         font.drawString(
            string + (this.inSearch ? this.typingIcon() : ""),
            (this.width / 2.0F - 90.0F) / f9,
            (this.height - 27.6F) / f9,
            RenderUtil.getColor(search.isEmpty() ? 0.6F : 1.0F, this.idk)
         );
         matrixStack.pop();
         GL11.glDisable(3089);
         this.renderSocialsButton();
         if (this.isSocial) {
            this.field842.setX(this.width / 2 + 130);
            this.field842.setY(this.height - 235);
            this.field842.render(mouseX, mouseY, delta, 1.0F);
         }

         Interface.drawable = null;

         for (Drawable drawable : this.tabs) {
            drawable.setY(drawable.getY() + this.y);
            drawable.render(mouseX, mouseY, delta, this.idk);
            drawable.setY(drawable.getY() - this.y);
         }

         if (Interface.drawable != null && Interface.drawable.getText() != null) {
            if (((String)Companion.getModuleManager().getMenu().getMode().getObject()).equals("Mouse")) {
               font.drawString(Interface.drawable.getText(), mouseX + 5.0F, mouseY + 5.0F, RenderUtil.getColor(230, this.idk));
            } else {
               font.drawString(
                  Interface.drawable.getText(),
                  this.width / 2.0F - font.getStringWidth(Interface.drawable.getText()) / 2.0F,
                  this.height - 45.1F,
                  RenderUtil.getColor(230, this.idk)
               );
            }
         }
      }
   }

   void renderSocialsButton() {
      RenderUtil.renderRoundedRect(this.width / 2 + 105, this.height - 30, this.width / 2 + 125.0F, this.height - 10, RenderUtil.getColor(0, this.idk), 7.0F);
      RenderUtil.renderRoundedRectOutline(
         this.width / 2 + 105, this.height - 30, this.width / 2 + 125.0F, this.height - 10, RenderUtil.getColor(-3, this.idk), 7.0F
      );
      Color themeColor = (Color)Companion.getModuleManager().getMenu().getColor().getObject();
      RenderUtil.renderColoredRoundedRect(
         this.width / 2 + 107.5F,
         this.height - 27.5F,
         this.width / 2 + 122.5F,
         this.height - 12.5F,
         4.0F,
         RenderUtil.getColor(themeColor, this.idk),
         RenderUtil.getColor(themeColor.darker(), this.idk),
         RenderUtil.getColor(themeColor.darker(), this.idk),
         RenderUtil.getColor(themeColor.darker().darker(), this.idk)
      );
      RenderUtil.renderTexturedRect(this.width / 2 + 110, this.height - 25, 10.0F, 10.0F, this.socialImage, RenderUtil.getColor(Color.WHITE, this.idk));
   }

   public void close() {
      ConfigStore.saveAutoSave(Companion.getConfigManager().getSettings());
      this.idk = 0.0F;
      this.getMc().getWindow().setScaleFactor(KeybindHanlder.getScale());
      super.close();
   }

   public boolean charTyped(char chr, int modifiers) {
      for (Drawable drawable : this.tabs) {
         drawable.charTyped(chr, modifiers);
      }

      if (this.inSearch && chr != 167 && chr >= ' ' && chr != 127) {
         search = search + chr;
      }

      if (this.isSocial) {
         this.field842.charTyped(chr, modifiers);
      }

      return super.charTyped(chr, modifiers);
   }

   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      for (Drawable drawable : this.tabs) {
         drawable.mouseClicked(mouseX, mouseY, button);
      }

      if (button == 0) {
         if (this.isInsideSearch(mouseX, mouseY)) {
            this.inSearch = !this.inSearch;
         }

         if (this.isInsideSocials(mouseX, mouseY)) {
            this.isSocial = !this.isSocial;
         }
      }

      if (this.isSocial) {
         this.field842.mouseClicked(mouseX, mouseY, button);
      }

      return super.mouseClicked(mouseX, mouseY, button);
   }

   public boolean mouseReleased(double mouseX, double mouseY, int button) {
      for (Drawable drawable : this.tabs) {
         drawable.mouseReleased(mouseX, mouseY, button);
      }

      return super.mouseReleased(mouseX, mouseY, button);
   }

   public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
      for (Drawable drawable : this.tabs) {
         drawable.keyPressed(keyCode, scanCode, modifiers);
      }

      if (this.inSearch) {
         switch (keyCode) {
            case 256:
            case 257:
               this.inSearch = false;
            default:
               if (keyCode == 259 && !search.isEmpty()) {
                  search = search.substring(0, search.length() - 1);
               }
         }
      }

      if (this.isSocial) {
         this.field842.keyPressed(keyCode, scanCode, modifiers);
      }

      return super.keyPressed(keyCode, scanCode, modifiers);
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      this.scroll += (float)verticalAmount * 10.0F;
      return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
   }

   String typingIcon() {
      if (System.currentTimeMillis() - this.animation > 1000L) {
         this.animation = System.currentTimeMillis();
      }

      return System.currentTimeMillis() - this.animation > 500L ? "|" : "";
   }

   boolean isInsideSearch(double n, double n2) {
      return n > this.width / 2.0 - 100.0 && n < this.width / 2.0 + 100.0 && n2 > this.height - 30 && n2 < this.height - 10;
   }

   boolean isInsideSocials(double n, double n2) {
      return n > this.width / 2.0 + 105.0 && n < this.width / 2.0 + 125.0 && n2 > this.height - 30 && n2 < this.height - 10;
   }

   public void onSelfDestruct() {
      for (Drawable drawable : this.tabs) {
         drawable.setText(null);
         drawable.clear();
      }
   }

   public static String getSearch() {
      return search;
   }

   public static void setHover(Drawable d) {
      drawable = d;
   }

   public static long getDeltaTime() {
      return deltaTime;
   }

   public void setInitPos(boolean bl) {
      this.setPos = bl;
   }
}
