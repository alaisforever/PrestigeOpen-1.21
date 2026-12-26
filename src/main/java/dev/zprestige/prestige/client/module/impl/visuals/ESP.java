package dev.zprestige.prestige.client.module.impl.visuals;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.zprestige.prestige.api.mixin.IWorld;
import dev.zprestige.prestige.api.mixin.IWorldRenderer;
import dev.zprestige.prestige.client.Prestige.Companion;
import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.impl.FrustrumEvent;
import dev.zprestige.prestige.client.event.impl.PacketReceiveEvent;
import dev.zprestige.prestige.client.event.impl.Render3DEvent;
import dev.zprestige.prestige.client.managers.AntiBotManager;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.BooleanSetting;
import dev.zprestige.prestige.client.setting.impl.ColorSetting;
import dev.zprestige.prestige.client.setting.impl.IntSetting;
import dev.zprestige.prestige.client.setting.impl.MultipleSetting;
import dev.zprestige.prestige.client.ui.font.FontRenderer;
import dev.zprestige.prestige.client.util.impl.RenderHelper;
import dev.zprestige.prestige.client.util.impl.RenderUtil;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.BlockBreakingInfo;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.BlockEntityTickInvoker;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class ESP extends Module {
   public MultipleSetting tracers = this.setting(
         "Tracers", new String[]{"Drops", "Broken Blocks", "Pearl Trajectories", "Storages", "Players"}, new Boolean[]{false, false, false, false, false}
      )
      .description("Renders tracers to various things");
   public BooleanSetting players = this.setting("Players", false).description("Renders players");
   public BooleanSetting drops = this.setting("Drops", false).description("Renders dropped items");
   public BooleanSetting brokenBlocks = this.setting("Broken Blocks", false).description("Renders broken blocks");
   public IntSetting radius = this.setting("Radius", 10, 1, 20)
      .invokeVisibility(arg_0 -> (Boolean)this.brokenBlocks.getObject())
      .description("Radius to render broken blocks at");
   public BooleanSetting pearlTrajectories = this.setting("Pearl Trajectories", false).description("Renders pearl trajectories");
   public BooleanSetting storages = this.setting("Storages", false).description("Renders storages");
   public BooleanSetting donutBypass = this.setting("Donut SMP Bypass", false)
      .invokeVisibility(arg_0 -> (Boolean)this.storages.getObject())
      .description("Bypasses Donut SMP");
   public ColorSetting chests = this.setting("Chests", new Color(150, 75, 0, 150))
      .invokeVisibility(arg_0 -> (Boolean)this.storages.getObject())
      .description("Color for chests");
   public ColorSetting enderChests = this.setting("Ender Chests", new Color(50, 72, 72, 150))
      .invokeVisibility(arg_0 -> (Boolean)this.storages.getObject())
      .description("Color for ender chests");
   public ColorSetting enchantingTable = this.setting("Enchanting Table", new Color(36, 111, 255, 150))
      .invokeVisibility(arg_0 -> (Boolean)this.storages.getObject())
      .description("Color for enchanting tables");
   public ColorSetting beacon = this.setting("Beacon", new Color(156, 240, 255, 150))
      .invokeVisibility(arg_0 -> (Boolean)this.storages.getObject())
      .description("Color for beacons");
   public ColorSetting spawners = this.setting("Spawners", new Color(24, 84, 24, 150))
      .invokeVisibility(arg_0 -> (Boolean)this.storages.getObject())
      .description("Color for spawners");
   public ColorSetting others = this.setting("Others", new Color(255, 255, 255, 150))
      .invokeVisibility(arg_0 -> (Boolean)this.storages.getObject())
      .description("Color for other storages");
   public HashMap<Entity, Map<Long, Vec3d>> entities = new HashMap<>();
   public Frustum frustrum;

   public ESP() {
      super("ESP", Category.Visual, "Renders various things through walls");
   }

   @EventListener
   public void event(Render3DEvent event) {
      MatrixStack matrixStack = event.getMatrixStack();
      RenderHelper.setMatrixStack(matrixStack);
      Companion.getFontManager().setMatrixStack(matrixStack);
      Vec3d vec3d = this.getRenderPosition();
      if ((Boolean)this.players.getObject()) {
         this.renderPlayers(vec3d);
      }

      if ((Boolean)this.drops.getObject()) {
         this.renderItems(vec3d);
      }

      if ((Boolean)this.brokenBlocks.getObject()) {
         this.renderBrokenBlocks(matrixStack, vec3d);
      }

      if ((Boolean)this.pearlTrajectories.getObject()) {
         this.renderPearlTrajectories(vec3d);
      }

      if ((Boolean)this.storages.getObject()) {
         this.renderStorages(vec3d);
      }
   }

   @EventListener
   public void event(FrustrumEvent event) {
      this.frustrum = event.getFrustrum();
   }

   @EventListener
   public void event(PacketReceiveEvent event) {
      if ((Boolean)this.donutBypass.getObject() && event.getPacket() instanceof ChunkDeltaUpdateS2CPacket) {
         event.setCancelled();
      }
   }

   private void renderPlayers(Vec3d vec3d) {
      for (PlayerEntity player : this.getMc().world.getPlayers()) {
         AntiBotManager antiBotManager = Companion.getAntiBotManager();
         if (antiBotManager.isNotBot(player) && (this.frustrum == null || this.frustrum.isVisible(player.getVisibilityBoundingBox()))) {
            String string = player.getNameForScoreboard();
            Color color;
            if (Companion.getSocialsManager().isFriend(string)) {
               color = new Color(0, 255, 255);
            } else {
               Color themeColor = (Color)Companion.getModuleManager().getMenu().getColor().getObject();
               color = Companion.getSocialsManager().isEnemy(player.getNameForScoreboard())
                  ? new Color(255, 0, 0)
                  : new Color(themeColor.getRed(), themeColor.getGreen(), themeColor.getBlue(), 100);
            }

            Vec3d pos = RenderUtil.getEntityPos(player);
            RenderUtil.setCameraAction();
            RenderUtil.renderFilledBox(
               (float)pos.x - player.getWidth() / 2.0F,
               (float)pos.y,
               (float)pos.z - player.getWidth() / 2.0F,
               (float)pos.x + player.getWidth() / 2.0F,
               (float)pos.y + player.getHeight(),
               (float)pos.z + player.getWidth() / 2.0F,
               RenderUtil.getColor(color, 0.5F)
            );
            RenderUtil.renderOutlinedBox(
               (float)pos.x - player.getWidth() / 2.0F,
               (float)pos.y,
               (float)pos.z - player.getWidth() / 2.0F,
               (float)pos.x + player.getWidth() / 2.0F,
               (float)pos.y + player.getHeight(),
               (float)pos.z + player.getWidth() / 2.0F,
               color
            );
            MatrixStack matrixStack = RenderHelper.getMatrixStack();
            matrixStack.pop();
            if (this.tracers.getValue("Players")) {
               ArrayList<Vec3d> arrayList = new ArrayList<>();
               arrayList.add(vec3d);
               arrayList.add(player.getPos());
               RenderUtil.setCameraAction();
               RenderUtil.renderLines(arrayList, color);
               matrixStack.pop();
            }
         }
      }
   }

   private void renderItems(Vec3d vec3d) {
      RenderUtil.setCameraAction();

      for (Entity entity : this.getMc().world.getEntities()) {
         if (entity instanceof ItemEntity itemEntity) {
            Item item = itemEntity.getStack().getItem();
            Color themeColor = (Color)Companion.getModuleManager().getMenu().getColor().getObject();
            Color color = item == Items.TOTEM_OF_UNDYING
               ? new Color(255, 255, 0, 100)
               : (
                  item == Items.ENDER_PEARL
                     ? new Color(45, 90, 60, 100)
                     : (
                        item instanceof ArmorItem
                           ? new Color(63, 63, 63, 100)
                           : new Color(themeColor.getRed(), themeColor.getGreen(), themeColor.getBlue(), 100)
                     )
               );
            Vec3d itemPos = RenderUtil.getEntityPos(entity);
            float f = entity.getWidth() / 2.0F;
            RenderUtil.renderFilledBox(
               (float)itemPos.x - f, (float)itemPos.y - f, (float)itemPos.z - f, (float)itemPos.x + f, (float)itemPos.y + f, (float)itemPos.z + f, color
            );
            RenderUtil.renderOutlinedBox(
               (float)itemPos.x - f,
               (float)itemPos.y - f,
               (float)itemPos.z - f,
               (float)itemPos.x + f,
               (float)itemPos.y + f,
               (float)itemPos.z + f,
               RenderUtil.getColor(color, 1.0F)
            );
            if (this.tracers.getValue("Drops")) {
               ArrayList<Vec3d> arrayList = new ArrayList<>();
               arrayList.add(vec3d);
               arrayList.add(itemEntity.getPos());
               RenderUtil.renderLines(arrayList, RenderUtil.getColor(color, 1.0F));
            }
         }
      }

      MatrixStack matrixStack = RenderHelper.getMatrixStack();
      matrixStack.pop();
   }

   private void renderBrokenBlocks(MatrixStack matrixStack, Vec3d vec3d) {
      Quaternionf quaternionf = this.getMc().getEntityRenderDispatcher().getRotation();
      if (quaternionf != null) {
         Int2ObjectMap<BlockBreakingInfo> int2ObjectMap = ((IWorldRenderer)this.getMc().worldRenderer).getBlockBreakingInfos();
         RenderUtil.setCameraAction();
         ObjectIterator var5 = int2ObjectMap.entrySet().iterator();

         while (var5.hasNext()) {
            Entry<Integer, BlockBreakingInfo> entry = (Entry<Integer, BlockBreakingInfo>)var5.next();
            BlockPos blockPos = entry.getValue().getPos();
            if (Math.sqrt(this.getMc().player.squaredDistanceTo(blockPos.toCenterPos())) < ((Integer)this.radius.getObject()).intValue()) {
               Color themeColor = RenderUtil.getColor((Color)Companion.getModuleManager().getMenu().getColor().getObject(), 0.5F);
               Color color = new Color(themeColor.getRed(), themeColor.getGreen(), themeColor.getBlue(), 50);
               float f = entry.getValue().getStage() / 8.0F;
               if (f > 0.0F) {
                  RenderUtil.renderFilledBox(
                     blockPos.getX() + 0.5F - 0.5F * f,
                     blockPos.getY() + 0.5F - 0.5F * f,
                     blockPos.getZ() + 0.5F - 0.5F * f,
                     blockPos.getX() + 0.5F + 0.5F * f,
                     blockPos.getY() + 0.5F + 0.5F * f,
                     blockPos.getZ() + 0.5F + 0.5F * f,
                     color
                  );
                  RenderUtil.renderOutlinedBox(
                     blockPos.getX() + 0.5F - 0.5F * f,
                     blockPos.getY() + 0.5F - 0.5F * f,
                     blockPos.getZ() + 0.5F - 0.5F * f,
                     blockPos.getX() + 0.5F + 0.5F * f,
                     blockPos.getY() + 0.5F + 0.5F * f,
                     blockPos.getZ() + 0.5F + 0.5F * f,
                     themeColor
                  );
                  if (this.tracers.getValue("Broken Blocks")) {
                     ArrayList<Vec3d> arrayList = new ArrayList<>();
                     arrayList.add(vec3d);
                     arrayList.add(blockPos.toCenterPos());
                     RenderUtil.renderLines(arrayList, themeColor);
                  }

                  matrixStack.push();
                  matrixStack.translate(blockPos.getX() + 0.5, blockPos.getY() + 0.5, blockPos.getZ() + 0.5);
                  matrixStack.multiply(quaternionf);
                  matrixStack.scale(-1.0F, -1.0F, 1.0F);
                  RenderSystem.disableDepthTest();
                  matrixStack.scale(0.015F, 0.015F, 0.015F);
                  Entity entity = this.getMc().world.getEntityById(entry.getValue().getActorId());
                  if (entity != null) {
                     FontRenderer font = Companion.getFontManager().getFontRenderer();
                     String string = entity.getNameForScoreboard() + " " + (int)(f * 100.0F) + "%";
                     font.drawString(entity.getNameForScoreboard(), -font.getStringWidth(string) / 2.0F, -font.getStringHeight() / 2.0F, themeColor);
                     String string2 = (int)(f * 100.0F) + "%";
                     font.drawString(
                        string2,
                        -font.getStringWidth(string) / 2.0F + font.getStringWidth(entity.getNameForScoreboard()) / 2.0F - font.getStringWidth(string2) / 2.0F,
                        font.getStringHeight() / 2.0F,
                        themeColor
                     );
                  }

                  RenderSystem.enableDepthTest();
                  matrixStack.pop();
               }
            }
         }

         matrixStack.pop();
      }
   }

   private void renderPearlTrajectories(Vec3d vec3d) {
      for (Entity entity : this.getMc().world.getEntities()) {
         if (entity instanceof EnderPearlEntity) {
            if (!this.entities.containsKey(entity)) {
               this.entities.put(entity, new HashMap<>());
            }

            this.entities.get(entity).put(System.currentTimeMillis(), entity.getPos());
         }
      }

      for (Entry<Entity, Map<Long, Vec3d>> entry : this.entities.entrySet()) {
         for (Entry<Long, Vec3d> entry2 : entry.getValue().entrySet()) {
            if (System.currentTimeMillis() - entry2.getKey() > 2000L) {
               this.entities.get(entry.getKey()).remove(entry2.getKey());
            }

            Color themeColor = (Color)Companion.getModuleManager().getMenu().getColor().getObject();
            RenderUtil.setCameraAction();
            RenderUtil.renderLines(new ArrayList<>(entry.getValue().values()), themeColor);
            if (this.tracers.getValue("Pearl Trajectories")) {
               ArrayList<Vec3d> arrayList = new ArrayList<>();
               arrayList.add(vec3d);
               arrayList.add(entry.getKey().getPos());
               RenderUtil.renderLines(arrayList, themeColor);
            }

            if (!entry.getKey().isAlive()) {
               if (entry.getValue().isEmpty()) {
                  this.entities.remove(entry.getKey());
               }

               for (Entry<Long, Vec3d> entry3 : new HashMap<>(entry.getValue()).entrySet()) {
                  if (System.currentTimeMillis() - entry3.getKey() > 2000L) {
                     this.entities.get(entry.getKey()).remove(entry3.getKey());
                  }
               }
            }
         }
      }
   }

   private void renderStorages(Vec3d vec3d) {
      RenderUtil.setCameraAction();

      for (BlockEntityTickInvoker blockEntityTickInvoker : ((IWorld)this.getMc().world).getBlockEntityTickers()) {
         BlockPos blockPos = blockEntityTickInvoker.getPos();
         Color color = this.getColor(blockEntityTickInvoker.getName().replace("minecraft:", ""));
         if (color == null) {
            color = (Color)this.others.getObject();
         }

         if (blockEntityTickInvoker.getPos() != null) {
            RenderUtil.renderFilledBox(blockPos.getX(), blockPos.getY(), blockPos.getZ(), blockPos.getX() + 1, blockPos.getY() + 1, blockPos.getZ() + 1, color);
            RenderUtil.renderOutlinedBox(
               blockPos.getX(), blockPos.getY(), blockPos.getZ(), blockPos.getX() + 1, blockPos.getY() + 1, blockPos.getZ() + 1, color
            );
            if (this.tracers.getValue("Storages")) {
               ArrayList<Vec3d> arrayList = new ArrayList<>();
               arrayList.add(vec3d);
               arrayList.add(blockPos.toCenterPos());
               RenderUtil.renderLines(arrayList, RenderUtil.getColor(color, 1.0F));
            }
         }
      }

      MatrixStack matrixStack = RenderHelper.getMatrixStack();
      matrixStack.pop();
   }

   private Vec3d getRenderPosition() {
      Vector3f vector3f = new Vector3f(0.0F, 0.0F, 1.0F);
      if ((Boolean)this.getMc().options.getBobView().getValue()) {
         MatrixStack matrixStack = new MatrixStack();
         this.setMatrix(matrixStack);
         vector3f.mulPosition(matrixStack.peek().getPositionMatrix().invert());
      }

      return new Vec3d(vector3f.x, -vector3f.y, vector3f.z)
         .rotateX(-((float)Math.toRadians(this.getMc().gameRenderer.getCamera().getPitch())))
         .rotateY(-((float)Math.toRadians(this.getMc().gameRenderer.getCamera().getYaw())))
         .add(this.getMc().gameRenderer.getCamera().getPos());
   }

   private void setMatrix(MatrixStack matrixStack) {
      Entity entity = this.getMc().cameraEntity;
      if (entity instanceof PlayerEntity player) {
         float f = this.getMc().getRenderTickCounter().getTickDelta(true);
         float f2 = entity.horizontalSpeed - entity.prevHorizontalSpeed;
         float f3 = -(entity.horizontalSpeed + f2 * f);
         float f4 = MathHelper.lerp(f, player.prevStrideDistance, player.strideDistance);
         matrixStack.translate(-(MathHelper.sin(f3 * (float) Math.PI) * f4 * 0.5), Math.abs(MathHelper.cos(f3 * (float) Math.PI) * f4), 0.0);
         matrixStack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(MathHelper.sin(f3 * (float) Math.PI) * f4 * 3.0F));
         matrixStack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(Math.abs(MathHelper.cos(f3 * (float) Math.PI - 0.2F) * f4) * 5.0F));
      }
   }

   private Color getColor(String string) {
      switch (string) {
         case "chest":
            return (Color)this.chests.getObject();
         case "beacon":
            return (Color)this.beacon.getObject();
         case "enchanting_table":
            return (Color)this.enchantingTable.getObject();
         case "ender_chest":
            return (Color)this.enderChests.getObject();
         case "mob_spawner":
            return (Color)this.spawners.getObject();
         default:
            return null;
      }
   }
}
