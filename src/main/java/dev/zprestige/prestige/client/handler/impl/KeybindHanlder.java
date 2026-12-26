package dev.zprestige.prestige.client.handler.impl;

import dev.zprestige.prestige.client.event.impl.Render2DEvent;
import net.minecraft.client.MinecraftClient;
import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.module.Module;
import net.minecraft.client.gui.screen.Screen;
import dev.zprestige.prestige.client.Prestige;
import dev.zprestige.prestige.client.event.impl.KeyEvent;
import dev.zprestige.prestige.client.handler.Handler;
import dev.zprestige.prestige.client.util.MC;
import org.lwjgl.glfw.GLFW;
import dev.zprestige.prestige.client.util.impl.MouseBindToggle;

public class KeybindHanlder implements MC, Handler {

    public static double scale;
    private boolean previousMiddleDown;
    private boolean previousLeftDown,previousRightDown;

    @Override
    public void register() {
        Prestige.Companion.getEventBus().registerListener(this);
    }
    
    @EventListener
    public void event(KeyEvent event) {
        var panic=dev.zprestige.prestige.client.module.impl.misc.Panic.get();
        if(getMc().currentScreen==null&&panic!=null&&event.getAction()==GLFW.GLFW_PRESS&&event.getKey()!=-1&&event.getKey()==panic.getKey()){
            panic.toggle();event.setCancelled();return;
        }
        int menuKey = ((Number)Prestige.Companion.getModuleManager().getMenu().getBind().getObject()).intValue();
        if (event.getKey() == menuKey && event.getAction() == GLFW.GLFW_REPEAT
                && dev.zprestige.prestige.client.ui.compact.ClickGuiController.isClickGui(this.getMc().currentScreen)) {
            event.setCancelled();
            return;
        }
        if (this.getMc().currentScreen == null) {
            if (event.getAction() == GLFW.GLFW_PRESS && event.getKey() == menuKey) {
                dev.zprestige.prestige.client.ui.compact.ClickGuiController.open();
                // Keyboard.onKey must not deliver this opening press to the new screen.
                event.setCancelled();
                return;
            }
        }
        if (this.getMc().currentScreen == null) {
            if(dev.zprestige.prestige.client.module.impl.misc.Panic.active())return;
            for (Module module : Prestige.Companion.getModuleManager().getModules()) {
                if(module==panic)continue;
                if (module.getKeybind().isListening()) {
                    if (event.getAction() == 0) {
                        if (!module.isEnabled() || module.getKey() != event.getKey()) continue;
                        module.toggle();
                        continue;
                    }
                    if (event.getAction() != 1 || module.isEnabled() || module.getKey() != event.getKey()) continue;
                    module.toggle();
                    continue;
                }
                if (module.getKey() == -1 || event.getAction() != 1 || module.getKey() != event.getKey()) continue;
                module.toggle();
            }
        }
    }

    @EventListener
    public void event(Render2DEvent event) {
        boolean b3 = GLFW.glfwGetMouseButton(getMc().getWindow().getHandle(), 2) == 1;
        boolean b = GLFW.glfwGetMouseButton(getMc().getWindow().getHandle(), 0) == 1;
        boolean b2 = GLFW.glfwGetMouseButton(getMc().getWindow().getHandle(), 1) == 1;
        var panic=dev.zprestige.prestige.client.module.impl.misc.Panic.get();
        boolean panicPress=panic!=null&&(panic.getKey()==9999&&b&&!previousLeftDown||panic.getKey()==9998&&b2&&!previousRightDown||panic.getKey()==9997&&b3&&!previousMiddleDown);
        if (getMc().currentScreen == null) {
            if(panicPress)panic.toggle();
            else if(!dev.zprestige.prestige.client.module.impl.misc.Panic.active())for (Module module : Prestige.Companion.getModuleManager().getModules()) {
                if(module==panic)continue;
                toggle(module, b, b2, b3);
            }
        }
        previousMiddleDown = b3;
        previousLeftDown=b;previousRightDown=b2;
    }

    @Override
    public MinecraftClient getMc() {
        return MinecraftClient.getInstance();
    }

    void toggle(Module module, boolean b, boolean b2, boolean b3) {
        if (module.getKey() == 9999) {
            if (!module.isEnabled() && b) {
                module.toggle();
            } else if (module.isEnabled() && !b) {
                module.toggle();
            }
        }
        if (module.getKey() == 9998) {
            if (!module.isEnabled() && b2) {
                module.toggle();
            } else if (module.isEnabled() && !b2) {
                module.toggle();
            }
        }
        if (module.getKey() == 9997) {
            module.getKeybind().setListening(false);
            if (MouseBindToggle.pressed(b3, previousMiddleDown)) module.toggle();
        }
    }

    public static double getScale() {
        return scale;
    }

    public static void setScale(double s) {
        scale = s;
    }
}
