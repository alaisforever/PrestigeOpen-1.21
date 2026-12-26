package dev.zprestige.prestige.client.module.impl.movement;

import dev.zprestige.prestige.api.mixin.IPlayerInteractEntityC2SPacket;
import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.impl.PacketSendEvent;
import dev.zprestige.prestige.client.event.impl.Render2DEvent;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.DragSetting;
import dev.zprestige.prestige.client.setting.impl.FloatSetting;
import dev.zprestige.prestige.client.util.impl.RandomUtil;
import dev.zprestige.prestige.client.util.impl.TimerUtil;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket.InteractType;
import org.lwjgl.glfw.GLFW;

public class WTap extends Module {
   public FloatSetting chance = this.setting("Chance", 100.0F, 0.0F, 100.0F).description("Chance of W-tapping");
   public DragSetting holdLenght = this.setting("Hold Length", 100.0F, 200.0F, 0.0F, 400.0F).description("How long W should be released");
   public DragSetting reaction = this.setting("Reaction", 10.0F, 30.0F, 0.0F, 50.0F).description("Reaction time to W-tap after hitting an entity");
   public TimerUtil timer = new TimerUtil();
   public TimerUtil timer2 = new TimerUtil();
   public boolean tap;
   public boolean idk;

   public WTap() {
      super("W Tap", Category.Movement, "Releases W and holds it again to reset server-side sprinting for more knockback");
   }

   @EventListener
   public void event(Render2DEvent event) {
      if (GLFW.glfwGetKey(this.getMc().getWindow().getHandle(), 87) != 1) {
         this.idk = false;
         this.tap = false;
      } else {
         if (this.tap && this.timer.delay(this.reaction)) {
            this.getMc().options.forwardKey.setPressed(false);
            this.timer2.reset();
            this.holdLenght.setValue();
            this.idk = true;
            this.tap = false;
         }

         if (this.idk && this.timer2.delay(this.holdLenght)) {
            this.getMc().options.forwardKey.setPressed(true);
            this.idk = false;
         }
      }
   }

   @EventListener
   public void event(PacketSendEvent event) {
      if (event.getPacket() instanceof PlayerInteractEntityC2SPacket packet
         && ((IPlayerInteractEntityC2SPacket)packet).getType().getType() == InteractType.ATTACK
         && this.getMc().options.forwardKey.isPressed()
         && this.getMc().player.isSprinting()
         && RandomUtil.INSTANCE.getRandom().nextFloat(100.0F) <= (Float)this.chance.getObject()) {
         this.reaction.setValue();
         this.timer.reset();
         this.tap = true;
      }
   }
}
