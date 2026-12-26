package dev.zprestige.prestige.client.module.impl.visuals;

import dev.zprestige.prestige.client.Prestige.Companion;
import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.impl.CrosshairEvent;
import dev.zprestige.prestige.client.event.impl.Render2DEvent;
import dev.zprestige.prestige.client.event.impl.StatusEffectOverlayEvent;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.BooleanSetting;
import dev.zprestige.prestige.client.ui.font.FontRenderer;
import dev.zprestige.prestige.client.util.impl.MathUtil;
import dev.zprestige.prestige.client.util.impl.RenderHelper;
import dev.zprestige.prestige.client.util.impl.RenderUtil;
import dev.zprestige.prestige.client.util.impl.animation.Animation;
import dev.zprestige.prestige.client.util.impl.animation.Easing;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;

public class Hud extends Module {
   public BooleanSetting watermark;
   public BooleanSetting modulelist;
   public BooleanSetting crosshair;
   public BooleanSetting targetHud;
   public BooleanSetting glow;
   public Identifier watermarkTexture;
   public Identifier playerTexture;
   public Iterable<ItemStack> items;
   public Animation animation;
   public float idk;
   public float health;
   public float prevHealth;
   public float healthval;
   public float prevHealthval;
   public long deltaTime;
   public long time;
   public String name = "";

   public Hud() {
      super("Hud", Category.Visual, "Displays information on your screen");
      this.watermark = this.setting("Watermark", true).description("Renders Prestige watermark");
      this.modulelist = this.setting("Module List", true).description("Renders each enabled module in a list");
      this.crosshair = this.setting("Crosshair", true).description("Custom circle crosshair");
      this.targetHud = this.setting("Target Hud", true).description("Renders information about your current target");
      this.glow = this.setting("Target Hud Glow", true)
         .invokeVisibility(arg_0 -> (Boolean)this.targetHud.getObject())
         .description("Renders a glow around the target hud");
      this.prevHealth = this.health;
      this.idk = this.healthval;
      this.animation = new Animation(500.0F, false, Easing.BACK_IN_OUT);
      this.watermarkTexture = Identifier.of("prestige", "icons/logo.png");
   }

