package dev.zprestige.prestige.client.module.impl.combat;

import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.Phase;
import dev.zprestige.prestige.client.event.impl.MoveEvent;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.BooleanSetting;
import dev.zprestige.prestige.client.setting.impl.DragSetting;
import dev.zprestige.prestige.client.setting.impl.IntSetting;
import dev.zprestige.prestige.client.setting.impl.ModeSetting;
import dev.zprestige.prestige.client.util.impl.AnchorUtil;
import dev.zprestige.prestige.client.util.impl.BlockUtil;
import dev.zprestige.prestige.client.util.impl.TimerUtil;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;

public class AnchorPlacer extends Module {
   public ModeSetting mode = this.setting("Mode", "Normal", new String[]{"Normal", "Glowstone"}).description("Anchor Placer mode");
   public DragSetting delay = this.setting("Delay", 30.0F, 50.0F, 0.0F, 200.0F).description("Delay between each action");
   public BooleanSetting glowstone = this.setting("Glowstone", true)
      .invokeVisibility(value -> ((String)this.mode.getObject()).equals("Normal"))
      .description("Whether to add a glowstone to the anchor");
   public BooleanSetting switchBack = this.setting("Switch Back", true)
      .invokeVisibility(value -> ((String)this.mode.getObject()).equals("Glowstone"))
      .description("Switches to another slot after charging");
   public IntSetting switchSlot = this.setting("Switch Slot", 1, 1, 9)
      .invokeVisibility(value -> ((String)this.mode.getObject()).equals("Glowstone") && (Boolean)this.switchBack.getObject())
      .description("Switches to another slot after charging");
   public TimerUtil timer = new TimerUtil();
   public int progress;
   private BlockPos anchorPos;
   private long placementTime;
   private long lastChargeAttempt;

   public AnchorPlacer() {
      super("Anchor Placer", Category.Combat, "Places an anchor on the block you are looking at and charges it");
   }

   @Override
   public void onEnable() {
      this.clearTarget();
      this.resetDelay();
   }

   @Override
   public void onDisable() {
      this.clearTarget();
   }

   private void clearTarget() {
      this.progress = 0;
      this.anchorPos = null;
      this.lastChargeAttempt = 0L;
   }

   public boolean isCharging(BlockPos pos) {
      return this.isEnabled()
         && this.anchorPos != null
         && this.anchorPos.equals(pos)
         && (((String)this.mode.getObject()).equals("Glowstone") || (Boolean)this.glowstone.getObject());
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
            boolean chargeOnly = ((String)this.mode.getObject()).equals("Glowstone");
            if (this.anchorPos != null && !this.getMc().world.getBlockState(this.anchorPos).isOf(Blocks.RESPAWN_ANCHOR)) {
               if (System.currentTimeMillis() - this.placementTime >= 1500L) {
                  this.clearTarget();
                  this.resetDelay();
               }
            } else {
               if (chargeOnly && this.anchorPos != null && hit != null && !this.anchorPos.equals(hit.getBlockPos())) {
                  this.clearTarget();
               }

               if (this.anchorPos != null) {
                  if (!chargeOnly && !(Boolean)this.glowstone.getObject()) {
                     this.toggle();
                  } else if ((Integer)this.getMc().world.getBlockState(this.anchorPos).get(RespawnAnchorBlock.CHARGES) > 0) {
                     if (chargeOnly) {
                        if ((Boolean)this.switchBack.getObject()) {
                           int slot = AnchorUtil.explosionSlot((Integer)this.switchSlot.getObject() - 1);
                           if (slot >= 0) {
                              this.getMc().player.getInventory().selectedSlot = slot;
                           }
                        }

                        this.clearTarget();
                        this.resetDelay();
                     } else {
                        this.toggle();
                     }
                  } else if (hit != null && this.anchorPos.equals(hit.getBlockPos())) {
                     int slot = AnchorUtil.findHotbar(Items.GLOWSTONE);
                     if (slot < 0) {
                        this.toggle();
                     } else if (this.getMc().player.getInventory().selectedSlot != slot) {
                        this.getMc().player.getInventory().selectedSlot = slot;
                        this.progress = 3;
                        this.resetDelay();
                     } else {
                        if (System.currentTimeMillis() - this.lastChargeAttempt >= 250L) {
                           AnchorUtil.interact(hit, Hand.MAIN_HAND);
                           this.lastChargeAttempt = System.currentTimeMillis();
                           this.resetDelay();
                        }
                     }
                  }
               } else if (hit != null) {
                  if (this.getMc().world.getBlockState(hit.getBlockPos()).isOf(Blocks.RESPAWN_ANCHOR)) {
                     if (!chargeOnly || (Integer)this.getMc().world.getBlockState(hit.getBlockPos()).get(RespawnAnchorBlock.CHARGES) <= 0) {
                        this.anchorPos = hit.getBlockPos().toImmutable();
                        this.placementTime = System.currentTimeMillis();
                        this.progress = 2;
                        this.resetDelay();
                     }
                  } else if (!chargeOnly) {
                     int slot = AnchorUtil.findHotbar(Items.RESPAWN_ANCHOR);
                     if (slot < 0) {
                        this.toggle();
                     } else if (this.getMc().player.getInventory().selectedSlot != slot) {
                        this.getMc().player.getInventory().selectedSlot = slot;
                        this.progress = 1;
                        this.resetDelay();
                     } else {
                        BlockPos placement = this.getMc().world.getBlockState(hit.getBlockPos()).isReplaceable()
                           ? hit.getBlockPos()
                           : hit.getBlockPos().offset(hit.getSide());
                        if (this.getMc().world.getBlockState(placement).isReplaceable() && !BlockUtil.INSTANCE.isCollidesEntity(placement)) {
                           if (AnchorUtil.interact(hit, Hand.MAIN_HAND)) {
                              this.anchorPos = placement.toImmutable();
                              this.placementTime = System.currentTimeMillis();
                              this.progress = 2;
                           }

                           this.resetDelay();
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private void resetDelay() {
      this.delay.setValue();
      this.timer.reset();
   }
}
