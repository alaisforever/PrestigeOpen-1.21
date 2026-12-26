package dev.zprestige.prestige.client.module.impl.combat;

import dev.zprestige.prestige.client.Prestige;
import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.impl.PacketReceiveEvent;
import dev.zprestige.prestige.client.event.impl.TickEvent;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.*;
import dev.zprestige.prestige.client.util.impl.OneLineUtil;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.MaceItem;
import net.minecraft.item.SwordItem;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

/** Settings and acquisition/cooldown behavior adapted from openprestige Triggerbot. */
public class Triggerbot extends Module {
    public final MultipleSetting targetMode, swordSettings, crystalSettings;
    public final BooleanSetting stickyTarget, requireLeftClick, pauseInScreen, ignoreFriends, debugTargets, tpsSync;
    public final FloatSetting stickyRange, missChance;
    public final DragSetting delay, cooldown, customCooldown;
    private ClientWorld world;
    private int locked = -1, acquired = -1, debugEntity = -1;
    private boolean missed;
    private long acquiredAt, lastAttack, lastDebug;
    private float nextDelay, nextCooldown, nextCustomCooldown;
    private volatile long lastTimePacket;
    private volatile double serverTps = 20;

    public Triggerbot() {
        super("Triggerbot", Category.Combat, "Attacks crosshair targets using configurable combat rules");
        targetMode = setting("Targets", new String[]{"Any", "Players", "Crystals"}, new Boolean[]{false, true, true});
        stickyTarget = setting("Sticky Target", false);
        stickyRange = setting("Sticky Range", 5f, 3f, 8f).invokeVisibility(v -> stickyTarget.getObject());
        swordSettings = setting("Sword Settings", new String[]{"Weapon Only", "Criticals Timing", "Attack Invisibles", "Crit Only"}, new Boolean[]{true, true, false, false});
        crystalSettings = setting("Crystal Settings", new String[]{"Crystal Only", "On Ground Only", "Pause On Kill"}, new Boolean[]{true, true, true});
        requireLeftClick = setting("Require Left Click", false);
        pauseInScreen = setting("Pause In Screen", true);
        ignoreFriends = setting("Ignore Friends", true);
        debugTargets = setting("Debug Targets", false).description("Shows rejected target reasons locally");
        delay = setting("Delay", 0f, 0f, 0f, 500f).description("Reaction delay after acquiring the target");
        cooldown = setting("Cooldown", 80f, 100f, 0f, 100f).description("Attack cooldown percentage window");
        tpsSync = setting("TPS Sync", true);
        missChance = setting("Miss Chance", 0f, 0f, 25f).description("Skip a player acquisition until the crosshair leaves them");
        customCooldown = setting("Custom Cooldown", 100f, 200f, 0f, 1000f)
                .invokeVisibility(v -> !swordSettings.getValue("Weapon Only")).description("Milliseconds between non-crystal hits without Weapon Only");
        roll();
    }

