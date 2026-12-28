package dev.accords;

import com.mojang.authlib.GameProfile;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import org.jetbrains.annotations.Nullable;
import xaero.pac.common.claims.player.api.IPlayerChunkClaimAPI;
import xaero.pac.common.parties.party.member.api.IPartyMemberAPI;
import xaero.pac.common.server.api.OpenPACServerAPI;
import xaero.pac.common.server.claims.player.api.IServerPlayerClaimInfoAPI;
import xaero.pac.common.server.config.ServerConfig;
import xaero.pac.common.server.parties.party.api.IServerPartyAPI;
import xaero.pac.common.server.player.config.api.IPlayerConfigAPI;
import xaero.pac.common.server.player.config.api.PlayerConfigOptions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * A division is an Open Parties and Claims party, or a player who is in none. Its id is the party id,
 * or the player's own UUID. All OPAC access goes through here.
 */
public final class Divisions {

    public record Division(UUID id, String name, boolean party) {
    }

    private Divisions() {
    }

    private static OpenPACServerAPI api(MinecraftServer server) {
        return OpenPACServerAPI.get(server);
    }

    /** Whether land can be claimed here: Open Parties and Claims' own switch. Without claims there are no sieges either. */
    public static boolean claimsOn() {
        return !ServerConfig.SPEC.isLoaded() || ServerConfig.CONFIG.claimsEnabled.get();
    }

    public static Division of(MinecraftServer server, UUID player) {
        IServerPartyAPI party = api(server).getPartyManager().getPartyByMember(player);
        if (party != null) {
            return new Division(party.getId(), partyName(server, party), true);
        }
        return new Division(player, playerName(server, player), false);
    }

    @Nullable
    public static Division byId(MinecraftServer server, UUID id) {
        IServerPartyAPI party = api(server).getPartyManager().getPartyById(id);
        if (party != null) {
            return new Division(party.getId(), partyName(server, party), true);
        }
        if (api(server).getPartyManager().getPartyByMember(id) != null) {
            return null; // a player who has since joined a party is no longer a division of their own
        }
        return new Division(id, playerName(server, id), false);
    }

    public static boolean isClaimed(MinecraftServer server, ResourceLocation dim, int cx, int cz) {
        return api(server).getServerClaimsManager().get(dim, cx, cz) != null;
    }

    /** The division that owns a claimed chunk; null for wilderness and for server or expired claims. */
    @Nullable
    public static Division claimOwner(MinecraftServer server, ResourceLocation dim, int cx, int cz) {
        IPlayerChunkClaimAPI claim = api(server).getServerClaimsManager().get(dim, cx, cz);
        return claim == null ? null : ownerDivision(server, claim.getPlayerId());
    }

    /** OPAC keeps server claims and expired claims under reserved ids (0-0, 0-1). They are nobody's division. */
    private static boolean reserved(UUID id) {
        return id.getMostSignificantBits() == 0L && id.getLeastSignificantBits() < 16L;
    }

    /** Claims are stored under a player (or, for party-owned claims, the party); map either to a division. */
    @Nullable
    public static Division ownerDivision(MinecraftServer server, UUID claimOwner) {
        if (claimOwner == null || reserved(claimOwner)) {
            return null;
        }
        IServerPartyAPI party = api(server).getPartyManager().getPartyById(claimOwner);
        if (party != null) {
            return new Division(party.getId(), partyName(server, party), true);
        }
        return of(server, claimOwner);
    }

    public static Set<UUID> members(MinecraftServer server, UUID division) {
        IServerPartyAPI party = api(server).getPartyManager().getPartyById(division);
        Set<UUID> out = new HashSet<>();
        if (party != null) {
            party.getMemberInfoStream().forEach(m -> out.add(m.getUUID()));
        } else {
            out.add(division);
        }
        return out;
    }

    public static int memberCount(MinecraftServer server, UUID division) {
        IServerPartyAPI party = api(server).getPartyManager().getPartyById(division);
        return party != null ? party.getMemberCount() : 1;
    }

    public static List<ServerPlayer> online(MinecraftServer server, UUID division) {
        List<ServerPlayer> out = new ArrayList<>();
        for (UUID id : members(server, division)) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) {
                out.add(p);
            }
        }
        return out;
    }

    /** OPAC alliances are one-way; either direction counts as friendly here. */
    public static boolean allied(MinecraftServer server, UUID a, UUID b) {
        if (a.equals(b)) {
            return true;
        }
        IServerPartyAPI pa = api(server).getPartyManager().getPartyById(a);
        IServerPartyAPI pb = api(server).getPartyManager().getPartyById(b);
        return (pa != null && pa.isAlly(b)) || (pb != null && pb.isAlly(a));
    }

    /** Claimed chunk count per division id, across every dimension. */
    public static Map<UUID, Integer> claimCounts(MinecraftServer server) {
        Map<UUID, Integer> out = new HashMap<>();
        api(server).getServerClaimsManager().getPlayerInfoStream().forEach(info -> {
            if (info.getClaimCount() <= 0) {
                return;
            }
            Division d = ownerDivision(server, info.getPlayerId());
            if (d != null) {
                out.merge(d.id(), info.getClaimCount(), Integer::sum);
            }
        });
        return out;
    }

    /** Every division that exists: parties, plus solo players who have claimed land or are online. */
    public static Map<UUID, Division> all(MinecraftServer server) {
        Map<UUID, Division> out = new HashMap<>();
        api(server).getPartyManager().getAllStream()
                .forEach(p -> out.put(p.getId(), new Division(p.getId(), partyName(server, p), true)));
        api(server).getServerClaimsManager().getPlayerInfoStream().forEach(info -> {
            if (info.getClaimCount() > 0) {
                Division d = ownerDivision(server, info.getPlayerId());
                if (d != null) {
                    out.putIfAbsent(d.id(), d);
                }
            }
        });
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Division d = of(server, p.getUUID());
            out.putIfAbsent(d.id(), d);
        }
        return out;
    }

    /** Visits every claimed chunk of a division in one dimension. */
    public static void forEachClaim(MinecraftServer server, UUID division, ResourceLocation dim, Consumer<ChunkPos> visit) {
        api(server).getServerClaimsManager().getPlayerInfoStream().forEach(info -> {
            Division d = ownerDivision(server, info.getPlayerId());
            if (d == null || !d.id().equals(division)) {
                return;
            }
            var claims = ((IServerPlayerClaimInfoAPI) info).getDimension(dim);
            if (claims != null) {
                claims.getStream().forEach(list -> list.getStream().forEach(visit));
            }
        });
    }

    public static String partyName(MinecraftServer server, IServerPartyAPI party) {
        try {
            IPartyMemberAPI owner = party.getOwner();
            if (owner != null) {
                IPlayerConfigAPI config = api(server).getPlayerConfigs().getLoadedConfig(owner.getUUID());
                String custom = config == null ? null : config.getEffective(PlayerConfigOptions.PARTY_NAME);
                if (custom != null && !custom.isBlank()) {
                    return custom;
                }
            }
        } catch (RuntimeException ignored) {
            // fall back to the generated name
        }
        String name = party.getDefaultName();
        return name == null || name.isBlank() ? "Unnamed division" : name;
    }

    public static String playerName(MinecraftServer server, UUID id) {
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        if (p != null) {
            return p.getGameProfile().getName();
        }
        var cache = server.getProfileCache();
        if (cache != null) {
            var profile = cache.get(id);
            if (profile.isPresent()) {
                return profile.map(GameProfile::getName).orElse("?");
            }
        }
        return id.toString().substring(0, 8);
    }
}
