package dev.zprestige.prestige.client.module.impl.combat;

import dev.zprestige.prestige.api.mixin.IClientPlayerInteractionManager;
import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.impl.MoveEvent;
import dev.zprestige.prestige.client.event.impl.Render2DEvent;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.BooleanSetting;
import dev.zprestige.prestige.client.setting.impl.DragSetting;
import dev.zprestige.prestige.client.setting.impl.ModeSetting;
import dev.zprestige.prestige.client.util.impl.BlockUtil;
import dev.zprestige.prestige.client.util.impl.EntityUtil;
import dev.zprestige.prestige.client.util.impl.InventoryUtil;
import dev.zprestige.prestige.client.util.impl.OneLineUtil;
import dev.zprestige.prestige.client.util.impl.RandomUtil;
import dev.zprestige.prestige.client.util.impl.Rotation;
import dev.zprestige.prestige.client.util.impl.RotationUtil;
import dev.zprestige.prestige.client.util.impl.TimerUtil;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.mob.MagmaCubeEntity;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;

public class AutoCrystal extends Module {
   public DragSetting delay;
   public BooleanSetting silentSwap;
   public BooleanSetting headBob;
   public BooleanSetting inAir;
   public BooleanSetting switchSetting;
   public BooleanSetting damageTick;
   public BooleanSetting pauseOnKill;
   public TimerUtil timer;
   public BlockPos pos;
   public final ModeSetting mode;
   private int attackedId = -1;
   private long placedAt;
   private long attackedAt;

   public AutoCrystal() {
      super("Auto Crystal", Category.Combat, "Automatically places and explodes crystals.");
      this.mode = this.setting("Mode", "Normal", new String[]{"Normal", "Blatant"})
         .description("Blatant reacts each frame to crystal spawn/removal without the action delay");
      this.delay = this.setting("Delay", 30.0F, 50.0F, 0.0F, 200.0F)
         .invokeVisibility(value -> ((String)this.mode.getObject()).equals("Normal"))
         .description("Delay between each action in Normal mode");
      this.silentSwap = this.setting("Silent Swap", false)
         .description("Silently swaps to crystals to place allowing you to hold e.g a sword and crystal at the same time");
      this.headBob = this.setting("Head Bob", false).description("Silently update your pitch to break crystals above/below you");
      this.inAir = this.setting("In Air", false).description("Place crystals while in air, otherwise will time out in air.");
      this.switchSetting = this.setting("Switch", false).description("Switches to crystals when the module is enabled.");
      this.damageTick = this.setting("Damage Tick", false).description("Only break crystals when they do damage");
      this.pauseOnKill = this.setting("Pause On Kill", false).description("Pauses when there is a dead body");
      this.timer = new TimerUtil();
   }

   @Override
   public void onEnable() {
      this.attackedId = -1;
      this.placedAt = 0L;
      if ((Boolean)this.switchSetting.getObject()) {
         Integer n = InventoryUtil.INSTANCE.findItemInHotbar(Items.END_CRYSTAL);
         if (n == null) {
            return;
         }

         InventoryUtil.INSTANCE.setCurrentSlot(n);
      }

      this.timer.reset();
   }

   @Override
   public void onDisable() {
      this.pos = null;
   }

