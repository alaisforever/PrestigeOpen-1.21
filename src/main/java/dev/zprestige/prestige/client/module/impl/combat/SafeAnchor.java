package dev.zprestige.prestige.client.module.impl.combat;

import dev.zprestige.prestige.api.mixin.IClientPlayerInteractionManager;
import dev.zprestige.prestige.client.Prestige;
import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.Phase;
import dev.zprestige.prestige.client.event.impl.MoveEvent;
import dev.zprestige.prestige.client.event.impl.PacketSendEvent;
import dev.zprestige.prestige.client.event.impl.TickEvent;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.*;
import dev.zprestige.prestige.client.util.impl.*;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.*;
import net.minecraft.world.RaycastContext;
import java.util.*;

/** Cover selection and settings adapted from openprestige SafeAnchor; 1.21 macro adapter retained. */
public class SafeAnchor extends Module {
    public final ModeSetting mode, when, swap, block;
    public final BooleanSetting onlyOwn;
    public final FloatSetting minDamage, maxDamage, fov;
    public final DragSetting delay;
    public final IntSetting limit;
    private final Set<BlockPos> owned = new HashSet<>();
    private final Map<BlockPos, Integer> covers = new HashMap<>();
    private final Map<BlockPos, Long> noticed = new HashMap<>();
    private final Map<BlockPos, Float> reactions = new HashMap<>();
    private ClientWorld world;
    private BlockPos tracked, attempted;
    private int previousCharges;
    private long startedAt, lastScan, attemptedAt, readyAt;
    private Plan pending;
    private boolean rotated, sent;
    private record Plan(BlockPos anchor, BlockPos target, BlockHitResult hit) {}

