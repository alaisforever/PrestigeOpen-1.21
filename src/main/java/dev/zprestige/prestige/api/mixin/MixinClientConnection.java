package dev.zprestige.prestige.api.mixin;

import dev.zprestige.prestige.client.Prestige;
import dev.zprestige.prestige.client.event.impl.PacketReceiveEvent;
import dev.zprestige.prestige.client.event.impl.PacketSendEvent;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.listener.PacketListener;
import net.minecraft.network.packet.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value={ClientConnection.class})
public class MixinClientConnection {
    @Shadow private static <T extends PacketListener> void handlePacket(Packet<T> packet, PacketListener listener) {
        throw new AssertionError();
    }
    @Inject(at={@At(value="HEAD")}, method={"handlePacket"}, cancellable=true)
    private static void handlePacket(Packet packet, PacketListener packetListener, CallbackInfo callbackInfo) {
        if (Prestige.Companion.getSelfDestructed()) {
            return;
        }
        if (!(packetListener instanceof ClientPlayNetworkHandler handler)) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (!client.isOnThread()) {
            callbackInfo.cancel();
            client.execute(() -> {
                // getNetworkHandler() is null until GameJoin creates the player.
                if (handler.isConnectionOpen()) handlePacket(packet, packetListener);
            });
            return;
        }
        if (!handler.isConnectionOpen()) { callbackInfo.cancel(); return; }
        PacketReceiveEvent event = new PacketReceiveEvent(packet);
        if (event.invoke()) {
            callbackInfo.cancel();
        }
    }

    @Inject(at={@At(value="HEAD")}, method={"send(Lnet/minecraft/network/packet/Packet;)V"}, cancellable=true)
    void onPacketSend(Packet packet, CallbackInfo callbackInfo) {
        if (Prestige.Companion.getSelfDestructed()) {
            return;
        }
        PacketSendEvent event = new PacketSendEvent(packet);
        if (event.invoke()) {
            callbackInfo.cancel();
        }
    }
}
