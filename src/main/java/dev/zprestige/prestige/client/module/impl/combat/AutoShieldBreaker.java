package dev.zprestige.prestige.client.module.impl.combat;

import dev.zprestige.prestige.api.mixin.IClientPlayerInteractionManager;
import dev.zprestige.prestige.client.Prestige;
import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.Phase;
import dev.zprestige.prestige.client.event.impl.MoveEvent;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.*;
import dev.zprestige.prestige.client.util.impl.RotationUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import java.util.concurrent.ThreadLocalRandom;

/** Adapted from the user's OpenPrestige AutoShieldBreaker and its UI manifest. */
public class AutoShieldBreaker extends Module {
    public final ModeSetting mode=setting("Mode","Automatic",new String[]{"On Hit","Automatic"});
    public final BooleanSetting stun=setting("Stun",false).invokeVisibility(v->automatic());
    public final FloatSetting chance=setting("Chance",100f,0f,100f).invokeVisibility(v->automatic());
    public final BooleanSetting fromInventory=setting("From Inventory",true).invokeVisibility(v->automatic());
    public final DragSetting hitDelay=setting("Hit Delay",100f,150f,0f,300f).invokeVisibility(v->automatic());
    public final DragSetting breakCooldown=setting("Break Cooldown",900f,1200f,0f,3000f).invokeVisibility(v->automatic());
    public final BooleanSetting swapBack=setting("Swap Back",true).invokeVisibility(v->automatic());
    public final BooleanSetting silentAim=setting("Silent Aim",false).invokeVisibility(v->automatic());
    public final FloatSetting maxYaw=setting("Max Yaw",180f,0f,180f).invokeVisibility(v->automatic()&&silentAim.getObject());
    private PlayerEntity pending;
    private Object session;
    private int oldSlot=-1,axeSlot=-1,inventorySlot=-1;
    private long hitAt,nextBreak,restoreAt;
    private boolean rotated;
    public AutoShieldBreaker(){super("Auto Shield Breaker",Category.Combat,"OpenPrestige automatic and on-hit shield breaking");}
    private boolean automatic(){return mode.getObject().equals("Automatic");}
    private void sync(){((IClientPlayerInteractionManager)getMc().interactionManager).prestige$syncSelectedSlot();}
    @Override public void onEnable(){resetState();session=getMc().world;nextBreak=0;}
    @Override public void onDisable(){restore();resetState();}
    private void resetState(){pending=null;oldSlot=axeSlot=inventorySlot=-1;rotated=false;}
    private boolean ready(){return isEnabled()&&getMc().player!=null&&getMc().world!=null&&getMc().interactionManager!=null
            &&getMc().currentScreen==null&&getMc().isWindowFocused()&&getMc().player.isAlive()&&!getMc().player.isSpectator()
            &&!getMc().player.isUsingItem()&&getMc().player.fallDistance<=2;}
    private boolean valid(PlayerEntity p){return p!=null&&p!=getMc().player&&p.isAlive()&&!p.isRemoved()&&!p.isSpectator()
            &&p.isUsingItem()&&p.getActiveItem().isOf(Items.SHIELD)
            &&!Prestige.Companion.getSocialsManager().isFriend(p.getGameProfile().getName())
            &&getMc().player.distanceTo(p)<=Math.min(3,getMc().player.getEntityInteractionRange())&&getMc().player.canSee(p);}
    private boolean withinYaw(PlayerEntity p){var r=RotationUtil.INSTANCE.getNeededRotations(p.getEyePos());return Math.abs(MathHelper.wrapDegrees(r.getYaw()-getMc().player.getYaw()))<=maxYaw.getObject();}
    private PlayerEntity target(){
        if(getMc().targetedEntity instanceof PlayerEntity p&&valid(p))return p;
        if(!silentAim.getObject())return null;
        PlayerEntity best=null;double angle=Double.MAX_VALUE;
        for(var p:getMc().world.getPlayers())if(valid(p)&&withinYaw(p)){
            var r=RotationUtil.INSTANCE.getNeededRotations(p.getEyePos());double score=Math.hypot(MathHelper.wrapDegrees(r.getYaw()-getMc().player.getYaw()),r.getPitch()-getMc().player.getPitch());
            if(score<angle){angle=score;best=p;}
        }
        return best;
    }
    private int axe(boolean inventory){for(int i=inventory?9:0;i<(inventory?36:9);i++)if(getMc().player.getInventory().getStack(i).getItem() instanceof AxeItem)return i;return -1;}
    private boolean selectAxe(boolean inventory){
        if(getMc().player.getMainHandStack().getItem() instanceof AxeItem)return true;
        int slot=axe(false),source=-1;
        if(slot<0&&inventory){source=axe(true);if(source>=0)slot=getMc().player.getInventory().selectedSlot;}
        if(slot<0)return false;
        if(source>=0&&(getMc().player.currentScreenHandler!=getMc().player.playerScreenHandler||!getMc().player.playerScreenHandler.getCursorStack().isEmpty()))return false;
        oldSlot=getMc().player.getInventory().selectedSlot;axeSlot=slot;inventorySlot=source;
        if(source>=0)getMc().interactionManager.clickSlot(getMc().player.playerScreenHandler.syncId,source,slot,SlotActionType.SWAP,getMc().player);
        getMc().player.getInventory().selectedSlot=slot;sync();return true;
    }
    private void restore(){
        if(oldSlot<0||getMc().player==null||getMc().interactionManager==null||getMc().world!=session)return;
        if(inventorySlot>=0&&getMc().player.currentScreenHandler==getMc().player.playerScreenHandler
                &&getMc().player.getInventory().getStack(axeSlot).getItem() instanceof AxeItem)
            getMc().interactionManager.clickSlot(getMc().player.playerScreenHandler.syncId,inventorySlot,axeSlot,SlotActionType.SWAP,getMc().player);
        if(getMc().player.getInventory().selectedSlot==axeSlot){getMc().player.getInventory().selectedSlot=oldSlot;sync();}
        oldSlot=axeSlot=inventorySlot=-1;
    }
    /** Called at the real attack boundary; On Hit swaps for that hit without adding an attack. */
    public static void beforeAttack(Entity entity){
        if(!(entity instanceof PlayerEntity p))return;
        for(var module:Prestige.Companion.getModuleManager().getModules())if(module instanceof AutoShieldBreaker b
                &&b.ready()&&!b.automatic()&&b.valid(p)){
            if(b.session!=b.getMc().world){b.resetState();b.session=b.getMc().world;}
            if(b.selectAxe(false))b.restoreAt=System.currentTimeMillis();
        }
    }
    @EventListener public void event(MoveEvent event){
        if(!isEnabled())return;
        if(session!=getMc().world){resetState();session=getMc().world;nextBreak=0;}
        long now=System.currentTimeMillis();
        if(event.getPhase()==Phase.PRE&&pending==null&&oldSlot>=0&&now>=restoreAt){if(swapBack.getObject()||!automatic())restore();else oldSlot=axeSlot=inventorySlot=-1;}
        if(!ready()){if(pending!=null){restore();pending=null;}return;}
        if(!automatic())return;
        if(event.getPhase()==Phase.PRE){
            if(pending!=null&&(!valid(pending)||now-hitAt>400||silentAim.getObject()&&!withinYaw(pending))){restore();pending=null;}
            if(pending==null){
                if(now<nextBreak)return;
                PlayerEntity target=target();if(target==null)return;
                if(ThreadLocalRandom.current().nextDouble(100)>=chance.getObject()){nextBreak=now+(long)breakCooldown.getRandomValue();return;}
                if(!selectAxe(fromInventory.getObject()))return;
                pending=target;hitAt=now+(long)hitDelay.getRandomValue();
            }
            rotated=false;
            if(silentAim.getObject()){
                if(!withinYaw(pending)){restore();pending=null;return;}
                var r=RotationUtil.INSTANCE.getNeededRotations(pending.getEyePos());event.setYaw(r.getYaw());event.setPitch(r.getPitch());event.setCancelled();rotated=true;
            }
        }else if(event.getPhase()==Phase.POST&&pending!=null&&now>=hitAt){
            if(!valid(pending)||!(getMc().player.getMainHandStack().getItem() instanceof AxeItem)
                    ||silentAim.getObject()&&!rotated||!silentAim.getObject()&&getMc().targetedEntity!=pending){restore();pending=null;return;}
            if(rotated)event.setCancelled();
            getMc().interactionManager.attackEntity(getMc().player,pending);getMc().player.swingHand(Hand.MAIN_HAND);
            if(stun.getObject()){getMc().interactionManager.attackEntity(getMc().player,pending);getMc().player.swingHand(Hand.MAIN_HAND);}
            pending=null;rotated=false;nextBreak=now+(long)breakCooldown.getRandomValue();restoreAt=now;
        }
    }
}

