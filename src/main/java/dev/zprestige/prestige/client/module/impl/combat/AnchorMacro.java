package dev.zprestige.prestige.client.module.impl.combat;

import dev.zprestige.prestige.api.mixin.IClientPlayerInteractionManager;
import dev.zprestige.prestige.client.Prestige;
import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.Phase;
import dev.zprestige.prestige.client.event.impl.Render2DEvent;
import dev.zprestige.prestige.client.event.impl.KeyEvent;
import dev.zprestige.prestige.client.event.impl.MoveEvent;
import dev.zprestige.prestige.client.event.impl.PacketReceiveEvent;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.block.BlockState;
import dev.zprestige.prestige.client.util.impl.RotationUtil;
import net.minecraft.util.math.*;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.RaycastContext;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.*;
import dev.zprestige.prestige.client.util.impl.AnchorUtil;
import dev.zprestige.prestige.client.util.impl.AnchorMacroActivation;
import dev.zprestige.prestige.client.util.impl.AnchorMacroStepper;
import dev.zprestige.prestige.client.util.impl.AnchorMacroPacer;
import dev.zprestige.prestige.client.util.impl.BlockUtil;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.glfw.GLFW;
import java.util.HashMap;
import java.util.Map;

public class AnchorMacro extends Module {
    public final DragSetting delay;
    public final BooleanSetting onlyOwnAnchors;
    public final BooleanSetting place;
    public final BindSetting placeBind;
    public final BooleanSetting placeSwapBack;
    public final BooleanSetting glowstone;
    public final ModeSetting glowstoneSwap;
    public final BooleanSetting glowstoneSwapBack;
    public final BooleanSetting onlyOnPlaceBind;
    public final BooleanSetting explode;
    public final ModeSetting explodeSwap;
    public final IntSetting switchTo;
    public final BooleanSetting explodeSwapBack;
    public final BooleanSetting silentAim;
    public final FloatSetting aimFov;
    public final BooleanSetting minepvpBypass;
    private AimAction aimed;
    private boolean dispatching, aimRotated;
    private record AimAction(Action action, BlockPos pos, int slot, String mode, boolean back, BlockHitResult hit, long generation) {}
    private final AnchorMacroPacer pacer = new AnchorMacroPacer();

    private enum Action { PLACE, CHARGE, EXPLODE }
    private final Map<BlockPos, Long> ownedAnchors = new HashMap<>();
    private ClientWorld sessionWorld;
    private int restoreSlot = -1;
    private int restoreFrom = -1;
    private BlockPos pendingPos;
    private Action pendingAction;
    private long pendingSince;
    private long pendingActivation;
    private boolean pendingConfirmed;
    private int inputKey = -1;
    private boolean inputHold;
    private boolean previousPlaceDown;
    private final AnchorMacroActivation activation = new AnchorMacroActivation();
    private BlockPos cycleAnchor;
    private final AnchorMacroStepper stepper = new AnchorMacroStepper();
    private long progressRevision;
    private int failedAttemptTick = Integer.MIN_VALUE;

