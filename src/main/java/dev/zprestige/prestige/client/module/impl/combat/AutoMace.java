package dev.zprestige.prestige.client.module.impl.combat;

import dev.zprestige.prestige.api.mixin.IClientPlayerInteractionManager;
import dev.zprestige.prestige.client.Prestige.Companion;
import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.Phase;
import dev.zprestige.prestige.client.event.impl.MoveEvent;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.BooleanSetting;
import dev.zprestige.prestige.client.setting.impl.FloatSetting;
import dev.zprestige.prestige.client.util.impl.MaceFallGate;
import dev.zprestige.prestige.client.util.impl.MaceSelection;
import dev.zprestige.prestige.client.util.impl.Rotation;
import dev.zprestige.prestige.client.util.impl.RotationUtil;
import java.util.Optional;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry.Reference;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;

public class AutoMace extends Module {
   public final BooleanSetting trigger;
   public final BooleanSetting silentAim;
   public final FloatSetting minimumFall;
   public final BooleanSetting breachPriorize;
   public final BooleanSetting autoChestplate;
   private final MaceFallGate gate = new MaceFallGate();
   private LivingEntity pending;
   private boolean manualRequested;

   public AutoMace() {
      super("Auto Mace", Category.Combat, "Swaps to a mace and attacks during a configured fall, without waiting for attack cooldown");
      this.trigger = this.setting("Trigger", true).description("Automatically attacks a detected target; disabled requires your attack click");
      this.silentAim = this.setting("Silent Aim", false).description("Aims at a reachable visible entity without moving the camera");
      this.minimumFall = this.setting("Min Fall Distance", 1.5F, 0.0F, 20.0F)
         .description("Minimum actual fall distance in blocks; attack cooldown does not block a hit");
      this.breachPriorize = this.setting("Breach Priorize", false).description("Prefer Breach maces; disabled prefers Wind Burst");
      this.autoChestplate = this.setting("Auto Chestplate", false)
         .description("Replaces an equipped elytra with an inventory chestplate when preparing a reachable mace hit");
   }

   public void onEnable() {
      this.resetState();
   }

   public void onDisable() {
      this.resetState();
   }

   private void resetState() {
      this.gate.reset();
      this.pending = null;
      this.manualRequested = false;
   }

   private boolean contextReady() {
      return this.isEnabled()
         && this.getMc().player != null
         && this.getMc().world != null
         && this.getMc().interactionManager != null
         && this.getMc().player.isAlive()
         && !this.getMc().player.isSpectator()
         && this.getMc().currentScreen == null
         && this.getMc().isWindowFocused()
         && !this.getMc().player.isUsingItem();
   }

   private boolean falling() {
      ClientPlayerEntity player = this.getMc().player;
      return !player.isOnGround()
         && player.getVelocity().y < 0.0
         && player.fallDistance >= (Float)this.minimumFall.getObject()
         && !player.isTouchingWater()
         && !player.isInLava()
         && !player.isClimbing()
         && !player.hasVehicle()
         && !player.isFallFlying();
   }

   private Vec3d aimPoint(Entity entity) {
      Box box = entity.getBoundingBox();
      Vec3d eye = this.getMc().player.getEyePos();
      return new Vec3d(
         MathHelper.clamp(eye.x, box.minX + 0.05, box.maxX - 0.05),
         MathHelper.clamp(eye.y, box.minY + 0.05, box.maxY - 0.05),
         MathHelper.clamp(eye.z, box.minZ + 0.05, box.maxZ - 0.05)
      );
   }

