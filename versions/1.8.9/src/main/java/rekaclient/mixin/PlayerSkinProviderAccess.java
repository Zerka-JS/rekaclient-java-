package rekaclient.mixin;

import java.io.File;
import net.minecraft.client.texture.PlayerSkinProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PlayerSkinProvider.class)
public interface PlayerSkinProviderAccess {
    @Accessor("skinCacheDir") File reka$folder();
}
