package gg.breathsmp.mixin;

import gg.breathsmp.BreathSmp;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sneak + swap hands (Shift + F) activates the ability. */
@Mixin(ServerPlayNetworkHandler.class)
public abstract class SwapHandsMixin {
    @Shadow public ServerPlayerEntity player;

    @Inject(method = "onPlayerAction", at = @At("HEAD"), cancellable = true)
    private void breathSmp$swapHands(PlayerActionC2SPacket packet, CallbackInfo info) {
        if (packet.getAction() != PlayerActionC2SPacket.Action.SWAP_ITEM_WITH_OFFHAND) return;
        // This method first runs on the network thread. Only act on the server thread.
        if (!((ServerWorld) player.getEntityWorld()).getServer().isOnThread()) return;
        if (!player.isSneaking() || player.isSpectator()) return;
        BreathSmp.activate(player);
        info.cancel();
    }
}