    private void roll() {
        nextDelay = delay.getRandomValue(); nextCooldown = cooldown.getRandomValue() / 100;
        nextCustomCooldown = customCooldown.getRandomValue();
    }
    private void clearAcquisition() { acquired = -1; missed = false; }
    @Override public void onEnable() { reset(); }
    @Override public void onDisable() { reset(); }
    private void reset() {
        world = getMc().world; locked = -1; clearAcquisition();
        acquiredAt = lastAttack = 0; lastTimePacket = 0; serverTps = 20; roll();
    }
    public static double cooldownThreshold(double threshold, double tps) {
        return MathHelper.clamp(threshold + (1 - threshold) * (20 - MathHelper.clamp(tps, 10, 20)) / 10, 0, 1);
    }
    @EventListener public void receive(PacketReceiveEvent event) {
        if (!(event.getPacket() instanceof WorldTimeUpdateS2CPacket)) return;
        long now = System.nanoTime(), previous = lastTimePacket; lastTimePacket = now;
        if (previous != 0 && now > previous) serverTps = MathHelper.clamp(20_000_000_000.0 / (now - previous), 1, 20);
    }
    private String rejected(Entity target) {
        if (target == getMc().player || !target.isAlive() || target.isRemoved()) return "self/dead";
        if (target.isInvisible() && !swordSettings.getValue("Attack Invisibles")) return "invisible";
        if (target instanceof PlayerEntity player) {
            if (player.isSpectator() || player.getAbilities().invulnerable) return "spectator/invulnerable";
            if (!targetMode.getValue("Any") && !targetMode.getValue("Players")) return "players disabled";
            if (ignoreFriends.getObject() && Prestige.Companion.getSocialsManager().isFriend(player.getNameForScoreboard())) return "friend";
        } else if (!targetMode.getValue("Any") && !(target instanceof EndCrystalEntity && targetMode.getValue("Crystals"))) return "targets filter";
        Vec3d eye = getMc().player.getEyePos();
        var box = target.getBoundingBox();
        Vec3d closest = new Vec3d(MathHelper.clamp(eye.x, box.minX, box.maxX), MathHelper.clamp(eye.y, box.minY, box.maxY), MathHelper.clamp(eye.z, box.minZ, box.maxZ));
        if (eye.squaredDistanceTo(closest) > Math.pow(getMc().player.getEntityInteractionRange(), 2)) return "out of reach";
        if (!getMc().player.canSee(target)) return "occluded";
        return null;
    }
    @EventListener public void event(TickEvent event) {
        if (!isEnabled() || getMc().player == null || getMc().world == null || getMc().interactionManager == null) return;
        if (world != getMc().world) reset();
        if (locked >= 0) {
            Entity entity = world.getEntityById(locked);
            if (entity == null || !entity.isAlive() || getMc().player.distanceTo(entity) > stickyRange.getObject()) locked = -1;
        }
        if (!getMc().isWindowFocused() || getMc().player.isUsingItem() || pauseInScreen.getObject() && getMc().currentScreen != null
                || requireLeftClick.getObject() && GLFW.glfwGetMouseButton(getMc().getWindow().getHandle(), 0) != GLFW.GLFW_PRESS) {
            clearAcquisition(); return;
        }
        if (!(getMc().crosshairTarget instanceof EntityHitResult hit)) { clearAcquisition(); return; }
        Entity target = hit.getEntity();
        long now = System.currentTimeMillis();
        String reason = rejected(target);
        if (reason != null) {
            clearAcquisition();
            if (debugTargets.getObject() && (debugEntity != target.getId() || now - lastDebug >= 3000)) {
                debugEntity = target.getId(); lastDebug = now;
                getMc().player.sendMessage(Text.literal("[Triggerbot] " + target.getName().getString() + ": " + reason), false);
            }
            return;
        }
        if (target.getId() != acquired) { acquired = target.getId(); acquiredAt = now; missed = false; roll(); }
        if (missed || now - acquiredAt < nextDelay) return;
        boolean crystal = target instanceof EndCrystalEntity;
        var item = getMc().player.getMainHandStack().getItem();
        boolean weapon = item instanceof SwordItem || item instanceof AxeItem || item instanceof MaceItem;
        if (crystal) {
            if (crystalSettings.getValue("Crystal Only") && item != net.minecraft.item.Items.END_CRYSTAL
                    || crystalSettings.getValue("On Ground Only") && !getMc().player.isOnGround()
                    || crystalSettings.getValue("Pause On Kill") && OneLineUtil.isInvalidPlayer()) return;
        } else {
            if (swordSettings.getValue("Weapon Only")) {
                if (!weapon || getMc().player.getAttackCooldownProgress(0) < (tpsSync.getObject() ? cooldownThreshold(nextCooldown, serverTps) : nextCooldown)) return;
            } else if (now - lastAttack < nextCustomCooldown) return;
        }
        if (target instanceof PlayerEntity player) {
            if (player.isBlocking() && !(item instanceof AxeItem)) return;
            boolean falling = !getMc().player.isOnGround() && getMc().player.fallDistance > 0 && getMc().player.getVelocity().y < 0;
            if (weapon && (swordSettings.getValue("Criticals Timing") && !getMc().player.isOnGround() && !falling
                    || swordSettings.getValue("Crit Only") && !falling)) return;
            if (stickyTarget.getObject() && locked >= 0 && locked != target.getId()) return;
            if (Math.random() * 100 < missChance.getObject()) { missed = true; return; }
            if (stickyTarget.getObject()) locked = target.getId();
        }
        getMc().interactionManager.attackEntity(getMc().player, target);
        getMc().player.swingHand(Hand.MAIN_HAND);
        lastAttack = acquiredAt = now; roll();
    }
}