   @EventListener
   public void event(MoveEvent event) {
      if (this.isEnabled()
         && !((String)this.mode.getObject()).equals("Blatant")
         && this.getMc().player != null
         && this.getMc().world != null
         && this.getMc().interactionManager != null) {
         if (this.getMc().currentScreen == null && this.getMc().isWindowFocused() && (!(Boolean)this.pauseOnKill.getObject() || !OneLineUtil.isInvalidPlayer())
            )
          {
            event.setCancelled();
            if (InventoryUtil.INSTANCE.isHoldingItem(Items.END_CRYSTAL)
               || !(Boolean)this.silentSwap.getObject()
               || InventoryUtil.INSTANCE.findItemInHotbar(Items.END_CRYSTAL) != null) {
               if (!this.getMc().player.isUsingItem() && (this.getMc().player.isOnGround() || (Boolean)this.inAir.getObject()) && this.timer.delay(this.delay)) {
                  this.timer.reset();
                  this.delay.setValue();
                  PlayerEntity entity = EntityUtil.INSTANCE.getPlayer();
                  boolean bool;
                  if ((Boolean)this.damageTick.getObject()) {
                     bool = true;
                  } else {
                     bool = entity == null || entity.hurtTime == 0;
                  }

                  if (bool) {
                     HitResult hitResult = this.getMc().crosshairTarget;
                     if (hitResult.getType() == Type.ENTITY) {
                        EntityHitResult entityHitResult = (EntityHitResult)hitResult;
                        if (entityHitResult.getEntity() instanceof EndCrystalEntity
                           || entityHitResult.getEntity() instanceof SlimeEntity
                           || entityHitResult.getEntity() instanceof MagmaCubeEntity) {
                           ClientPlayerInteractionManager clientPlayerInteractionManager = this.getMc().interactionManager;
                           clientPlayerInteractionManager.attackEntity(this.getMc().player, entityHitResult.getEntity());
                           this.getMc().player.swingHand(Hand.MAIN_HAND);
                           this.pos = null;
                        }
                     } else if ((Boolean)this.headBob.getObject()) {
                        BlockPos blockPos = this.pos;
                        if (blockPos == null) {
                           HitResult hitResult2 = this.getMc().crosshairTarget;
                           if (hitResult2.getType() == Type.BLOCK) {
                              blockPos = ((BlockHitResult)hitResult2).getBlockPos();
                           }
                        }

                        if (blockPos != null) {
                           for (Object object : this.getMc().world.getEntities()) {
                              if (object instanceof EndCrystalEntity endCrystalEntity
                                 && endCrystalEntity.getPos().distanceTo(blockPos.up().toCenterPos()) < 1.0
                                 && this.getMc().player.distanceTo(endCrystalEntity) <= 4.5F) {
                                 Rotation rotation = RotationUtil.INSTANCE
                                    .getNeededRotations(
                                       (float)(endCrystalEntity.getPos().x + RandomUtil.INSTANCE.randomInRange(-0.25F, 0.25F)),
                                       (float)(endCrystalEntity.getPos().y + RandomUtil.INSTANCE.randomInRange(0.3F, 0.6F)),
                                       (float)(endCrystalEntity.getPos().z + RandomUtil.INSTANCE.randomInRange(-0.25F, 0.25F))
                                    );
                                 event.setPitch(rotation.getPitch());
                                 ClientPlayerInteractionManager clientPlayerInteractionManager = this.getMc().interactionManager;
                                 clientPlayerInteractionManager.attackEntity(this.getMc().player, endCrystalEntity);
                                 this.getMc().player.swingHand(Hand.MAIN_HAND);
                                 this.pos = null;
                                 return;
                              }
                           }
                        }
                     }
                  }

                  HitResult hitResult = this.getMc().crosshairTarget;
                  if (hitResult.getType() == Type.BLOCK) {
                     BlockHitResult blockHitResult = (BlockHitResult)hitResult;
                     if (this.getMc().world.getBlockState(blockHitResult.getBlockPos()).getBlock() == Blocks.BEDROCK
                        || this.getMc().world.getBlockState(blockHitResult.getBlockPos()).getBlock() == Blocks.OBSIDIAN) {
                        BlockPos blockPos = blockHitResult.getBlockPos().up();
                        if (BlockUtil.INSTANCE.isCollidesEntity(blockPos)) {
                           return;
                        }

                        if (InventoryUtil.INSTANCE.isHoldingItem(Items.END_CRYSTAL) || (Boolean)this.silentSwap.getObject()) {
                           int n = this.getMc().player.getInventory().selectedSlot;
                           int n2 = InventoryUtil.INSTANCE.findItemInHotbar(Items.END_CRYSTAL);
                           if (n2 != -1 && (Boolean)this.silentSwap.getObject()) {
                              this.getMc().player.getInventory().selectedSlot = n2;
                           }

                           ClientPlayerInteractionManager clientPlayerInteractionManager = this.getMc().interactionManager;
                           clientPlayerInteractionManager.interactBlock(this.getMc().player, Hand.MAIN_HAND, blockHitResult);
                           this.getMc().player.getInventory().selectedSlot = n;
                           this.pos = blockHitResult.getBlockPos();
                        }
                     }
                  }

                  this.timer.reset();
               }
            }
         }
      }
   }