    public AnchorMacro() {
        super("Anchor Macro", Category.Combat, "Configurable anchor placement, charging and detonation");
        delay = setting("Delay", 30.0f, 50.0f, 0.0f, 200.0f).description("Shared delay in milliseconds between macro actions");
        minepvpBypass = setting("MinePVP Bypass", false).description("Waits for server block confirmations; disable for the faster predicted sequence on other servers");
        silentAim = setting("Silent Aim", false).description("Finds visible anchor targets without turning the camera");
        aimFov = setting("Aim FOV", 90f, 0f, 180f).invokeVisibility(v -> silentAim.getObject()).description("Maximum yaw offset in degrees, following OpenPrestige Anchor Placer");
        onlyOwnAnchors = setting("Only Own Anchors", false).description("Only charge or detonate anchors placed by this module during this activation");
        place = setting("Place", false).description("Enables placement while Place Bind is active");
        placeBind = setting("Place Bind", -1).description("Runs the macro; right-click the bind to switch between Toggle and Hold");
        placeSwapBack = setting("Place Swap Back", false).invokeVisibility(value -> place.getObject()).description("Returns to the previous slot after placing");
        glowstone = setting("Glowstone", false).description("Charges an empty anchor once before exploding");
        glowstoneSwap = setting("Glowstone Swap", "None", new String[]{"None", "Swap"}).invokeVisibility(value -> glowstone.getObject()).description("None requires glowstone in hand; Swap selects it from the hotbar");
        glowstoneSwapBack = setting("Glowstone Swap Back", false).invokeVisibility(value -> glowstone.getObject() && glowstoneSwap.getObject().equals("Swap")).description("Returns to the previous slot after charging");
        onlyOnPlaceBind = setting("Only On Place Bind", false).description("Requires the bind to remain active; when off, a started cycle may finish after release");
        explode = setting("Explode", false).description("Detonates charged anchors");
        explodeSwap = setting("Explode Swap", "None", new String[]{"None", "Swap", "Silent"}).invokeVisibility(value -> explode.getObject()).description("None uses the held item; Swap selects Explode Slot; Silent restores it within the interaction");
        switchTo = setting("Explode Slot", 1, 1, 9).invokeVisibility(value -> explode.getObject() && !explodeSwap.getObject().equals("None")).description("Hotbar slot used to explode; it must not contain glowstone");
        explodeSwapBack = setting("Explode Swap Back", false).invokeVisibility(value -> explode.getObject() && explodeSwap.getObject().equals("Swap")).description("Returns to the previous slot after exploding; Silent always restores it");
    }

    public static boolean controlsAnchorActions() {
        for (Module module : Prestige.Companion.getModuleManager().getModules()) {
            if (module instanceof AnchorMacro macro && macro.isEnabled() && macro.hasControl()) return true;
        }
        return false;
    }

    private boolean hasControl() {
        if (getMc().player == null || getMc().world == null || getMc().currentScreen != null
                || !getMc().isWindowFocused()) return false;
        if (restoreSlot >= 0 || pendingAction != null) return true;
        boolean held = isPlaceBindActive();
        if (!activation.started() || activation.finished()) return false;
        if (onlyOnPlaceBind.getObject() && !held) return false;
        return place.getObject() && held || glowstone.getObject() || explode.getObject();
    }

    @Override
    public void onEnable() {
        clearState();
        sessionWorld = getMc().world;
        resetDelay();
    }

    @Override
    public void onDisable() {
        restoreSelection();
        clearState();
    }

    private void clearState() {
        aimed = null; dispatching = aimRotated = false;
        ownedAnchors.clear();
        sessionWorld = null;
        restoreSlot = restoreFrom = -1;
        pendingPos = null;
        pendingAction = null;
        pendingConfirmed = false;
        inputKey = -1;
        previousPlaceDown = false;
        activation.reset();
        cycleAnchor = null;
        failedAttemptTick = Integer.MIN_VALUE;
    }

    @EventListener
    public void event(KeyEvent event) {
        if (!isEnabled()) return;
        if (event.getKey() != placeBind.getObject() || getMc().currentScreen != null
                || !getMc().isWindowFocused()) return;
        boolean hold = placeBind.isListening();
        if (inputKey != event.getKey() || inputHold != hold) {
            inputKey = event.getKey();
            inputHold = hold;
            activation.reset();
        }
        if (event.getAction() == GLFW.GLFW_PRESS) {
            pressPlaceBind(hold);
            previousPlaceDown = true;
        } else if (event.getAction() == GLFW.GLFW_RELEASE) {
            previousPlaceDown = false;
            activation.release(hold);
        }
    }

    @EventListener
    public void event(Render2DEvent event) {
        if (isEnabled()) advanceMacro();
    }

