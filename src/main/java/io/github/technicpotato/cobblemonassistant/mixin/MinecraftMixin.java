package io.github.technicpotato.cobblemonassistant.mixin;

import io.github.technicpotato.cobblemonassistant.GlowTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Makes entities tracked by GlowTracker glow. */
@Mixin(Minecraft.class)
public class MinecraftMixin {

	@Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
	private void cobblemonassistant$glowIfTracked(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (GlowTracker.get(entity.getId()) != null) {
			cir.setReturnValue(true);
		}
	}
}
