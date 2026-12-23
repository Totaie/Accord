package dev.accords;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server rules. Times are real-world minutes so they mean the same thing however often people play. */
public final class AccordsConfig {

    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.IntValue MEMBER_POWER;
    public static final ModConfigSpec.DoubleValue HEGEMON_LEAD;
    public static final ModConfigSpec.IntValue HEGEMON_MIN_POWER;

    public static final ModConfigSpec.IntValue WARNING_MINUTES;
    public static final ModConfigSpec.IntValue WARNING_MINUTES_BY_HEGEMON;
    public static final ModConfigSpec.IntValue WARNING_MINUTES_VS_HEGEMON;
    public static final ModConfigSpec.IntValue DEFENDER_WAIT_MINUTES;
    public static final ModConfigSpec.IntValue SIEGE_MINUTES;
    public static final ModConfigSpec.IntValue SIEGE_MINUTES_VS_HEGEMON;
    public static final ModConfigSpec.IntValue ZONE_RADIUS;
    public static final ModConfigSpec.IntValue ZONE_RADIUS_BY_HEGEMON;
    public static final ModConfigSpec.IntValue ZONE_RADIUS_VS_HEGEMON;
    public static final ModConfigSpec.IntValue COALITION_RADIUS_BONUS;
    public static final ModConfigSpec.IntValue STANDARD_REACH;
    public static final ModConfigSpec.IntValue IMMUNITY_MINUTES;
    public static final ModConfigSpec.IntValue IMMUNITY_MINUTES_HEGEMON;
    public static final ModConfigSpec.IntValue ATTACKER_COOLDOWN_MINUTES;
    public static final ModConfigSpec.DoubleValue UNDERDOG_RATIO;
    public static final ModConfigSpec.IntValue PROVOCATION_DAYS;
    public static final ModConfigSpec.BooleanValue SIEGE_EXPLOSIONS;
    public static final ModConfigSpec.BooleanValue SIEGE_PVP;

    public static final ModConfigSpec.IntValue TREATY_DAYS;
    public static final ModConfigSpec.IntValue TREATY_NOTICE_MINUTES;

    public static final ModConfigSpec.BooleanValue BOUNTIES;

    public static final ModConfigSpec.BooleanValue GIVE_HANDBOOK;

    public static final ModConfigSpec.BooleanValue NOTES;
    public static final ModConfigSpec.IntValue NOTE_GAP_SECONDS;
    public static final ModConfigSpec.IntValue PLACE_GAP_SECONDS;
    public static final ModConfigSpec.BooleanValue CHOOSER_ON_JOIN;
    public static final ModConfigSpec.BooleanValue PIN_FIRST_STEPS;

    public static final ModConfigSpec.BooleanValue PEACEFUL_BY_DEFAULT;
    public static final ModConfigSpec.IntValue WAR_NOTICE_MINUTES;
    public static final ModConfigSpec.IntValue MIN_WAR_MINUTES;

    public static final ModConfigSpec.BooleanValue PVP_SOFT_CAP;
    public static final ModConfigSpec.DoubleValue PVP_CAP;
    public static final ModConfigSpec.DoubleValue PVP_OVER_CAP_FACTOR;

    public static final ModConfigSpec.BooleanValue VOICE_VIBRATIONS;
    public static final ModConfigSpec.IntValue VOICE_QUIETEST;
    public static final ModConfigSpec.IntValue VOICE_LOUDEST;
    public static final ModConfigSpec.IntValue VOICE_RANGE;
    public static final ModConfigSpec.BooleanValue WAYPOINTS;
    public static final ModConfigSpec.BooleanValue MISSILES;
    public static final ModConfigSpec.IntValue MISSILES_AT_ONCE;
    public static final ModConfigSpec.IntValue BEACON_SHIPS;
    public static final ModConfigSpec.IntValue BEACON_IDLE_SECONDS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.push("census");
        MEMBER_POWER = b.comment("Power = claimed chunks + this much per member.")
                .defineInRange("memberPower", 40, 0, 10_000);
        HEGEMON_LEAD = b.comment("A division is the Hegemon when its power is at least this many times the runner-up's.")
                .defineInRange("hegemonLead", 1.5, 1.0, 100.0);
        HEGEMON_MIN_POWER = b.comment("...and at least this much power (so two newcomers never trigger it).")
                .defineInRange("hegemonMinPower", 150, 0, 1_000_000);
        b.pop();

