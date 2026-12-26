package dev.zprestige.prestige.api.mixin;

import dev.zprestige.prestige.client.shader.GlProgram;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import dev.zprestige.prestige.client.Prestige;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;

@Mixin({ ShaderProgram.class })
public class MixinShaderProgram {
    @Redirect(method = { "<init>" }, at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Identifier;ofVanilla(Ljava/lang/String;)Lnet/minecraft/util/Identifier;"))
    private Identifier fixIdentifier(final String s) {
        if (!Prestige.Companion.getSelfDestructed() && (Object) this instanceof GlProgram.Shader) {
            final String[] split = s.split(":");
            if (split.length == 2 && split[0].startsWith("shaders/core/")) {
                return Identifier.of(split[0].replace("shaders/core", "").substring(1) + ":shaders/core/" + split[1]);
            }
        }
        return Identifier.ofVanilla(s);
    }
}
