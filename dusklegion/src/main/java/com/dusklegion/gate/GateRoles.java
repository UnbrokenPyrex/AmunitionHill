package com.dusklegion.gate;

import com.dusklegion.DuskLegion;
import com.dusklegion.boss.Telegraph;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * The gate's dead fight as a band, not a crowd. Some of them carry a part to play, shown by what they hold and a name:
 * <ul>
 *     <li>SHIELD (a Shieldbearer): a shield up; blows from in front of it mostly glance off. Go round it.</li>
 *     <li>PRIEST (a Gate Priest): keeps back from you, mends the dead round it and strengthens them. Kill it first.</li>
 *     <li>BOMBER (an Ashbound): quick, and when it reaches you its fuse is lit (a circle on the floor): get out.</li>
 *     <li>LURKER: unseen until it is close; it comes for whoever is alone.</li>
 * </ul>
 */
public final class GateRoles {
    public static final String KEY = "dusklegion_gate_role";
    private static final UUID SHIELD_ARMOR = UUID.fromString("3c1f8a2e-6b4d-4f9a-8e7c-2d1b0a9f8e71");
    private static final UUID QUICK = UUID.fromString("9e8d7c6b-5a4f-4e3d-8c2b-1a0f9e8d7c72");
    private static int logged;

    private GateRoles() {
    }

    /** Maybe give one of a hall's dead a part to play (more of them in the deeper gates). */
    static void assign(Mob m, GateTier tier, net.minecraft.util.RandomSource r) {
        if (r.nextFloat() >= 0.15F + tier.ordinal() * 0.04F) {
            return;
        }
        int t = tier.ordinal();
        int roll = r.nextInt(100);
        String role;
        if (roll < 30) {
            role = "shield";
        } else if (roll < 50 && t >= 1) {
            role = "priest";
        } else if (roll < 75 || t < 2) {
            role = "bomber";
        } else {
            role = "lurker";
        }
        m.getPersistentData().putString(KEY, role);
        switch (role) {
            case "shield" -> {
                m.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
                m.setDropChance(EquipmentSlot.OFFHAND, 0.0F);
                var armor = m.getAttribute(Attributes.ARMOR);
                if (armor != null && armor.getModifier(SHIELD_ARMOR) == null) {
                    armor.addPermanentModifier(new AttributeModifier(SHIELD_ARMOR, "shieldbearer", 4.0D, AttributeModifier.Operation.ADDITION));
                }
            }
            case "bomber" -> {
                var speed = m.getAttribute(Attributes.MOVEMENT_SPEED);
                if (speed != null && speed.getModifier(QUICK) == null) {
                    speed.addPermanentModifier(new AttributeModifier(QUICK, "ashbound", 0.3D, AttributeModifier.Operation.MULTIPLY_TOTAL));
                }
            }
            default -> {
            }
        }
        m.setCustomName(Component.translatable("role.dusklegion." + role).withStyle(st -> st.withColor(color(role))));
        m.setCustomNameVisible(true);
    }

    private static int color(String role) {
        return switch (role) {
            case "shield" -> 0x9FB4C8;
            case "priest" -> 0x7CF0A0;
            case "bomber" -> 0xFF7A3A;
            default -> 0xB08AE0;
        };
    }

    public static String of(LivingEntity e) {
        return e.getPersistentData().getString(KEY);
    }

