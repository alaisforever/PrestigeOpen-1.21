package dev.zprestige.prestige.client.module.impl.menu;

import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.ModeSetting;
import dev.zprestige.prestige.client.ui.compact.ClickGuiController;

/** A GUI launcher and persistent selector; style selection does not require enabling it. */
public class ClickGui extends Module {
    public final ModeSetting style;

    public ClickGui() {
        super("Click GUI", Category.Menu, "Selects and opens the client interface");
        style = new StyleSetting();
        settings.add(style);
    }

    @Override public void onEnable() {
        ClickGuiController.open();
        if (isEnabled()) toggle();
    }

    private static final class StyleSetting extends ModeSetting {
        StyleSetting() { super("Style", "Original", new String[]{"Original", "Retro"}); }
        @Override public void invokeValue(String value) {
            if (value == null) { super.invokeValue(null); return; }
            if (!value.equals("Original") && !value.equals("Retro")) return;
            super.invokeValue(value);
            ClickGuiController.styleChanged();
        }
    }
}
