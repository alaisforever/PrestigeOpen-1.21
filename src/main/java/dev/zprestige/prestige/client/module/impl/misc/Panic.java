package dev.zprestige.prestige.client.module.impl.misc;

import dev.zprestige.prestige.client.Prestige;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.impl.RunEvent;
import dev.zprestige.prestige.client.setting.impl.BooleanSetting;
import dev.zprestige.prestige.client.setting.impl.IntSetting;
import dev.zprestige.prestige.client.setting.impl.ModeSetting;
import dev.zprestige.prestige.client.ui.PanicPlayerScreen;
import java.util.*;
import java.util.function.Supplier;

/** A reversible, session-local pause of the currently enabled modules. */
public final class Panic extends Module {
    public static final String NO_PLAYER="(None)";
    private static Panic instance;
    private final Supplier<? extends List<Module>> modules;
    private final Set<Module> previous=Collections.newSetFromMap(new IdentityHashMap<>());
    public final BooleanSetting detectPlayers=setting("Detect Players",false)
            .description("Pause when the selected player enters the detection radius");
    public final IntSetting distance=setting("Distance",32,1,256)
            .invokeVisibility(value->Boolean.TRUE.equals(detectPlayers.getObject()))
            .description("Detection radius in blocks; only uses positions received by the client");
    public final PlayerSetting selectedPlayer=new PlayerSetting();
    public final SelectPlayerSetting selectPlayer=new SelectPlayerSetting();
    private Object observedWorld;
    private String observedTarget="";
    private boolean wasNear;
    public Panic(){
        this(()->Prestige.Companion.getModuleManager().getModules());instance=this;
        // A separate listener stays registered while Panic itself is disabled.
        Prestige.Companion.getEventBus().registerListener(new Detector(this));
    }
    public Panic(Supplier<? extends List<Module>> modules){
        super("Panic",Category.Misc,"Pauses active modules; toggle again to restore them");this.modules=modules;
        getKeybind().setListening(false);
        settings.add(selectedPlayer);settings.add(selectPlayer);
        selectedPlayer.invokeVisibility(value->Boolean.TRUE.equals(detectPlayers.getObject()));
        selectPlayer.invokeVisibility(value->Boolean.TRUE.equals(detectPlayers.getObject()));
    }
    public static Panic get(){return instance;}
    public static boolean active(){return instance!=null&&Boolean.TRUE.equals(instance.getEnabled().getObject());}
    public void selectPlayer(String name){
        selectedPlayer.invokeValue(name==null||name.isBlank()?NO_PLAYER:name);
    }
    /** One client-tick scan; TAB membership and entity invisibility are intentionally irrelevant. */
    public void scanPlayers(){
        if(Prestige.Companion.getSelfDestructed())return;
        var mc=getMc();
        String target=selectedPlayer.getObject();
        if(mc.world==null||mc.player==null||!Boolean.TRUE.equals(detectPlayers.getObject())
                ||target==null||target.isBlank()||target.equals(NO_PLAYER)){
            observedWorld=null;observedTarget="";wasNear=false;return;
        }
        if(observedWorld!=mc.world||!target.equalsIgnoreCase(observedTarget)){
            observedWorld=mc.world;observedTarget=target;wasNear=false;
        }
        int radius=Math.max(1,Math.min(256,distance.getObject()));
        boolean near=false;
        for(var player:mc.world.getPlayers()){
            if(player!=mc.player&&!player.isRemoved()&&target.equalsIgnoreCase(player.getGameProfile().getName())
                    &&mc.player.squaredDistanceTo(player)<=(double)radius*radius){near=true;break;}
        }
        boolean entered=near&&!wasNear;
        wasNear=near; // Latch before toggling; a manual restore in range must stay restored.
        if(entered&&!isEnabled())toggle();
    }
    public static final class Detector{
        private final Panic panic;
        public Detector(Panic panic){this.panic=panic;}
        @EventListener public void onRun(RunEvent event){panic.scanPlayers();}
    }
    public static final class PlayerSetting extends ModeSetting{
        public PlayerSetting(){super("Player",NO_PLAYER,new String[]{NO_PLAYER});}
        @Override public String[] getValues(){
            String name=getObject();
            return name==null||name.equals(NO_PLAYER)?new String[]{NO_PLAYER}:new String[]{name,NO_PLAYER};
        }
    }
    public final class SelectPlayerSetting extends BooleanSetting{
        public SelectPlayerSetting(){super("Select Player",false);description("Open the searchable server player list");}
        @Override public void invokeValue(Boolean value){
            super.invokeValue(false);
            if(Boolean.TRUE.equals(value)){
                var mc=getMc();
                // Config files always save this action as false. Never open it during startup.
                if(mc.currentScreen!=null&&mc.player!=null)
                    mc.setScreen(new PanicPlayerScreen(mc.currentScreen,Panic.this));
            }
        }
    }
    @Override public void onEnable(){
        getKeybind().setListening(false);previous.clear();
        List<Module> current=new ArrayList<>(modules.get());
        for(Module module:current)if(module!=this&&module.isEnabled())previous.add(module);
        for(Module module:current)if(module!=this&&module.isEnabled())module.toggle();
    }
    @Override public void onDisable(){
        if(this==instance&&Prestige.Companion.getSelfDestructed()){previous.clear();return;}
        List<Module> current=new ArrayList<>(modules.get());
        for(Module module:current)if(module!=this&&!previous.contains(module)&&module.isEnabled())module.toggle();
        for(Module module:current)if(module!=this&&previous.contains(module)&&!module.isEnabled())module.toggle();
        previous.clear();
    }
}
