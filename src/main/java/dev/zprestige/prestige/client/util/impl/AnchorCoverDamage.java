package dev.zprestige.prestige.client.util.impl;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.DamageUtil;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.*;
import net.minecraft.world.BlockView;
import net.minecraft.world.RaycastContext;

/** Anchor damage with an optional virtual cover block; never edits the live world. */
public final class AnchorCoverDamage {
    private AnchorCoverDamage() {}

    public static double estimate(PlayerEntity player, BlockPos anchor, BlockPos cover, BlockState coverState) {
        if (player.getAbilities().creativeMode || player.isSpectator()) return 0;
        var world = player.getWorld();
        Vec3d source = anchor.toCenterPos();
        double distance = player.getPos().distanceTo(source) / 10;
        if (distance > 1) return 0;
        BlockView view = new BlockView() {
            public BlockEntity getBlockEntity(BlockPos pos) { return world.getBlockEntity(pos); }
            public BlockState getBlockState(BlockPos pos) {
                if (pos.equals(anchor)) return Blocks.AIR.getDefaultState();
                return cover != null && pos.equals(cover) ? coverState : world.getBlockState(pos);
            }
            public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
            public int getHeight() { return world.getHeight(); }
            public int getBottomY() { return world.getBottomY(); }
        };
        Box box = player.getBoundingBox();
        double dx = 1 / (box.getLengthX() * 2 + 1), dy = 1 / (box.getLengthY() * 2 + 1), dz = 1 / (box.getLengthZ() * 2 + 1);
        double ox = (1 - Math.floor(1 / dx) * dx) / 2, oz = (1 - Math.floor(1 / dz) * dz) / 2;
        int visible = 0, total = 0;
        for (double x = 0; x <= 1; x += dx) for (double y = 0; y <= 1; y += dy) for (double z = 0; z <= 1; z += dz) {
            Vec3d sample = new Vec3d(MathHelper.lerp(x, box.minX, box.maxX) + ox, MathHelper.lerp(y, box.minY, box.maxY), MathHelper.lerp(z, box.minZ, box.maxZ) + oz);
            if (view.raycast(new RaycastContext(sample, source, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player)).getType() == HitResult.Type.MISS) visible++;
            total++;
        }
        double impact = (1 - distance) * visible / Math.max(1, total);
        float damage = (float)((impact * impact + impact) * 35 + 1);
        damage = switch (world.getDifficulty()) {
            case PEACEFUL -> 0;
            case EASY -> Math.min(damage / 2 + 1, damage);
            case HARD -> damage * 1.5f;
            default -> damage;
        };
        damage = DamageUtil.getDamageLeft(player, damage, world.getDamageSources().explosion(null, null), player.getArmor(),
                (float)player.getAttributeValue(EntityAttributes.GENERIC_ARMOR_TOUGHNESS));
        var resistance = player.getStatusEffect(StatusEffects.RESISTANCE);
        if (resistance != null) damage *= Math.max(0, 1 - (resistance.getAmplifier() + 1) * .2f);
        var registry = world.getRegistryManager().get(RegistryKeys.ENCHANTMENT);
        int epf = 0;
        for (var stack : player.getArmorItems()) {
            epf += EnchantmentHelper.getLevel(registry.entryOf(Enchantments.PROTECTION), stack);
            epf += 2 * EnchantmentHelper.getLevel(registry.entryOf(Enchantments.BLAST_PROTECTION), stack);
        }
        return Math.max(0, damage * (1 - Math.min(20, epf) / 25.0));
    }
}
