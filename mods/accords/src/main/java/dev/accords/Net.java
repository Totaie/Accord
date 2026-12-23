package dev.accords;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** All of the mod's packets. Optional, so the client still joins servers without Accords (and the reverse). */
public final class Net {

    private Net() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar("3").optional();
        // Client classes are only named inside the lambdas, which never run on a dedicated server.
        r.playToClient(JoinCardPayload.TYPE, JoinCardPayload.CODEC, (p, ctx) ->
                ctx.enqueueWork(() -> dev.accords.client.JoinCard.request(p.first(), p.next())));
        r.playToClient(NotePayload.TYPE, NotePayload.CODEC, (p, ctx) ->
                ctx.enqueueWork(() -> dev.accords.client.NoteCard.show(p.title(), p.text(), p.icon())));
        r.playToClient(PathsPayload.TYPE, PathsPayload.CODEC, (p, ctx) ->
                ctx.enqueueWork(() -> dev.accords.client.PathScreen.request(p.paths(), p.chosen())));
        WaypointStore.register(r);
        if (Accords.FLIGHT) {
            dev.accords.flight.ConsolePayloads.register(r);
        }
    }
}
