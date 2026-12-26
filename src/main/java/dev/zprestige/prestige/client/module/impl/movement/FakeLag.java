package dev.zprestige.prestige.client.module.impl.movement;

import dev.zprestige.prestige.client.Prestige.Companion;
import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.Priority;
import dev.zprestige.prestige.client.event.impl.PacketReceiveEvent;
import dev.zprestige.prestige.client.event.impl.PacketSendEvent;
import dev.zprestige.prestige.client.event.impl.Render3DEvent;
import dev.zprestige.prestige.client.event.impl.TickEvent;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.BooleanSetting;
import dev.zprestige.prestige.client.setting.impl.DragSetting;
import dev.zprestige.prestige.client.setting.impl.FloatSetting;
import dev.zprestige.prestige.client.util.impl.PacketUtil;
import dev.zprestige.prestige.client.util.impl.RenderHelper;
import dev.zprestige.prestige.client.util.impl.RenderUtil;
import dev.zprestige.prestige.client.util.impl.TimerUtil;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.ClickSlotC2SPacket;
import net.minecraft.network.packet.c2s.play.HandSwingC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.util.math.Vec3d;

public class FakeLag extends Module {
   public DragSetting choke = this.setting("Choke", 100.0F, 150.0F, 0.0F, 1000.0F).description("Interval between packet bursts");
   public BooleanSetting holdOnKB = this.setting("Hold On KB", false).description("When to hold packets (Can be blatant)");
   public FloatSetting kbHoldTime = this.setting("KB Hold Time", 100.0F, 0.0F, 1000.0F)
      .invokeVisibility(arg_0 -> (Boolean)this.holdOnKB.getObject())
      .description("How long to hold packets for when you get knocked back");
   public BooleanSetting render = this.setting("Render", true).description("Renders a circle to show how long have been holding packets for");
   public TimerUtil timer;
   public Vec3d pos;
   public ArrayList unusedList;
   public Queue<Packet<?>> packets = new ConcurrentLinkedQueue<>();
   public boolean bruh;

   public FakeLag() {
      super("Fake Lag", Category.Movement, "Lags your packets to make it seem like you are lagging");
      this.timer = new TimerUtil();
      this.pos = Vec3d.ZERO;
      this.unusedList = new ArrayList();
   }

   public void onEnable() {
      this.timer.reset();
      this.pos = this.getMc().player.getPos();
   }

   public void onDisable() {
      this.reset();
   }

   @EventListener
   public void event(PacketReceiveEvent event) {
      if (this.getMc().world != null && this.getMc().player != null) {
         if (event.getPacket() instanceof ExplosionS2CPacket) {
            this.reset();
            this.choke.setValue();
         }

         if (event.getPacket() instanceof EntityVelocityUpdateS2CPacket packet
            && packet.getEntityId() == this.getMc().player.getId()
            && this.unusedList.isEmpty()
            && (Boolean)this.holdOnKB.getObject()) {
            this.reset();
            this.choke.setValue((Float)this.kbHoldTime.getObject());
         }
      }
   }

   @EventListener(getPriority = Priority.LOWEST)
   public void event(PacketSendEvent event) {
      if (this.getMc().world != null && this.getMc().player != null) {
         if (!(event.getPacket() instanceof PlayerInteractEntityC2SPacket)
            && !(event.getPacket() instanceof HandSwingC2SPacket)
            && !(event.getPacket() instanceof PlayerInteractBlockC2SPacket)
            && !(event.getPacket() instanceof PlayerInteractItemC2SPacket)
            && !(event.getPacket() instanceof ClickSlotC2SPacket)) {
            if (!this.bruh) {
               this.packets.add(event.getPacket());
               event.setCancelled();
            }
         } else {
            this.reset();
         }
      }
   }

   @EventListener
   public void event(Render3DEvent event) {
      if ((Boolean)this.render.getObject()) {
         RenderHelper.setMatrixStack(event.getMatrixStack());
         RenderUtil.setCameraAction();
         RenderUtil.renderColoredEllipse3D(
            (float)this.pos.x,
            (float)this.pos.y,
            (float)this.pos.z,
            Math.min(0.5F, this.timer.getElapsedTime() / 500.0F),
            (Color)Companion.getModuleManager().getMenu().getColor().getObject()
         );
         event.getMatrixStack().pop();
      }
   }

   @EventListener
   public void event(TickEvent event) {
      if (this.timer.delay(this.choke) && this.getMc().player != null && !this.getMc().player.isUsingItem()) {
         this.reset();
         this.choke.setValue();
      }
   }

   private void reset() {
      if (this.getMc().player != null && this.getMc().world != null) {
         this.bruh = true;

         while (!this.packets.isEmpty()) {
            PacketUtil.INSTANCE.sendPacket(this.packets.poll());
         }

         this.bruh = false;
         this.timer.reset();
         this.pos = this.getMc().player.getPos();
      }
   }

   public String method224() {
      return (float)Math.ceil(this.choke.getValue()) + "ms";
   }
}
