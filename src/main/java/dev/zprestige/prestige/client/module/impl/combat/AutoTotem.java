package dev.zprestige.prestige.client.module.impl.combat;

import dev.zprestige.prestige.api.mixin.IHandledScreen;
import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.impl.TickEvent;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.BooleanSetting;
import dev.zprestige.prestige.client.setting.impl.DragSetting;
import dev.zprestige.prestige.client.setting.impl.IntSetting;
import dev.zprestige.prestige.client.setting.impl.MultipleSetting;
import dev.zprestige.prestige.client.ui.drawables.gui.screens.impl.AutoTotemScreen;
import dev.zprestige.prestige.client.util.impl.TimerUtil;
import dev.zprestige.prestige.client.util.impl.TotemHotbarRefill;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

public class AutoTotem extends Module {
   public DragSetting delay = this.setting("Delay", 30.0F, 50.0F, 0.0F, 300.0F).description("Delay between each action");
   public MultipleSetting multipleSetting = this.setting(
         "Actions", new String[]{"Double Hand", "Open Inventory", "Switch", "Close Inventory", "Refill Hotbar"}, new Boolean[]{true, true, true, true, false}
      )
      .description("Actions to perform");
   public BooleanSetting silentInventory = this.setting("Silent Inventory", false)
      .description("Equips and refills without opening or closing the inventory screen");
   public BooleanSetting legit = this.setting("Legit", false)
      .invokeVisibility(value -> !(Boolean)this.silentInventory.getObject())
      .description("Switches ONLY when hovering over a totem.");
   public IntSetting totemSlot = this.setting("Totem Slot", 8, 1, 9)
      .invokeVisibility(value -> !this.multipleSetting.getValue("Refill Hotbar"))
      .description("Single spare slot when hotbar refill is disabled");
   public IntSetting hotbarStart = this.setting("Hotbar Start Slot", 1, 1, 9)
      .invokeVisibility(value -> this.multipleSetting.getValue("Refill Hotbar"))
      .description("First hotbar slot to refill");
   public IntSetting hotbarEnd = this.setting("Hotbar End Slot", 9, 1, 9)
      .invokeVisibility(value -> this.multipleSetting.getValue("Refill Hotbar"))
      .description("Last hotbar slot to refill");
   public TimerUtil timer = new TimerUtil();
   public boolean bruh;

   public AutoTotem() {
      super("Auto Totem", Category.Combat, "Automatically equips and replenishes totems");
   }

   public void onEnable() {
      this.bruh = false;
      this.reset();
   }

   public void onDisable() {
      this.bruh = false;
   }

