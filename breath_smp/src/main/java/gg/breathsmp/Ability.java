package gg.breathsmp;

import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.List;
import java.util.Locale;

/** All 20 abilities. Amplifier 0 means level I. */
public enum Ability {
    SPEEDSTER(45, "Speed IV for 8s",
            List.of(p(StatusEffects.SPEED, 1)),
            (m, s) -> m.buff(s, 8, p(StatusEffects.SPEED, 3))),
    DASH(35, "Launch forward with Resistance",
            List.of(p(StatusEffects.SPEED, 0)),
            Actions::dash),
    JUMPER(45, "Jump Boost VIII and Slow Falling for 8s",
            List.of(p(StatusEffects.JUMP_BOOST, 1)),
            (m, s) -> m.buff(s, 8, p(StatusEffects.JUMP_BOOST, 7), p(StatusEffects.SLOW_FALLING, 0))),
    FEATHER(45, "Big jumps and Slow Falling for 8s",
            List.of(p(StatusEffects.SLOW_FALLING, 0)),
            (m, s) -> m.buff(s, 8, p(StatusEffects.JUMP_BOOST, 4), p(StatusEffects.SLOW_FALLING, 0))),
    GRAPPLER(35, "Pull yourself to what you look at",
            List.of(p(StatusEffects.SPEED, 0)),
            Actions::grapple),
    DOLPHIN(50, "Speed IV and Dolphin's Grace for 10s",
            List.of(p(StatusEffects.DOLPHINS_GRACE, 0), p(StatusEffects.WATER_BREATHING, 0)),
            (m, s) -> m.buff(s, 10, p(StatusEffects.SPEED, 3), p(StatusEffects.DOLPHINS_GRACE, 0))),
    STRENGTH(60, "Strength III and Resistance I for 8s",
            List.of(p(StatusEffects.STRENGTH, 0)),
            (m, s) -> m.buff(s, 8, p(StatusEffects.STRENGTH, 2), p(StatusEffects.RESISTANCE, 0))),
    BERSERKER(65, "Strength III, Speed II, Resistance I for 8s",
            List.of(),
            (m, s) -> m.buff(s, 8, p(StatusEffects.STRENGTH, 2), p(StatusEffects.SPEED, 1),
                    p(StatusEffects.RESISTANCE, 0))),
    VAMPIRE(55, "Next 4 melee hits steal health",
            List.of(p(StatusEffects.STRENGTH, 0)),
            Actions::vampire),
    THUNDER(65, "Lightning strikes on your target",
            List.of(p(StatusEffects.SPEED, 0)),
            Actions::thunder),
    FROST(55, "Icy area that slows enemies",
            List.of(p(StatusEffects.RESISTANCE, 0)),
            Actions::frost),
    INFERNO(55, "Fire burst: true damage that water cannot stop",
            List.of(p(StatusEffects.FIRE_RESISTANCE, 0)),
            Actions::inferno),
    GUARDIAN(70, "Absorption IV and Resistance II for 8s",
            List.of(p(StatusEffects.HEALTH_BOOST, 0)),
            (m, s) -> m.buff(s, 8, p(StatusEffects.ABSORPTION, 3), p(StatusEffects.RESISTANCE, 1))),
    PHANTOM(60, "Invisibility and Speed III for 8s (armor stays visible)",
            List.of(p(StatusEffects.NIGHT_VISION, 0)),
            (m, s) -> m.buff(s, 8, p(StatusEffects.INVISIBILITY, 0), p(StatusEffects.SPEED, 2))),
    SHADOW(45, "Teleport behind your target and blind it",
            List.of(p(StatusEffects.SPEED, 0)),
            Actions::shadow),
    GRAVITY(55, "Pull nearby enemies in and slow them",
            List.of(p(StatusEffects.JUMP_BOOST, 0)),
            Actions::gravity),
    SHOCKWAVE(50, "Blast nearby enemies away",
            List.of(p(StatusEffects.RESISTANCE, 0)),
            Actions::shockwave),
    VENOM(55, "Next 4 melee hits poison and weaken",
            List.of(p(StatusEffects.SPEED, 0)),
            Actions::venom),
    PHOENIX(75, "Heal 4 hearts and gain Regeneration III for 6s",
            List.of(),
            Actions::phoenix),
    TRACKER(50, "Reveal nearby enemies for 10s and gain Speed II",
            List.of(p(StatusEffects.HASTE, 0)),
            Actions::tracker);

    public record Effect(RegistryEntry<StatusEffect> type, int amplifier) {}

    /** Returns false when nothing happened, so no cooldown is charged. */
    public interface Active {
        boolean run(AbilityManager manager, ServerPlayerEntity player);
    }

    public final int cooldownSeconds;
    public final String description;
    public final List<Effect> passives;
    public final Active active;

    Ability(int cooldownSeconds, String description, List<Effect> passives, Active active) {
        this.cooldownSeconds = cooldownSeconds;
        this.description = description;
        this.passives = passives;
        this.active = active;
    }

    private static Effect p(RegistryEntry<StatusEffect> type, int amplifier) {
        return new Effect(type, amplifier);
    }

    public String displayName() {
        return name().charAt(0) + name().substring(1).toLowerCase(Locale.ROOT);
    }

    /** Icon shown above the hotbar. All are in Minecraft's default font. */
    public String symbol() {
        return switch (this) {
            case SPEEDSTER -> "\u00BB";
            case DASH -> "\u27A4";
            case JUMPER -> "\u25B2";
            case FEATHER -> "\u2740";
            case GRAPPLER -> "\u2693";
            case DOLPHIN -> "\u2248";
            case STRENGTH -> "\u2694";
            case BERSERKER -> "\u2620";
            case VAMPIRE -> "\u2666";
            case THUNDER -> "\u26A1";
            case FROST -> "\u2744";
            case INFERNO -> "\u2600";
            case GUARDIAN -> "\u26E8";
            case PHANTOM -> "\u25CC";
            case SHADOW -> "\u263D";
            case GRAVITY -> "\u25CE";
            case SHOCKWAVE -> "\u2739";
            case VENOM -> "\u2623";
            case PHOENIX -> "\u2764";
            case TRACKER -> "\u25C9";
        };
    }

    public static Ability byName(String name) {
        for (Ability ability : values()) {
            if (ability.name().equalsIgnoreCase(name)) return ability;
        }
        return null;
    }
}