    @EventListener public void event(MoveEvent event) {
        if(isEnabled() && event.getPhase()==Phase.POST) advanceMacro();
    }

    private void advanceMacro() {
        stepper.advance(() -> progressRevision, this::stepMacro);
    }

    private void stepMacro() {
        if (!isEnabled()) return;
        if (getMc().world != sessionWorld) {
            clearState();
            sessionWorld = getMc().world;
            resetDelay();
        }
        if (getMc().player == null || getMc().world == null || getMc().interactionManager == null) return;
        if (aimed != null) return;
        cleanOwnership();
        if (!pacer.ready(delay.getValue())) return;
        if (restoreSlot >= 0) {
            restoreSelection();
            progressRevision++;
        }
        boolean held = isPlaceBindActive();
        if ((!activation.started() || activation.finished()) && pendingAction == null) return;
        if (!getMc().isWindowFocused() || getMc().currentScreen != null || !getMc().player.isAlive()
                || getMc().player.isUsingItem() || getMc().player.isSneaking()
                || getMc().world.getDimension().respawnAnchorWorks()) {
            return;
        }
        if (getMc().player.age == failedAttemptTick) return;
        SafeAnchor safeAnchor = SafeAnchor.active();
        if (safeAnchor != null && safeAnchor.mode.getObject().equals("Blatant") && safeAnchor.busy()) return;
        if (pendingAction != null) {
            boolean isAnchor = getMc().world.getBlockState(pendingPos).isOf(Blocks.RESPAWN_ANCHOR);
            boolean complete = actionComplete(getMc().world.getBlockState(pendingPos));
            if (!complete && System.currentTimeMillis() - pendingSince < 1500) return;
            Action previousAction = pendingAction;
            // A locally predicted explosion can be rejected/reverted by the server.
            // Keep the same activation alive when the server still has its anchor.
            boolean retryExplosion = minepvpBypass.getObject() && previousAction == Action.EXPLODE && !complete && isAnchor;
            if (!complete && previousAction == Action.PLACE) ownedAnchors.remove(pendingPos);
            if (complete && previousAction == Action.EXPLODE) ownedAnchors.remove(pendingPos);
            pendingAction = null;
            pendingPos = null;
            pendingConfirmed = false;
            progressRevision++;
            if (previousAction == Action.EXPLODE && !retryExplosion || !complete && previousAction == Action.PLACE
                    || !isAnchor && previousAction == Action.CHARGE
                    || complete && previousAction == Action.CHARGE && !explode.getObject()
                    || complete && previousAction == Action.PLACE && !glowstone.getObject() && !explode.getObject()) {
                activation.finish(pendingActivation);
                cycleAnchor = null;
                if (activation.finished()) return;
            }
        }
        if (!activation.started() || activation.finished() || onlyOnPlaceBind.getObject() && !held) return;
        if (activation.hasPlaced() && cycleAnchor != null
                && !getMc().world.getBlockState(cycleAnchor).isOf(Blocks.RESPAWN_ANCHOR)) {
            activation.finish();
            cycleAnchor = null;
            return;
        }
        BlockHitResult hit = silentAim.getObject() ? aimTarget() : AnchorUtil.getTarget();
        if (hit == null) return;
        var state = getMc().world.getBlockState(hit.getBlockPos());
        if (state.isOf(Blocks.RESPAWN_ANCHOR)) {
            if (onlyOwnAnchors.getObject() && !ownedAnchors.containsKey(hit.getBlockPos())) return;
            if (state.get(RespawnAnchorBlock.CHARGES) == 0) {
                if (!glowstone.getObject()) {
                    if (activation.hasPlaced()) activation.finish();
                    return;
                }
                int slot = glowstoneSwap.getObject().equals("None") ? selectedSlot() : AnchorUtil.findHotbar(Items.GLOWSTONE);
                if (slot >= 0 && getMc().player.getInventory().getStack(slot).isOf(Items.GLOWSTONE)) {
                    prepare(Action.CHARGE, hit.getBlockPos(), slot, glowstoneSwap.getObject(), glowstoneSwapBack.getObject(), hit);
                }
            } else if (!explode.getObject()) {
                if (activation.hasPlaced()) activation.finish();
            } else if (!getMc().player.getOffHandStack().isOf(Items.GLOWSTONE)) {
                int slot = explodeSwap.getObject().equals("None") ? selectedSlot() : switchTo.getObject() - 1;
                if (slot >= 0 && slot < 9 && !getMc().player.getInventory().getStack(slot).isOf(Items.GLOWSTONE)) {
                    if (safeAnchor != null && !safeAnchor.beforeExplosion(hit.getBlockPos())) return;
                    prepare(Action.EXPLODE, hit.getBlockPos(), slot, explodeSwap.getObject(), explodeSwapBack.getObject(), hit);
                }
            }
            return;
        }
        if (!place.getObject() || !held || !activation.canPlace()) return;
        int slot = AnchorUtil.findHotbar(Items.RESPAWN_ANCHOR);
        if (slot < 0) return;
        BlockPos pos = placementPos(hit);
        if (canPlace(pos)) prepare(Action.PLACE, pos, slot, "Swap", placeSwapBack.getObject(), hit);
    }

