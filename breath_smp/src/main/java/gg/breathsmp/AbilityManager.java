package gg.breathsmp;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

final class AbilityManager {
    private static final long COMBAT_TAG_MILLIS = 15_000;

    final DataStore data = new DataStore();
    final Map<UUID, Integer> vampireHits = new HashMap<>();
    final Map<UUID, Integer> venomHits = new HashMap<>();
    private final Map<UUID, Long> combatUntil = new HashMap<>();
    private final Map<UUID, Long> lastUse = new HashMap<>();
    private final Map<UUID, Long> messageUntil = new HashMap<>();
    private final List<Task> tasks = new ArrayList<>();
    private long tick;

    private record Task(long at, Runnable action) {}

    void later(int ticks, Runnable action) {
        tasks.add(new Task(tick + ticks, action));
    }

    void reset() {
        tasks.clear();
        vampireHits.clear();
        venomHits.clear();
        combatUntil.clear();
        lastUse.clear();
        messageUntil.clear();
        tick = 0;
    }

    Ability abilityOf(ServerPlayerEntity player) {
        DataStore.Entry entry = data.get(player.getUuid());
        return entry == null || entry.ability == null ? null : Ability.byName(entry.ability);
    }

    void onJoin(ServerPlayerEntity player) {
        Ability current = abilityOf(player);
        if (current == null) {
            setAbility(player, randomAbility(null));
        } else {
            tell(player, "Your ability: " + current.displayName() + " - " + current.description);
        }
    }

    private Ability randomAbility(Ability exclude) {
        Ability[] all = Ability.values();
        Ability pick;
        do {
            pick = all[ThreadLocalRandom.current().nextInt(all.length)];
        } while (pick == exclude);
        return pick;
    }

    void setAbility(ServerPlayerEntity player, Ability ability) {
        clearOurEffects(player);
        vampireHits.remove(player.getUuid());
        venomHits.remove(player.getUuid());
        DataStore.Entry entry = data.create(player.getUuid());
        entry.ability = ability.name();
        entry.cooldownUntil = 0;
        data.markDirty();
        data.save();
        refreshPassives(player);
        tell(player, "Your ability is now " + ability.displayName() + " - " + ability.description);
    }

    /** Our effects are flagged "ambient", so potion effects are left alone. */
    private void clearOurEffects(ServerPlayerEntity player) {
        Ability old = abilityOf(player);
        if (old == null) return;
        List<StatusEffectInstance> ours = player.getStatusEffects().stream()
                .filter(StatusEffectInstance::isAmbient).toList();
        for (StatusEffectInstance effect : ours) {
            player.removeStatusEffect(effect.getEffectType());
        }
    }

    private static void apply(ServerPlayerEntity player, RegistryEntry<StatusEffect> type,
                              int duration, int amplifier) {
        player.addStatusEffect(new StatusEffectInstance(type, duration, amplifier, true, false, true));
    }

    /** Returns true so ability lambdas can report that they fired. */
    boolean buff(ServerPlayerEntity player, int seconds, Ability.Effect... effects) {
        for (Ability.Effect effect : effects) {
            apply(player, effect.type(), seconds * 20, effect.amplifier());
        }
        return true;
    }

    private void refreshPassives(ServerPlayerEntity player) {
        Ability ability = abilityOf(player);
        if (ability == null || !player.isAlive()) return;
        for (Ability.Effect effect : ability.passives) {
            apply(player, effect.type(), StatusEffectInstance.INFINITE, effect.amplifier());
        }
        removeStaleEffects(player, ability);
        float health = player.getHealth() / player.getMaxHealth();
        if (ability == Ability.BERSERKER) {
            conditional(player, StatusEffects.STRENGTH, health < 0.5f);
        } else if (ability == Ability.PHOENIX) {
            conditional(player, StatusEffects.REGENERATION, health < 0.4f);
        }
    }

    /** Removes permanent effects left over from a previous ability. */
    private void removeStaleEffects(ServerPlayerEntity player, Ability ability) {
        List<RegistryEntry<StatusEffect>> allowed = new ArrayList<>();
        ability.passives.forEach(effect -> allowed.add(effect.type()));
        if (ability == Ability.BERSERKER) allowed.add(StatusEffects.STRENGTH);
        if (ability == Ability.PHOENIX) allowed.add(StatusEffects.REGENERATION);
        List<StatusEffectInstance> stale = player.getStatusEffects().stream()
                .filter(effect -> effect.isInfinite() && !allowed.contains(effect.getEffectType()))
                .toList();
        stale.forEach(effect -> player.removeStatusEffect(effect.getEffectType()));
    }

    private void conditional(ServerPlayerEntity player, RegistryEntry<StatusEffect> type, boolean wanted) {
        if (wanted) {
            apply(player, type, StatusEffectInstance.INFINITE, 0);
            return;
        }
        StatusEffectInstance current = player.getStatusEffect(type);
        if (current != null && current.isAmbient() && current.isInfinite()) {
            player.removeStatusEffect(type);
        }
    }

