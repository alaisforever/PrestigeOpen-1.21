package dev.zprestige.prestige.client.module.impl.misc;

import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.impl.Render2DEvent;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.DragSetting;
import dev.zprestige.prestige.client.util.impl.InventoryUtil;
import dev.zprestige.prestige.client.util.impl.TimerUtil;
import net.minecraft.block.Blocks;
import net.minecraft.item.Items;
import net.minecraft.item.PickaxeItem;
import net.minecraft.util.hit.BlockHitResult;

public class AutoPickaxe extends Module {
   public DragSetting delay;
   public TimerUtil timer;
   public int originalSlot = -1;

   public AutoPickaxe() {
      super("Auto Pickaxe", Category.Misc, "Automatically switches to a pickaxe in your hotbar when mining the block below you");
      this.delay = this.setting("Delay", 30.0F, 50.0F, 0.0F, 300.0F).description("Delay between each action");
      this.timer = new TimerUtil();
   }

   @EventListener
   public void event(Render2DEvent event) {
      if (this.getMc().crosshairTarget instanceof BlockHitResult && this.getMc().world.getBlockState(this.getMc().player.getBlockPos().down()).isReplaceable()) {
         if (!this.idk()) {
            this.reset();
         }
      } else if (this.getMc().world.getBlockState(this.getMc().player.getBlockPos().down()).getBlock() == Blocks.BEDROCK) {
         if (!this.idk()) {
            this.reset();
         }
      } else if (this.getMc().player.getMainHandStack().getItem() instanceof PickaxeItem) {
         this.reset();
      } else if (this.timer.delay(this.delay)) {
         int slot = InventoryUtil.INSTANCE.findItemInHotbar(Items.NETHERITE_PICKAXE);
         if (slot == 0) {
            slot = InventoryUtil.INSTANCE.findItemInHotbar(Items.DIAMOND_PICKAXE);
            if (slot == 0) {
               return;
            }
         }

         this.originalSlot = this.getMc().player.getInventory().selectedSlot;
         this.getMc().player.getInventory().selectedSlot = slot;
      }
   }

   boolean idk() {
      if (this.originalSlot != -1) {
         if (this.timer.delay(this.delay)) {
            this.getMc().player.getInventory().selectedSlot = this.originalSlot;
            this.originalSlot = -1;
         }

         return true;
      } else {
         return false;
      }
   }

   void reset() {
      this.timer.reset();
      this.delay.setValue();
   }
}
