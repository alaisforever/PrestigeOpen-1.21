package dev.zprestige.prestige.client.module.impl.combat;

import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.impl.MoveEvent;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.BooleanSetting;
import dev.zprestige.prestige.client.setting.impl.DragSetting;
import dev.zprestige.prestige.client.setting.impl.ModeSetting;
import dev.zprestige.prestige.client.util.impl.AnchorUtil;
import dev.zprestige.prestige.client.util.impl.BlockUtil;
import dev.zprestige.prestige.client.util.impl.EntityUtil;
import dev.zprestige.prestige.client.util.impl.InventoryUtil;
import dev.zprestige.prestige.client.util.impl.OneLineUtil;
import dev.zprestige.prestige.client.util.impl.RandomUtil;
import dev.zprestige.prestige.client.util.impl.RaytraceUtil;
import dev.zprestige.prestige.client.util.impl.Rotation;
import dev.zprestige.prestige.client.util.impl.RotationUtil;
import dev.zprestige.prestige.client.util.impl.TimerUtil;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;

public class AutoHitCrystal extends Module {
   public DragSetting delay = this.setting("Delay", 30.0F, 50.0F, 0.0F, 200.0F).description("Delay between each action");
   public ModeSetting mode = this.setting("Crystal", "Single Tap", new String[]{"None", "Single Tap", "Double Tap"})
      .description("How many crystals should be placed");
   public BooleanSetting silent = this.setting("Silent", false).description("Whether crystals should be attacked using silent rotations");
   public BooleanSetting perfectTiming = this.setting("Perfect Timing", false).description("Times crystals perfectly with enemy damage ticks");
   public BooleanSetting pauseOnKill = this.setting("Pause On Kill", false).description("Pauses when there is a dead body");
   public TimerUtil timer = new TimerUtil();
   public PlayerEntity target;
   public int progress;

   public AutoHitCrystal() {
      super("Auto Hit Crystal", Category.Combat, "Automatically hit crystals and attempts to d-tap them by syncing with enemy damage ticks");
   }

   @Override
   public void onEnable() {
      this.progress = 0;
      this.timer.reset();
      this.delay.setValue();
   }

   @Override
   public void onDisable() {
      this.target = null;
      this.progress = 0;
   }