    void tick(MinecraftServer server) {
        tick++;
        // Copy first: a running task may schedule another one.
        List<Task> due = tasks.stream().filter(t -> t.at() <= tick).toList();
        tasks.removeAll(due);
        due.forEach(t -> t.action().run());

        if (tick % 2 == 0) {
            server.getPlayerManager().getPlayerList().forEach(PotionStacking::update);
        }

        if (tick % 20 == 0) {
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                refreshPassives(player);
                showHud(player);
            }
        }
        if (tick % 600 == 0) data.save();
    }

    /** Symbol, ability name and cooldown above the hotbar, resent every second. */
    private void showHud(ServerPlayerEntity player) {
        Ability ability = abilityOf(player);
        if (ability == null || messageUntil.getOrDefault(player.getUuid(), 0L) > tick) return;
        long millis = data.get(player.getUuid()).cooldownUntil - System.currentTimeMillis();
        String state = millis > 0 ? (millis + 999) / 1000 + "s" : "READY";
        player.sendMessage(Text.literal(ability.symbol() + " " + ability.displayName() + " | " + state)
                .formatted(millis > 0 ? Formatting.GRAY : Formatting.GREEN), true);
    }

    /** Returns true if the ability fired. */
    boolean activate(ServerPlayerEntity player) {
        Ability ability = abilityOf(player);
        if (ability == null || player.isSpectator() || !player.isAlive()) return false;
        Long previous = lastUse.put(player.getUuid(), tick);
        if (previous != null && tick - previous < 5) return false;

        DataStore.Entry entry = data.get(player.getUuid());
        long now = System.currentTimeMillis();
        if (entry.cooldownUntil > now) {
            long left = (entry.cooldownUntil - now + 999) / 1000;
            actionBar(player, ability.displayName() + " is on cooldown: " + left + "s", Formatting.RED);
            return false;
        }
        if (!ability.active.run(this, player)) {
            actionBar(player, ability.displayName() + ": no target or no room", Formatting.RED);
            return false;
        }
        entry.cooldownUntil = now + ability.cooldownSeconds * 1000L;
        Visuals.play(this, player, ability);
        data.markDirty();
        actionBar(player, ability.displayName() + " activated! Cooldown " + ability.cooldownSeconds + "s",
                Formatting.GOLD);
        Actions.world(player).playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 1.0f, 1.4f);
        return true;
    }

    static boolean isReroll(ItemStack stack) {
        NbtComponent custom = stack.get(DataComponentTypes.CUSTOM_DATA);
        return custom != null && custom.copyNbt().contains("breath_smp_reroll");
    }

    void reroll(ServerPlayerEntity player, ItemStack stack) {
        Long previous = lastUse.put(player.getUuid(), tick);
        if (previous != null && tick - previous < 10) return;
        if (combatUntil.getOrDefault(player.getUuid(), 0L) > System.currentTimeMillis()) {
            actionBar(player, "You can't reroll while in combat", Formatting.RED);
            return;
        }
        stack.decrement(1);
        setAbility(player, randomAbility(abilityOf(player)));
    }

    void onDamage(LivingEntity victim, DamageSource source, float damageTaken, boolean blocked) {
        if (blocked || damageTaken <= 0) return;
        if (!(source.getAttacker() instanceof ServerPlayerEntity attacker) || attacker == victim) return;

        if (victim instanceof ServerPlayerEntity hit) {
            long until = System.currentTimeMillis() + COMBAT_TAG_MILLIS;
            combatUntil.put(hit.getUuid(), until);
            combatUntil.put(attacker.getUuid(), until);
        }
        if (source.getSource() != attacker || !source.isOf(DamageTypes.PLAYER_ATTACK)) return;

        if (useCharge(vampireHits, attacker.getUuid())) {
            attacker.heal(4.0f);
        }
        if (useCharge(venomHits, attacker.getUuid())) {
            victim.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 80, 1));
            victim.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 80, 0));
        }
    }

    private static boolean useCharge(Map<UUID, Integer> charges, UUID id) {
        Integer left = charges.get(id);
        if (left == null) return false;
        if (left <= 1) charges.remove(id);
        else charges.put(id, left - 1);
        return true;
    }

    void onDeath(ServerPlayerEntity player) {
        combatUntil.remove(player.getUuid());
        vampireHits.remove(player.getUuid());
        venomHits.remove(player.getUuid());
    }

    static void tell(ServerPlayerEntity player, String message) {
        player.sendMessage(Text.literal("[BREATH] " + message).formatted(Formatting.AQUA), false);
    }

    /** A short message that the HUD does not overwrite for 2 seconds. */
    private void actionBar(ServerPlayerEntity player, String message, Formatting color) {
        messageUntil.put(player.getUuid(), tick + 40);
        player.sendMessage(Text.literal(message).formatted(color), true);
    }
}
