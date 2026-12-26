package dev.zprestige.prestige.api.mixin;

import dev.zprestige.prestige.client.Prestige.Companion;
import dev.zprestige.prestige.client.event.impl.OnJoinEvent;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public class MixinClientPlayNetworkHandler {
   @Unique
   public boolean worldNotNull;
   @Shadow
   public ClientWorld field_3699;

   @Inject(method = "onGameJoin", at = @At("HEAD"))
   void onGameJoinHead(GameJoinS2CPacket gameJoinS2CPacket, CallbackInfo callbackInfo) {
      this.worldNotNull = this.field_3699 != null;
   }

   @Inject(method = "onGameJoin", at = @At("TAIL"))
   void onGameJoinTail(GameJoinS2CPacket gameJoinS2CPacket, CallbackInfo callbackInfo) {
      if (!Companion.getSelfDestructed()) {
         if (!this.worldNotNull) {
            new OnJoinEvent().invoke();
         }
      }
   }
}
