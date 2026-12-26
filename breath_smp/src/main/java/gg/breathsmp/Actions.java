package gg.breathsmp;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/** Active abilities that need custom logic. */
final class Actions {
    private static final double TARGET_RANGE = 24;

    private static final RegistryKey<DamageType> TRUE_FIRE =
            RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Identifier.of("breath_smp", "true_fire"));

    private Actions() {}

    static ServerWorld world(ServerPlayerEntity player) {
        return (ServerWorld) player.getEntityWorld();
    }

    private static boolean isEnemy(ServerPlayerEntity self, Entity other) {
        if (other == self || !other.isAlive() || other.isSpectator()) return false;
        if (!(other instanceof LivingEntity) || other instanceof ArmorStandEntity) return false;
        if (self.isTeammate(other)) return false;
        if (other instanceof PlayerEntity player) return !player.isCreative();
        return other instanceof HostileEntity;
    }

    private static List<LivingEntity> enemiesAround(ServerPlayerEntity self, Vec3d center, double radius) {
        Box box = Box.of(center, radius * 2, radius * 2, radius * 2);
        List<LivingEntity> found = new ArrayList<>();
        for (Entity e : world(self).getOtherEntities(self, box)) {
            if (isEnemy(self, e) && e.squaredDistanceTo(center) <= radius * radius) {
                found.add((LivingEntity) e);
            }
        }
        return found;
    }

    /** The enemy in the crosshair, not looking through walls. */
    private static LivingEntity target(ServerPlayerEntity self) {
        Vec3d start = self.getEyePos();
        HitResult wall = self.raycast(TARGET_RANGE, 1.0f, false);
        Vec3d end = wall.getPos();
        Box search = Box.of(start, TARGET_RANGE * 2, TARGET_RANGE * 2, TARGET_RANGE * 2);
        EntityHitResult hit = ProjectileUtil.raycast(self, start, end, search,
                e -> isEnemy(self, e), start.squaredDistanceTo(end));
        return hit == null ? null : (LivingEntity) hit.getEntity();
    }

    private static void effect(LivingEntity target, net.minecraft.registry.entry.RegistryEntry<
            net.minecraft.entity.effect.StatusEffect> type, int ticks, int amplifier) {
        target.addStatusEffect(new StatusEffectInstance(type, ticks, amplifier));
    }

    private static void hurt(ServerPlayerEntity self, LivingEntity target, float amount) {
        ServerWorld world = world(self);
        target.damage(world, world.getDamageSources().indirectMagic(self, self), amount);
    }

    private static void push(Entity entity, Vec3d velocity) {
        entity.setVelocity(velocity);
        entity.velocityDirty = true;
        if (entity instanceof ServerPlayerEntity player) {
            player.networkHandler.sendPacket(new EntityVelocityUpdateS2CPacket(player));
        }
    }

    static boolean dash(AbilityManager manager, ServerPlayerEntity self) {
        Vec3d look = self.getRotationVec(1.0f);
        push(self, new Vec3d(look.x * 2.0, Math.max(0.35, look.y * 1.2), look.z * 2.0));
        manager.buff(self, 2, new Ability.Effect(StatusEffects.RESISTANCE, 1));
        return true;
    }

    static boolean grapple(AbilityManager manager, ServerPlayerEntity self) {
        LivingEntity enemy = target(self);
        Vec3d goal;
        if (enemy != null) {
            goal = enemy.getEyePos();
        } else {
            HitResult hit = self.raycast(32, 1.0f, false);
            if (hit.getType() == HitResult.Type.MISS) return false;
            goal = hit.getPos();
        }
        Vec3d offset = goal.subtract(self.getEyePos());
        double strength = Math.min(2.5, 0.4 + Math.sqrt(offset.squaredDistanceTo(Vec3d.ZERO)) * 0.09);
        push(self, offset.normalize().multiply(strength).add(0, 0.35, 0));
        manager.buff(self, 4, new Ability.Effect(StatusEffects.SLOW_FALLING, 0));
        return true;
    }

    static boolean vampire(AbilityManager manager, ServerPlayerEntity self) {
        manager.vampireHits.put(self.getUuid(), 4);
        manager.venomHits.remove(self.getUuid());
        return true;
    }

    static boolean venom(AbilityManager manager, ServerPlayerEntity self) {
        manager.venomHits.put(self.getUuid(), 4);
        manager.vampireHits.remove(self.getUuid());
        return true;
    }

    static boolean thunder(AbilityManager manager, ServerPlayerEntity self) {
        LivingEntity enemy = target(self);
        if (enemy == null) return false;
        ServerWorld world = world(self);
        for (int i = 0; i < 3; i++) {
            manager.later(i * 12, () -> {
                if (!enemy.isAlive() || enemy.getEntityWorld() != world) return;
                // Cosmetic bolt: no fire and no block damage. Damage is applied separately.
                LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(world, SpawnReason.TRIGGERED);
                if (bolt != null) {
                    bolt.refreshPositionAfterTeleport(enemy.getX(), enemy.getY(), enemy.getZ());
                    bolt.setCosmetic(true);
                    world.spawnEntity(bolt);
                }
                hurt(self, enemy, 5.0f);
                effect(enemy, StatusEffects.SLOWNESS, 20, 1);
            });
        }
        return true;
    }

    static boolean frost(AbilityManager manager, ServerPlayerEntity self) {
        ServerWorld world = world(self);
        Vec3d center = new Vec3d(self.getX(), self.getY(), self.getZ());
        for (int i = 0; i < 12; i++) {
            manager.later(i * 10, () -> {
                if (!self.isAlive() || self.getEntityWorld() != world) return;
                world.spawnParticles(ParticleTypes.SNOWFLAKE, center.x, center.y + 0.5, center.z,
                        120, 3.0, 0.5, 3.0, 0.02);
                for (LivingEntity enemy : enemiesAround(self, center, 7)) {
                    effect(enemy, StatusEffects.SLOWNESS, 30, 2);
                    enemy.setFrozenTicks(160);
                }
            });
        }
        return true;
    }

    static boolean inferno(AbilityManager manager, ServerPlayerEntity self) {
        ServerWorld world = world(self);
        world.spawnParticles(ParticleTypes.FLAME, self.getX(), self.getY() + 1, self.getZ(),
                150, 3.0, 0.8, 3.0, 0.05);
        for (LivingEntity enemy : enemiesAround(self, new Vec3d(self.getX(), self.getY(), self.getZ()), 6)) {
            burn(manager, self, enemy);
        }
        manager.buff(self, 5, new Ability.Effect(StatusEffects.SPEED, 1));
        return true;
    }

    /**
     * True damage: 4 (2 hearts) at once, then 1 (half a heart) each second for 6 seconds.
     * Water cannot stop it, because the damage does not depend on the target being on fire.
     */
    private static void burn(AbilityManager manager, ServerPlayerEntity self, LivingEntity enemy) {
        ServerWorld world = world(self);
        trueDamage(self, enemy, 4.0f);
        for (int tick = 0; tick <= 120; tick += 5) {
            int now = tick;
            manager.later(now, () -> {
                if (!enemy.isAlive() || enemy.getEntityWorld() != world) return;
                enemy.setFireTicks(30);
                world.spawnParticles(ParticleTypes.FLAME, enemy.getX(), enemy.getY() + 1, enemy.getZ(),
                        8, 0.3, 0.6, 0.3, 0.01);
                if (now > 0 && now % 20 == 0) trueDamage(self, enemy, 1.0f);
            });
        }
    }

    private static void trueDamage(ServerPlayerEntity self, LivingEntity enemy, float amount) {
        ServerWorld world = world(self);
        enemy.damage(world, world.getDamageSources().create(TRUE_FIRE, self), amount);
    }

    static boolean shadow(AbilityManager manager, ServerPlayerEntity self) {
        LivingEntity enemy = target(self);
        if (enemy == null) return false;
        Vec3d look = enemy.getRotationVec(1.0f);
        Vec3d flat = new Vec3d(look.x, 0, look.z).normalize().multiply(1.5);
        double x = enemy.getX() - flat.x;
        double y = enemy.getY();
        double z = enemy.getZ() - flat.z;
        Box moved = self.getBoundingBox().offset(x - self.getX(), y - self.getY(), z - self.getZ());
        if (!world(self).isSpaceEmpty(self, moved)) return false;
        self.requestTeleport(x, y, z);
        self.onLanding();
        effect(enemy, StatusEffects.BLINDNESS, 60, 0);
        return true;
    }

    static boolean gravity(AbilityManager manager, ServerPlayerEntity self) {
        Vec3d center = new Vec3d(self.getX(), self.getY(), self.getZ());
        List<LivingEntity> enemies = enemiesAround(self, center, 12);
        if (enemies.isEmpty()) return false;
        for (LivingEntity enemy : enemies) {
            Vec3d toward = center.subtract(new Vec3d(enemy.getX(), enemy.getY(), enemy.getZ()));
            push(enemy, toward.multiply(0.18).add(0, 0.3, 0));
            effect(enemy, StatusEffects.SLOWNESS, 80, 2);
        }
        world(self).spawnParticles(ParticleTypes.PORTAL, center.x, center.y + 1, center.z,
                150, 2.0, 1.0, 2.0, 0.5);
        return true;
    }

    static boolean shockwave(AbilityManager manager, ServerPlayerEntity self) {
        Vec3d center = new Vec3d(self.getX(), self.getY(), self.getZ());
        List<LivingEntity> enemies = enemiesAround(self, center, 7);
        if (enemies.isEmpty()) return false;
        for (LivingEntity enemy : enemies) {
            Vec3d away = new Vec3d(enemy.getX() - center.x, 0, enemy.getZ() - center.z).normalize();
            hurt(self, enemy, 6.0f);
            push(enemy, away.multiply(1.6).add(0, 0.8, 0));
        }
        world(self).spawnParticles(ParticleTypes.CLOUD, center.x, center.y + 0.2, center.z,
                120, 3.0, 0.2, 3.0, 0.1);
        return true;
    }

    static boolean phoenix(AbilityManager manager, ServerPlayerEntity self) {
        self.heal(8.0f);
        manager.buff(self, 6, new Ability.Effect(StatusEffects.REGENERATION, 2));
        world(self).spawnParticles(ParticleTypes.HEART, self.getX(), self.getY() + 1.5, self.getZ(),
                10, 0.6, 0.4, 0.6, 0.0);
        return true;
    }

    static boolean tracker(AbilityManager manager, ServerPlayerEntity self) {
        for (LivingEntity enemy : enemiesAround(self, new Vec3d(self.getX(), self.getY(), self.getZ()), 40)) {
            effect(enemy, StatusEffects.GLOWING, 200, 0);
        }
        manager.buff(self, 10, new Ability.Effect(StatusEffects.SPEED, 1));
        return true;
    }
}
