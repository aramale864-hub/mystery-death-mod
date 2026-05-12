package com.mysterydeath;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateManager;

import java.util.Random;

/**
 * Saved per-world data:
 *  - secretLimit   : the hidden HP threshold (1–100 HP = 0.5–50 hearts)
 *  - totalDamageTaken : cumulative HP lost by all players in this world
 *
 * 1 HP = 0.5 hearts in Minecraft, so:
 *   secretLimit=1  → 0.5 hearts
 *   secretLimit=100 → 50 hearts
 */
public class MysteryDeathData extends PersistentState {

    private static final String DATA_ID = "mystery_death_data";

    /** Secret damage threshold in HP (1–100). Never shown to the player. */
    private int secretLimit;

    /** Running total of actual HP taken (after armor / enchants). */
    private float totalDamageTaken;

    // ── Constructor for brand-new worlds ─────────────────────────────────────
    public MysteryDeathData() {
        // Pick a random limit: 1–100 HP → 0.5–50 hearts
        this.secretLimit = new Random().nextInt(100) + 1;
        this.totalDamageTaken = 0f;
        MysteryDeathMod.LOGGER.info("[MysteryDeath] A secret fate has been chosen for this world...");
    }

    // ── NBT serialisation ────────────────────────────────────────────────────
    public static MysteryDeathData fromNbt(NbtCompound tag) {
        MysteryDeathData data = new MysteryDeathData();
        data.secretLimit      = tag.getInt("SecretLimit");
        data.totalDamageTaken = tag.getFloat("TotalDamageTaken");
        return data;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound tag) {
        tag.putInt("SecretLimit", secretLimit);
        tag.putFloat("TotalDamageTaken", totalDamageTaken);
        return tag;
    }

    // ── Helper: always read from / write to the Overworld ───────────────────
    public static MysteryDeathData getOrCreate(ServerWorld world) {
        // Use the overworld so data is shared across all dimensions
        ServerWorld overworld = world.getServer().getOverworld();
        PersistentStateManager mgr = overworld.getPersistentStateManager();
        return mgr.getOrCreate(MysteryDeathData::fromNbt, MysteryDeathData::new, DATA_ID);
    }

    // ── Game logic ───────────────────────────────────────────────────────────
    /** Add HP damage and save. */
    public void addDamage(float hp) {
        if (hp <= 0f) return;
        totalDamageTaken += hp;
        markDirty();
    }

    /** Returns true when the hidden limit has been reached or exceeded. */
    public boolean isLimitReached() {
        return totalDamageTaken >= secretLimit;
    }

    // ── Getters (used only for logging, never exposed in-game) ───────────────
    public int   getSecretLimit()      { return secretLimit; }
    public float getTotalDamageTaken() { return totalDamageTaken; }
}