    /** Four times a second for each living one of a fighting hall. */
    static void tick(ServerLevel level, Dungeon d, Mob m, long now) {
        String role = of(m);
        if (role.isEmpty()) {
            return;
        }
        LivingEntity t = m.getTarget();
        CompoundTag data = m.getPersistentData();
        switch (role) {
            case "priest" -> {
                // keeps away from whoever it fights
                if (t != null && m.distanceTo(t) < 6.0D && now % 20 == 0) {
                    Vec3 away = m.position().subtract(t.position()).normalize().scale(5.0D);
                    m.getNavigation().moveTo(m.getX() + away.x, m.getY(), m.getZ() + away.z, 1.2D);
                }
                if (now >= data.getLong("RoleAt")) {
                    data.putLong("RoleAt", now + 120L);
                    int n = 0;
                    for (Mob o : level.getEntitiesOfClass(Mob.class, m.getBoundingBox().inflate(8.0D),
                            o -> o != m && o.isAlive() && o.getPersistentData().contains(DungeonRun.TAG))) {
                        if (o.getHealth() < o.getMaxHealth()) {
                            o.heal(4.0F + d.tier.ordinal() * 2.0F);
                            com.dusklegion.nature.Arts.trail(level, m.position().add(0, m.getBbHeight() * 0.7D, 0),
                                    o.position().add(0, o.getBbHeight() * 0.6D, 0), ParticleTypes.HAPPY_VILLAGER, 2);
                        }
                        if (n++ < 2) {
                            o.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 80, 0));
                        }
                    }
                    level.sendParticles(ParticleTypes.ENCHANT, m.getX(), m.getY() + m.getBbHeight() + 0.5D, m.getZ(), 20, 0.4D, 0.4D, 0.4D, 0.5D);
                    log("a gate priest mends {} of the dead", n);
                }
            }
            case "bomber" -> {
                long fuse = data.getLong("Fuse");
                if (fuse == 0L && t != null && m.distanceTo(t) < 2.6D) {
                    data.putLong("Fuse", now + 25L);
                    Telegraph.circle(level, m.position(), 3.2F, 25, 0xFF7A3A);
                    level.playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.CREEPER_PRIMED, SoundSource.HOSTILE, 1.2F, 0.6F);
                    m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 3));
                } else if (fuse > 0L) {
                    level.sendParticles(ParticleTypes.FLAME, m.getX(), m.getY() + m.getBbHeight(), m.getZ(), 3, 0.2D, 0.2D, 0.2D, 0.02D);
                    if (now >= fuse) {
                        level.explode(m, m.getX(), m.getY() + 0.5D, m.getZ(), 2.2F + d.tier.ordinal() * 0.3F, Level.ExplosionInteraction.NONE);
                        log("an ashbound bursts");
                        m.discard();
                    }
                }
            }
            case "lurker" -> {
                boolean close = t != null && m.distanceTo(t) < 5.0D;
                if (!close) {
                    m.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 20, 0, false, false));
                    m.setCustomNameVisible(false);
                } else if (m.hasEffect(MobEffects.INVISIBILITY)) {
                    m.removeEffect(MobEffects.INVISIBILITY);
                    m.setCustomNameVisible(true);
                    m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 1));
                    level.sendParticles(ParticleTypes.LARGE_SMOKE, m.getX(), m.getY() + m.getBbHeight() * 0.5D, m.getZ(), 16, 0.3D, 0.5D, 0.3D, 0.02D);
                }
            }
            default -> {
            }
        }
    }

    /** A Shieldbearer's shield: a blow from in front of it mostly glances off. */
    public static float shielded(LivingEntity victim, LivingEntity attacker, float amount) {
        if (!"shield".equals(of(victim))) {
            return amount;
        }
        Vec3 look = victim.getLookAngle();
        Vec3 to = attacker.position().subtract(victim.position());
        double len = Math.sqrt(to.x * to.x + to.z * to.z);
        if (len < 1.0E-3D) {
            return amount;
        }
        double cos = (look.x * to.x + look.z * to.z) / (len * Math.max(1.0E-3D, Math.sqrt(look.x * look.x + look.z * look.z)));
        if (cos > 0.35D) {
            victim.level().playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 1.0F, 0.9F);
            return amount * 0.3F;
        }
        return amount;
    }

    private static void log(String fmt, Object... args) {
        if (logged++ < 20) {
            DuskLegion.LOGGER.info("Dusk Legion: " + fmt, args);
        }
    }
}