        b.push("sieges");
        WARNING_MINUTES = b.comment("Notice the defenders get before a siege starts.")
                .defineInRange("warningMinutes", 720, 0, 100_000);
        WARNING_MINUTES_BY_HEGEMON = b.comment("Notice when the Hegemon is the attacker.")
                .defineInRange("warningMinutesByHegemon", 1440, 0, 100_000);
        WARNING_MINUTES_VS_HEGEMON = b.comment("Notice when the Hegemon is the target.")
                .defineInRange("warningMinutesVsHegemon", 360, 0, 100_000);
        DEFENDER_WAIT_MINUTES = b.comment("A siege only starts while a defender is online. After this long with nobody on, it lapses and the standard drops back.")
                .defineInRange("defenderWaitMinutes", 1440, 0, 100_000);
        SIEGE_MINUTES = b.comment("How long the fighting lasts.")
                .defineInRange("siegeMinutes", 60, 1, 10_000);
        SIEGE_MINUTES_VS_HEGEMON = b.defineInRange("siegeMinutesVsHegemon", 90, 1, 10_000);
        ZONE_RADIUS = b.comment("Defender claims within this many chunks of the standard are open to the attackers.")
                .defineInRange("zoneRadius", 4, 0, 32);
        ZONE_RADIUS_BY_HEGEMON = b.defineInRange("zoneRadiusByHegemon", 3, 0, 32);
        ZONE_RADIUS_VS_HEGEMON = b.defineInRange("zoneRadiusVsHegemon", 6, 0, 32);
        COALITION_RADIUS_BONUS = b.comment("Extra radius per division that joins the siege, up to 3 joiners.")
                .defineInRange("coalitionRadiusBonus", 1, 0, 8);
        STANDARD_REACH = b.comment("The standard must stand in wilderness within this many chunks of the target's claims.")
                .defineInRange("standardReach", 2, 1, 8);
        IMMUNITY_MINUTES = b.comment("After a siege ends the defenders cannot be sieged again for this long.")
                .defineInRange("immunityMinutes", 4320, 0, 100_000);
        IMMUNITY_MINUTES_HEGEMON = b.defineInRange("immunityMinutesHegemon", 1440, 0, 100_000);
        ATTACKER_COOLDOWN_MINUTES = b.comment("After a siege ends the attackers must wait this long to declare another.")
                .defineInRange("attackerCooldownMinutes", 2880, 0, 100_000);
        UNDERDOG_RATIO = b.comment("A division cannot siege one with less than this fraction of its power, unless provoked.")
                .defineInRange("underdogRatio", 0.34, 0.0, 1.0);
        PROVOCATION_DAYS = b.comment("Being sieged by a small division lets you answer it for this many days.")
                .defineInRange("provocationDays", 7, 0, 365);
        SIEGE_EXPLOSIONS = b.comment("Explosions (cannons, TNT) can break blocks in an active siege zone.")
                .define("siegeExplosions", true);
        SIEGE_PVP = b.comment("Claims stop protecting players from players inside an active siege zone, for fights",
                        "that involve the attacking side. Everywhere else the Open Parties and Claims setting applies.")
                .define("siegePvp", true);
        b.pop();

        b.push("treaties");
        TREATY_DAYS = b.comment("How long a non-aggression treaty lasts.")
                .defineInRange("treatyDays", 14, 1, 365);
        TREATY_NOTICE_MINUTES = b.comment("Breaking a treaty early takes this much public notice.")
                .defineInRange("treatyNoticeMinutes", 1440, 0, 100_000);
        b.pop();

        b.push("bounties");
        BOUNTIES = b.define("enabled", true);
        b.pop();

        b.push("handbook");
        GIVE_HANDBOOK = b.comment("Also put the book in every player's bag on their first join (needs Patchouli).",
                        "Off by default: the Field Notes key opens it, and pages unlock as notes turn up.")
                .define("giveOnJoin", false);
        b.pop();

