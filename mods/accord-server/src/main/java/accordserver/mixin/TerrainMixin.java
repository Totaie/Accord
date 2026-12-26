package accordserver.mixin;

import dev.ryanhcode.sable.sublevel.system.ticket.PhysicsChunkTicketManager;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Sable drops the physics copy of terrain as soon as its chunk stops ticking. "Sable: Far and Wide" keeps a ship active
 * while only a part of it is in ticking chunks and asks for the rest again in the same tick, so that terrain was thrown
 * away and rebuilt 20 times per second. Here only the other rule counts: terrain no ship has asked for in a second goes.
 */
@Mixin(value = PhysicsChunkTicketManager.class, remap = false)
abstract class TerrainMixin {

    @Redirect(method = "expirePhysicsChunkTickets", at = @At(value = "INVOKE",
            target = "Ldev/ryanhcode/sable/sublevel/system/ticket/PhysicsChunkTicketManager;isChunkLoadedEnough(Lnet/minecraft/server/level/ServerLevel;II)Z"))
    private boolean accordserver$keepTerrainInUse(ServerLevel level, int x, int z) {
        return true;
    }
}
