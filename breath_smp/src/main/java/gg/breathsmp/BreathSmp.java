package gg.breathsmp;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class BreathSmp implements ModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("breath_smp");

    private static final AbilityManager manager = new AbilityManager();

    /** Used by the swap-hands mixin. */
    public static void activate(ServerPlayerEntity player) {
        manager.activate(player);
    }

    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            manager.reset();
            manager.data.load();
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> manager.data.save());
        ServerTickEvents.END_SERVER_TICK.register(manager::tick);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> manager.onJoin(handler.player));

        UseItemCallback.EVENT.register((player, world, hand) -> onUse(player, hand, true));
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> onUse(player, hand, false));

        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) ->
                manager.onDamage(victim, source, taken, blocked));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayerEntity player) manager.onDeath(player);
        });

        registerCommands();
        LOGGER.info("BREATH SMP loaded with {} abilities", Ability.values().length);
    }

    private ActionResult onUse(PlayerEntity user, Hand hand, boolean itemUse) {
        if (!(user instanceof ServerPlayerEntity player) || player.isSpectator()) return ActionResult.PASS;
        ItemStack stack = player.getStackInHand(hand);
        if (itemUse && AbilityManager.isReroll(stack)) {
            manager.reroll(player, stack);
            return ActionResult.SUCCESS_SERVER;
        }
        if (hand == Hand.OFF_HAND && player.isSneaking() && !stack.isEmpty() && manager.activate(player)) {
            return ActionResult.SUCCESS_SERVER;
        }
        return ActionResult.PASS;
    }

    private void registerCommands() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> dispatcher.register(
                CommandManager.literal("ability")
                        .executes(context -> {
                            ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
                            Ability ability = manager.abilityOf(player);
                            if (ability != null) {
                                AbilityManager.tell(player, ability.displayName() + " - " + ability.description
                                        + " (cooldown " + ability.cooldownSeconds + "s)");
                            }
                            return 1;
                        })
                        .then(CommandManager.literal("use").executes(context -> {
                            manager.activate(context.getSource().getPlayerOrThrow());
                            return 1;
                        }))
                        .then(CommandManager.literal("list").executes(context -> {
                            for (Ability ability : Ability.values()) {
                                String line = ability.displayName() + " - " + ability.description;
                                context.getSource().sendFeedback(() -> Text.literal(line), false);
                            }
                            return 1;
                        }))
                        .then(CommandManager.literal("set")
                                .requires(CommandManager.requirePermissionLevel(CommandManager.GAMEMASTERS_CHECK))
                                .then(CommandManager.argument("player",
                                                net.minecraft.command.argument.EntityArgumentType.player())
                                        .then(CommandManager.argument("name", StringArgumentType.word())
                                                .suggests((context, builder) -> {
                                                    for (Ability a : Ability.values()) builder.suggest(a.name());
                                                    return builder.buildFuture();
                                                })
                                                .executes(context -> {
                                                    ServerPlayerEntity target = net.minecraft.command.argument
                                                            .EntityArgumentType.getPlayer(context, "player");
                                                    Ability ability = Ability.byName(
                                                            StringArgumentType.getString(context, "name"));
                                                    if (ability == null) {
                                                        context.getSource().sendError(
                                                                Text.literal("Unknown ability"));
                                                        return 0;
                                                    }
                                                    manager.setAbility(target, ability);
                                                    return 1;
                                                }))))));
    }
}