    private boolean actionComplete(BlockState state) {
        if(minepvpBypass.getObject())return pendingConfirmed;
        boolean anchor=state.isOf(Blocks.RESPAWN_ANCHOR);
        return switch(pendingAction){
            case PLACE -> anchor;
            case CHARGE -> anchor && state.get(RespawnAnchorBlock.CHARGES)>0;
            case EXPLODE -> !anchor;
        };
    }

    private void prepare(Action action, BlockPos pos, int slot, String mode, boolean swapBack, BlockHitResult hit) {
        if (silentAim.getObject() && !dispatching) {
            aimed = new AimAction(action, pos.toImmutable(), slot, mode, swapBack, hit, activation.generation());
            return;
        }
        int previous = selectedSlot();
        if (mode.equals("Silent")) {
            try {
                getMc().player.getInventory().selectedSlot = slot;
                interact(action, pos, hit);
            } finally {
                getMc().player.getInventory().selectedSlot = previous;
                syncSelectedSlot();
            }
        } else if (previous != slot && mode.equals("Swap")) {
            getMc().player.getInventory().selectedSlot = slot;
            try {
                interact(action, pos, hit);
            } finally {
                if (swapBack) {
                    restoreSlot = previous;
                    restoreFrom = slot;
                }
            }
        } else {
            interact(action, pos, hit);
        }
        resetDelay();
    }

    private boolean withinAim(BlockHitResult hit) {
        var rotation = RotationUtil.INSTANCE.getNeededRotations(hit.getPos());
        return Math.abs(MathHelper.wrapDegrees(rotation.getYaw()-getMc().player.getYaw())) <= aimFov.getObject();
    }

    private BlockHitResult visibleFace(BlockPos pos, Direction face) {
        Vec3d point=pos.toCenterPos().add(Vec3d.of(face.getVector()).multiply(.5));
        if (getMc().player.getEyePos().squaredDistanceTo(point)>Math.pow(getMc().player.getBlockInteractionRange(),2)) return null;
        var hit=getMc().world.raycast(new RaycastContext(getMc().player.getEyePos(),point.subtract(Vec3d.of(face.getVector()).multiply(.001)),RaycastContext.ShapeType.OUTLINE,RaycastContext.FluidHandling.NONE,getMc().player));
        return hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(pos)&&hit.getSide()==face&&withinAim(hit)?hit:null;
    }

