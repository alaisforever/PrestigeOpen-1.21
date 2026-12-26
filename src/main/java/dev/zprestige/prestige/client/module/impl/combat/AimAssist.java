package dev.zprestige.prestige.client.module.impl.combat;

import dev.zprestige.prestige.client.Prestige.Companion;
import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.impl.Render2DEvent;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.BooleanSetting;
import dev.zprestige.prestige.client.setting.impl.DragSetting;
import dev.zprestige.prestige.client.setting.impl.FloatSetting;
import dev.zprestige.prestige.client.setting.impl.ModeSetting;
import dev.zprestige.prestige.client.setting.impl.MultipleSetting;
import dev.zprestige.prestige.client.util.impl.RandomUtil;
import dev.zprestige.prestige.client.util.impl.Rotation;
import dev.zprestige.prestige.client.util.impl.RotationUtil;
import dev.zprestige.prestige.client.util.impl.TimerUtil;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.SwordItem;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;

public class AimAssist extends Module {
   public MultipleSetting targets = this.setting("Targets", new String[]{"Players", "Crystals"}, new Boolean[]{true, true})
      .description("What entities to aim at");
   public ModeSetting mode = this.setting("Mode", "Both", new String[]{"Both", "Horizontal", "Vertical"}).description("What axis to aim at");
   public DragSetting visibleTime = this.setting("Visible Time", 100.0F, 150.0F, 0.0F, 500.0F)
      .description("How long the enemy has to be visible in order for aim assist to start");
   public FloatSetting smoothing = this.setting("Smoothing", 0.5F, 0.1F, 1.0F).description("The speed of the aim assist");
   public FloatSetting fov = this.setting("Fov", 50.0F, 0.1F, 180.0F).description("The fov the target has to be in for aim assist to activate");
   public FloatSetting range = this.setting("Range", 5.0F, 0.1F, 10.0F).description("The range the target has to be in for aim assist to activate");
   public FloatSetting random = this.setting("Random", 0.1F, 0.0F, 10.0F).description("Randomness of the mouse movement");
   public ModeSetting hitbox = this.setting("Hitbox", "Eye", new String[]{"Eye", "Center", "Bottom"}).description("Hitbox that will be aimed at");
   public BooleanSetting weaponOnly = this.setting("Weapon Only", false).description("Only use Aim Assist when holding weapons");
   public BooleanSetting oneTarget = this.setting("Sticky Targeting", true).description("Holds onto 1 target until it is no longer valid");
   public TimerUtil randomTimer = new TimerUtil();
   public TimerUtil visibleTimer = new TimerUtil();
   public float randomValue;
   public Entity target;

   public AimAssist() {
      super("Aim Assist", Category.Combat, "Aims at targets");
   }

