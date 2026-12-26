package pl.muzyka.mixin;

import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(DisplayEntity.TextDisplayEntity.class)
public interface TextInvoker {
    @Invoker("setText") void muzyka$text(Text text);
    @Invoker("setBackground") void muzyka$background(int argb);
    @Invoker("setDisplayFlags") void muzyka$flags(byte flags);
    @Invoker("setTextOpacity") void muzyka$opacity(byte opacity);
}
