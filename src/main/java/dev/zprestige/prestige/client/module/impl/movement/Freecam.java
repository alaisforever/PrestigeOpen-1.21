package dev.zprestige.prestige.client.module.impl.movement;

import dev.zprestige.prestige.api.mixin.IKeyBinding;
import dev.zprestige.prestige.client.Prestige.Companion;
import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.impl.CameraOffsetEvent;
import dev.zprestige.prestige.client.event.impl.Render3DEvent;
import dev.zprestige.prestige.client.event.impl.TickEvent;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.BooleanSetting;
import dev.zprestige.prestige.client.setting.impl.FloatSetting;
import dev.zprestige.prestige.client.util.impl.RenderHelper;
import dev.zprestige.prestige.client.util.impl.RenderUtil;
import java.awt.Color;
import java.util.ArrayList;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.glfw.GLFW;

public class Freecam extends Module {
   public FloatSetting speed = this.setting("Speed", 1.0F, 0.1F, 10.0F).description("How fast you move");
   public BooleanSetting renderLine = this.setting("Render Line", true);
   public Vec3d pos = Vec3d.ZERO;
   public Vec3d pos2 = Vec3d.ZERO;

   public Freecam() {
      super("Freecam", Category.Movement, "Allows you to move your camera around without actually moving your player");
   }

   public void onEnable() {
      this.pos = this.pos2 = this.getMc().player.getEyePos();
   }

   @EventListener
   public void event(TickEvent event) {
      this.getMc().options.forwardKey.setPressed(false);
      this.getMc().options.backKey.setPressed(false);
      this.getMc().options.leftKey.setPressed(false);
      this.getMc().options.rightKey.setPressed(false);
      this.getMc().options.jumpKey.setPressed(false);
      this.getMc().options.sneakKey.setPressed(false);
      float f = (float) (Math.PI / 180.0);
      float f2 = (float) Math.PI;
      ClientPlayerEntity clientPlayerEntity = this.getMc().player;
      Vec3d vec3d = new Vec3d(-MathHelper.sin(-this.getMc().player.getYaw() * f - f2), 0.0, -MathHelper.cos(-clientPlayerEntity.getYaw() * f - f2));
      Vec3d vec3d2 = new Vec3d(0.0, 1.0, 0.0);
      Vec3d vec3d3 = vec3d2.crossProduct(vec3d);
      Vec3d vec3d4 = vec3d.crossProduct(vec3d2);
      Vec3d vec3d5 = Vec3d.ZERO;
      KeyBinding keyBinding = this.getMc().options.forwardKey;
      if (GLFW.glfwGetKey(this.getMc().getWindow().getHandle(), ((IKeyBinding)keyBinding).getBoundKey().getCode()) == 1) {
         vec3d5 = vec3d5.add(vec3d);
      }

      KeyBinding keyBinding2 = this.getMc().options.backKey;
      if (GLFW.glfwGetKey(this.getMc().getWindow().getHandle(), ((IKeyBinding)keyBinding2).getBoundKey().getCode()) == 1) {
         vec3d5 = vec3d5.subtract(vec3d);
      }

      KeyBinding keyBinding3 = this.getMc().options.leftKey;
      if (GLFW.glfwGetKey(this.getMc().getWindow().getHandle(), ((IKeyBinding)keyBinding3).getBoundKey().getCode()) == 1) {
         vec3d5 = vec3d5.add(vec3d3);
      }

      KeyBinding keyBinding4 = this.getMc().options.rightKey;
      if (GLFW.glfwGetKey(this.getMc().getWindow().getHandle(), ((IKeyBinding)keyBinding4).getBoundKey().getCode()) == 1) {
         vec3d5 = vec3d5.add(vec3d4);
      }

      KeyBinding keyBinding5 = this.getMc().options.jumpKey;
      if (GLFW.glfwGetKey(this.getMc().getWindow().getHandle(), ((IKeyBinding)keyBinding5).getBoundKey().getCode()) == 1) {
         vec3d5 = vec3d5.add(0.0, ((Float)this.speed.getObject()).floatValue(), 0.0);
      }

      KeyBinding keyBinding6 = this.getMc().options.sneakKey;
      if (GLFW.glfwGetKey(this.getMc().getWindow().getHandle(), ((IKeyBinding)keyBinding6).getBoundKey().getCode()) == 1) {
         vec3d5 = vec3d5.add(0.0, -(Float)this.speed.getObject(), 0.0);
      }

      KeyBinding keyBinding7 = this.getMc().options.sprintKey;
      vec3d5 = vec3d5.normalize()
         .multiply(
            (Float)this.speed.getObject()
               * (GLFW.glfwGetKey(this.getMc().getWindow().getHandle(), ((IKeyBinding)keyBinding7).getBoundKey().getCode()) == 1 ? 2 : 1)
         );
      this.pos = this.pos2;
      this.pos2 = this.pos2.add(vec3d5);
   }

   @EventListener
   public void event(Render3DEvent event) {
      if ((Boolean)this.renderLine.getObject()) {
         RenderHelper.setMatrixStack(event.getMatrixStack());
         RenderUtil.setCameraAction();
         double d = MathHelper.lerp(event.getTickDelta(), this.pos.x, this.pos2.x);
         double d2 = MathHelper.lerp(event.getTickDelta(), this.pos.y, this.pos2.y);
         double d3 = MathHelper.lerp(event.getTickDelta(), this.pos.z, this.pos2.z);
         ArrayList<Vec3d> arrayList = new ArrayList<>();
         arrayList.add(this.getMc().player.getPos());
         arrayList.add(new Vec3d(d, d2 - this.getMc().player.getEyeHeight(this.getMc().player.getPose()), d3));
         RenderUtil.renderLines(arrayList, (Color)Companion.getModuleManager().getMenu().getColor().getObject());
         event.getMatrixStack().pop();
      }
   }

   @EventListener
   public void event(@NotNull CameraOffsetEvent event) {
      float f = this.getMc().getRenderTickCounter().getTickDelta(true);
      event.setX(MathHelper.lerp(f, this.pos.x, this.pos2.x));
      event.setY(MathHelper.lerp(f, this.pos.y, this.pos2.y));
      event.setZ(MathHelper.lerp(f, this.pos.z, this.pos2.z));
      event.setCancelled();
   }
}
