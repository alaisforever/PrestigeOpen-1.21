package dev.zprestige.prestige.client.managers;

import dev.zprestige.prestige.client.Prestige;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.module.impl.visuals.NoRender;
import dev.zprestige.prestige.client.setting.Setting;
import dev.zprestige.prestige.client.setting.impl.*;

import java.awt.*;

public class ConfigManager {

    public void load(String string) {
        if (string == null) return;
        java.util.Map<Module, Boolean> enabledStates = new java.util.LinkedHashMap<>();
        Boolean legacyTotemEnabled = null;
        Integer legacyTotemSpeed = null;
        String[] split = string.split(";");
        for (String s : split) {
            if (!s.isEmpty()) {
                try {
                String[] split2 = s.split(",", 3);
                if (split2.length < 3) {
                    continue;
                }
                if (split2[0].equals("Hero's Anchor Optimizer")) {
                    split2[0] = "Anchor Optimizer";
                }
                if (split2[0].equals("Anchor Macro") && split2[1].equals("Switch To")) {
                    split2[1] = "Explode Slot";
                }
                if (split2[0].equals("Totem Animation")) {
                    if (split2[1].equals("Enabled")) {
                        legacyTotemEnabled = Boolean.parseBoolean(split2[2]);
                    } else if (split2[1].equals("Speed")) {
                        legacyTotemSpeed = Math.max(0, Math.min(5, Integer.parseInt(split2[2])));
                    }
                    continue;
                }
                if (split2[0].equals("MenuOptions")) {
                    for (Setting<?> setting : Prestige.Companion.getModuleManager().getMenu().getSettings()) {
                        if (setting.getName().equals(split2[1])) {
                            loadSetting(setting, split2[2]);
                        }
                    }
                    continue;
                }
                for (Module module : Prestige.Companion.getModuleManager().getModules()) {
                    if (!module.getName().equals(split2[0])) continue;
                    for (Setting<?> setting : module.getModuleSettings()) {
                        if (!setting.getName().equals(split2[1])) continue;
                        if (split2[1].equals("Enabled")) {
                            enabledStates.put(module, Boolean.parseBoolean(split2[2]));
                            continue;
                        }
                        loadSetting(setting, split2[2]);
                    }
                    for (Setting<?> setting : module.getSettings()) {
                        if (setting.getName().equals(split2[1])) {
                            loadSetting(setting, split2[2]);
                        }
                    }
                }
                } catch (RuntimeException failure) {
                    com.mojang.logging.LogUtils.getLogger().warn("[Prestige] Ignored invalid configuration entry for {}",
                            s.split(",", 2)[0], failure);
                }
            }
        }
        for (var entry : enabledStates.entrySet()) {
            if (entry.getValue() != entry.getKey().isEnabled()) entry.getKey().toggle();
        }
        for (Module module : Prestige.Companion.getModuleManager().getModules()) {
            if (module instanceof NoRender noRender) {
                if (legacyTotemSpeed != null) {
                    noRender.totemSpeed.invokeValue(legacyTotemSpeed);
                }
                if (legacyTotemEnabled != null) {
                    noRender.totemAnimation.invokeValue(legacyTotemEnabled);
                    if (legacyTotemEnabled && !noRender.isEnabled()) {
                        noRender.toggle();
                    }
                }
            }
        }
    }

    private String getValue(Setting setting) {
        if (setting instanceof ColorSetting setting1) {
            Color color = setting1.getObject();
            return color.getRed() + "." + color.getGreen() + "." + color.getBlue() + "." + color.getAlpha();
        }
        if (setting instanceof BindSetting setting1) {
            return setting1.getObject() + "." + setting1.isListening();
        }
        if (setting instanceof MultipleSetting setting1) {
            StringBuilder stringBuilder = new StringBuilder();
            for (String string : setting1.getOptions()) {
                stringBuilder.append(string).append(".").append(setting1.getValue(string)).append("&");
            }
            return stringBuilder.toString();
        }
        if (setting instanceof DragSetting setting1) {
            return setting1.getFirst() + "|" + setting1.getSecond();
        }
        return setting.getObject().toString();
    }

    public String getSettings() {
        StringBuilder stringBuilder = new StringBuilder();
        for (Setting<?> setting : Prestige.Companion.getModuleManager().getMenu().getSettings()) {
            stringBuilder.append("MenuOptions").append(",").append(setting.getName()).append(",").append(getValue(setting)).append(";");
        }
        for (Module module : Prestige.Companion.getModuleManager().getModules()) {
            for (Setting<?> setting : module.getModuleSettings()) {
                stringBuilder.append(module.getName()).append(",").append(setting.getName()).append(",").append(getValue(setting)).append(";");
            }
            for (Setting<?> setting : module.getSettings()) {
                stringBuilder.append(module.getName()).append(",").append(setting.getName()).append(",").append(getValue(setting)).append(";");
            }
        }
        return stringBuilder.toString();
    }

    public void loadSetting(Setting setting, Object value) {
        if (setting instanceof BooleanSetting setting1) {
            setting1.invokeValue(Boolean.parseBoolean(value.toString()));
        }
        if (setting instanceof BindSetting setting1) {
            String[] split = value.toString().split("\\.");
            setting1.invokeValue(Integer.parseInt(split[0]));
            setting1.setListening(Boolean.parseBoolean(split[1]));
        }
        if (setting instanceof ColorSetting setting1) {
            String[] split = value.toString().split("\\.");
            setting1.invokeValue(new Color(Integer.parseInt(split[0]), Integer.parseInt(split[1]), Integer.parseInt(split[2]), Integer.parseInt(split[3])));
        }
        if (setting instanceof FloatSetting setting1) {
            setting1.invokeValue(Float.parseFloat(value.toString()));
        }
        if (setting instanceof IntSetting setting1) {
            setting1.invokeValue(Integer.parseInt(value.toString()));
        }
        if (setting instanceof ModeSetting setting1) {
            setting1.invokeValue(value.toString());
        }
        if (setting instanceof MultipleSetting setting1) {
            String[] split = value.toString().split("&");
            for (String s : split) {
                String[] split2 = s.split("\\.");
                setting1.invokeValue(split2[0], Boolean.parseBoolean(split2[1]));
            }
        }
        if (setting instanceof DragSetting setting1) {
            String[] split = value.toString().split("\\|");
            setting1.setFirst(Float.parseFloat(split[0]));
            setting1.setSecond(Float.parseFloat(split[1]));
        }
    }
}
