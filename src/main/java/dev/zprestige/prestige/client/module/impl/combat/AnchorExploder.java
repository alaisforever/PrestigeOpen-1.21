package dev.zprestige.prestige.client.module.impl.combat;

import dev.zprestige.prestige.client.Prestige.Companion;
import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.Phase;
import dev.zprestige.prestige.client.event.impl.MoveEvent;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.DragSetting;
import dev.zprestige.prestige.client.setting.impl.IntSetting;
import dev.zprestige.prestige.client.util.impl.AnchorUtil;
import dev.zprestige.prestige.client.util.impl.TimerUtil;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;

public class AnchorExploder extends Module {
   public DragSetting delay = this.setting("Delay", 30.0F, 50.0F, 0.0F, 200.0F).description("Delay between each action");
   public IntSetting switchTo = this.setting("Switch To", 1, 1, 9).description("Preferred slot for exploding anchors; glowstone slots are skipped");
   public TimerUtil timer = new TimerUtil();
   private BlockPos pendingPos;
   private long lastAttempt;

   public AnchorExploder() {
      super("Anchor Exploder", Category.Combat, "Explodes charged anchors when looking at them");
   }

   @Override
   public void onEnable() {
      this.pendingPos = null;
      this.lastAttempt = 0L;
      this.resetDelay();
   }

   @Override
   public void onDisable() {
      this.pendingPos = null;
   }

   @EventListener
   public void event(MoveEvent event) {
      if (!AnchorMacro.controlsAnchorActions()) {
         if (event.getPhase() == Phase.POST
            && this.getMc().player != null
            && this.getMc().world != null
            && this.getMc().interactionManager != null
            && this.getMc().currentScreen == null
            && this.getMc().isWindowFocused()
            && this.getMc().player.isAlive()
            && !this.getMc().player.isUsingItem()
            && !this.getMc().player.isSneaking()
            && this.timer.delay(this.delay)) {
            BlockHitResult hit = AnchorUtil.getTarget();
            if (hit != null
               && this.getMc().world.getBlockState(hit.getBlockPos()).isOf(Blocks.RESPAWN_ANCHOR)
               && (Integer)this.getMc().world.getBlockState(hit.getBlockPos()).get(RespawnAnchorBlock.CHARGES) != 0) {
               if (!this.getMc().world.getDimension().respawnAnchorWorks()) {
                  for (Module module : Companion.getModuleManager().getModules()) {
                     if (module instanceof AnchorPlacer placer && placer.isCharging(hit.getBlockPos())) {
                        return;
                     }
                  }

                  if (!hit.getBlockPos().equals(this.pendingPos) || System.currentTimeMillis() - this.lastAttempt >= 250L) {
                     if (this.getMc().player.getMainHandStack().isOf(Items.GLOWSTONE)) {
                        int slot = AnchorUtil.explosionSlot((Integer)this.switchTo.getObject() - 1);
                        if (slot >= 0) {
                           this.getMc().player.getInventory().selectedSlot = slot;
                           this.resetDelay();
                        }
                     } else if (!this.getMc().player.getOffHandStack().isOf(Items.GLOWSTONE)) {
                        AnchorUtil.interact(hit, Hand.MAIN_HAND);
                        this.pendingPos = hit.getBlockPos().toImmutable();
                        this.lastAttempt = System.currentTimeMillis();
                        this.resetDelay();
                     }
                  }
               }
            } else {
               this.pendingPos = null;
            }
         }
      }
   }

   private void resetDelay() {
      this.delay.setValue();
      this.timer.reset();
   }
}
