package com.mysterydeath.mixin;

import com.mysterydeath.MysteryDeathData;
import com.mysterydeath.MysteryDeathMod;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hooks into ServerPlayerEntity.damage() to measure how many HP the player
 * actually lost (after armor, enchantments, resistance, etc.).
 *
 * Strategy:
 *   • On HEAD  → snapshot getHealth() before Minecraft processes damage.
 *   • On RETURN → compare new getHealth(); the difference is the true HP lost.
 *
 * This avoids using the raw `amount` parameter which hasn't been reduced yet.
 */
@Mixin(ServerPlayerEntity.class)
public class PlayerDamageMixin {

    /** Health captured just before the damage call; -1 = not set. */
    @Unique
    private float mysterydeath$healthBefore = -1f;

    // ── Snapshot health before damage is processed ────────────────────────────
    @Inject(method = "damage", at = @At("HEAD"))
    private void mysterydeath$captureHealth(DamageSource source,
                                             float amount,
                                             CallbackInfoReturnable<Boolean> cir) {
        ServerPlayerEntity self = (ServerPlayerEntity) (Object) this;
        mysterydeath$healthBefore = self.getHealth();
    }

    // ── After damage is resolved, measure actual HP lost ─────────────────────
    @Inject(method = "damage", at = @At("RETURN"))
    private void mysterydeath$trackDamage(DamageSource source,
                                           float amount,
                                           CallbackInfoReturnable<Boolean> cir) {

        // damage() returns false if no damage was actually applied
        if (!Boolean.TRUE.equals(cir.getReturnValue())) return;

        ServerPlayerEntity self = (ServerPlayerEntity) (Object) this;

        // Must be server-side
        if (!(self.getWorld() instanceof ServerWorld world)) return;

        float healthAfter  = self.getHealth();
        float actualDamage = mysterydeath$healthBefore - healthAfter;
        if (actualDamage <= 0f) return; // healed or no change (e.g. absorption absorbed all)

        // --- accumulate and check ---
        MysteryDeathData data = MysteryDeathData.getOrCreate(world);
        data.addDamage(actualDamage);

        MysteryDeathMod.LOGGER.debug(
            "[MysteryDeath] Damage: +{} HP  |  Total: {} HP",
            actualDamage, data.getTotalDamageTaken()
        );

        if (data.isLimitReached()) {
            MinecraftServer server = self.getServer();
            if (server != null) {
                MysteryDeathMod.triggerWorldDeletion(server);
            }
        }
    }
}
