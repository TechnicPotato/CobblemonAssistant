package io.github.technicpotato.cobblemonassistant.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import io.github.technicpotato.cobblemonassistant.Category;
import io.github.technicpotato.cobblemonassistant.Config;
import io.github.technicpotato.cobblemonassistant.GlowTracker;

/** Picks the outline colour of tracked Pokémon, and keeps them drawn at any distance. */
@Mixin(Entity.class)
public class EntityMixin {

	// Vanilla uses the team's colour, or white without a team.
	@Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
	private void cobblemonassistant$categoryColor(CallbackInfoReturnable<Integer> cir) {
		// This code is merged into Entity, so "this" is the entity. The compiler only sees
		// an EntityMixin, so the cast has to go through Object.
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
