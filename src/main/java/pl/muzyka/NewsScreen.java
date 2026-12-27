package pl.muzyka;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Okno „co nowego”, pokazywane raz po aktualizacji. */
public class NewsScreen extends Screen {
    static final int VERSION = 16;
    private static final String[] NEWS = {"Czas mikstur i własny celownik", "Cisza przy niskim życiu i dźwięk pod wodą",
            "Pora dnia i deszcz tylko u Ciebie", "Combo, zasięg ciosu i życie moba", "Pomiar odległości (J)",
            "10 bindów (Numpad 1-9 i 0)", "Włączasz to w menu B, zakładka Opcje"};

    NewsScreen() { super(Text.literal("Co nowego")); }

    @Override
    protected void init() {
        addDrawableChild(ButtonWidget.builder(Text.literal("OK"), b -> close())
                .dimensions(width / 2 - 50, 150, 100, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, "★ Co nowego ★", width / 2, 30, 0xFFFFDD55);
        for (int i = 0; i < NEWS.length; i++)
            context.drawCenteredTextWithShadow(textRenderer, NEWS[i], width / 2, 50 + i * 13, 0xFFFFFFFF);
    }
}
