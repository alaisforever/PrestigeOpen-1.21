package dev.zprestige.prestige.client.module.impl.misc;

import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.impl.Render2DEvent;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.DragSetting;
import dev.zprestige.prestige.client.setting.impl.IntSetting;
import dev.zprestige.prestige.client.util.impl.InventoryUtil;
import dev.zprestige.prestige.client.util.impl.TimerUtil;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;

public class KeyPearl extends Module {
   public DragSetting delay = this.setting("Delay", 10.0F, 30.0F, 0.0F, 50.0F).description("Delay between each action");
   public IntSetting switchSlot = this.setting("Switch Back Slot", 1, 1, 9).description("Slot to switch back to after throwing pearl");
   public TimerUtil timer = new TimerUtil();
   public boolean throwPearl;

   public KeyPearl() {
      super("Key Pearl", Category.Misc, "Swaps to pearl, throws it and then swaps back whenever enabled");
   }

   @Override
   public void onEnable() {
      this.throwPearl = false;
      this.reset();
   }

   @EventListener
   public void event(Render2DEvent event) {
      if (this.isEnabled()
         && this.getMc().player != null
         && this.getMc().world != null
         && this.getMc().interactionManager != null
         && this.getMc().currentScreen == null
         && this.getMc().isWindowFocused()
         && this.timer.delay(this.delay)) {
         if (this.throwPearl) {
            InventoryUtil.INSTANCE.setCurrentSlot((Integer)this.switchSlot.getObject() - 1);
            this.toggle();
         } else if (!this.getMc().player.getMainHandStack().isOf(Items.ENDER_PEARL)) {
            Integer slot = InventoryUtil.INSTANCE.findItemInHotbar(Items.ENDER_PEARL);
            if (slot != null && slot >= 0) {
               InventoryUtil.INSTANCE.setCurrentSlot(slot);
               this.reset();
            } else {
               this.toggle();
            }
         } else {
            ActionResult result = this.getMc().interactionManager.interactItem(this.getMc().player, Hand.MAIN_HAND);
            if (result.shouldSwingHand()) {
               this.getMc().player.swingHand(Hand.MAIN_HAND);
            }

            if (result.isAccepted()) {
               this.throwPearl = true;
               this.reset();
            }
         }
      }
   }

   public void reset() {
      this.delay.setValue();
      this.timer.reset();
   }
}
