package com.drwu.rotp_drwu.init;

import com.drwu.rotp_drwu.DrWuAddon;
import com.drwu.rotp_drwu.action.DrWuDustCloud;
import com.drwu.rotp_drwu.action.DrWuMobAttack;
import com.drwu.rotp_drwu.action.DrWuParticleForm;
import com.drwu.rotp_drwu.action.DrWuPossess;
import com.github.standobyte.jojo.action.Action;
import com.github.standobyte.jojo.action.stand.StandAction;
import com.github.standobyte.jojo.init.power.stand.ModStandsInit;
import com.github.standobyte.jojo.power.impl.stand.stats.StandStats;
import com.github.standobyte.jojo.power.impl.stand.type.NoManifestationStandType;
import com.github.standobyte.jojo.power.impl.stand.type.StandType;

import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;

public class InitStands {
    @SuppressWarnings("unchecked")
    public static final DeferredRegister<Action<?>> ACTIONS = DeferredRegister.create(
            (Class<Action<?>>) ((Class<?>) Action.class), DrWuAddon.MOD_ID);
    @SuppressWarnings("unchecked")
    public static final DeferredRegister<StandType<?>> STANDS = DeferredRegister.create(
            (Class<StandType<?>>) ((Class<?>) StandType.class), DrWuAddon.MOD_ID);

    // ======================================== Doctor Wu ========================================
    // JoJolion: a body-less (integrated) Stand that lets Wu Tomoki break into gravel and reassemble.

    /** Toggle: Gravel Transformation / reform. Also pulls you out of a possessed mob. */
    public static final RegistryObject<StandAction> DR_WU_PARTICLE_FORM = ACTIONS.register("dr_wu_particle_form",
            () -> new DrWuParticleForm(new StandAction.Builder()
                    .staminaCost(30)
                    .cooldown(20)
                    .noResolveUnlock()));

    /** Gravel Cloud: allergic-reaction / sedative dust in front of you. No damage (canon). */
    public static final RegistryObject<StandAction> DR_WU_DUST_CLOUD = ACTIONS.register("dr_wu_dust_cloud",
            () -> new DrWuDustCloud(new StandAction.Builder()
                    .staminaCost(100)
                    .cooldown(100)
                    .resolveLevelToUnlock(1)));

    /** Bone Possession: target a mob and take it over. */
    public static final RegistryObject<StandAction> DR_WU_POSSESS = ACTIONS.register("dr_wu_possess",
            () -> new DrWuPossess(new StandAction.Builder()
                    .staminaCost(150)
                    .cooldown(300)
                    .resolveLevelToUnlock(2)));

    /** While possessing: shoot / ignite / bite where you aim. */
    public static final RegistryObject<StandAction> DR_WU_MOB_ATTACK = ACTIONS.register("dr_wu_mob_attack",
            () -> new DrWuMobAttack(new StandAction.Builder()
                    .staminaCost(10)
                    .cooldown(15)
                    .resolveLevelToUnlock(2)));

    public static final RegistryObject<NoManifestationStandType<StandStats>> STAND_DR_WU = STANDS.register("dr_wu",
            () -> new NoManifestationStandType.Builder<StandStats>()
                    .color(0xC9B99A) // dusty beige
                    .storyPartName(ModStandsInit.PART_8_NAME)
                    .leftClickHotbar(
                            DR_WU_DUST_CLOUD.get(),
                            DR_WU_POSSESS.get(),
                            DR_WU_MOB_ATTACK.get()
                    )
                    .rightClickHotbar(
                            DR_WU_PARTICLE_FORM.get()
                    )
                    .defaultStats(StandStats.class, new StandStats.Builder()
                            .tier(3)
                            .power(2.0)      // canon: the gravel itself has no power
                            .speed(8.0)
                            .range(6.0)
                            .durability(14.0)
                            .precision(8.0)
                            .randomWeight(1)
                    )
                    .build());
}