    public SafeAnchor() {
        super("Safe Anchor", Category.Combat, "Covers dangerous anchors with glowstone or obsidian");
        mode = setting("Mode", "Legit", new String[]{"Legit", "Blatant"});
        onlyOwn = setting("Only Own", true).invokeVisibility(v -> mode.getObject().equals("Blatant"));
        minDamage = setting("Min Damage", 5f, 0f, 30f).description("Minimum estimated damage to you before cover");
        maxDamage = setting("Max Damage", 5f, 0f, 30f).description("Maximum estimated damage to you after cover");
        when = setting("When", "Before Charge", new String[]{"Before Charge", "After Charge"}).invokeVisibility(v -> mode.getObject().equals("Legit"));
        delay = setting("Delay", 20f, 100f, 0f, 500f);
        swap = setting("Swap", "None", new String[]{"None", "Normal", "Silent"});
        block = setting("Block", "Glowstone", new String[]{"Glowstone", "Obsidian"});
        limit = setting("Limit", 1, 1, 5);
        fov = setting("FOV", 180f, 0f, 180f).invokeVisibility(v -> mode.getObject().equals("Blatant"));
    }
    public static SafeAnchor active() {
        for (Module module : Prestige.Companion.getModuleManager().getModules())
            if (module instanceof SafeAnchor safe && safe.isEnabled()) return safe;
        return null;
    }
    private void reset() {
        owned.clear(); covers.clear(); noticed.clear(); reactions.clear();
        tracked = attempted = null; pending = null; rotated = sent = false;
        previousCharges = 0; lastScan = startedAt = attemptedAt = 0; world = getMc().world;
    }
    @Override public void onEnable() { reset(); }
    @Override public void onDisable() { reset(); }
    public void beginMacroActivation() { pending = null; attempted = null; sent = rotated = false; }
    private boolean ready() {
        return isEnabled() && getMc().player != null && getMc().world != null && getMc().interactionManager != null
                && getMc().currentScreen == null && getMc().isWindowFocused() && getMc().player.isAlive()
                && !getMc().player.isSpectator() && !getMc().player.isUsingItem() && !getMc().world.getDimension().respawnAnchorWorks();
    }
    private net.minecraft.item.Item item() { return block.getObject().equals("Glowstone") ? Items.GLOWSTONE : Items.OBSIDIAN; }
    private net.minecraft.block.BlockState coverState() { return (block.getObject().equals("Glowstone") ? Blocks.GLOWSTONE : Blocks.OBSIDIAN).getDefaultState(); }
    private boolean anchor(BlockPos pos) { return pos != null && world.getBlockState(pos).isOf(Blocks.RESPAWN_ANCHOR); }
    private boolean eligible(BlockPos pos) {
        if (!anchor(pos) || covers.getOrDefault(pos, 0) >= limit.getObject()) return false;
        if (getMc().player.getEyePos().squaredDistanceTo(pos.toCenterPos()) > Math.pow(getMc().player.getBlockInteractionRange() + 1, 2)) return false;
        return AnchorCoverDamage.estimate(getMc().player, pos, null, null) >= minDamage.getObject();
    }
    private boolean hasBlock() {
        return swap.getObject().equals("None") ? getMc().player.getMainHandStack().isOf(item()) : AnchorUtil.findHotbar(item()) >= 0;
    }
    @EventListener public void sent(PacketSendEvent event) {
        if (!isEnabled() || getMc().player == null || getMc().world == null || event.isCancelled()) return;
        if (!(event.getPacket() instanceof PlayerInteractBlockC2SPacket packet)
                || !getMc().player.getStackInHand(packet.getHand()).isOf(Items.RESPAWN_ANCHOR)) return;
        if (world != getMc().world) reset();
        BlockHitResult hit = packet.getBlockHitResult();
        BlockPos pos = world.getBlockState(hit.getBlockPos()).isReplaceable() ? hit.getBlockPos() : hit.getBlockPos().offset(hit.getSide());
        owned.add(pos.toImmutable()); tracked = pos.toImmutable(); previousCharges = 0;
        noticed.put(pos.toImmutable(), System.currentTimeMillis()); reactions.put(pos.toImmutable(), delay.getRandomValue());
    }
    private void updatePending() {
        if (pending == null) return;
        if (!anchor(pending.anchor) || sent && world.getBlockState(pending.target).isOf(coverState().getBlock())
                || sent && System.currentTimeMillis() - startedAt >= 250) {
            attempted = pending.anchor; attemptedAt = System.currentTimeMillis();
            pending = null; sent = rotated = false;
        }
    }
    public boolean busy() {
        if (!ready()) return false;
        if (world != getMc().world) { reset(); return false; }
        updatePending(); return pending != null;
    }
    public boolean beforeExplosion(BlockPos pos) {
        if (!ready() || !mode.getObject().equals("Blatant")) return true;
        if (world != getMc().world) reset();
        updatePending();
        if (pending != null) return false;
        if (pos.equals(attempted) && System.currentTimeMillis() - attemptedAt < 1500) return true;
        if (!eligible(pos) || onlyOwn.getObject() && !owned.contains(pos) || !hasBlock()) return true;
        Plan plan = choose(pos);
        if (plan == null) { attempted = pos.toImmutable(); attemptedAt = System.currentTimeMillis(); return true; }
        long now = System.currentTimeMillis();
        noticed.putIfAbsent(pos.toImmutable(), now);
        reactions.computeIfAbsent(pos.toImmutable(), p -> delay.getRandomValue());
        pending = plan; readyAt = noticed.get(pos) + (long)(float)reactions.get(pos); return false;
    }
    @EventListener public void event(TickEvent event) {
        if (!ready()) return;
        if (world != getMc().world) reset();
        updatePending();
        owned.removeIf(pos -> !anchor(pos) && System.currentTimeMillis() - noticed.getOrDefault(pos, 0L) > 1500);
        covers.keySet().removeIf(pos -> !anchor(pos));
        if (pending != null) return;
        long now = System.currentTimeMillis();
        if (mode.getObject().equals("Legit")) {
            if (!anchor(tracked) || !hasBlock()) return;
            int charges = world.getBlockState(tracked).get(RespawnAnchorBlock.CHARGES);
            if (charges > previousCharges) { noticed.put(tracked, now); reactions.put(tracked, delay.getRandomValue()); }
            previousCharges = charges;
            if (when.getObject().equals("After Charge") && charges == 0 || !eligible(tracked)) return;
            if (now - noticed.getOrDefault(tracked, now) < reactions.getOrDefault(tracked, delay.getFirst())) return;
            BlockHitResult hit = AnchorUtil.getTarget();
            if (hit == null || hit.getBlockPos().equals(tracked)) return;
            BlockPos target = world.getBlockState(hit.getBlockPos()).isReplaceable() ? hit.getBlockPos() : hit.getBlockPos().offset(hit.getSide());
            if (target.getY() != tracked.getY() || target.getSquaredDistance(tracked) > 25 || !placeable(target)) return;
            if (AnchorCoverDamage.estimate(getMc().player, tracked, target, coverState()) > maxDamage.getObject()) return;
            pending = new Plan(tracked, target.toImmutable(), hit); place();
        } else {
            if (now - lastScan < 100 || !hasBlock()) return;
            lastScan = now;
            BlockPos center = getMc().player.getBlockPos();
            List<BlockPos> anchors = new ArrayList<>();
            for (BlockPos pos : BlockPos.iterate(center.add(-5,-3,-5), center.add(5,3,5))) {
                if (anchor(pos) && (!onlyOwn.getObject() || owned.contains(pos))) anchors.add(pos.toImmutable());
            }
            anchors.sort(Comparator.comparingDouble(pos -> getMc().player.squaredDistanceTo(pos.toCenterPos())));
            noticed.keySet().removeIf(pos -> !anchors.contains(pos) && !owned.contains(pos));
            reactions.keySet().retainAll(noticed.keySet());
            int checked = 0;
            for (BlockPos pos : anchors) {
                noticed.putIfAbsent(pos, now); reactions.computeIfAbsent(pos, p -> delay.getRandomValue());
                if (now - noticed.get(pos) < reactions.get(pos) || pos.equals(attempted) && now - attemptedAt < 1500) continue;
                if (!eligible(pos)) continue;
                pending = choose(pos); readyAt = now;
                if (pending != null || ++checked >= 4) break;
            }
        }
    }
    private boolean placeable(BlockPos target) { return world.getBlockState(target).isReplaceable() && !BlockUtil.INSTANCE.isCollidesEntity(target); }
    private BlockHitResult trace(Vec3d point) {
        return world.raycast(new RaycastContext(getMc().player.getEyePos(), point, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, getMc().player));
    }
    private Plan choose(BlockPos anchor) {
        Plan best = null; double bestDamage = Double.MAX_VALUE;
        for (int x=-5; x<=5; x++) for (int z=-5; z<=5; z++) {
            BlockPos target = anchor.add(x,0,z);
            if (target.equals(anchor) || !placeable(target)) continue;
            for(Direction face:Direction.values()) {
            BlockPos support=target.offset(face.getOpposite());
            if(world.getBlockState(support).isReplaceable() || world.getBlockState(support).isOf(Blocks.RESPAWN_ANCHOR))continue;
            Vec3d point = support.toCenterPos().add(Vec3d.of(face.getVector()).multiply(.5));
            if (getMc().player.getEyePos().squaredDistanceTo(point) > Math.pow(getMc().player.getBlockInteractionRange(), 2)) continue;
            BlockHitResult hit = trace(point.subtract(Vec3d.of(face.getVector()).multiply(.001)));
            if (hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(support) || hit.getSide() != face) continue;
            Rotation rotation = RotationUtil.INSTANCE.getNeededRotations(hit.getPos());
            if (Math.abs(MathHelper.wrapDegrees(rotation.getYaw() - getMc().player.getYaw())) > fov.getObject()) continue;
            double damage = AnchorCoverDamage.estimate(getMc().player, anchor, target, coverState());
            if (damage <= maxDamage.getObject() && damage < bestDamage) { bestDamage = damage; best = new Plan(anchor.toImmutable(), target.toImmutable(), hit); }
            }
        }
        return best;
    }
    @EventListener public void event(MoveEvent event) {
        if (!ready() || !mode.getObject().equals("Blatant")) return;
        if (world != getMc().world) { reset(); return; }
        updatePending();
        if (pending == null || sent || System.currentTimeMillis() < readyAt) return;
        if (event.getPhase() == Phase.PRE) {
            Rotation rotation = RotationUtil.INSTANCE.getNeededRotations(pending.hit.getPos());
            event.setYaw(rotation.getYaw()); event.setPitch(rotation.getPitch()); event.setCancelled(); rotated = true;
        } else if (event.getPhase() == Phase.POST && rotated) { event.setCancelled(); place(); rotated = false; }
    }
    private void place() {
        if (pending == null || sent || !ready()) return;
        if (!placeable(pending.target) || !hasBlock()) { attempted = pending.anchor; attemptedAt = System.currentTimeMillis(); pending = null; return; }
        int previous = getMc().player.getInventory().selectedSlot;
        try {
            if (!swap.getObject().equals("None")) getMc().player.getInventory().selectedSlot = AnchorUtil.findHotbar(item());
            if (AnchorUtil.interact(pending.hit, Hand.MAIN_HAND)) {
                sent = true; startedAt = System.currentTimeMillis();
                covers.merge(pending.anchor, 1, Integer::sum);
                noticed.put(pending.anchor, startedAt); reactions.put(pending.anchor, delay.getRandomValue());
            } else {
                attempted = pending.anchor; attemptedAt = System.currentTimeMillis(); pending = null;
            }
        } finally {
            if (swap.getObject().equals("Silent")) {
                getMc().player.getInventory().selectedSlot = previous;
                ((IClientPlayerInteractionManager)getMc().interactionManager).prestige$syncSelectedSlot();
            }
        }
    }
}
