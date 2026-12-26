package gg.breathsmp;

import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

/** Particle effects, sent by the server so vanilla clients see them. */
final class Visuals {
    private Visuals() {}

    private static ParticleEffect particle(Ability ability) {
        return switch (ability) {
            case SPEEDSTER, DASH -> ParticleTypes.ELECTRIC_SPARK;
            case JUMPER, FEATHER, SHOCKWAVE -> ParticleTypes.CLOUD;
            case GRAPPLER -> ParticleTypes.CRIT;
            case DOLPHIN -> ParticleTypes.SPLASH;
            case STRENGTH, BERSERKER -> ParticleTypes.ANGRY_VILLAGER;
            case VAMPIRE -> ParticleTypes.DAMAGE_INDICATOR;
            case THUNDER -> ParticleTypes.ELECTRIC_SPARK;
            case FROST -> ParticleTypes.SNOWFLAKE;
            case INFERNO -> ParticleTypes.FLAME;
            case GUARDIAN -> ParticleTypes.ENCHANTED_HIT;
            case PHANTOM, SHADOW -> ParticleTypes.LARGE_SMOKE;
            case GRAVITY -> ParticleTypes.PORTAL;
            case VENOM -> ParticleTypes.WITCH;
            case PHOENIX -> ParticleTypes.SOUL_FIRE_FLAME;
            case TRACKER -> ParticleTypes.END_ROD;
        };
    }

    /** Three rings that rise around the player, plus a burst. */
    static void play(AbilityManager manager, ServerPlayerEntity player, Ability ability) {
        ServerWorld world = Actions.world(player);
        ParticleEffect effect = particle(ability);
        double x = player.getX();
        double y = player.getY();
        double z = player.getZ();
        world.spawnParticles(effect, x, y + 1.0, z, 40, 0.6, 0.8, 0.6, 0.05);
        for (int ring = 0; ring < 3; ring++) {
            double height = y + 0.2 + ring * 0.8;
            manager.later(ring * 3, () -> {
                for (int i = 0; i < 24; i++) {
                    double angle = Math.PI * 2 * i / 24;
                    world.spawnParticles(effect, x + Math.cos(angle) * 1.5, height,
                            z + Math.sin(angle) * 1.5, 1, 0.0, 0.0, 0.0, 0.0);
                }
            });
        }
    }
}
