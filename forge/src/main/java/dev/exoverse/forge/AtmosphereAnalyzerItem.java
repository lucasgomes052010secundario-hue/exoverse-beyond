package dev.exoverse.forge;

import dev.exoverse.core.habitat.RoomScanner;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class AtmosphereAnalyzerItem extends Item {
    private static final int MAX_VOLUME = 4096;

    public AtmosphereAnalyzerItem(Properties properties) { super(properties); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            BlockPos p = BlockPos.containing(player.getEyePosition());
            var result = RoomScanner.scan(new LevelGrid(level), p.getX(), p.getY(), p.getZ(), MAX_VOLUME);
            player.displayClientMessage(result.sealed()
                    ? Component.translatable("message.exoverse.sealed", result.volume())
                    : Component.translatable("message.exoverse.leak", MAX_VOLUME), false);
            player.getCooldowns().addCooldown(this, 20);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