    /** Same visible-face / least angular distance selection as the supplied Anchor Placer. */
    private BlockHitResult aimTarget() {
        if (cycleAnchor!=null && getMc().world.getBlockState(cycleAnchor).isOf(Blocks.RESPAWN_ANCHOR)) {
            for (Direction face:Direction.values()) { var hit=visibleFace(cycleAnchor,face);if(hit!=null)return hit; }
            return null;
        }
        BlockHitResult direct=AnchorUtil.getTarget();
        if(direct!=null&&withinAim(direct)&&(getMc().world.getBlockState(direct.getBlockPos()).isOf(Blocks.RESPAWN_ANCHOR)||canPlace(placementPos(direct))))return direct;
        BlockHitResult best=null;double score=Double.MAX_VALUE;
        BlockPos center=getMc().player.getBlockPos();
        for(BlockPos pos:BlockPos.iterate(center.add(-5,-5,-5),center.add(5,5,5))) {
            if(getMc().player.getEyePos().squaredDistanceTo(pos.toCenterPos())>Math.pow(getMc().player.getBlockInteractionRange()+.9,2))continue;
            var state=getMc().world.getBlockState(pos);if(state.isReplaceable())continue;
            for(Direction face:Direction.values()) {
                if(!state.isOf(Blocks.RESPAWN_ANCHOR)&&(!place.getObject()||!canPlace(pos.offset(face))))continue;
                var hit=visibleFace(pos,face);if(hit==null)continue;
                var rotation=RotationUtil.INSTANCE.getNeededRotations(hit.getPos());
                double angle=Math.hypot(MathHelper.wrapDegrees(rotation.getYaw()-getMc().player.getYaw()),rotation.getPitch()-getMc().player.getPitch());
                if(angle<score){score=angle;best=hit;}
            }
        }
        return best;
    }

    @EventListener public void aim(MoveEvent event) {
        if(aimed==null)return;
        if(!isEnabled()||!silentAim.getObject()||getMc().world!=sessionWorld||getMc().player==null||getMc().currentScreen!=null
                ||!getMc().isWindowFocused()||getMc().player.isUsingItem()||getMc().player.isSneaking()
                ||!getMc().player.isAlive()||!activation.started()||onlyOnPlaceBind.getObject()&&!isPlaceBindActive()
                ||aimed.generation()!=activation.generation()||activation.finished()) {aimed=null;aimRotated=false;return;}
        SafeAnchor safe=SafeAnchor.active();if(safe!=null&&safe.busy())return;
        if(event.getPhase()==Phase.PRE){
            if(!withinAim(aimed.hit())){aimed=null;return;}
            var rotation=RotationUtil.INSTANCE.getNeededRotations(aimed.hit().getPos());
            event.setYaw(rotation.getYaw());event.setPitch(rotation.getPitch());event.setCancelled();aimRotated=true;
        }else if(event.getPhase()==Phase.POST&&aimRotated){
            event.setCancelled();AimAction action=aimed;aimed=null;aimRotated=false;
            dispatching=true;
            try{prepare(action.action(),action.pos(),action.slot(),action.mode(),action.back(),action.hit());}
            finally{dispatching=false;}
        }
    }

    private void interact(Action action, BlockPos pos, BlockHitResult hit) {
        if (!isEnabled() || !activation.started() || activation.finished()) return;
        if (getMc().player.age == failedAttemptTick) return;
        if (AnchorUtil.interact(hit, Hand.MAIN_HAND)) {
            progressRevision++;
            if (action == Action.PLACE) {
                ownedAnchors.put(pos.toImmutable(), System.currentTimeMillis());
                cycleAnchor = pos.toImmutable();
                activation.placed();
            }
            pendingAction = action;
            pendingPos = pos.toImmutable();
            pendingSince = System.currentTimeMillis();
            pendingActivation = activation.generation();
            pendingConfirmed = false;
        } else {
            // A rejected local interaction may have sent a request; retry only
            // after the next game tick, rather than once per rendered frame.
            failedAttemptTick = getMc().player.age;
        }
    }