   @EventListener
   public void event(Render2DEvent event) {
      if (this.isEnabled()
         && ((String)this.mode.getObject()).equals("Blatant")
         && this.getMc().player != null
         && this.getMc().world != null
         && this.getMc().interactionManager != null
         && this.getMc().currentScreen == null
         && this.getMc().isWindowFocused()
         && !this.getMc().player.isUsingItem()
         && (this.getMc().player.isOnGround() || (Boolean)this.inAir.getObject())
         && (!(Boolean)this.pauseOnKill.getObject() || !OneLineUtil.isInvalidPlayer())) {
         if (this.getMc().crosshairTarget instanceof BlockHitResult hit && hit.getType() == Type.BLOCK) {
            BlockState state = this.getMc().world.getBlockState(hit.getBlockPos());
            if (!state.isOf(Blocks.OBSIDIAN) && !state.isOf(Blocks.BEDROCK)) {
               this.pos = null;
               return;
            }

            this.pos = hit.getBlockPos().toImmutable();
         } else {
            if (!(this.getMc().crosshairTarget instanceof EntityHitResult hit) || !(hit.getEntity() instanceof EndCrystalEntity crystal)) {
               this.pos = null;
               return;
            }

            this.pos = crystal.getBlockPos().down();
         }

         if (this.pos != null) {
            for (Entity entity : this.getMc().world.getOtherEntities(this.getMc().player, new Box(this.pos.up()).expand(1.0))) {
               if (entity instanceof EndCrystalEntity crystal && crystal.isAlive() && crystal.getPos().distanceTo(this.pos.up().toCenterPos()) < 1.0) {
                  if (this.getMc().player.getEyePos().distanceTo(crystal.getBoundingBox().getCenter()) > this.getMc().player.getEntityInteractionRange()) {
                     return;
                  }

                  if (!this.getMc().player.canSee(crystal)) {
                     return;
                  }

                  this.placedAt = 0L;
                  if (this.attackedId != crystal.getId() || System.currentTimeMillis() - this.attackedAt >= 250L) {
                     this.getMc().interactionManager.attackEntity(this.getMc().player, crystal);
                     this.getMc().player.swingHand(Hand.MAIN_HAND);
                     this.attackedId = crystal.getId();
                     this.attackedAt = System.currentTimeMillis();
                  }

                  return;
               }
            }

            this.attackedId = -1;
            if (!(this.getMc().player.getEyePos().distanceTo(this.pos.up().toCenterPos()) > this.getMc().player.getBlockInteractionRange())
               && this.getMc().world.getBlockState(this.pos.up()).isAir()
               && this.getMc().world.getBlockState(this.pos.up(2)).isAir()
               && !BlockUtil.INSTANCE.isCollidesEntity(this.pos.up())
               && System.currentTimeMillis() - this.placedAt >= 150L) {
               BlockState baseState = this.getMc().world.getBlockState(this.pos);
               if (baseState.isOf(Blocks.OBSIDIAN) || baseState.isOf(Blocks.BEDROCK)) {
                  int previous = this.getMc().player.getInventory().selectedSlot;
                  Hand hand = this.getMc().player.getOffHandStack().isOf(Items.END_CRYSTAL) ? Hand.OFF_HAND : Hand.MAIN_HAND;
                  Integer crystalSlot = InventoryUtil.INSTANCE.findItemInHotbar(Items.END_CRYSTAL);
                  if (hand != Hand.MAIN_HAND
                     || this.getMc().player.getMainHandStack().isOf(Items.END_CRYSTAL)
                     || (Boolean)this.silentSwap.getObject() && crystalSlot != null && crystalSlot >= 0) {
                     try {
                        if (hand == Hand.MAIN_HAND && (Boolean)this.silentSwap.getObject() && crystalSlot != null && crystalSlot >= 0) {
                           this.getMc().player.getInventory().selectedSlot = crystalSlot;
                        }

                        this.placedAt = System.currentTimeMillis();
                        ActionResult result = this.getMc()
                           .interactionManager
                           .interactBlock(
                              this.getMc().player, hand, new BlockHitResult(this.pos.up().toCenterPos().add(0.0, -0.5, 0.0), Direction.UP, this.pos, false)
                           );
                        if (result.shouldSwingHand()) {
                           this.getMc().player.swingHand(hand);
                        }
                     } finally {
                        this.getMc().player.getInventory().selectedSlot = previous;
                        ((IClientPlayerInteractionManager)this.getMc().interactionManager).prestige$syncSelectedSlot();
                     }
                  }
               }
            }
         }
      }
   }
}