   @EventListener
   public void event(MoveEvent event) {
      if (this.isEnabled() && this.getMc().player != null && this.getMc().world != null && this.getMc().interactionManager != null) {
         if (this.getMc().currentScreen == null
            && this.getMc().isWindowFocused()
            && this.timer.delay(this.delay)
            && (!(Boolean)this.pauseOnKill.getObject() || !OneLineUtil.isInvalidPlayer())) {
            if (this.getMc().crosshairTarget != null) {
               BlockHitResult baseHit = AnchorUtil.getTarget();
               if (this.progress <= 1 && baseHit != null && this.isCrystalBase(baseHit.getBlockPos())) {
                  int crystalSlot = AnchorUtil.findHotbar(Items.END_CRYSTAL);
                  if (crystalSlot >= 0) {
                     InventoryUtil.INSTANCE.setCurrentSlot(crystalSlot);
                     this.progress = this.getMc().crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof EndCrystalEntity ? 4 : 3;
                     this.delay.setValue();
                     this.timer.reset();
                  }
               } else {
                  PlayerEntity playerEntity = EntityUtil.INSTANCE.getPlayer();
                  if (playerEntity != null && playerEntity.distanceTo(this.getMc().player) > 10.0F) {
                     playerEntity = null;
                  }

                  switch (this.progress) {
                     case 0:
                        int obsidianSlot = AnchorUtil.findHotbar(Items.OBSIDIAN);
                        if (obsidianSlot >= 0) {
                           InventoryUtil.INSTANCE.setCurrentSlot(obsidianSlot);
                           this.setProgress();
                        }
                        break;
                     case 1:
                        if (this.getMc().crosshairTarget != null) {
                           HitResult hitResult = this.getMc().crosshairTarget;
                           if (hitResult instanceof BlockHitResult blockHitResult && !this.getMc().world.getBlockState(blockHitResult.getBlockPos()).isAir()) {
                              BlockPos blockPos = blockHitResult.getBlockPos()
                                 .add(
                                    blockHitResult.getSide().getOffsetX(),
                                    blockHitResult.getSide().getOffsetY(),
                                    ((BlockHitResult)hitResult).getSide().getOffsetZ()
                                 );
                              if (!BlockUtil.INSTANCE.isCollidesEntity(blockPos)) {
                                 if (this.isCrystalBase(blockHitResult.getBlockPos())) {
                                    this.setProgress();
                                 } else {
                                    this.getMc().interactionManager.interactBlock(this.getMc().player, Hand.MAIN_HAND, blockHitResult);
                                    this.getMc().player.swingHand(Hand.MAIN_HAND);
                                    this.setProgress();
                                 }
                              }
                           }
                        }
                        break;
                     case 2:
                        int crystalSlot = AnchorUtil.findHotbar(Items.END_CRYSTAL);
                        if (crystalSlot < 0) {
                           break;
                        }

                        InventoryUtil.INSTANCE.setCurrentSlot(crystalSlot);
                        this.setProgress();
                     case 3:
                        if (this.getMc().crosshairTarget != null
                           && this.getMc().crosshairTarget instanceof BlockHitResult blockHitResult
                           && this.isCrystalBase(blockHitResult.getBlockPos())
                           && !BlockUtil.INSTANCE.isCollidesEntity(blockHitResult.getBlockPos().up())
                           && this.placeCrystal(blockHitResult)) {
                           this.setProgress();
                        }
                        break;
                     case 4:
                        if (((String)this.mode.getObject()).equals("None")) {
                           this.toggle();
                        } else if (!(Boolean)this.perfectTiming.getObject() || playerEntity == null || playerEntity.hurtTime == 0) {
                           HitResult hitResult = this.getMc().crosshairTarget;
                           if (hitResult.getType() == Type.ENTITY) {
                              EntityHitResult entityHitResult = (EntityHitResult)hitResult;
                              if (entityHitResult.getEntity() instanceof EndCrystalEntity) {
                                 this.getMc().interactionManager.attackEntity(this.getMc().player, entityHitResult.getEntity());
                                 this.getMc().player.swingHand(Hand.MAIN_HAND);
                                 if (((String)this.mode.getObject()).equals("Double Tap")) {
                                    this.setProgress();
                                 } else {
                                    this.toggle();
                                 }
                              }
                           } else if (!(Boolean)this.silent.getObject()) {
                              BlockPos blockPos = null;
                              HitResult hitResult2 = this.getMc().crosshairTarget;
                              if (hitResult2.getType() == Type.BLOCK) {
                                 blockPos = ((BlockHitResult)hitResult2).getBlockPos();
                              }

                              if (blockPos != null && RaytraceUtil.isBlockAtPosition(blockPos, Blocks.OBSIDIAN)) {
                                 for (Entity entity : this.getMc().world.getEntities()) {
                                    if (entity instanceof EndCrystalEntity
                                       && entity.getPos().distanceTo(blockPos.up().toCenterPos()) < 1.0
                                       && this.getMc().player.distanceTo(entity) <= 4.5F) {
                                       Rotation rotation = RotationUtil.INSTANCE
                                          .getNeededRotations(
                                             (float)(entity.getPos().x + RandomUtil.INSTANCE.randomInRange(-0.25F, 0.25F)),
                                             (float)(entity.getPos().y + RandomUtil.INSTANCE.randomInRange(0.3F, 0.6F)),
                                             (float)(entity.getPos().z + RandomUtil.INSTANCE.randomInRange(-0.25F, 0.25F))
                                          );
                                       event.setPitch(rotation.getPitch());
                                       this.getMc().interactionManager.attackEntity(this.getMc().player, entity);
                                       this.getMc().player.swingHand(Hand.MAIN_HAND);
                                       if (((String)this.mode.getObject()).equals("Double Tap")) {
                                          this.setProgress();
                                       } else {
                                          this.toggle();
                                       }
                                    }
                                 }
                              }
                           }
                        }
                        break;
                     case 5:
                        if (this.getMc().crosshairTarget != null
                           && this.getMc().crosshairTarget instanceof BlockHitResult blockHitResult
                           && this.isCrystalBase(blockHitResult.getBlockPos())
                           && !BlockUtil.INSTANCE.isCollidesEntity(blockHitResult.getBlockPos().up())
                           && this.placeCrystal(blockHitResult)) {
                           this.setProgress();
                        }
                        break;
                     case 6:
                        if (!(Boolean)this.perfectTiming.getObject() || playerEntity == null || playerEntity.hurtTime == 0) {
                           HitResult hitResult = this.getMc().crosshairTarget;
                           if (hitResult.getType() == Type.ENTITY) {
                              EntityHitResult entityHitResult = (EntityHitResult)hitResult;
                              if (entityHitResult.getEntity() instanceof EndCrystalEntity) {
                                 this.getMc().interactionManager.attackEntity(this.getMc().player, entityHitResult.getEntity());
                                 this.getMc().player.swingHand(Hand.MAIN_HAND);
                                 if (((String)this.mode.getObject()).equals("Double Tap")) {
                                    this.setProgress();
                                 } else {
                                    this.toggle();
                                 }
                              }
                           } else if (!(Boolean)this.silent.getObject()) {
                              BlockPos blockPos = null;
                              HitResult hitResult2 = this.getMc().crosshairTarget;
                              if (hitResult2.getType() == Type.BLOCK) {
                                 blockPos = ((BlockHitResult)hitResult2).getBlockPos();
                              }

                              if (blockPos != null && RaytraceUtil.isBlockAtPosition(blockPos, Blocks.OBSIDIAN)) {
                                 for (Entity entity : this.getMc().world.getEntities()) {
                                    if (entity instanceof EndCrystalEntity
                                       && entity.getPos().distanceTo(blockPos.up().toCenterPos()) < 1.0
                                       && this.getMc().player.distanceTo(entity) <= 4.5F) {
                                       Rotation rotation = RotationUtil.INSTANCE
                                          .getNeededRotations(
                                             (float)(entity.getPos().x + RandomUtil.INSTANCE.randomInRange(-0.25F, 0.25F)),
                                             (float)(entity.getPos().y + RandomUtil.INSTANCE.randomInRange(0.3F, 0.6F)),
                                             (float)(entity.getPos().z + RandomUtil.INSTANCE.randomInRange(-0.25F, 0.25F))
                                          );
                                       event.setPitch(rotation.getPitch());
                                       this.getMc().interactionManager.attackEntity(this.getMc().player, entity);
                                       this.getMc().player.swingHand(Hand.MAIN_HAND);
                                       this.toggle();
                                    }
                                 }
                              }
                           }
                        }
                  }
               }
            }
         }
      }
   }

   private void setProgress() {
      this.delay.setValue();
      this.progress++;
      this.timer.reset();
   }

   private boolean isCrystalBase(BlockPos pos) {
      BlockState state = this.getMc().world.getBlockState(pos);
      return state.isOf(Blocks.OBSIDIAN) || state.isOf(Blocks.BEDROCK);
   }

   private boolean placeCrystal(BlockHitResult hit) {
      int slot = AnchorUtil.findHotbar(Items.END_CRYSTAL);
      if (slot < 0) {
         return false;
      }

      InventoryUtil.INSTANCE.setCurrentSlot(slot);
      ActionResult result = this.getMc().interactionManager.interactBlock(this.getMc().player, Hand.MAIN_HAND, hit);
      if (result.shouldSwingHand()) {
         this.getMc().player.swingHand(Hand.MAIN_HAND);
      }

      return result.isAccepted();
   }
}
