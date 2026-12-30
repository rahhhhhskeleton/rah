package com.example.ricoshot;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class CoinItem extends Item {
    public CoinItem(Properties p) { super(p); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) toss(level, player);
        player.getCooldowns().addCooldown(this, 10);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private void toss(Level level, Player player) {
        CoinEntity coin = new CoinEntity(RicoshotMod.COIN.get(), level);
        Vec3 look = player.getLookAngle();
        coin.setPos(player.getEyePosition().add(look.scale(0.8)));
        coin.setDeltaMovement(look.scale(0.35).add(0, 0.3, 0).add(player.getDeltaMovement()));
        level.addFreshEntity(coin);
        level.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6F, 1.8F);
    }
}