        b.push("guide");
        CHOOSER_ON_JOIN = b.comment("Open the path chooser by itself about a minute after a player's first join.",
                        "Off by default: nothing is pinned and nobody is asked. /paths opens it for whoever wants ideas.")
                .define("chooserOnFirstJoin", false);
        PIN_FIRST_STEPS = b.comment("Pin the first steps (wood, a bed) for players who haven't picked a path.")
                .define("pinFirstSteps", false);
        b.pop();

        b.push("notes");
        NOTES = b.comment("Field Notes: short tips shown once each, at the moment they matter. Players can still turn",
                        "them off for themselves with /accords notes off.")
                .define("enabled", true);
        NOTE_GAP_SECONDS = b.comment("At least this long between two ordinary notes. Important ones (a new dimension, a boss)",
                        "only wait for the previous card to fade.")
                .defineInRange("gapSeconds", 180, 0, 3600);
        PLACE_GAP_SECONDS = b.comment("Place guides (what you can do in this biome) wait at least this long after any other card.",
                        "Structures don't wait as long. A place that is skipped gets its card on the next visit.")
                .defineInRange("placeGapSeconds", 150, 0, 3600);
        b.pop();

        b.push("stance");
        PEACEFUL_BY_DEFAULT = b.comment("Every division starts peaceful: it can't be besieged and can't besiege. Divisions that want",
                        "war open themselves to it (/accords stance war). false = everyone starts open to war, and",
                        "divisions can declare themselves peaceful instead.")
                .define("peacefulByDefault", true);
        WAR_NOTICE_MINUTES = b.comment("Public notice before a division's opening to war takes effect.")
                .defineInRange("warNoticeMinutes", 1440, 0, 100_000);
        MIN_WAR_MINUTES = b.comment("A division that opened to war must stay open at least this long before going back to peace.")
                .defineInRange("minWarMinutes", 4320, 0, 100_000);
        b.pop();

        b.push("pvp");
        PVP_SOFT_CAP = b.comment("Soften big player-on-player hits so boss weapons cannot one-shot people.")
                .define("softCap", true);
        PVP_CAP = b.comment("Damage up to this much per hit is untouched (10 = five hearts).")
                .defineInRange("cap", 10.0, 1.0, 1000.0);
        PVP_OVER_CAP_FACTOR = b.comment("Damage above the cap is multiplied by this.")
                .defineInRange("overCapFactor", 0.5, 0.0, 1.0);
        b.pop();

        b.push("voice");
        VOICE_VIBRATIONS = b.comment("Talking in voice chat makes a vibration, so sculk sensors and wardens react to it, also when sneaking.",
                        "The louder the voice, the further it is heard.")
                .define("vibrations", true);
        VOICE_QUIETEST = b.comment("How loud a voice has to be before anything hears it, in decibels: 0 is the loudest a microphone can send, normal",
                        "talking is about -30 to -20, breathing and background noise are below -40. Higher (closer to 0) = less sensitive.")
                .defineInRange("quietest", -36, -90, 0);
        VOICE_LOUDEST = b.comment("From this loudness on, a voice is heard at the full range (shouting).")
                .defineInRange("loudest", -14, -90, 0);
        VOICE_RANGE = b.comment("How many blocks away the loudest voice is heard. The quietest one that counts is heard at a quarter of that.")
                .defineInRange("range", 16, 1, 16);
        b.pop();

        b.push("waypoints");
        WAYPOINTS = b.comment("Keep each player's Xaero's Minimap waypoints on the server too, so they are the same on every PC they play from.")
                .define("sync", true);
        b.pop();

        b.push("flight");
        MISSILES = b.comment("The launch console works.").define("missiles", true);
        MISSILES_AT_ONCE = b.comment("Missiles in the air at the same time, on the whole server.")
                .defineInRange("missilesAtOnce", 4, 1, 64);
        BEACON_SHIPS = b.comment("Ships with a flight beacon that are kept loaded at the same time. Each one costs about as much as a slow player.")
                .defineInRange("beaconShips", 6, 0, 64);
        BEACON_IDLE_SECONDS = b.comment("A beacon ship that has not moved for this long goes to sleep until a player comes near.")
                .defineInRange("beaconIdleSeconds", 120, 10, 86_400);
        b.pop();

        SPEC = b.build();
    }

    private AccordsConfig() {
    }

    public static long minutes(ModConfigSpec.IntValue v) {
        return v.get() * 60_000L;
    }
}
