package dev.zprestige.prestige.api.mixin;
import dev.zprestige.prestige.client.module.impl.combat.AutoShieldBreaker;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ClientPlayerInteractionManager.class)
public class MixinShieldBreakerAttack {
    @Inject(method="attackEntity",at=@At("HEAD"))
    private void prestige$shieldBreaker(PlayerEntity player,Entity target,CallbackInfo ci){AutoShieldBreaker.beforeAttack(target);}
}
