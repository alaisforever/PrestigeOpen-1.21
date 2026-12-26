package dev.zprestige.prestige.client.module.impl.movement;

import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.impl.Render2DEvent;
import dev.zprestige.prestige.client.event.impl.TickEvent;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.BooleanSetting;
import dev.zprestige.prestige.client.setting.impl.DragSetting;
import dev.zprestige.prestige.client.setting.impl.FloatSetting;
import dev.zprestige.prestige.client.setting.impl.ModeSetting;
import dev.zprestige.prestige.client.util.impl.InventoryUtil;
import dev.zprestige.prestige.client.util.impl.PacketUtil;
import dev.zprestige.prestige.client.util.impl.RandomUtil;
import dev.zprestige.prestige.client.util.impl.Rotation;
import dev.zprestige.prestige.client.util.impl.RotationUtil;
import dev.zprestige.prestige.client.util.impl.TimerUtil;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.util.Hand;

public class ShortPearl extends Module {
   public ModeSetting mode = this.setting("Mode", "Legit", new String[]{"Legit", "Silent"});
   public FloatSetting smoothing = this.setting("Smoothing", 0.5F, 0.1F, 2.0F)
      .description("Speed of the mouse movement")
      .invokeVisibility(arg_0 -> ((String)this.mode.getObject()).equals("Legit"));
   public DragSetting minDelay = this.setting("Min Delay", 30.0F, 50.0F, 0.0F, 200.0F)
      .description("Delay between each action")
      .invokeVisibility(arg_0 -> ((String)this.mode.getObject()).equals("Legit"));
   public BooleanSetting switchBack = this.setting("Switch Back", true)
      .description("Switches back to your previous slot after throwing pearl")
      .invokeVisibility(arg_0 -> ((String)this.mode.getObject()).equals("Legit"));
   public FloatSetting pitchSetting = this.setting("Pitch", 70.0F, 30.0F, 90.0F).description("Pitch to throw pearl at");
   public TimerUtil timer = new TimerUtil();
   public float pitch;
   public int progress;
   public int slot;

   public ShortPearl() {
      super("Short Pearl", Category.Movement, "Throws a pearl at your feet");
   }

   @Override
   public void onEnable() {
      this.timer.reset();
      this.pitch = this.getMc().player.getPitch();
      this.progress = 0;
      this.timer.reset();
      this.minDelay.setValue();
   }

   @EventListener
   public void event(Render2DEvent event) {
      if (((String)this.mode.getObject()).equals("Legit") && this.timer.delay(this.minDelay)) {
         switch (this.progress) {
            case 0:
               ClientPlayerEntity clientPlayerEntity = this.getMc().player;
               if (clientPlayerEntity.getMainHandStack().getItem() == Items.ENDER_PEARL) {
                  this.reset();
                  return;
               }

               Item item = Items.ENDER_PEARL;
               Integer n = InventoryUtil.INSTANCE.findItemInHotbar(item);
               if (n == null) {
                  this.toggle();
                  return;
               }

               this.slot = clientPlayerEntity.getInventory().selectedSlot;
               InventoryUtil.INSTANCE.setCurrentSlot(n);
               this.reset();
               break;
            case 1:
               if (RotationUtil.INSTANCE
                  .setPitch(new Rotation(0.0F, (Float)this.pitchSetting.getObject()), (Float)this.smoothing.getObject() / 2.0F, 0.0F, 0.5F)) {
                  PacketUtil.INSTANCE
                     .sendPacket(new PlayerInteractItemC2SPacket(Hand.MAIN_HAND, 0, this.getMc().player.getYaw(), this.getMc().player.getPitch()));
                  this.reset();
               }
               break;
            case 2:
               if (RotationUtil.INSTANCE.setPitch(new Rotation(0.0F, this.pitch), (Float)this.smoothing.getObject() / 2.0F, 0.0F, 0.5F)) {
                  if (!(Boolean)this.switchBack.getObject()) {
                     this.toggle();
                  } else {
                     this.reset();
                  }
               }
               break;
            case 3:
               if ((Boolean)this.switchBack.getObject()) {
                  InventoryUtil.INSTANCE.setCurrentSlot(this.slot);
                  this.toggle();
               }
         }
      }
   }

   @EventListener
   public void event(TickEvent event) {
      if (((String)this.mode.getObject()).equals("Silent")) {
         Integer n = InventoryUtil.INSTANCE.findItemInHotbar(Items.ENDER_PEARL);
         if (n == null) {
            this.toggle();
            return;
         }

         float pitch = this.getMc().player.getPitch();
         int slot = this.getMc().player.getInventory().selectedSlot;
         InventoryUtil.INSTANCE.setCurrentSlot(n);
         this.getMc().player.setPitch((Float)this.pitchSetting.getObject() - 1.0F + RandomUtil.INSTANCE.getRandom().nextFloat() * 2.0F);
         this.getMc().interactionManager.interactItem(this.getMc().player, Hand.MAIN_HAND);
         this.getMc().player.setPitch(pitch);
         InventoryUtil.INSTANCE.setCurrentSlot(slot);
         this.toggle();
      }
   }

   void reset() {
      this.timer.reset();
      this.minDelay.setValue();
      this.progress++;
   }
}
