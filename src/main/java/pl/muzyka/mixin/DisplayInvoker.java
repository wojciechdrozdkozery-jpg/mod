package pl.muzyka.mixin;

import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.util.math.AffineTransformation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(DisplayEntity.class)
public interface DisplayInvoker {
    @Invoker("setBillboardMode") void muzyka$billboard(DisplayEntity.BillboardMode mode);
    @Invoker("setBrightness") void muzyka$brightness(net.minecraft.entity.decoration.Brightness brightness);
    @Invoker("setViewRange") void muzyka$range(float range);
    @Invoker("setTransformation") void muzyka$transform(AffineTransformation t);
    @Invoker("setInterpolationDuration") void muzyka$duration(int ticks);
    @Invoker("setStartInterpolation") void muzyka$start(int ticks);
}
