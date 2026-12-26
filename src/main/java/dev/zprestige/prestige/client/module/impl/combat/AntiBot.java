package dev.zprestige.prestige.client.module.impl.combat;

import dev.zprestige.prestige.client.Prestige;
import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.impl.BotEvent;
import dev.zprestige.prestige.client.event.impl.PacketReceiveEvent;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.MultipleSetting;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.EntityPositionS2CPacket;

public class AntiBot extends Module {

    public MultipleSetting setting;

    public AntiBot() {
        super("Anti Bot", Category.Combat, "Removes bots from the game");
        setting = this.setting("Mode", new String[]{"Packet"}, new Boolean[]{true}).description("Mode to use to detect bots");
    }


    @EventListener
    public void event(BotEvent event) {
        event.setCancelled();
    }

    @EventListener
    public void event(PacketReceiveEvent event) {
        if (setting.getValue("Packet") && getMc().world != null
                && event.getPacket() instanceof net.minecraft.network.packet.s2c.play.EntityS2CPacket movement) {
            Entity entity = movement.getEntity(getMc().world);
            if (entity instanceof PlayerEntity player && !Prestige.Companion.getAntiBotManager().getBots().contains(player)) {
                Prestige.Companion.getAntiBotManager().addBot(player);
            }
        }
        if (setting.getValue("Packet") && event.getPacket() instanceof EntityPositionS2CPacket && getMc().world != null) {
            Entity entity = getMc().world.getEntityById(((EntityPositionS2CPacket)event.getPacket()).getEntityId());
            if (entity == null) {
                return;
            }
            if (entity instanceof PlayerEntity && !Prestige.Companion.getAntiBotManager().getBots().contains(entity)) {
                Prestige.Companion.getAntiBotManager().addBot((PlayerEntity)entity);
            }
        }
    }
}
