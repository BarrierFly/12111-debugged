package people.fly.client.config;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

/**
 * Shown from Mod Menu when Cloth Config is not installed (it is an optional dependency), so
 * the player gets an explanation instead of a crash. The JSON config file still works without it.
 */
final class MissingClothConfigScreen extends Screen {
	private final Screen parent;

	MissingClothConfigScreen(Screen parent) {
		super(Text.translatable("debugging-12111.config.cloth_missing.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		this.addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, button -> this.close())
				.dimensions(this.width / 2 - 100, this.height - 40, 200, 20)
				.build());
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
		super.render(context, mouseX, mouseY, deltaTicks);
		context.drawCenteredTextWithShadow(this.textRenderer,
				Text.translatable("debugging-12111.config.cloth_missing.message"),
				this.width / 2, this.height / 2 - 20, 0xFFFFFF);
	}

	@Override
	public void close() {
		if (this.client != null) {
			this.client.setScreen(this.parent);
		}
	}
}
