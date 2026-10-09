package space.wtfbox.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import space.wtfbox.FireSuppressorMod;


@Mixin(ServerLevel.class)
public class ServerLevelMixin {
    @ModifyReturnValue(
        method = "canSpreadFireAround(Lnet/minecraft/core/BlockPos;)Z",  // cspell:disable-line
        at = @At("RETURN")
    )
    public boolean can_spread_fire_around(boolean can_spread, BlockPos at) {
        // not enabled or no player nearby
        if ( !can_spread ) {
            return false;
        }

        // cancel fire spread, if cauldron nearby
        ServerLevel self = (ServerLevel) (Object) this;
        return !FireSuppressorMod.any_cauldron_nearby(self, at);
    }
}
