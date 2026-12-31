package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.spongepowered.asm.mixin.Mixin;
import rekaclient.fabric.Filters;

@Mixin(GuiRenderState.class)
abstract class GuiRenderStateMixin {
    /** The game stops when two things ask for a blur: another screen can open while our menu goes away. */
    @WrapMethod(method = "blurBeforeThisStratum")
    private void reka$blurOnce(Operation<Void> original) { if (!Filters.softens()) original.call(); }
}
