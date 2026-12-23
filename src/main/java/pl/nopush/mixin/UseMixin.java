package pl.nopush.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public class UseMixin {
    @Inject(method = "startUseItem()V", at = @At("HEAD"), cancellable = true)
    private void nopush$use(CallbackInfo ci) {
        if (pl.nopush.Mod.onUse()) ci.cancel();
    }
}