   @EventListener
   public void event(Render2DEvent event) {
      if (this.getMc().currentScreen == null && this.getMc().isWindowFocused()) {
         if (this.getMc().crosshairTarget != null) {
            HitResult hitResult = this.getMc().crosshairTarget;
            if (hitResult.getType() == Type.ENTITY) {
               return;
            }
         }

         if (!(Boolean)this.weaponOnly.getObject()
            || this.getMc().player.getMainHandStack().getItem() instanceof SwordItem
            || this.getMc().player.getMainHandStack().getItem() instanceof AxeItem) {
            Rotation rotation = new Rotation(this.getMc().player.getYaw(), this.getMc().player.getPitch());
            if (this.target != null) {
               Vec3d vec3d = this.target.getPos();
               ClientPlayerEntity clientPlayerEntity3 = this.getMc().player;
               if (Math.sqrt(clientPlayerEntity3.squaredDistanceTo(vec3d.x, vec3d.y, vec3d.z)) > ((Float)this.range.getObject()).floatValue()) {
                  this.target = null;
               }

               if (!RotationUtil.INSTANCE
                  .inRange(
                     rotation,
                     RotationUtil.INSTANCE.getNeededRotations((float)vec3d.x, (float)(vec3d.y - this.getHeight(this.target.getHeight())), (float)vec3d.z),
                     (Float)this.fov.getObject()
                  )) {
                  this.target = null;
               }
            }

            if (!(Boolean)this.oneTarget.getObject() || this.target == null) {
               this.target = this.getTarget(rotation);
            }

            if (this.target == null) {
               this.visibleTime.setValue();
               this.visibleTimer.reset();
            } else {
               Vec3d vec3d = this.target.getEyePos();
               double d = vec3d.y - this.getHeight(this.target.getHeight());
               BlockHitResult raycast = this.getMc()
                  .world
                  .raycast(
                     new RaycastContext(
                        this.getMc().player.getCameraPosVec(this.getMc().getRenderTickCounter().getTickDelta(true)),
                        new Vec3d(vec3d.x, d, vec3d.z),
                        ShapeType.OUTLINE,
                        FluidHandling.ANY,
                        this.getMc().player
                     )
                  );
               if (raycast.getType() == Type.BLOCK) {
                  this.visibleTime.setValue();
                  this.visibleTimer.reset();
               } else if (this.randomTimer.delay(this.visibleTime)) {
                  Rotation rotation3 = RotationUtil.INSTANCE.getNeededRotations((float)vec3d.x, (float)d, (float)vec3d.z);
                  if (this.randomTimer.delay(1000.0F * (Float)this.smoothing.getObject())) {
                     this.randomValue = this.random.getObject() > 0.0F
                        ? -((Float)this.random.getObject() / 2.0F) + RandomUtil.INSTANCE.getRandom().nextFloat() * (Float)this.random.getObject()
                        : 0.0F;
                     this.randomTimer.reset();
                  }

                  switch ((String)this.mode.getObject()) {
                     case "Vertical":
                        RotationUtil.INSTANCE.setPitch(rotation3, (Float)this.smoothing.getObject(), this.randomValue, 2.0F);
                     case "Horizontal":
                     default:
                        break;
                     case "Both":
                        RotationUtil.INSTANCE.setRotation(rotation3, (Float)this.smoothing.getObject(), this.randomValue, 2.0F);
                  }
               }
            }
         }
      }
   }

   private Entity getTarget(Rotation rotation) {
      Entity entity = null;
      double d = Double.MAX_VALUE;

      for (Entity entity2 : this.getMc().world.getEntities()) {
         if (this.isEntityValid(entity2)
            && Companion.getAntiBotManager().isNotBot(entity2)
            && entity2 instanceof PlayerEntity player
            && !Companion.getSocialsManager().isFriend(player.getNameForScoreboard())) {
            Vec3d vec3d = entity2.getEyePos();
            double d2 = vec3d.y - this.getHeight(entity2.getHeight());
            double d3 = this.getMc().player.squaredDistanceTo(vec3d.x, d2, vec3d.z);
            if (d3 < d
               && Math.sqrt(this.getMc().player.squaredDistanceTo(vec3d.x, vec3d.y, vec3d.z)) <= ((Float)this.range.getObject()).floatValue()
               && RotationUtil.INSTANCE
                  .inRange(rotation, RotationUtil.INSTANCE.getNeededRotations((float)vec3d.x, (float)d2, (float)vec3d.z), (Float)this.fov.getObject())) {
               entity = entity2;
               d = d3;
            }
         }
      }

      return entity;
   }

   boolean isEntityValid(Entity entity) {
      if (!(entity instanceof EndCrystalEntity) && !(entity instanceof PlayerEntity)) {
         return false;
      } else {
         return entity != this.getMc().player
               && (!(entity instanceof PlayerEntity) || this.targets.getValue("Players") && Companion.getAntiBotManager().isNotBot(entity))
            ? !(entity instanceof EndCrystalEntity) || this.targets.getValue("Crystals")
            : false;
      }
   }

   private float getHeight(float f) {
      return ((String)this.hitbox.getObject()).equals("Eye") ? 0.0F : (((String)this.hitbox.getObject()).equals("Center") ? f / 2.0F : f);
   }

   public String method224() {
      String string;
      if (this.target == null) {
         string = "";
      } else if (this.target instanceof PlayerEntity) {
         string = this.target.getNameForScoreboard();
      } else {
         string = "Crystal";
      }

      return string;
   }
}
