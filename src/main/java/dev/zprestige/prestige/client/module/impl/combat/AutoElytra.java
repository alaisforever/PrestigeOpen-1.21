package dev.zprestige.prestige.client.module.impl.combat;

import dev.zprestige.prestige.api.mixin.IClientPlayerInteractionManager;
import dev.zprestige.prestige.client.Prestige.Companion;
import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.impl.KeyEvent;
import dev.zprestige.prestige.client.event.impl.TickEvent;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.BooleanSetting;
import dev.zprestige.prestige.client.setting.impl.DragSetting;
import dev.zprestige.prestige.client.util.impl.AnchorMacroPacer;
import dev.zprestige.prestige.client.util.impl.ElytraBoostRequest;
import dev.zprestige.prestige.client.util.impl.ElytraLaunchSequence;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ElytraItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket.Mode;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;

public class AutoElytra extends Module {
   public final BooleanSetting fireworkOnSpace;
   public final BooleanSetting fireworkOnKey;
   public final DragSetting fireworkDelay;
   public final DragSetting equipDelay;
   private final AnchorMacroPacer equipTimer = new AnchorMacroPacer();
   private final ElytraBoostRequest boost = new ElytraBoostRequest();
   private final ElytraBoostRequest keyBoost = new ElytraBoostRequest();
   private final ElytraLaunchSequence launch = new ElytraLaunchSequence();
   private boolean launchRequested;
   private final AutoElytra.RestoreTask restoreTask = new AutoElytra.RestoreTask();
   private ClientPlayerEntity owner;
   private ClientWorld world;
   private ItemStack originalChest;
   private int originalSlot = -1;
   private boolean equippedByUs;
   private boolean equipmentReady;
   private boolean restoreQueued;
   private boolean restoreListening;

   public AutoElytra() {
      super("Auto Elytra", Category.Combat, "Equips an elytra until toggled off and optionally boosts on Space");
      this.fireworkOnSpace = this.setting("Firework On Space", true).description("Uses one firework per Space press while gliding");
      this.fireworkOnKey = this.setting("Firework On Key", false).description("When activated: equips, jumps, starts gliding and uses one rocket");
      this.fireworkDelay = this.setting("Firework Delay", 100.0F, 100.0F, 0.0F, 1000.0F)
         .invokeVisibility(value -> (Boolean)this.fireworkOnSpace.getObject() || (Boolean)this.fireworkOnKey.getObject())
         .description("Milliseconds before Space or automatic launch boost");
      this.equipDelay = this.setting("Equip Delay", 30.0F, 50.0F, 0.0F, 1000.0F).description("Milliseconds before equipping the elytra");
   }

   public void onEnable() {
      this.boost.reset();
      this.equipDelay.setValue();
      this.equipTimer.reset();
      this.equipmentReady = false;
      if (!this.restoreQueued) {
         this.forgetEquipment();
      }

      this.launch.cancel();
      this.keyBoost.reset();
      this.launchRequested = (Boolean)this.fireworkOnKey.getObject();
   }

   public void onDisable() {
      this.boost.reset();
      this.launch.cancel();
      this.keyBoost.reset();
      this.launchRequested = false;
      if (!this.equippedByUs) {
         this.forgetEquipment();
      } else {
         this.restoreQueued = true;
         if (this.tryRestore()) {
            this.stopRestoreListener();
         } else if (!this.restoreListening) {
            Companion.getEventBus().registerListener(this.restoreTask);
            this.restoreListening = true;
         }
      }
   }

