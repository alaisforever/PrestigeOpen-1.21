package dev.zprestige.prestige.client.module.impl.misc;

import dev.zprestige.prestige.api.mixin.IPlayerInteractEntityC2SPacket;
import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.impl.PacketSendEvent;
import dev.zprestige.prestige.client.event.impl.SwingHandEvent;
import dev.zprestige.prestige.client.event.impl.TickEvent;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.ModeSetting;
import dev.zprestige.prestige.client.util.impl.PacketUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.c2s.play.HandSwingC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket.InteractType;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.PositionAndOnGround;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.Vec3d;

public class Criticals extends Module {
   public ModeSetting mode = this.setting("Mode", "Legit", new String[]{"Legit", "Minimal", "Silent"})
      .description("Criticals modes: Legit = jump, Minimal = minimal jump, Silent = no jump");
   public boolean bruh;
   public PlayerInteractEntityC2SPacket packet;
   public int time;

   public Criticals() {
      super("Criticals", Category.Misc, "Turns hits into critical hits");
   }

   @EventListener
   public void event(TickEvent event) {
      if (this.packet != null) {
         if (this.time <= 0) {
            this.bruh = true;
            HitResult hitResult = this.getMc().crosshairTarget;
            if (hitResult.getType() == Type.ENTITY) {
               PacketUtil.INSTANCE.sendPacket(this.packet);
               this.getMc().player.swingHand(Hand.MAIN_HAND);
            }

            this.bruh = false;
            this.packet = null;
         } else {
            this.time--;
         }
      }
   }

   @EventListener
   public void event(PacketSendEvent event) {
      if (this.canCrit() && !this.bruh) {
         if (event.getPacket() instanceof PlayerInteractEntityC2SPacket packet
            && ((IPlayerInteractEntityC2SPacket)packet).getType().getType() == InteractType.ATTACK) {
            Entity entity = this.getMc().world.getEntityById(((IPlayerInteractEntityC2SPacket)packet).getEntityId());
            if (entity == null) {
               return;
            }

            if (entity instanceof PlayerEntity) {
               if (((String)this.mode.getObject()).equals("Silent")) {
                  this.sendPacket(0.0625F);
                  this.sendPacket(0.0F);
               } else {
                  this.packet = packet;
                  if (((String)this.mode.getObject()).equals("Legit")) {
                     this.getMc().player.jump();
                  } else {
                     this.getMc()
                        .player
                        .setVelocity(
                           new Vec3d(this.getMc().player.getVelocity().x, this.getMc().player.getVelocity().y + 0.15, this.getMc().player.getVelocity().z)
                        );
                  }

                  this.time = ((String)this.mode.getObject()).equals("Legit") ? 6 : 1;
                  event.setCancelled();
               }
            }
         }

         if (event.getPacket() instanceof HandSwingC2SPacket && !((String)this.mode.getObject()).equals("Silent") && this.packet != null) {
            event.setCancelled();
         }
      }
   }

   @EventListener
   public void event(SwingHandEvent event) {
      if (this.packet != null && this.time > 0) {
         event.setCancelled();
      }
   }

   public String method224() {
      return (String)this.mode.getObject();
   }

   private boolean canCrit() {
      return this.getMc().player != null
         && this.getMc().player.isOnGround()
         && !this.getMc().player.isSubmergedInWater()
         && !this.getMc().player.isInLava()
         && !this.getMc().player.isClimbing();
   }

   private void sendPacket(float f) {
      PacketUtil.INSTANCE.sendPacket(new PositionAndOnGround(this.getMc().player.getX(), this.getMc().player.getY() + f, this.getMc().player.getZ(), false));
   }
}
