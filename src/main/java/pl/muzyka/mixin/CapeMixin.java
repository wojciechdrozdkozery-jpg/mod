package pl.muzyka.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.muzyka.Capes;

@Mixin(AbstractClientPlayerEntity.class)
public class CapeMixin {
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void muzyka$cape(CallbackInfoReturnable<SkinTextures> cir) {
        if ((Object) this != MinecraftClient.getInstance().player) return;
        var cape = Capes.current();
        if (cape == null) return;
        var skin = cir.getReturnValue();
        cir.setReturnValue(new SkinTextures(skin.body(), cape, skin.elytra(), skin.model(), skin.secure()));
    }
}