   private boolean valid(Entity entity) {
      if (entity instanceof LivingEntity living && living.isAlive() && entity != this.getMc().player && !entity.isSpectator()) {
         if (!(
            entity instanceof PlayerEntity player
               && (
                  player.getAbilities().creativeMode
                     || Companion.getSocialsManager().isFriend(player.getNameForScoreboard())
                     || !Companion.getAntiBotManager().isNotBot(player)
               )
         )) {
            Vec3d point = this.aimPoint(entity);
            return point.squaredDistanceTo(this.getMc().player.getEyePos()) > Math.pow(this.getMc().player.getEntityInteractionRange(), 2.0)
               ? false
               : this.getMc()
                     .world
                     .raycast(new RaycastContext(this.getMc().player.getEyePos(), point, ShapeType.COLLIDER, FluidHandling.NONE, this.getMc().player))
                     .getType()
                  == Type.MISS;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private LivingEntity findTarget() {
      if (this.getMc().crosshairTarget instanceof EntityHitResult hit && this.valid(hit.getEntity())) {
         return (LivingEntity)hit.getEntity();
      } else {
         if (!(Boolean)this.silentAim.getObject()) {
            return null;
         }

         double reach = this.getMc().player.getEntityInteractionRange();
         LivingEntity best = null;
         double distance = Double.POSITIVE_INFINITY;

         for (Entity entity : this.getMc().world.getOtherEntities(this.getMc().player, this.getMc().player.getBoundingBox().expand(reach))) {
            if (this.valid(entity)) {
               double current = this.aimPoint(entity).squaredDistanceTo(this.getMc().player.getEyePos());
               if (current < distance) {
                  distance = current;
                  best = (LivingEntity)entity;
               }
            }
         }

         return best;
      }
   }

   public static boolean handleManualAttack() {
      if (Companion.getSelfDestructed()) {
         return false;
      }

      for (Module module : Companion.getModuleManager().getModules()) {
         if (module instanceof AutoMace mace && mace.contextReady() && mace.readyToPrepare() && mace.findMace() >= 0 && mace.findTarget() != null) {
            mace.manualRequested = true;
            return true;
         }
      }

      return false;
   }

   @EventListener
   public void event(MoveEvent event) {
      if (this.isEnabled()) {
         if (!this.contextReady()) {
            this.resetState();
         } else {
            this.gate.update(this.getMc().player.fallDistance, this.getMc().player.isOnGround());
            if (event.getPhase() == Phase.PRE) {
               this.pending = null;
               if (!this.readyToPrepare() || !(Boolean)this.trigger.getObject() && !this.manualRequested) {
                  this.manualRequested = false;
                  return;
               }

               boolean requested = this.manualRequested;
               this.manualRequested = false;
               LivingEntity target = this.findTarget();
               if (target == null) {
                  return;
               }

               int slot = this.findMace();
               if (slot < 0) {
                  return;
               }

               if ((Boolean)this.autoChestplate.getObject() && this.equipChestplate()) {
                  this.manualRequested = requested;
                  return;
               }

               if (!this.falling() || !this.gate.ready(this.getMc().player.fallDistance, (Float)this.minimumFall.getObject(), target.getId())) {
                  return;
               }

               this.getMc().player.getInventory().selectedSlot = slot;
               this.pending = target;
               if ((Boolean)this.silentAim.getObject()) {
                  Rotation rotation = RotationUtil.INSTANCE.getNeededRotations(this.aimPoint(target));
                  event.setYaw(rotation.getYaw());
                  event.setPitch(rotation.getPitch());
                  event.setCancelled();
               }
            } else if (event.getPhase() == Phase.POST && this.pending != null) {
               LivingEntity target = this.pending;
               this.pending = null;
               if ((Boolean)this.silentAim.getObject()) {
                  event.setCancelled();
               }

               if (!this.falling()
                  || !this.valid(target)
                  || !this.getMc().player.getMainHandStack().isOf(Items.MACE)
                  || !this.gate.ready(this.getMc().player.fallDistance, (Float)this.minimumFall.getObject(), target.getId())
                  || !this.aimHits(target)) {
                  return;
               }

               ((IClientPlayerInteractionManager)this.getMc().interactionManager).prestige$syncSelectedSlot();
               this.gate.mark(target.getId());
               this.getMc().interactionManager.attackEntity(this.getMc().player, target);
               this.getMc().player.swingHand(Hand.MAIN_HAND);
            }
         }
      }
   }

   private boolean aimHits(Entity target) {
      Vec3d start = this.getMc().player.getEyePos();
      Vec3d end = start.add(this.getMc().player.getRotationVec(1.0F).multiply(this.getMc().player.getEntityInteractionRange()));
      Optional<Vec3d> hit = target.getBoundingBox().expand(target.getTargetingMargin()).raycast(start, end);
      if (hit.isEmpty()) {
         return false;
      }

      double distance = start.squaredDistanceTo(hit.get());

      for (Entity other : this.getMc().world.getOtherEntities(this.getMc().player, new Box(start, end).expand(0.1))) {
         if (other != target && other instanceof LivingEntity && other.isAlive() && !other.isSpectator()) {
            Optional<Vec3d> obstruction = other.getBoundingBox().expand(other.getTargetingMargin()).raycast(start, end);
            if (obstruction.isPresent() && start.squaredDistanceTo(obstruction.get()) < distance) {
               return false;
            }
         }
      }

      return true;
   }

   private boolean readyToPrepare() {
      if (this.falling()) {
         return true;
      }

      ClientPlayerEntity player = this.getMc().player;
      return (Boolean)this.autoChestplate.getObject()
         && player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)
         && player.isFallFlying()
         && player.getVelocity().y < 0.0
         && !player.isOnGround()
         && !player.hasVehicle()
         && !player.isTouchingWater()
         && !player.isInLava();
   }

   private int findMace() {
      Registry<Enchantment> enchants = this.getMc().world.getRegistryManager().get(RegistryKeys.ENCHANTMENT);
      Reference<Enchantment> wind = enchants.entryOf(Enchantments.WIND_BURST);
      Reference<Enchantment> breach = enchants.entryOf(Enchantments.BREACH);
      int[] winds = new int[9];
      int[] breaches = new int[9];

      for (int i = 0; i < 9; i++) {
         ItemStack stack = this.getMc().player.getInventory().getStack(i);
         winds[i] = stack.isOf(Items.MACE) ? EnchantmentHelper.getLevel(wind, stack) : -1;
         breaches[i] = stack.isOf(Items.MACE) ? EnchantmentHelper.getLevel(breach, stack) : -1;
      }

      return MaceSelection.choose(winds, breaches, (Boolean)this.breachPriorize.getObject(), this.getMc().player.getInventory().selectedSlot);
   }

   private boolean equipChestplate() {
      ClientPlayerEntity player = this.getMc().player;
      if (player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)
         && player.currentScreenHandler == player.playerScreenHandler
         && player.playerScreenHandler.getCursorStack().isEmpty()) {
         Slot chest = null;
         Slot source = null;
         double best = -1.0;

         for (Slot slot : player.playerScreenHandler.slots) {
            if (slot.inventory == player.getInventory()) {
               if (slot.getIndex() == 38) {
                  chest = slot;
               }

               if (slot.getIndex() >= 0
                  && slot.getIndex() < 36
                  && slot.getStack().getItem() instanceof ArmorItem armor
                  && armor.getSlotType() == EquipmentSlot.CHEST
                  && slot.canTakeItems(player)) {
                  double score = armor.getProtection() * 10 + armor.getToughness();
                  if (score > best) {
                     best = score;
                     source = slot;
                  }
               }
            }
         }

         if (source != null && chest != null && chest.canTakeItems(player) && chest.canInsert(source.getStack())) {
            int syncId = player.playerScreenHandler.syncId;
            this.getMc().interactionManager.clickSlot(syncId, source.id, 0, SlotActionType.PICKUP, player);
            this.getMc().interactionManager.clickSlot(syncId, chest.id, 0, SlotActionType.PICKUP, player);
            if (!player.playerScreenHandler.getCursorStack().isEmpty()) {
               this.getMc().interactionManager.clickSlot(syncId, source.id, 0, SlotActionType.PICKUP, player);
            }

            if (player.getEquippedStack(EquipmentSlot.CHEST).getItem() instanceof ArmorItem) {
               player.stopFallFlying();
               return true;
            } else {
               return false;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }
}