   @EventListener
   public void event(TickEvent event) {
      if (this.isEnabled()) {
         if (this.restoreQueued) {
            if (!this.tryRestore()) {
               return;
            }

            this.stopRestoreListener();
         }

         if (this.getMc().player != null && this.getMc().world != null) {
            if (this.owner != this.getMc().player || this.world != this.getMc().world) {
               if (this.owner != null) {
                  this.launch.cancel();
                  this.keyBoost.reset();
                  this.launchRequested = false;
               }

               this.forgetEquipment();
               this.owner = this.getMc().player;
               this.world = this.getMc().world;
               this.equipTimer.reset();
            }

            if (!this.inventoryReady()) {
               this.boost.reset();
               this.keyBoost.reset();
               this.launch.cancel();
            } else if (!this.equipmentReady) {
               if (this.equipTimer.ready(this.equipDelay.getValue())) {
                  this.equip();
               }
            } else if (this.getMc().currentScreen == null && this.chest().isOf(Items.ELYTRA)) {
               if (!(Boolean)this.fireworkOnKey.getObject()) {
                  this.launchRequested = false;
                  this.launch.cancel();
                  this.keyBoost.reset();
               } else {
                  if (this.launchRequested) {
                     this.launch.start();
                     this.launchRequested = false;
                  }

                  if (!this.getMc().player.hasVehicle() && !this.getMc().player.isTouchingWater() && !this.getMc().player.isInLava()) {
                     switch (this.launch.next(this.getMc().player.isOnGround(), this.getMc().player.isFallFlying(), this.getMc().player.getVelocity().y < 0.0)) {
                        case JUMP:
                           this.getMc().player.jump();
                           break;
                        case START_GLIDING:
                           if (this.getMc().player.checkFallFlying()) {
                              this.getMc().player.networkHandler.sendPacket(new ClientCommandC2SPacket(this.getMc().player, Mode.START_FALL_FLYING));
                           } else {
                              this.launch.cancel();
                           }
                           break;
                        case BOOST:
                           this.fireworkDelay.setValue();
                           this.keyBoost.press(this.fireworkDelay.getValue());
                        case NONE:
                     }
                  } else {
                     this.launch.cancel();
                     this.keyBoost.reset();
                  }
               }

               if (this.keyBoost.consume(this.getMc().player.isFallFlying())) {
                  this.boost.reset();
                  this.useFirework();
               }

               if (this.getMc().player.isOnGround()) {
                  this.keyBoost.reset();
               }

               if ((Boolean)this.fireworkOnSpace.getObject()
                  && this.getMc().currentScreen == null
                  && !this.getMc().player.isOnGround()
                  && this.chest().isOf(Items.ELYTRA)) {
                  if (this.boost.consume(this.getMc().player.isFallFlying())) {
                     this.useFirework();
                  }
               } else {
                  this.boost.reset();
               }
            } else {
               this.boost.reset();
               this.keyBoost.reset();
               this.launch.cancel();
            }
         } else {
            this.boost.reset();
            this.keyBoost.reset();
            this.launch.cancel();
            this.launchRequested = false;
         }
      }
   }

   @EventListener
   public void event(KeyEvent event) {
      if (this.isEnabled()
         && (Boolean)this.fireworkOnSpace.getObject()
         && event.getKey() == 32
         && event.getAction() == 1
         && this.equipmentReady
         && this.getMc().player != null
         && this.getMc().currentScreen == null
         && this.getMc().isWindowFocused()
         && !this.getMc().player.isOnGround()
         && this.chest().isOf(Items.ELYTRA)) {
         this.fireworkDelay.setValue();
         this.boost.press(this.fireworkDelay.getValue());
      }
   }

   private boolean inventoryReady() {
      return this.getMc().player != null
         && this.getMc().world != null
         && this.getMc().interactionManager != null
         && this.getMc().player.isAlive()
         && !this.getMc().player.isSpectator()
         && this.getMc().isWindowFocused()
         && !this.getMc().player.isUsingItem()
         && (this.getMc().currentScreen == null || this.getMc().currentScreen instanceof InventoryScreen)
         && this.getMc().player.currentScreenHandler == this.getMc().player.playerScreenHandler
         && this.getMc().player.playerScreenHandler.getCursorStack().isEmpty();
   }

   private ItemStack chest() {
      return this.getMc().player.getEquippedStack(EquipmentSlot.CHEST);
   }

   private Slot inventorySlot(int index) {
      for (Slot slot : this.getMc().player.playerScreenHandler.slots) {
         if (slot.inventory == this.getMc().player.getInventory() && slot.getIndex() == index) {
            return slot;
         }
      }

      return null;
   }

   private void equip() {
      if (this.chest().isOf(Items.ELYTRA)) {
         this.equipmentReady = true;
      } else {
         for (int index = 0; index < 36; index++) {
            Slot source = this.inventorySlot(index);
            if (source != null && source.getStack().isOf(Items.ELYTRA) && ElytraItem.isUsable(source.getStack())) {
               ItemStack previous = this.chest().copy();
               if (!this.swapChest(source)) {
                  return;
               }

               this.originalChest = previous;
               this.originalSlot = index;
               this.equippedByUs = true;
               this.equipmentReady = true;
               return;
            }
         }
      }
   }

