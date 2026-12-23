package dev.accords;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** The pack handbook, a Patchouli book handed to every player once. Only touched when Patchouli is installed. */
public final class Handbook {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(Accords.MOD_ID, "handbook");
    /** A hidden advancement records that the book was given: it survives death, unlike player NBT. */
    private static final ResourceLocation GIVEN = ResourceLocation.fromNamespaceAndPath(Accords.MOD_ID, "internal/handbook_given");

    private Handbook() {
    }

    public static void onJoin(ServerPlayer player) {
        if (!AccordsConfig.GIVE_HANDBOOK.get()) {
            return;
        }
        var holder = player.server.getAdvancements().get(GIVEN);
        if (holder == null || player.getAdvancements().getOrStartProgress(holder).isDone()) {
            return;
        }
        player.getAdvancements().award(holder, "trigger");
        ItemStack book = vazkii.patchouli.api.PatchouliAPI.get().getBookStack(ID);
        if (!player.getInventory().add(book)) {
            player.drop(book, false);
        }
    }
}