   @EventListener
   public void event(TickEvent event) {
      if (this.isEnabled()) {
         if (this.getMc().player == null || this.getMc().world == null || this.getMc().interactionManager == null) {
            this.bruh = false;
         } else if (this.getMc().player.getAbilities().creativeMode || this.getMc().player.isSpectator()) {
            this.bruh = false;
         } else if (this.getMc().isWindowFocused() && this.getMc().player.isAlive()) {
            if (this.getMc().currentScreen == null || this.getMc().currentScreen instanceof InventoryScreen) {
               boolean offhandReady = this.getMc().player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING);
               Slot available = this.findTotem(false);
               boolean refillEnabled = this.multipleSetting.getValue("Refill Hotbar");
               boolean needsRefill = refillEnabled && this.findRefillSource() != null && this.refillTarget() >= 0;
               if (!this.bruh) {
                  if ((offhandReady || available == null) && !needsRefill) {
                     return;
                  }

                  this.bruh = true;
                  this.reset();
               }

               if (this.timer.delay(this.delay)
                  && (
                     !this.getMc().player.isUsingItem()
                        || !this.getMc().player.getMainHandStack().isOf(Items.SHIELD) && !this.getMc().player.getOffHandStack().isOf(Items.SHIELD)
                  )) {
                  if (this.getMc().player.currentScreenHandler == this.getMc().player.playerScreenHandler
                     && this.getMc().player.playerScreenHandler.getCursorStack().isEmpty()) {
                     Slot hotbarTotem = this.findTotem(true);
                     Slot doubleHandTotem = this.findDoubleHandTotem();
                     if (!offhandReady
                        && doubleHandTotem != null
                        && this.multipleSetting.getValue("Double Hand")
                        && this.getMc().player.getInventory().selectedSlot != doubleHandTotem.getIndex()) {
                        this.getMc().player.getInventory().selectedSlot = doubleHandTotem.getIndex();
                        this.reset();
                     } else if (!(Boolean)this.silentInventory.getObject() && !(this.getMc().currentScreen instanceof InventoryScreen)) {
                        if (this.getMc().currentScreen == null
                           && (!offhandReady && available != null || needsRefill)
                           && this.multipleSetting.getValue("Open Inventory")) {
                           this.getMc().getTutorialManager().onInventoryOpened();
                           this.getMc()
                              .setScreen(
                                 (Screen)(this.multipleSetting.getValue("Switch")
                                    ? new AutoTotemScreen(this, this.getMc().player)
                                    : new InventoryScreen(this.getMc().player))
                              );
                           this.reset();
                        } else if ((offhandReady || available == null) && !needsRefill) {
                           this.bruh = false;
                        }
                     } else {
                        if (this.multipleSetting.getValue("Switch")) {
                           Slot source = this.legit.getObject() && !this.silentInventory.getObject()
                              ? ((IHandledScreen)this.getMc().currentScreen).getFocusedSlot()
                              : available;
                           if (this.isInventoryTotem(source)) {
                              if (!offhandReady) {
                                 this.swap(source, 40);
                                 return;
                              }

                              if (!refillEnabled && hotbarTotem == null) {
                                 this.swap(source, (Integer)this.totemSlot.getObject() - 1);
                                 return;
                              }
                           }
                        }

                        if (needsRefill && (offhandReady || !this.multipleSetting.getValue("Switch"))) {
                           Slot source = this.legit.getObject() && !this.silentInventory.getObject()
                              ? ((IHandledScreen)this.getMc().currentScreen).getFocusedSlot()
                              : this.findRefillSource();
                           int destination = this.refillTarget();
                           if (this.isInventoryTotem(source) && source.getIndex() >= 9 && destination >= 0) {
                              this.swap(source, destination);
                              return;
                           }
                        }

                        boolean offhandDone = offhandReady || refillEnabled && !this.multipleSetting.getValue("Switch");
                        boolean hotbarDone = refillEnabled ? !needsRefill : hotbarTotem != null || available == null;
                        if (offhandDone && hotbarDone) {
                           if (!(Boolean)this.silentInventory.getObject() && this.multipleSetting.getValue("Close Inventory")) {
                              this.getMc().player.closeScreen();
                           }

                           this.bruh = false;
                           this.reset();
                        } else if (available == null) {
                           this.bruh = false;
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private boolean isInventoryTotem(Slot slot) {
      return slot != null
         && slot.inventory == this.getMc().player.getInventory()
         && slot.getIndex() >= 0
         && slot.getIndex() < 36
         && slot.getStack().isOf(Items.TOTEM_OF_UNDYING);
   }

   private Slot findTotem(boolean hotbarOnly) {
      for (Slot slot : this.getMc().player.playerScreenHandler.slots) {
         if (this.isInventoryTotem(slot) && (!hotbarOnly || slot.getIndex() < 9)) {
            return slot;
         }
      }

      return null;
   }

   private Slot findRefillSource() {
      for (Slot slot : this.getMc().player.playerScreenHandler.slots) {
         if (this.isInventoryTotem(slot) && slot.getIndex() >= 9) {
            return slot;
         }
      }

      return null;
   }

   private Slot findDoubleHandTotem() {
      int start = this.multipleSetting.getValue("Refill Hotbar") ? (Integer)this.hotbarStart.getObject() : (Integer)this.totemSlot.getObject();
      int end = this.multipleSetting.getValue("Refill Hotbar") ? (Integer)this.hotbarEnd.getObject() : start;
      boolean[] totems = new boolean[9];

      for (int i = 0; i < 9; i++) {
         totems[i] = this.getMc().player.getInventory().getStack(i).isOf(Items.TOTEM_OF_UNDYING);
      }

      int preferred = TotemHotbarRefill.handSlot(totems, start, end, this.getMc().player.getInventory().selectedSlot);

      for (Slot slot : this.getMc().player.playerScreenHandler.slots) {
         if (this.isInventoryTotem(slot) && slot.getIndex() == preferred) {
            return slot;
         }
      }

      return null;
   }

   private int refillTarget() {
      boolean[] totems = new boolean[9];
      boolean[] empty = new boolean[9];

      for (int slot = 0; slot < 9; slot++) {
         ItemStack stack = this.getMc().player.getInventory().getStack(slot);
         totems[slot] = stack.isOf(Items.TOTEM_OF_UNDYING);
         empty[slot] = stack.isEmpty();
      }

      return TotemHotbarRefill.target(totems, empty, (Integer)this.hotbarStart.getObject(), (Integer)this.hotbarEnd.getObject());
   }

   private void swap(Slot source, int destination) {
      this.getMc()
         .interactionManager
         .clickSlot(this.getMc().player.playerScreenHandler.syncId, source.id, destination, SlotActionType.SWAP, this.getMc().player);
      if (destination >= 0 && destination < 9 && this.multipleSetting.getValue("Double Hand")) {
         Slot preferred = this.findDoubleHandTotem();
         if (preferred != null) {
            this.getMc().player.getInventory().selectedSlot = preferred.getIndex();
         }
      }

      this.reset();
   }

   boolean reset() {
      this.delay.setValue(this.delay.getRandomValue());
      this.timer.reset();
      return true;
   }
}
