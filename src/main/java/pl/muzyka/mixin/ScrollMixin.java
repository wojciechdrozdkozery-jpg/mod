package pl.muzyka.mixin;

import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.muzyka.Extras;

@Mixin(Mouse.class)
public class ScrollMixin {
    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
    private void muzyka$scroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (Extras.scroll(vertical)) ci.cancel();
    }
}
