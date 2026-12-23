package pl.nopush.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public class EntityMixin {
    @Inject(method = "push(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
    private void nopush$cancel(Entity other, CallbackInfo ci) {
        Object self = this;
        Object me = Minecraft.getInstance().player;
        if (pl.nopush.Mod.noPush && me != null && (self == me || other == me)) ci.cancel();
    }
}
