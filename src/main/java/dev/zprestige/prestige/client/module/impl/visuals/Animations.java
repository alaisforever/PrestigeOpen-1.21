package dev.zprestige.prestige.client.module.impl.visuals;

import dev.zprestige.prestige.client.Prestige;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.BooleanSetting;
import dev.zprestige.prestige.client.setting.impl.IntSetting;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.SwordItem;
import net.minecraft.util.Arm;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** Swing transforms adapted from openprestige/module/visual/Animations for 1.21. */
public class Animations extends Module {
    private static Animations instance;
    public final IntSetting mode;
    public final BooleanSetting slow;

    public Animations() {
        super("Animations", Category.Visual, "Changes first-person swing animations");
        instance = this;
        mode = setting("Mode", 1, 1, 3).description("Swing animation style");
        slow = setting("Slow", true).description("Slows the visual swing animation");
    }

    public static Animations active() {
        return instance != null && instance.isEnabled() && !Prestige.Companion.getSelfDestructed() ? instance : null;
    }

    public static void transform(MatrixStack matrices, Arm arm, float progress, int mode, boolean sword) {
        int side = arm == Arm.RIGHT ? 1 : -1;
        float swing = MathHelper.sin(MathHelper.sqrt(MathHelper.clamp(progress, 0, 1)) * (float)Math.PI);
        // 1.21 has already applied the equip translation before applySwingOffset.
        if (mode == 3 && arm == Arm.RIGHT && sword) {
            matrices.translate(0, .1f, -.2f);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * 65));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(side * -100));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * 20));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * -220));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * swing * -40));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * -45));
        } else {
            float curved = MathHelper.sin(progress * progress * (float)Math.PI);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * (45 + (mode == 2 ? 0 : curved * -20))));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * swing * (mode == 3 ? -20 : -10)));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(swing * (mode == 2 ? -40 : -80)));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * -45));
        }
    }

    public boolean swordIn(Arm arm) {
        if (getMc().player == null) return false;
        var stack = arm == getMc().player.getMainArm() ? getMc().player.getMainHandStack() : getMc().player.getOffHandStack();
        return stack.getItem() instanceof SwordItem;
    }
}
