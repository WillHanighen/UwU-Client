package xyz.cottageindustries.uwu_client.mixin.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.cottageindustries.uwu_client.client.module.runtime.NoHitDelayHelper;

@Mixin(PlayerEntity.class)
public abstract class PlayerEntityMixin {

    @Inject(method = "getAttackCooldownProgress", at = @At("HEAD"), cancellable = true)
    private void uwu_noHitDelay(float baseTime, CallbackInfoReturnable<Float> cir) {
        PlayerEntity self = (PlayerEntity) (Object) this;
        if (MinecraftClient.getInstance().player != self) {
            return;
        }
        if (NoHitDelayHelper.shouldSkipCooldown(self)) {
            cir.setReturnValue(1.0f);
        }
    }
}
