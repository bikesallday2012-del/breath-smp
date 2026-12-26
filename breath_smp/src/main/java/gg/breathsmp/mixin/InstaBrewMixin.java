package gg.breathsmp.mixin;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BrewingStandBlockEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Brewing stands finish almost at once. Fuel and ingredients are used as normal. */
@Mixin(BrewingStandBlockEntity.class)
public abstract class InstaBrewMixin {
    @Shadow int brewTime;

    @Inject(method = "tick", at = @At("HEAD"))
    private static void breathSmp$instaBrew(World world, BlockPos pos, BlockState state,
                                            BrewingStandBlockEntity stand, CallbackInfo info) {
        InstaBrewMixin self = (InstaBrewMixin) (Object) stand;
        // The normal tick then counts this last step down and makes the potions.
        if (self.brewTime > 1) self.brewTime = 1;
    }
}