    @EventListener public void confirmation(PacketReceiveEvent event) {
        if(!(event.getPacket() instanceof BlockUpdateS2CPacket) && !(event.getPacket() instanceof ChunkDeltaUpdateS2CPacket))return;
        if(!getMc().isOnThread()){getMc().execute(()->confirmation(event));return;}
        if(!isEnabled() || pendingAction==null || getMc().world!=sessionWorld)return;
        if(event.getPacket() instanceof BlockUpdateS2CPacket update) confirm(update.getPos(),update.getState());
        else if(event.getPacket() instanceof ChunkDeltaUpdateS2CPacket update) update.visitUpdates(this::confirm);
    }

    private void confirm(BlockPos pos, BlockState state) {
        if(pendingAction==null || !pos.equals(pendingPos))return;
        boolean anchor=state.isOf(Blocks.RESPAWN_ANCHOR);
        pendingConfirmed |= switch(pendingAction){
            case PLACE -> anchor;
            case CHARGE -> anchor && state.get(RespawnAnchorBlock.CHARGES)>0;
            case EXPLODE -> !anchor;
        };
    }

    private void cleanOwnership() {
        long now = System.currentTimeMillis();
        ownedAnchors.entrySet().removeIf(entry -> {
            if (getMc().world.getBlockState(entry.getKey()).isOf(Blocks.RESPAWN_ANCHOR)) {
                entry.setValue(-1L);
                return false;
            }
            return entry.getValue() < 0 || now - entry.getValue() > 1500;
        });
    }

    private BlockPos placementPos(BlockHitResult hit) {
        return getMc().world.getBlockState(hit.getBlockPos()).isReplaceable()
                ? hit.getBlockPos().toImmutable() : hit.getBlockPos().offset(hit.getSide());
    }

    private boolean canPlace(BlockPos pos) {
        return getMc().world.getBlockState(pos).isReplaceable() && !BlockUtil.INSTANCE.isCollidesEntity(pos);
    }

    private boolean isPlaceBindActive() {
        int key = placeBind.getObject();
        long window = getMc().getWindow().getHandle();
        boolean down = key >= 9997 && key <= 9999
                ? GLFW.glfwGetMouseButton(window, 9999 - key) == GLFW.GLFW_PRESS
                : key >= GLFW.GLFW_KEY_SPACE && key <= GLFW.GLFW_KEY_LAST && GLFW.glfwGetKey(window, key) == GLFW.GLFW_PRESS;
        boolean hold = placeBind.isListening();
        if (key != inputKey || hold != inputHold) {
            inputKey = key;
            inputHold = hold;
            previousPlaceDown = down;
            activation.reset();
            return false;
        }
        if (getMc().currentScreen != null || !getMc().isWindowFocused()) {
            previousPlaceDown = down;
            activation.reset();
            return false;
        }
        if (down && !previousPlaceDown) pressPlaceBind(hold);
        if (!down && previousPlaceDown) activation.release(hold);
        previousPlaceDown = down;
        return activation.active(hold, down);
    }

    private int selectedSlot() {
        return getMc().player.getInventory().selectedSlot;
    }

    private void pressPlaceBind(boolean hold) {
        long previous = activation.generation();
        activation.press(hold);
        if (previous != activation.generation()) {
            SafeAnchor safe = SafeAnchor.active();
            if (safe != null) safe.beginMacroActivation();
        }
    }

    private void restoreSelection() {
        if (restoreSlot >= 0 && getMc().player != null && selectedSlot() == restoreFrom) {
            getMc().player.getInventory().selectedSlot = restoreSlot;
        }
        restoreSlot = restoreFrom = -1;
    }

    private void syncSelectedSlot() {
        if (getMc().interactionManager != null && getMc().getNetworkHandler() != null) {
            ((IClientPlayerInteractionManager) getMc().interactionManager).prestige$syncSelectedSlot();
        }
    }

    private void resetDelay() {
        delay.setValue();
        pacer.reset();
    }
}
