package dev.zprestige.prestige.client.module.impl.combat;

import dev.zprestige.prestige.api.interfaces.IRotatable;
import dev.zprestige.prestige.client.Prestige.Companion;
import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.impl.SwingHandEvent;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.BooleanSetting;
import dev.zprestige.prestige.client.util.impl.EntityUtil;
import dev.zprestige.prestige.client.util.impl.Rotation;
import dev.zprestige.prestige.client.util.impl.RotationUtil;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.SwordItem;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.hit.HitResult.Type;

public class SilentAim extends Module implements IRotatable {
   public BooleanSetting weaponOnly = this.setting("Weapon Only", false).description("Only works with swords or axes");
   public boolean preClick;
   public boolean postClick;

   public SilentAim() {
      super("Silent Aim", Category.Combat, "Redirects missed hits to hit ones");
   }

   public void onEnable() {
      Companion.getRotationManager().addRotation(this);
   }

   public void onDisable() {
      Companion.getRotationManager().removeRotation(this);
   }

   public Rotation getRotation() {
      if (!this.preClick) {
         return null;
      }

      if ((Boolean)this.weaponOnly.getObject()
         && !(this.getMc().player.getMainHandStack().getItem() instanceof SwordItem)
         && !(this.getMc().player.getMainHandStack().getItem() instanceof AxeItem)) {
         return null;
      }

      HitResult hitResult = this.getMc().crosshairTarget;
      if (hitResult != null && hitResult.getType() == Type.MISS) {
         PlayerEntity playerEntity = EntityUtil.INSTANCE.getPlayer();
         if (playerEntity != null && (!(this.getMc().player.distanceTo(playerEntity) > 3.0F) || this.getMc().player.canSee(playerEntity))) {
            this.postClick = true;
            this.getMc().player.swingHand(Hand.MAIN_HAND);
            this.getMc().interactionManager.attackEntity(this.getMc().player, playerEntity);
            this.postClick = false;
            this.preClick = false;
            return RotationUtil.INSTANCE.getNeededRotations(playerEntity.getEyePos());
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   @EventListener
   public void event(SwingHandEvent event) {
      if (!this.postClick) {
         if ((Boolean)this.weaponOnly.getObject()
            && !(this.getMc().player.getMainHandStack().getItem() instanceof SwordItem)
            && !(this.getMc().player.getMainHandStack().getItem() instanceof AxeItem)) {
            return;
         }

         HitResult hitResult = this.getMc().crosshairTarget;
         if (hitResult == null || hitResult.getType() != Type.MISS) {
            return;
         }

         PlayerEntity playerEntity = EntityUtil.INSTANCE.getPlayer();
         if (playerEntity == null || this.getMc().player.distanceTo(playerEntity) > 3.0F && !this.getMc().player.canSee(playerEntity)) {
            return;
         }
      }

      this.preClick = true;
      event.setCancelled();
   }
}