   @EventListener
   public void event(Render2DEvent event) {
      Companion.getFontManager().setMatrixStack(event.getMatrixStack());
      RenderHelper.setMatrixStack(event.getMatrixStack());
      Color color = (Color)Companion.getModuleManager().getMenu().getColor().getObject();
      this.deltaTime = System.currentTimeMillis() - this.time;
      this.time = System.currentTimeMillis();
      if ((Boolean)this.targetHud.getObject()) {
         PlayerEntity player = Companion.getTargetManager().getTarget();
         this.animation.setState(player != null);
         float f = 150.0F;
         float f2 = 40.0F;
         float f3 = event.getScaledWidth() / 2.0F - f / 2.0F;
         float f4 = event.getScaledHeight() / 2.0F - f2 / 2.0F + 100.0F;
         float f5 = this.animation.getAnimationFactor();
         if (f5 > 0.1F) {
            event.getMatrixStack().push();
            event.getMatrixStack().translate(f3 + f / 2.0F, f4 + f2 / 2.0F, 0.0F);
            event.getMatrixStack().scale(f5, f5, f5);
            event.getMatrixStack().translate(-f3 - f / 2.0F, -f4 - f2 / 2.0F, 0.0F);
            if ((Boolean)this.glow.getObject()) {
               RenderUtil.renderShaderRect(
                  event.getMatrixStack(),
                  RenderUtil.getThemeColor(color, 10, 1),
                  RenderUtil.getThemeColor(color, 10, 2),
                  RenderUtil.getThemeColor(color, 10, 3),
                  RenderUtil.getThemeColor(color, 10, 4),
                  f3,
                  f4,
                  f,
                  f2,
                  5.0F,
                  10.0F
               );
            }

            RenderUtil.renderRoundedRect(f3, f4, f3 + f, f4 + f2, new Color(14, 14, 14), 5.0F);
            if (player != null) {
               this.playerTexture = this.getMc().getNetworkHandler().getPlayerListEntry(player.getUuid()).getSkinTextures().texture();
               this.name = player.getNameForScoreboard();
               this.health = (float)Math.ceil(player.getHealth() + player.getAbsorptionAmount());
               this.healthval = MathUtil.findMiddleValue((player.getHealth() + player.getAbsorptionAmount()) / 24.0F, 0.0F, 1.0F);
               this.items = player.getArmorItems();
            }

            if (this.playerTexture != null) {
               RenderUtil.renderTexturedQuad(this.playerTexture, f3 + 5.0F, f4 + 5.0F, 0.0F, 30.0F, 30.0F, 30, 30, 240, 240);
               RenderUtil.renderRoundedRectOutline(f3 + 5.0F, f4 + 5.0F, f3 + 35.0F, f4 + 35.0F, new Color(14, 14, 14), 1.0F);
               RenderUtil.renderRoundedRectOutline(f3 + 5.0F, f4 + 5.0F, f3 + 35.0F, f4 + 35.0F, new Color(14, 14, 14), 2.0F);
               RenderUtil.renderRoundedRectOutline(f3 + 5.0F, f4 + 5.0F, f3 + 35.0F, f4 + 35.0F, new Color(14, 14, 14), 3.0F);
            }

            Companion.getFontManager().getFontRenderer().drawString(this.name, f3 + 40.0F, f4 + 2.5F, Color.WHITE);
            this.idk = MathUtil.interpolate(this.idk, this.healthval, (float)this.deltaTime * 0.005F);
            this.prevHealthval = MathUtil.interpolate(this.prevHealthval, this.health, (float)this.deltaTime * 0.01F);
            RenderUtil.renderRoundedRect(
               f3 + 40.0F,
               f4 + 29.0F,
               f3 + 40.0F + (f - 65.0F) * this.idk,
               f4 + 34.0F,
               new Color(MathUtil.findMiddleValue(1.0F - this.idk, 0.0F, 1.0F), MathUtil.findMiddleValue(this.idk, 0.0F, 1.0F), 0.0F),
               2.0F
            );
            String string = String.valueOf(MathUtil.scaleAndRoundFloat(this.prevHealthval, 1));
            FontRenderer fontRenderer2 = Companion.getFontManager().getFontRenderer();
            float f7 = f3 + f - Companion.getFontManager().getFontRenderer().getStringWidth(string) - 2.5F;
            Color color2 = Color.WHITE;
            fontRenderer2.drawString(string, f7, f4 + 23.0F, color2);
            if (this.items != null) {
               float f8 = 0.0F;

               for (ItemStack itemStack : this.items) {
                  if (!itemStack.isEmpty()) {
                     RenderUtil.renderItem(itemStack, f3 + 40.5F + f8, f4 + 15.0F, 0.8F, true);
                  }

                  f8 += 18.0F;
               }
            }

            event.getMatrixStack().pop();
         }
      }

      if ((Boolean)this.watermark.getObject()) {
         RenderUtil.renderTexturedRect(0.0F, 0.0F, 30.0F, 30.0F, this.watermarkTexture, RenderUtil.getThemeColor(color, 10, 1));
      }

      if ((Boolean)this.modulelist.getObject()) {
         FontRenderer font = Companion.getFontManager().getFontRenderer();
         int n = event.getScaledWidth();
         ArrayList<Module> arrayList = new ArrayList<>(Companion.getModuleManager().getModules());
         Comparator<Module> comparator = Comparator.comparing(Module::getStringWidthFull).reversed();
         Collections.sort(arrayList, comparator);
         float f9 = -3.0F;
         int n2 = 10;

         for (Module module : arrayList) {
            if (module.isEnabled()) {
               float f11 = n - font.getStringWidth(module.getName() + " " + module.method224());
               font.drawString(
                  module.getName(), f11 - (!module.method224().isEmpty() ? font.getStringWidth(" ") : 0.0F), f9, RenderUtil.getThemeColor(color, 10, n2)
               );
               font.drawString(module.method224(), f11 + font.getStringWidth(module.getName()), f9, RenderUtil.getThemeColor(Color.WHITE, 10, n2));
               f9 += font.getStringHeight() - 2.0F;
               n2++;
            }
         }
      }

      if ((Boolean)this.crosshair.getObject()) {
         RenderUtil.renderCircleOutline(event.getScaledWidth() / 2.0F - 0.5F, event.getScaledHeight() / 2.0F - 0.5F, 1.0F, color);
      }
   }

   @EventListener
   public void event(StatusEffectOverlayEvent event) {
      if ((Boolean)this.modulelist.getObject()) {
         event.setCancelled();
      }
   }

   @EventListener
   public void event(CrosshairEvent event) {
      if ((Boolean)this.crosshair.getObject()) {
         event.setCancelled();
      }
   }
}
