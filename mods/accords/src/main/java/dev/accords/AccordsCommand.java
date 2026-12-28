package dev.accords;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.UUID;

/** /accords: census, status, sieges, treaties, bounties, and a few operator tools. */
public final class AccordsCommand {

    private AccordsCommand() {
    }

    private static boolean quests() {
        return net.neoforged.fml.ModList.get().isLoaded("heracles");
    }

    /** /paths and /notes: short top-level commands every player is told about. */
    private static void registerPlayerCommands(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("paths")
                .executes(c -> {
                    if (!quests()) {
                        return say(c, Component.literal("The quest mod isn't installed, so there are no paths."));
                    }
                    Guide.openChooser(c.getSource().getPlayerOrException());
                    return 1;
                })
                .then(Commands.literal("list").executes(c -> quests() ? say(c, Guide.describe(c.getSource().getPlayerOrException())) : 0))
                .then(Commands.argument("choice", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                        .suggests((c, b) -> {
                            if (quests()) {
                                Guide.paths().keySet().forEach(b::suggest);
                            }
                            b.suggest("none");
                            return b.buildFuture();
                        })
                        .executes(c -> quests() ? say(c, Guide.choose(c.getSource().getPlayerOrException(),
                                com.mojang.brigadier.arguments.StringArgumentType.getString(c, "choice"))) : 0)));
        d.register(Commands.literal("notes")
                .executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    if (net.neoforged.fml.ModList.get().isLoaded("patchouli")) {
                        vazkii.patchouli.api.PatchouliAPI.get().openBookGUI(p, Handbook.ID);
                    }
                    return 1;
                })
                .then(Commands.literal("off").executes(c -> {
                    Notes.setEnabled(c.getSource().getPlayerOrException(), false);
                    return say(c, Component.translatable("accords.notes.off").withStyle(ChatFormatting.GRAY));
                }))
                .then(Commands.literal("on").executes(c -> {
                    Notes.setEnabled(c.getSource().getPlayerOrException(), true);
                    return say(c, Component.translatable("accords.notes.on").withStyle(ChatFormatting.GOLD));
                }))
                .then(Commands.literal("again").executes(c -> {
                    Notes.reset(c.getSource().getPlayerOrException());
                    return say(c, Component.translatable("accords.notes.again").withStyle(ChatFormatting.GOLD));
                }))
                .then(Commands.literal("preview").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("id", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .suggests((c, b) -> {
                                    Notes.ids().forEach(b::suggest);
                                    return b.buildFuture();
                                })
                                .executes(c -> Notes.preview(c.getSource().getPlayerOrException(),
                                        com.mojang.brigadier.arguments.StringArgumentType.getString(c, "id")) ? 1 : 0)))
                .then(Commands.literal("reload").requires(s -> s.hasPermission(2)).executes(c -> {
                    Notes.reload();
                    if (quests()) {
                        Guide.reload();
                    }
                    return say(c, Component.literal("Field Notes and paths reloaded: " + Notes.count() + " notes."));
                })));
    }

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        registerPlayerCommands(d);
        d.register(Commands.literal("accords")
                .executes(c -> say(c, help()))
                .then(Commands.literal("stance")
                        .executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            return say(c, Stances.describe(p.server, Divisions.of(p.server, p.getUUID()).id()));
                        })
                        .then(Commands.literal("war").executes(c -> say(c, Stances.openToWar(c.getSource().getPlayerOrException()))))
                        .then(Commands.literal("peace").executes(c -> say(c, Stances.makePeace(c.getSource().getPlayerOrException())))))
                .then(Commands.literal("census").executes(c -> say(c, census(c.getSource().getServer()))))
                .then(Commands.literal("status").executes(c -> say(c, status(c.getSource().getServer(), c.getSource().getPlayerOrException()))))
                .then(Commands.literal("sieges").executes(c -> say(c, sieges(c.getSource().getServer()))))
                .then(Commands.literal("treaty")
                        .then(Commands.literal("offer").then(Commands.argument("player", GameProfileArgument.gameProfile())
                                .executes(c -> say(c, Treaties.offer(c.getSource().getServer(), own(c), division(c))))))
                        .then(Commands.literal("break").then(Commands.argument("player", GameProfileArgument.gameProfile())
                                .executes(c -> say(c, Treaties.breakTreaty(c.getSource().getServer(), own(c), division(c))))))
                        .then(Commands.literal("list").executes(c -> say(c, treaties(c.getSource().getServer())))))
                .then(Commands.literal("bounty")
                        .then(Commands.literal("list").executes(c -> say(c, Bounties.list(c.getSource().getServer()))))
                        .then(Commands.argument("player", GameProfileArgument.gameProfile()).executes(c -> {
                            GameProfile target = profile(c);
                            return say(c, Bounties.place(c.getSource().getPlayerOrException(), target.getId(), target.getName()));
                        })))
                .then(Commands.literal("admin").requires(s -> s.hasPermission(2))
                        .then(Commands.literal("flights").requires(c -> Accords.FLIGHT).executes(c -> say(c, Component.literal(
                                String.join("\n", dev.accords.flight.FlightLoader.describe(c.getSource().getServer())) + "\nend of list"))))
                        .then(Commands.literal("launch").requires(c -> Accords.FLIGHT)
                                .then(Commands.argument("console", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .then(Commands.argument("target", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos()).executes(c ->
                                                say(c, Component.literal(dev.accords.flight.FlightLoader.command(c.getSource().getLevel(),
                                                        net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(c, "console"),
                                                        net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(c, "target"))))))
                                        .executes(c -> say(c, Component.literal(dev.accords.flight.FlightLoader.command(c.getSource().getLevel(),
                                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(c, "console"), null))))))
                        .then(Commands.literal("talk").then(Commands.argument("at", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                .then(Commands.argument("blocks", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 16)).executes(c -> {
                            int blocks = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "blocks");
                            dev.accords.voice.VoiceVibrations.vibrate(c.getSource().getLevel(), null, net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(c, "at").getCenter(), blocks);
                            return say(c, Component.literal("Made the vibration of a voice that is heard " + blocks + " blocks away."));
                        }))))
                        .then(Commands.literal("recount").executes(c -> {
                            Census.refresh(c.getSource().getServer(), true);
                            return say(c, census(c.getSource().getServer()));
                        }))
                        .then(Commands.literal("plant").then(Commands.argument("player", EntityArgument.player()).executes(c -> {
                            ServerPlayer p = EntityArgument.getPlayer(c, "player");
                            return say(c, plant(p));
                        })))
                        .then(Commands.literal("access").then(Commands.argument("player", EntityArgument.player()).executes(c -> {
                            ServerPlayer p = EntityArgument.getPlayer(c, "player");
                            boolean ok = xaero.pac.common.server.api.OpenPACServerAPI.get(p.getServer()).getChunkProtection()
                                    .hasChunkAccess(p.getUUID(), p.level().dimension().location(), p.chunkPosition().x, p.chunkPosition().z);
                            return say(c, Component.literal(p.getGameProfile().getName() + (ok ? " has" : " does NOT have")
                                    + " access to chunk " + p.chunkPosition() + " (siege zone: "
                                    + Sieges.inZone(p.level().dimension().location(), p.chunkPosition().x, p.chunkPosition().z) + ")"));
                        })))
                        .then(Commands.literal("startnow").executes(c -> {
                            Sieges.startNow(c.getSource().getServer());
                            return say(c, Component.literal("All pending sieges started."));
                        }))
                        .then(Commands.literal("endall").executes(c -> {
                            Sieges.endAll(c.getSource().getServer(), "ended by an operator");
                            return say(c, Component.literal("All sieges ended."));
                        }))
                        .then(Commands.literal("endtreaties").executes(c -> {
                            AccordsData data = AccordsData.get(c.getSource().getServer());
                            int n = data.treaties.size();
                            data.treaties.clear();
                            data.offers.clear();
                            data.setDirty();
                            return say(c, Component.literal(n + " treaties ended."));
                        }))
                        .then(Commands.literal("clearcooldowns").executes(c -> {
                            AccordsData data = AccordsData.get(c.getSource().getServer());
                            data.immuneUntil.clear();
                            data.cooldownUntil.clear();
                            data.setDirty();
                            return say(c, Component.literal("Immunity and cooldowns cleared."));
                        }))));
    }

    /** Plants a standard at a player's feet as if they had placed it, with the same rules. */
    private static Component plant(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos pos = player.blockPosition();
        if (!level.getBlockState(pos).canBeReplaced()) {
            return Sieges.error("No room at " + pos.toShortString() + ".");
        }
        BlockState state = Accords.SIEGE_STANDARD.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        Component error = Sieges.declare(player, level, pos);
        if (error != null) {
            level.removeBlock(pos, false);
            return error;
        }
        return Component.literal("Standard planted at " + pos.toShortString() + " for " + player.getGameProfile().getName() + ".");
    }

    private static int say(CommandContext<CommandSourceStack> c, Component msg) {
        c.getSource().sendSystemMessage(msg);
        return 1;
    }

    private static GameProfile profile(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        Collection<GameProfile> ps = GameProfileArgument.getGameProfiles(c, "player");
        return ps.iterator().next();
    }

    private static UUID division(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return Divisions.of(c.getSource().getServer(), profile(c).getId()).id();
    }

    private static UUID own(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return Divisions.of(c.getSource().getServer(), c.getSource().getPlayerOrException().getUUID()).id();
    }

    private static Component help() {
        if (!Divisions.claimsOn()) {
            return Component.literal("""
                    Accords - politics with rules everyone can see.
                    /paths - choose what's pinned on your screen; /notes - your Field Notes
                    /accords census - every division on the server
                    /accords status - your division and its treaties
                    /accords treaty offer|break <player> - non-aggression pacts
                    /accords bounty <player> - pay the item in your hand to their killer
                    Land can't be claimed on this server, so there are no sieges.""")
                    .withStyle(ChatFormatting.GRAY);
        }
        return Component.literal("""
                Accords - politics with rules everyone can see.
                /paths - choose what's pinned on your screen; /notes - your Field Notes
                /accords stance [war|peace] - divisions start peaceful: no sieges either way
                /accords census - every division's power; the Hegemon is marked
                /accords status - your division: shield, immunity, treaties
                /accords sieges - sieges declared and under way
                /accords treaty offer|break <player> - non-aggression pacts
                /accords bounty <player> - pay the item in your hand to their killer
                Siege Standard (Combat tab): plant it in wilderness at a rival's border to declare a siege.""")
                .withStyle(ChatFormatting.GRAY);
    }

    private static Component census(MinecraftServer server) {
        if (!Divisions.claimsOn()) {
            Census.refresh(server, true);
            MutableComponent list = Component.literal("Divisions:").withStyle(ChatFormatting.GOLD);
            for (Census.Entry e : Census.entries(server)) {
                list.append(Component.literal("\n " + e.division().name() + (e.members() == 1 ? "  (1 member)" : "  (" + e.members() + " members)"))
                        .withStyle(ChatFormatting.GRAY));
            }
            return list;
        }
        UUID hegemon = Census.hegemon(server);
        MutableComponent out = Component.literal("Census (power = claimed chunks + " + AccordsConfig.MEMBER_POWER.get() + " per member):")
                .withStyle(ChatFormatting.GOLD);
        int rank = 1;
        for (Census.Entry e : Census.entries(server)) {
            boolean h = e.division().id().equals(hegemon);
            out.append(Component.literal("\n " + rank++ + ". " + e.division().name() + "  " + e.power() + " power ("
                    + e.claims() + " chunks, " + e.members() + (e.members() == 1 ? " member)" : " members)"))
                    .withStyle(h ? ChatFormatting.GOLD : ChatFormatting.GRAY));
            if (h) {
                out.append(Component.literal("  ⚖ HEGEMON").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            }
        }
        return out;
    }

    private static Component status(MinecraftServer server, ServerPlayer player) {
        AccordsData data = AccordsData.get(server);
        long now = System.currentTimeMillis();
        Divisions.Division me = Divisions.of(server, player.getUUID());
        int power = Census.power(server, me.id());
        boolean claims = Divisions.claimsOn();
        MutableComponent out = Component.literal(claims ? me.name() + ": " + power + " power" : me.name()).withStyle(ChatFormatting.GOLD);
        if (me.id().equals(Census.hegemon(server))) {
            out.append(Component.literal(" - you are the Hegemon. Everyone can besiege you on short notice.").withStyle(ChatFormatting.GOLD));
        }
        out.append(Component.literal("\n ").append(Stances.describe(server, me.id())));
        Long imm = data.immuneUntil.get(me.id());
        if (imm != null && imm > now) {
            out.append(line("Immune to sieges for " + Sieges.duration(imm - now), ChatFormatting.GREEN));
        }
        Long cd = data.cooldownUntil.get(me.id());
        if (cd != null && cd > now) {
            out.append(line("Can declare a siege again in " + Sieges.duration(cd - now), ChatFormatting.GRAY));
        }
        int shieldedFrom = 0;
        for (Census.Entry e : Census.entries(server)) {
            if (claims && !e.division().id().equals(me.id()) && power < e.power() * AccordsConfig.UNDERDOG_RATIO.get()) {
                shieldedFrom++;
            }
        }
        if (shieldedFrom > 0) {
            out.append(line("Shielded from " + shieldedFrom + " much larger division(s) unless you besiege them first", ChatFormatting.GREEN));
        }
        for (AccordsData.Treaty t : data.treaties) {
            if ((t.a.equals(me.id()) || t.b.equals(me.id())) && t.endsAt > now) {
                UUID other = t.a.equals(me.id()) ? t.b : t.a;
                out.append(line("Treaty with " + Sieges.name(server, other) + (t.broken ? " (broken, " : " (")
                        + Sieges.duration(t.endsAt - now) + " left)", ChatFormatting.AQUA));
            }
        }
        for (AccordsData.Siege s : data.sieges.values()) {
            if (s.sides().contains(me.id()) || s.defender.equals(me.id())) {
                out.append(Component.literal("\n ").append(Sieges.status(server, s)));
            }
        }
        return out;
    }

    private static Component sieges(MinecraftServer server) {
        AccordsData data = AccordsData.get(server);
        if (data.sieges.isEmpty()) {
            return Component.literal("No sieges. Peace, for now.").withStyle(ChatFormatting.GRAY);
        }
        MutableComponent out = Component.literal("Sieges:").withStyle(ChatFormatting.RED);
        data.sieges.values().forEach(s -> out.append(Component.literal("\n ").append(Sieges.status(server, s))));
        return out;
    }

    private static Component treaties(MinecraftServer server) {
        AccordsData data = AccordsData.get(server);
        long now = System.currentTimeMillis();
        MutableComponent out = Component.literal("Treaties:").withStyle(ChatFormatting.AQUA);
        boolean any = false;
        for (AccordsData.Treaty t : data.treaties) {
            if (t.endsAt > now) {
                any = true;
                out.append(line(Sieges.name(server, t.a) + " & " + Sieges.name(server, t.b) + ", " + Sieges.duration(t.endsAt - now)
                        + " left" + (t.broken ? " (notice given)" : ""), ChatFormatting.GRAY));
            }
        }
        return any ? out : Component.literal("No treaties.").withStyle(ChatFormatting.GRAY);
    }

    private static Component line(String text, ChatFormatting colour) {
        return Component.literal("\n " + text).withStyle(colour);
    }
}
