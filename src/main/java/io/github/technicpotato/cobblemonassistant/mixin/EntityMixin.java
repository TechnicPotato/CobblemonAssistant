package io.github.technicpotato.cobblemonassistant.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import io.github.technicpotato.cobblemonassistant.Category;
import io.github.technicpotato.cobblemonassistant.Config;
import io.github.technicpotato.cobblemonassistant.GlowTracker;

/** Sets tracked Pokémon's outline colour and bypasses vanilla render-distance culling. */
@Mixin(Entity.class)
public class EntityMixin {

	@Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
	private void cobblemonassistant$categoryColor(CallbackInfoReturnable<Integer> cir) {
		// Mixin code runs on Entity even though Java sees this as EntityMixin.
		Entity self = (Entity) (Object) this;
		Category category = GlowTracker.get(self.getId());
		if (category != null) {
			cir.setReturnValue(Config.color(category));
		}
	}

	// Vanilla stops drawing small entities sooner than big ones, and the glow goes with them.
	@Inject(method = "shouldRenderAtSqrDistance", at = @At("HEAD"), cancellable = true)
	private void cobblemonassistant$renderIfTracked(double sqrDistance, CallbackInfoReturnable<Boolean> cir) {
		Entity self = (Entity) (Object) this;
		if (GlowTracker.get(self.getId()) != null) {
			cir.setReturnValue(true);
		}
	}
}