   private boolean swapChest(Slot source) {
      Slot armor = this.inventorySlot(38);
      if (source != null
         && armor != null
         && source.canTakeItems(this.getMc().player)
         && armor.canTakeItems(this.getMc().player)
         && (source.getStack().isEmpty() || armor.canInsert(source.getStack()))) {
         if (source.getStack().isEmpty()) {
            this.click(armor, 0, SlotActionType.PICKUP);
            if (!this.getMc().player.playerScreenHandler.getCursorStack().isEmpty()) {
               this.click(source, 0, SlotActionType.PICKUP);
            }
         } else {
            this.click(source, 0, SlotActionType.PICKUP);
            this.click(armor, 0, SlotActionType.PICKUP);
            if (!this.getMc().player.playerScreenHandler.getCursorStack().isEmpty()) {
               this.click(source, 0, SlotActionType.PICKUP);
            }
         }

         return this.getMc().player.playerScreenHandler.getCursorStack().isEmpty();
      } else {
         return false;
      }
   }

   private void click(Slot slot, int button, SlotActionType action) {
      this.getMc().interactionManager.clickSlot(this.getMc().player.playerScreenHandler.syncId, slot.id, button, action, this.getMc().player);
   }

   private boolean tryRestore() {
      if (this.getMc().player != this.owner || this.getMc().world != this.world || this.owner == null || !this.owner.isAlive()) {
         this.forgetEquipment();
         return true;
      }

      if (!this.inventoryReady()) {
         return false;
      }

      if (!this.chest().isOf(Items.ELYTRA)) {
         this.forgetEquipment();
         return true;
      }

      Slot destination = this.inventorySlot(this.originalSlot);
      if (!this.matchesOriginal(destination)) {
         destination = null;

         for (int i = 0; i < 36; i++) {
            Slot slot = this.inventorySlot(i);
            if (this.matchesOriginal(slot)) {
               destination = slot;
               break;
            }
         }
      }

      if (destination != null && this.swapChest(destination)) {
         if (this.originalChest.isEmpty() ? this.chest().isEmpty() : ItemStack.areItemsAndComponentsEqual(this.chest(), this.originalChest)) {
            this.forgetEquipment();
            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private boolean matchesOriginal(Slot slot) {
      return slot != null
         && this.originalChest != null
         && (this.originalChest.isEmpty() ? slot.getStack().isEmpty() : ItemStack.areItemsAndComponentsEqual(slot.getStack(), this.originalChest));
   }

   private void forgetEquipment() {
      this.boost.reset();
      this.owner = null;
      this.world = null;
      this.originalChest = null;
      this.originalSlot = -1;
      this.equippedByUs = this.equipmentReady = this.restoreQueued = false;
   }

   private void stopRestoreListener() {
      if (this.restoreListening) {
         Companion.getEventBus().unregisterListener(this.restoreTask);
         this.restoreListening = false;
      }
   }

   private void useFirework() {
      if (this.inventoryReady() && this.getMc().player.isFallFlying()) {
         if (this.getMc().player.getOffHandStack().isOf(Items.FIREWORK_ROCKET)) {
            this.interactRocket(Hand.OFF_HAND);
         } else {
            int selected = this.getMc().player.getInventory().selectedSlot;
            Slot source = null;
            if (this.getMc().player.getMainHandStack().isOf(Items.FIREWORK_ROCKET)) {
               this.interactRocket(Hand.MAIN_HAND);
            } else {
               for (int index = 0; index < 36; index++) {
                  Slot slot = this.inventorySlot(index);
                  if (slot != null && slot.getStack().isOf(Items.FIREWORK_ROCKET)) {
                     source = slot;
                     break;
                  }
               }

               if (source != null) {
                  boolean swappedInventory = source.getIndex() >= 9;

                  try {
                     if (swappedInventory) {
                        this.click(source, selected, SlotActionType.SWAP);
                     } else {
                        this.getMc().player.getInventory().selectedSlot = source.getIndex();
                     }

                     if (this.getMc().player.getMainHandStack().isOf(Items.FIREWORK_ROCKET)) {
                        this.interactRocket(Hand.MAIN_HAND);
                     }
                  } finally {
                     if (swappedInventory) {
                        this.click(source, selected, SlotActionType.SWAP);
                     }

                     this.getMc().player.getInventory().selectedSlot = selected;
                     ((IClientPlayerInteractionManager)this.getMc().interactionManager).prestige$syncSelectedSlot();
                  }
               }
            }
         }
      }
   }

   private void interactRocket(Hand hand) {
      ActionResult result = this.getMc().interactionManager.interactItem(this.getMc().player, hand);
      if (result.shouldSwingHand()) {
         this.getMc().player.swingHand(hand);
      }
   }

   public final class RestoreTask {
      @EventListener
      public void event(TickEvent event) {
         if (!AutoElytra.this.restoreQueued || AutoElytra.this.tryRestore()) {
            AutoElytra.this.stopRestoreListener();
         }
      }
   }
}
