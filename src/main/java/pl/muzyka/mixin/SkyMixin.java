package pl.muzyka.mixin;

import net.minecraft.client.render.Camera;
import net.minecraft.client.render.SkyRendering;
import net.minecraft.client.render.state.SkyRenderState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.muzyka.SkyColor;

@Mixin(SkyRendering.class)
public class SkyMixin {
    @Inject(method = "updateRenderState", at = @At("TAIL"))
    private void muzyka$sky(ClientWorld world, float tickProgress, Camera camera, SkyRenderState state, CallbackInfo ci) {
        if (world.getRegistryKey() == World.OVERWORLD) state.skyColor = SkyColor.apply(state.skyColor);
    }
}
