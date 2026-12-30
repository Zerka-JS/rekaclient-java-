package rekaclient.fabric;

import net.fabricmc.api.ClientModInitializer;

/** Where Fabric starts the client. The game itself is not ready yet: see MinecraftMixin. */
public final class Start implements ClientModInitializer {
    @Override public void onInitializeClient() {}
}
