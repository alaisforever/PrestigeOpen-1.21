package dev.zprestige.prestige.client.module.impl.misc;

import dev.zprestige.prestige.client.Prestige.Companion;
import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.impl.TickEvent;
import dev.zprestige.prestige.client.managers.SocialsManager;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import net.minecraft.client.util.Window;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.EntityHitResult;
import org.lwjgl.glfw.GLFW;

public class MiddleClickFriend extends Module {
   public MiddleClickFriend() {
      super("Middle Click Friend", Category.Misc, "Adds friends when middle clicking on them");
   }

   @EventListener
   public void event(TickEvent event) {
      if (this.getMc().currentScreen == null) {
         Window window = this.getMc().getWindow();
         if (GLFW.glfwGetKey(window.getHandle(), 2) == 1
            && this.getMc().crosshairTarget instanceof EntityHitResult hitResult
            && hitResult.getEntity() instanceof PlayerEntity) {
            String name = hitResult.getEntity().getNameForScoreboard();
            SocialsManager socialsManager = Companion.getSocialsManager();
            if (socialsManager.isFriend(name)) {
               socialsManager.removeFriend(name);
            } else {
               socialsManager.addFriend(name);
            }
         }
      }
   }
}
