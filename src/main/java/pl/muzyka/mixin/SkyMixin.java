package pl.muzyka.mixin;

import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeInterpolator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.muzyka.SkyColor;

/** Kolory nieba, horyzontu (mgły) i chmur. */
@Mixin(EnvironmentAttributeInterpolator.class)
public class SkyMixin {
    @Inject(method = "get", at = @At("RETURN"), cancellable = true)
    private void muzyka$sky(EnvironmentAttribute<?> attribute, float tickProgress, CallbackInfoReturnable<Object> cir) {
        if (cir.getReturnValue() instanceof Integer original) {
            int color = SkyColor.apply(attribute, original);
            if (color != original) cir.setReturnValue(color);
        }
    }
}
