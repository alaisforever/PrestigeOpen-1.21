package dev.zprestige.prestige.client.module.impl.movement;

import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.impl.KnockbackEvent;
import dev.zprestige.prestige.client.event.impl.PacketReceiveEvent;
import dev.zprestige.prestige.client.event.impl.TickEvent;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.BooleanSetting;
import dev.zprestige.prestige.client.setting.impl.DragSetting;
import dev.zprestige.prestige.client.setting.impl.FloatSetting;
import dev.zprestige.prestige.client.util.impl.RandomUtil;
import java.util.ArrayList;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;

public class Velocity extends Module {
   public FloatSetting chance = this.setting("Chance", 60.0F, 0.0F, 100.0F).description("Chance of taking reduced/no knockback");
   public DragSetting vertical = this.setting("Vertical", 80.0F, 100.0F, 0.0F, 100.0F).description("How much vertical knockback to take");
   public DragSetting horizontal = this.setting("Horizontal", 80.0F, 100.0F, 0.0F, 100.0F).description("How much horizontal knockback to take");
   public BooleanSetting ignoreExplosion = this.setting("Ignore Explosions", true).description("Ignores knockback when flying away from explosions");
   public ArrayList<ExplosionS2CPacket> packets = new ArrayList<>();

   public Velocity() {
      super("Velocity", Category.Movement, "Reduces knockback you take");
   }

   @EventListener
   public void event(KnockbackEvent event) {
      if ((this.packets.isEmpty() || !(Boolean)this.ignoreExplosion.getObject())
         && RandomUtil.INSTANCE.getRandom().nextFloat(100.0F) <= (Float)this.chance.getObject()) {
         float f = this.vertical.getValue() / 100.0F;
         float f2 = this.horizontal.getValue() / 100.0F;
         event.setX(event.getX() * f2);
         event.setY(event.getY() * f);
         event.setZ(event.getZ() * f2);
      }
   }

   @EventListener
   public void event(TickEvent event) {
      for (ExplosionS2CPacket packet : this.packets) {
         if (this.getMc().player != null && this.getMc().player.isOnGround()) {
            this.packets.remove(packet);
         }
      }
   }

   @EventListener
   public void event(PacketReceiveEvent event) {
      if (event.getPacket() instanceof ExplosionS2CPacket packet
         && (packet.getPlayerVelocityX() > 0.0F || packet.getPlayerVelocityY() > 0.0F || packet.getPlayerVelocityZ() > 0.0F)) {
         this.packets.add(packet);
      }
   }
}
