package com.example.ricoshot;

import com.tacz.guns.api.entity.ITargetEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;

public class CoinEntity extends Entity implements ITargetEntity, ItemSupplier {
    private static final double RANGE = 32;

    public CoinEntity(EntityType<?> type, Level level) { super(type, level); }

    @Override
    public void tick() {
        super.tick();
        setDeltaMovement(getDeltaMovement().scale(0.98).add(0, -0.035, 0));
        move(MoverType.SELF, getDeltaMovement());
        if (!level().isClientSide && (onGround() || tickCount > 100)) discard();
    }

    // TaCZ calls this when one of its bullets touches the coin
    @Override
    public void onProjectileHit(Entity projectile, EntityHitResult result, DamageSource source, float damage) {
        if (!(level() instanceof ServerLevel level) || isRemoved()) return;
        Entity owner = source.getEntity();

        // Chain through every other coin in range: +1x damage per coin
        float multiplier = 2;
        CoinEntity current = this;
        Set<CoinEntity> used = new HashSet<>();
        used.add(this);
        while (true) {
            CoinEntity from = current;
            CoinEntity next = level.getEntitiesOfClass(CoinEntity.class, from.getBoundingBox().inflate(RANGE),
                            c -> !used.contains(c) && c.isAlive() && from.canSee(c.getBoundingBox().getCenter()))
                    .stream().min(Comparator.comparingDouble(from::distanceToSqr)).orElse(null);
            if (next == null) break;
            trail(level, from.getBoundingBox().getCenter(), next.getBoundingBox().getCenter());
            used.add(next);
            current = next;
            multiplier++;
        }

        // Nearest visible enemy: hostile mobs, or players you're allowed to PvP
        CoinEntity last = current;
        LivingEntity target = level.getEntitiesOfClass(LivingEntity.class, last.getBoundingBox().inflate(RANGE),
                        e -> isValidTarget(e, owner) && last.canSee(e.getEyePosition()))
                .stream().min(Comparator.comparingDouble(last::distanceToSqr)).orElse(null);

        if (target != null) {
            trail(level, last.getBoundingBox().getCenter(), target.getEyePosition());
            target.invulnerableTime = 0;
            target.hurt(source, damage * multiplier);
        }
        level.playSound(null, blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5F, 2.0F);
        used.forEach(Entity::discard);
    }

    private static boolean isValidTarget(LivingEntity e, Entity owner) {
        if (!e.isAlive() || e == owner || e.isSpectator()) return false;
        if (owner != null && e.isAlliedTo(owner)) return false;
        if (e instanceof Player p) return owner instanceof Player o && !p.isCreative() && o.canHarmPlayer(p);
        return e instanceof Enemy;
    }

    private boolean canSee(Vec3 to) {
        return level().clip(new ClipContext(getBoundingBox().getCenter(), to,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    private static void trail(ServerLevel level, Vec3 a, Vec3 b) {
        int steps = (int) (a.distanceTo(b) * 3) + 1;
        for (int i = 0; i <= steps; i++) {
            Vec3 p = a.lerp(b, (double) i / steps);
            level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
    }

    @Override public boolean isPickable() { return !isRemoved(); }
    @Override public ItemStack getItem() { return new ItemStack(RicoshotMod.COIN_ITEM.get()); }
    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
