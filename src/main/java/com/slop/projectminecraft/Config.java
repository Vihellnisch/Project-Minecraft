package com.slop.projectminecraft;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    private Config() {}

    // ---------------- COMMON (gameplay, server side) ----------------
    private static final ModConfigSpec.Builder C = new ModConfigSpec.Builder();

    public static final ModConfigSpec.DoubleValue COOLDOWN = C
            .comment("Multiplier for the cooldowns of the E.G.O weapons.")
            .defineInRange("cooldownMultiplier", 1.0, 0.0, 10.0);
    static { C.push("gloves"); }
    public static final ModConfigSpec.DoubleValue GLOVE_DAMAGE = C
            .comment("Multiplier for the Black Silence gloves' damage: every workshop weapon and Furioso (raise it for modpacks with tougher mobs).")
            .defineInRange("damage", 1.0, 0.0, 100.0);
    public static final ModConfigSpec.IntValue RANDOM_SWAP_HITS = C
            .comment("Random mode: how many hits before the gloves switch to another weapon (1 = a new weapon after every hit).")
            .defineInRange("randomSwapHits", 3, 1, 50);
    public static final ModConfigSpec.IntValue FURIOSO_SWITCH_GRACE = C
            .comment("Furioso needs all twelve weapons on one enemy. Hitting a different enemy only makes it the new Furioso target",
                    "(and starts the count again) once your current target hasn't been hit for this many seconds. 0 = at once.")
            .defineInRange("furiosoSwitchGrace", 0, 0, 120);
    public static final ModConfigSpec.BooleanValue FURIOSO_KEEP_PROGRESS = C
            .comment("If true, the weapons you've used count no matter which enemies they hit: switching enemies (or the one you were",
                    "hitting dying) never resets the count, and Furioso goes on whoever you hit last.")
            .define("furiosoKeepProgress", false);
    static { C.pop(); }
    static { C.push("claw"); }
    public static final ModConfigSpec.DoubleValue CLAW_HEALTH = C
            .comment("The Claw's health.")
            .defineInRange("health", 400.0, 50.0, 4000.0);
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> WARP_DIMENSIONS = C
            .comment("Dimensions Serum W drags its target through (3 are picked, never the one you're in if there are enough).",
                    "Any mod's dimension id works; ids that don't exist on the server are skipped.")
            .defineListAllowEmpty("warpDimensions", java.util.List.of("minecraft:overworld", "minecraft:the_nether", "minecraft:the_end"),
                    () -> "minecraft:overworld", o -> o instanceof String s && net.minecraft.resources.ResourceLocation.tryParse(s) != null);
    public static final ModConfigSpec.DoubleValue WARP_DAMAGE = C
            .comment("Serum W's dimension slash: total damage as a fraction of the victim's max health (armour ignored).")
            .defineInRange("warpDamage", 0.35, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue WARP_STILL_DAMAGE = C
            .comment("Keep perfectly still: the share of Serum W's dimension slash a player takes if they don't move, jump or crouch",
                    "while they're dragged through (1 = no difference).")
            .defineInRange("warpStillDamage", 0.5, 0.0, 1.0);
    public static final ModConfigSpec.IntValue TRI_USES = C
            .comment("How many times a fight the Tri-serum Cocktail can be used. The first comes below a quarter of his health",
                    "(the rebuilt Claw: below 35%), each one after it at under half the health of the one before.")
            .defineInRange("triUses", 2, 0, 10);
    public static final ModConfigSpec.DoubleValue TRI_HEAL = C
            .comment("Health the Claw gets back for each Tri-serum dash that lands.")
            .defineInRange("triHeal", 6.0, 0.0, 1000.0);
    static { C.pop(); }
    static { C.push("vergilius"); }
    public static final ModConfigSpec.DoubleValue VERGILIUS_HEALTH = C
            .comment("Vergilius's health.")
            .defineInRange("health", 600.0, 50.0, 6000.0);
    public static final ModConfigSpec.DoubleValue VERGILIUS_DAMAGE = C
            .comment("Multiplier for the damage Vergilius deals as a boss (his companion damage is a share of it).")
            .defineInRange("damage", 1.0, 0.0, 10.0);
    public static final ModConfigSpec.DoubleValue REBUILT_CLAW_HEALTH = C
            .comment("The rebuilt Claw (the rematch beside Vergilius): his health as a multiple of the Claw's.")
            .defineInRange("rebuiltClawHealth", 1.6, 0.5, 10.0);
    public static final ModConfigSpec.DoubleValue REBUILT_AGGRO = C
            .comment("The rematch: how often the rebuilt Claw goes after Vergilius instead of you (0 to 1). If Vergilius falls, the fight is lost.")
            .defineInRange("rebuiltClawAggro", 0.75, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue ALLY_DAMAGE = C
            .comment("Multiplier for Vergilius's damage beside you in the rematch. On top of it, his health and damage there grow with",
                    "the rebuilt Claw's health when that's raised above the default (by this config or by other mods).")
            .defineInRange("allyDamage", 1.0, 0.0, 10.0);
    public static final ModConfigSpec.IntValue TRAIL_DISTANCE = C
            .comment("How far from where the hitlist is first opened the trail starts (blocks).")
            .defineInRange("trailDistance", 600, 64, 5000);
    static { C.pop(); }
    static { C.push("abnormalities"); }
    public static final ModConfigSpec.IntValue PE_CAPACITY = C
            .comment("How much Enkephalin (PE) the world's tanks hold (one amount for the whole world).")
            .defineInRange("enkephalinCapacity", 2000, 100, 1000000);
    public static final ModConfigSpec.IntValue REFORM_DAYS = C
            .comment("In-game days before a suppressed abnormality's egg reforms and it stands in its unit again.")
            .defineInRange("reformDays", 3, 0, 100);
    public static final ModConfigSpec.IntValue WORK_PE = C
            .comment("Enkephalin (PE) each well-done box of a work puts in the tanks (a work has 15 boxes).")
            .defineInRange("workPe", 2, 0, 1000);
    public static final ModConfigSpec.DoubleValue WORK_XP = C
            .comment("Experience a work gives (1 per well-done box, +8 for a Good result, +3 for Normal), as a multiple of that (0 = none).")
            .defineInRange("workXp", 1.0, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue UPGRADE_COST = C
            .comment("The facility upgrades bought at the ruins' PC: their PE costs, as a multiple of the defaults.")
            .defineInRange("upgradeCostScale", 1.0, 0.0, 100.0);
    public static final ModConfigSpec.IntValue TAP_COST = C
            .comment("PE a bottle of Enkephalin costs at the tap (the Refinery's second level takes a quarter off).")
            .defineInRange("tapCost", 40, 0, 100000);
    public static final ModConfigSpec.IntValue INTOX_NAUSEA = C
            .comment("Bottled Enkephalin: each drink adds a stack of Intoxication. Stacks at which nausea sets in.")
            .defineInRange("intoxicationNausea", 3, 1, 50);
    public static final ModConfigSpec.IntValue INTOX_SLOW = C
            .comment("Stacks at which you're slowed and weakened.")
            .defineInRange("intoxicationSlow", 4, 1, 50);
    public static final ModConfigSpec.IntValue INTOX_HEAVY = C
            .comment("Stacks at which it gets bad (heavier slowness, mining fatigue, blackouts).")
            .defineInRange("intoxicationHeavy", 6, 1, 50);
    public static final ModConfigSpec.IntValue INTOX_OVERDOSE = C
            .comment("Stacks that kill you (an overdose).")
            .defineInRange("intoxicationOverdose", 8, 2, 50);
    public static final ModConfigSpec.IntValue INTOX_DECAY = C
            .comment("Seconds for one stack of Intoxication to wear off.")
            .defineInRange("intoxicationDecaySeconds", 120, 5, 3600);
    public static final ModConfigSpec.IntValue GIFT_SLOTS = C
            .comment("How many abnormality gifts (the Darkflame Pipe, the Pendant of Nostalgia, the Torn Bandolier...) a player can wear at once. Only one gift on each part of the body (mouth, neck, chest...).")
            .defineInRange("giftSlots", 2, 0, 4);
    public static final ModConfigSpec.IntValue EXTRACTION_SECONDS = C
            .comment("Seconds the Extraction machine runs once its PE is pumped in, before the E.G.O can be taken out.")
            .defineInRange("extractionSeconds", 20, 1, 600);
    public static final ModConfigSpec.DoubleValue SHOT_DAMAGE = C
            .comment("Damage of Der Freischütz's shot across the ruin when his Qliphoth counter reaches 0.")
            .defineInRange("meltdownShotDamage", 12.0, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue REQUEST_DAMAGE = C
            .comment("Damage of the bullet Der Freischütz fires for a Request (everything on its line, the one who asked excepted).")
            .defineInRange("requestDamage", 16.0, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue DREAM_DASH_DAMAGE = C
            .comment("The Dreaming Current's breach: damage of his charge down a lane (once to each thing in his way).")
            .defineInRange("dreamDashDamage", 24.0, 0.0, 1000.0);
    public static final ModConfigSpec.IntValue DREAM_BREACH_SECONDS = C
            .comment("The Dreaming Current's breach: seconds before he swims back to his unit by himself if nobody suppresses him. 0: never (the Rainbow Sea keeps spreading until he's suppressed).")
            .defineInRange("dreamBreachSeconds", 0, 0, 36000);
    public static final ModConfigSpec.DoubleValue DREAM_HEALTH = C
            .comment("The Dreaming Current's health while breached (a WAW: tough).")
            .defineInRange("dreamHealth", 600.0, 1.0, 100000.0);
    public static final ModConfigSpec.DoubleValue DREAM_HIT_CAP = C
            .comment("The most damage one hit can do to The Dreaming Current (after his resistances and the Delay's double), so no single blow or ability deletes him.")
            .defineInRange("dreamHitCap", 30.0, 1.0, 100000.0);
    public static final ModConfigSpec.IntValue DREAM_SUPPRESS_PE = C
            .comment("Enkephalin (PE) paid into the tanks for suppressing The Dreaming Current (a WAW: twice Der Freischütz's 200).")
            .defineInRange("dreamSuppressPe", 400, 0, 1000000);
    public static final ModConfigSpec.DoubleValue SCORCHED_BLAST_DAMAGE = C
            .comment("Scorched Girl's breach: damage of her explosion (Red) to everything in its reach, other loose abnormalities included.")
            .defineInRange("scorchedBlastDamage", 24.0, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue SCORCHED_BLAST_RADIUS = C
            .comment("Scorched Girl's breach: how far her explosion reaches (blocks). She stops and ignites about 6 blocks from the one she marked.")
            .defineInRange("scorchedBlastRadius", 6.0, 1.0, 32.0);
    public static final ModConfigSpec.DoubleValue SCORCHED_HEALTH = C
            .comment("Scorched Girl's health while breached (a TETH: frail; magic and armour-piercing hurt her double, plain blows half).")
            .defineInRange("scorchedHealth", 60.0, 1.0, 100000.0);
    public static final ModConfigSpec.IntValue SCORCHED_SUPPRESS_PE = C
            .comment("Enkephalin (PE) paid into the tanks for suppressing Scorched Girl before she explodes (a TETH: half Der Freischütz's 200).")
            .defineInRange("scorchedSuppressPe", 100, 0, 1000000);
    public static final ModConfigSpec.DoubleValue MOUNTAIN_HEALTH = C
            .comment("The Mountain of Smiling Bodies' health while breached at one ball; two balls have twice this, three four times (at most 1024, Minecraft's limit). Hurt under the level below's, it loses a ball.")
            .defineInRange("mountainHealth", 300.0, 1.0, 100000.0);
    public static final ModConfigSpec.DoubleValue MOUNTAIN_HIT_CAP = C
            .comment("The most damage one hit can do to the Mountain of Smiling Bodies (after its resistances).")
            .defineInRange("mountainHitCap", 40.0, 1.0, 100000.0);
    public static final ModConfigSpec.DoubleValue MOUNTAIN_BITE = C
            .comment("The Mountain's bite at one ball (Red), in front of it. What it kills, it eats.")
            .defineInRange("mountainBite", 8.0, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue MOUNTAIN_ROAR = C
            .comment("The Mountain's roar at two balls (Black): everyone it can see within 14 blocks.")
            .defineInRange("mountainRoar", 10.0, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue MOUNTAIN_SLAM = C
            .comment("The Mountain's slams at three balls (Black): the front slam ahead of it, the tail slam behind it. What they kill, it eats.")
            .defineInRange("mountainSlam", 10.0, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue MOUNTAIN_VOMIT = C
            .comment("The Mountain's acid vomit at three balls (Black, 30% of its attacks): the whole of it to someone standing in it, in a narrow line ahead; it slows and poisons.")
            .defineInRange("mountainVomit", 30.0, 0.0, 1000.0);
    public static final ModConfigSpec.IntValue MOUNTAIN_SUPPRESS_PE = C
            .comment("Enkephalin (PE) paid into the tanks for suppressing the Mountain of Smiling Bodies (an ALEPH).")
            .defineInRange("mountainSuppressPe", 600, 0, 1000000);
    static { C.pop(); }

    static { C.push("suppression"); }
    public static final ModConfigSpec.DoubleValue FIGHT_STAGGER = C
            .comment("Suppressing Der Freischütz: damage that fills his stagger bar (a full bar costs him one of his 7 segments).")
            .defineInRange("staggerDamage", 60.0, 1.0, 10000.0);
    public static final ModConfigSpec.IntValue FIGHT_WINDOW = C
            .comment("Seconds he lowers the rifle after each bullet: find him (after each stagger he is somewhere else in the ruin) and hit him.")
            .defineInRange("searchSeconds", 10, 1, 60);
    public static final ModConfigSpec.DoubleValue FIGHT_DAMAGE = C
            .comment("Damage of his bullets in the fight (the Inevitable and Silent ones do part of it).")
            .defineInRange("bulletDamage", 8.0, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue FIGHT_SEVENTH = C
            .comment("Damage of his Seventh Bullet, which comes down on one of the fighters.")
            .defineInRange("seventhBulletDamage", 6.0, 0.0, 1000.0);
    public static final ModConfigSpec.IntValue FIGHT_BURN = C
            .comment("Seconds his bullets' Dark Flame burns (bullet n burns n a second).")
            .defineInRange("burnSeconds", 2, 0, 60);
    public static final ModConfigSpec.IntValue FIGHT_SEVENTH_BURN = C
            .comment("Seconds his Seventh Bullet's Dark Flame 7 burns. With the defaults it takes most of a full-health player's life, but not all.")
            .defineInRange("seventhBurnSeconds", 1, 0, 60);
    public static final ModConfigSpec.IntValue FIGHT_PE = C
            .comment("Enkephalin (PE) paid into the tanks when he's beaten.")
            .defineInRange("rewardPe", 200, 0, 1000000);
    static { C.pop(); }

    static { C.push("magic_bullet"); }
    public static final ModConfigSpec.DoubleValue DF_DAMAGE = C
            .comment("Dark Flame burn: damage each second for every level (Dark Flame 5 burns 5x this a second).")
            .defineInRange("darkFlameDamagePerLevel", 1.0, 0.0, 100.0);
    public static final ModConfigSpec.IntValue DF_SECONDS = C
            .comment("How long the rifle's Dark Flame burns (seconds).")
            .defineInRange("darkFlameSeconds", 4, 1, 120);
    public static final ModConfigSpec.DoubleValue RIFLE_MELEE = C
            .comment("Damage of the butt-stroke (left-click).")
            .defineInRange("meleeDamage", 7.0, 0.0, 1000.0);
    public static final ModConfigSpec.IntValue RIFLE_MELEE_CAP = C
            .comment("The highest Dark Flame level butt-strokes stack up to.")
            .defineInRange("meleeBurnCap", 3, 1, 7);
    public static final ModConfigSpec.DoubleValue RIFLE_SHOT = C
            .comment("Damage of the plain shot (right-click let go before the charge).")
            .defineInRange("shotDamage", 7.0, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue RIFLE_BULLET = C
            .comment("Damage of a charged Magic Bullet: this, plus bulletDamagePerLevel for each bullet number.")
            .defineInRange("bulletDamage", 8.0, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue RIFLE_BULLET_STEP = C
            .comment("Extra damage for each bullet number (bullet 5 does bulletDamage + 5x this).")
            .defineInRange("bulletDamagePerLevel", 1.0, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue RIFLE_SEVENTH = C
            .comment("Damage of the seventh bullet when it turns back on you.")
            .defineInRange("seventhDamage", 10.0, 0.0, 1000.0);
    public static final ModConfigSpec.IntValue RIFLE_SEVENTH_BURN = C
            .comment("Seconds the seventh bullet's Dark Flame 7 burns you.")
            .defineInRange("seventhBurnSeconds", 1, 0, 60);
    public static final ModConfigSpec.DoubleValue RIFLE_DRESSED = C
            .comment("Extra damage for every shot while wearing his suit or his pipe.")
            .defineInRange("dressedBonus", 3.0, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue RIFLE_REQUEST = C
            .comment("Extra damage to your Requested Target.")
            .defineInRange("requestBonus", 4.0, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue EGO_BULLET = C
            .comment("Resonance: damage of each strike of an E.G.O bullet: this, plus egoDamagePerLevel for each bullet number.")
            .defineInRange("egoDamage", 12.0, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue EGO_BULLET_STEP = C
            .comment("Resonance: extra damage for each bullet number.")
            .defineInRange("egoDamagePerLevel", 2.0, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue EGO_SEVENTH = C
            .comment("Resonance: damage of each of the E.G.O seventh's seven strikes.")
            .defineInRange("egoSeventhDamage", 26.0, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue EGO_RETURN = C
            .comment("Resonance: damage when the E.G.O seventh comes back to you.")
            .defineInRange("egoReturnDamage", 4.0, 0.0, 1000.0);
    public static final ModConfigSpec.IntValue EGO_RETURN_SECONDS = C
            .comment("Resonance: how long the E.G.O seventh's Dark Flame 7 burns you (seconds).")
            .defineInRange("egoReturnBurnSeconds", 2, 0, 60);
    public static final ModConfigSpec.IntValue RIFLE_CHARGE = C
            .comment("Ticks to hold right-click to charge a Magic Bullet (20 ticks = 1 second).")
            .defineInRange("chargeTicks", 16, 5, 200);
    public static final ModConfigSpec.IntValue RIFLE_SHOT_CD = C
            .comment("Cooldown after a plain shot (ticks).")
            .defineInRange("shotCooldown", 8, 0, 1200);
    public static final ModConfigSpec.IntValue RIFLE_BULLET_CD = C
            .comment("Cooldown after a charged bullet (ticks).")
            .defineInRange("bulletCooldown", 12, 0, 1200);
    public static final ModConfigSpec.IntValue RIFLE_SEVENTH_CD = C
            .comment("Cooldown after the seventh bullet (ticks).")
            .defineInRange("seventhCooldown", 40, 0, 1200);
    public static final ModConfigSpec.IntValue EGO_CD = C
            .comment("Resonance: cooldown after an E.G.O bullet (ticks; the seventh waits out its cinematic).")
            .defineInRange("egoCooldown", 16, 0, 1200);
    static { C.pop(); }

    static { C.push("fell_bullet"); }
    public static final ModConfigSpec.DoubleValue FELL_DAMAGE = C
            .comment("Der Fluchschütze: multiplier on all his shots' damage.")
            .defineInRange("fellDamageScale", 1.0, 0.0, 10.0);
    public static final ModConfigSpec.DoubleValue FELL_CLASH = C
            .comment("Damage you must deal him while he aims a heavy shot to win the clash (paralyse him, or cost him a Targeting Setting).")
            .defineInRange("fellClash", 25.0, 1.0, 1000.0);
    public static final ModConfigSpec.DoubleValue FELL_READJUST = C
            .comment("Target Readjustment Fire: the share of its target's max health it takes if it lands unbroken (0.8 = 80%).")
            .defineInRange("fellReadjust", 0.8, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue FELL_SHIELD = C
            .comment("The shield he raises in his second phase (and again after each stagger).")
            .defineInRange("fellShield", 300.0, 0.0, 10000.0);
    public static final ModConfigSpec.DoubleValue SILT_HEALTH = C
            .comment("The Dream-Devouring Siltcurrent's health (at most 1024, Minecraft's limit).")
            .defineInRange("siltHealth", 800.0, 1.0, 1024.0);
    public static final ModConfigSpec.DoubleValue SILT_DAMAGE = C
            .comment("A multiplier on the damage of all the Siltcurrent's blows.")
            .defineInRange("siltDamage", 1.0, 0.0, 100.0);
    public static final ModConfigSpec.IntValue SILT_RESPAWN_DAYS = C
            .comment("In-game days before the Siltcurrent hatches from its egg again after it's beaten.")
            .defineInRange("siltRespawnDays", 3, 0, 100);
    public static final ModConfigSpec.DoubleValue TOAD_HEALTH = C
            .comment("The Blubbering Toad's health (its body; each eye has 90 of its own).")
            .defineInRange("toadHealth", 500.0, 1.0, 1024.0);
    public static final ModConfigSpec.DoubleValue TOAD_DAMAGE = C
            .comment("A multiplier on the damage of all the Blubbering Toad's blows.")
            .defineInRange("toadDamage", 1.0, 0.0, 100.0);
    public static final ModConfigSpec.IntValue TOAD_RESPAWN_DAYS = C
            .comment("In-game days before the Blubbering Toad hatches from its egg again after it's beaten.")
            .defineInRange("toadRespawnDays", 3, 0, 100);
    public static final ModConfigSpec.IntValue FELL_RESPAWN_DAYS = C
            .comment("In-game days before he stands on his mound again after he's beaten.")
            .defineInRange("fellRespawnDays", 3, 0, 100);
    public static final ModConfigSpec.DoubleValue FELL_RIFLE_DAMAGE = C
            .comment("The Fell Bullet rifle (his E.G.O): a shot's damage up close (it falls to about half at 40 blocks; Torn Memory adds to it).")
            .defineInRange("fellRifleDamage", 9.0, 0.0, 1000.0);
    public static final ModConfigSpec.BooleanValue FELL_RIFLE_ALLIES = C
            .comment("The Fell Bullet rifle: at 7 Torn Memory, its Fell Bullet aims at your own pets and allies first, and killing one gives the Fell Bullet buff (canon, and dark). False: allies are never its target.")
            .define("fellRifleAllies", true);
    static { C.pop(); }
    static { C.push("identities"); }
    public static final ModConfigSpec.DoubleValue STORM_CHANCE = C
            .comment("Once a player has met Limbus (the bus came for Vergilius), thunderstorms come this many times as often until they've",
                    "faced the Wild Hunt (1 = vanilla).")
            .defineInRange("stormChance", 2.0, 1.0, 20.0);
    public static final ModConfigSpec.DoubleValue HEATHCLIFF_HEALTH = C
            .comment("Heathcliff's health, by the broken-down bus (the hunt's ghosts can kill him; if he falls, the hunt rides off).")
            .defineInRange("heathcliffHealth", 110.0, 10.0, 1000.0);
    public static final ModConfigSpec.DoubleValue HUNTER_HEALTH = C
            .comment("The Wild Hunt's ghosts: their health as a multiple of the mob they were.")
            .defineInRange("hunterHealth", 1.0, 0.1, 10.0);
    public static final ModConfigSpec.DoubleValue WILD_HUNT_HEALTH = C
            .comment("Wild Hunt Heathcliff's health (the hunt's master, who comes once its ghosts are beaten).")
            .defineInRange("wildHuntHealth", 320.0, 20.0, 5000.0);
    public static final ModConfigSpec.DoubleValue WILD_HUNT_DAMAGE = C
            .comment("Wild Hunt Heathcliff's damage, as a multiple (his Coffin and Dullahan add to it).")
            .defineInRange("wildHuntDamage", 1.0, 0.1, 10.0);
    static { C.pop(); }

    static { C.push("identities"); }
    public static final ModConfigSpec.DoubleValue ID_DAMAGE = C
            .comment("The Wild Hunt Identity's skills: their damage, as a multiple.")
            .defineInRange("idDamage", 1.0, 0.1, 10.0);
    public static final ModConfigSpec.IntValue ID_PROCESSION_CD = C.comment("Memorial Procession's cooldown after you get off Dullahan (seconds).").defineInRange("processionCooldown", 30, 0, 600);
    public static final ModConfigSpec.IntValue ID_REQUIEM_CD = C.comment("Requiem's cooldown (seconds).").defineInRange("requiemCooldown", 8, 0, 600);
    public static final ModConfigSpec.IntValue ID_LAMENT_CD = C.comment("Lament, Mourn, and Despair's cooldown (seconds).").defineInRange("lamentCooldown", 30, 0, 600);
    public static final ModConfigSpec.IntValue THREAD_RUN_COST = C.comment("A Thread run at Faust's Mirror terminal: its cost in PE (Enkephalin).").defineInRange("threadRunCost", 150, 0, 100000);
    public static final ModConfigSpec.IntValue THREAD_RUN_REWARD = C.comment("Threads for surviving a Thread run.").defineInRange("threadRunReward", 2, 1, 64);
    public static final ModConfigSpec.IntValue UPTIE_2 = C.comment("Threads to uptie an Identity to tier 2 (Call of the Erlking).").defineInRange("uptie2", 3, 0, 64);
    public static final ModConfigSpec.IntValue UPTIE_3 = C.comment("Threads to uptie an Identity to tier 3 (Lament, Mourn, and Despair).").defineInRange("uptie3", 5, 0, 64);
    static { C.pop(); }
    static { C.push("middle"); }
    public static final ModConfigSpec.BooleanValue SIBLING_SPAWNS = C.comment("Little Brothers of the Middle turn up now and then (at night, round villages; more with a grudge).").define("siblingSpawns", true);
    public static final ModConfigSpec.DoubleValue SIBLING_CHANCE = C.comment("The chance, every 10 seconds per player, of a group of Little Brothers (at grudge 0; more with a grudge).").defineInRange("siblingChance", 0.08, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue SIBLING_DAMAGE = C.comment("Little Brothers' punches, as a multiple.").defineInRange("siblingDamage", 1.0, 0.1, 10.0);
    public static final ModConfigSpec.DoubleValue SIBLING_GUARD_CHANCE = C.comment("The chance a Little Brother puts his guard up when hit (hit him through it and he counters).").defineInRange("siblingGuardChance", 0.25, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue DROP_INK = C.comment("A Little Brother's chance to drop Enhancement Ink.").defineInRange("dropInk", 0.2, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue DROP_COUPON = C.comment("A Little Brother's chance to drop a Hair Salon Coupon (picking one up angers the Middle).").defineInRange("dropCoupon", 0.08, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue DROP_BOOK = C.comment("A Little Brother's chance to drop a Book of Vengeance.").defineInRange("dropBook", 0.04, 0.0, 1.0);
    public static final ModConfigSpec.IntValue GRUDGE_KILL = C.comment("The Middle's grudge for each Little Brother you kill (it runs 0 to 5).").defineInRange("grudgeKill", 1, 0, 5);
    public static final ModConfigSpec.IntValue GRUDGE_COUPON = C.comment("The Middle's grudge for picking up a hair coupon.").defineInRange("grudgeCoupon", 2, 0, 5);
    public static final ModConfigSpec.DoubleValue RICARDO_DAMAGE = C.comment("Ricardo's punches and kicks, as a multiple.").defineInRange("ricardoDamage", 1.0, 0.1, 10.0);
    public static final ModConfigSpec.BooleanValue RICARDO_ARRIVES = C.comment("Ricardo comes for you when the grudge gets high enough.").define("ricardoArrives", true);
    static { C.pop(); }
    static { C.push("thumb"); }
    public static final ModConfigSpec.BooleanValue THUMB_SPAWNS = C.comment("Soldati of the Thumb turn up now and then (at night, round villages; more with Infractions).").define("thumbSpawns", true);
    public static final ModConfigSpec.DoubleValue THUMB_CHANCE = C.comment("The chance, every 10 seconds per player, of a squad of Soldati (at 0 Infractions; more with them).").defineInRange("thumbChance", 0.06, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue SOLDATO_DAMAGE = C.comment("Soldati's stabs and lunges, as a multiple.").defineInRange("soldatoDamage", 1.0, 0.1, 10.0);
    public static final ModConfigSpec.IntValue INFRACTION_HIT = C.comment("Infractions for striking a Soldato who wasn't after you (they run 0 to 5; Lei Heng comes at 5).").defineInRange("infractionHit", 1, 0, 5);
    public static final ModConfigSpec.IntValue INFRACTION_KILL = C.comment("Infractions for killing a Soldato.").defineInRange("infractionPerKill", 1, 0, 5);
    public static final ModConfigSpec.DoubleValue LEI_HENG_DAMAGE = C.comment("Lei Heng's cuts and blasts, as a multiple.").defineInRange("leiHengDamage", 1.0, 0.1, 10.0);
    public static final ModConfigSpec.BooleanValue LEI_HENG_ARRIVES = C.comment("Lei Heng comes for you at 5 Infractions.").define("leiHengArrives", true);
    public static final ModConfigSpec.IntValue SOLDATO_CHASE = C.comment("Seconds a Soldato keeps after you with no blow landed either way before he lets you go (sooner if you're far off or out of sight).").defineInRange("soldatoChase", 20, 5, 600);
    public static final ModConfigSpec.DoubleValue BRAWL_CHANCE = C.comment("The chance, every 10 seconds while you're in a village, that the Middle and the Thumb come to blows there.").defineInRange("brawlChance", 0.01, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue DROP_BADGE = C.comment("A Soldato's chance to drop his rank badge.").defineInRange("dropBadge", 0.05, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue DROP_RIFLE = C.comment("A Soldato's chance to drop his rifle.").defineInRange("dropRifle", 0.06, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue DROP_SUIT = C.comment("A Soldato's chance to drop a piece of his suit (fedora, coat, trousers or shoes).").defineInRange("dropSuit", 0.05, 0.0, 1.0);
    static { C.pop(); }
    static { C.push("index"); }
    /** What a Prescript may ask for. */
    public enum Cruelty { HARMLESS, NO_PETS_OR_ITEMS, ANYTHING }
    public static final ModConfigSpec.EnumValue<Cruelty> PRESCRIPT_CRUELTY = C.comment("What the Index's Prescripts may ask of you. ANYTHING: your own pets, bed, house and best things too (the mod never harms them itself, it only gives the order).",
            "NO_PETS_OR_ITEMS: villagers and other players may still be asked for, what's yours isn't. HARMLESS: nothing cruel.").defineEnum("prescriptCruelty", Cruelty.ANYTHING);
    public static final ModConfigSpec.IntValue PRESCRIPT_MINUTES = C.comment("Minutes of play between one Prescript ending and the next coming, on average (a third more or less).").defineInRange("prescriptMinutes", 15, 1, 600);
    public static final ModConfigSpec.DoubleValue PROSELYTE_CHANCE = C.comment("The chance, every 10 seconds at night or round villages, per player who has never worn the blindfold, of a lone Proselyte standing about nearby.").defineInRange("indexLoneChance", 0.08, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue PROCESSION_CHANCE = C.comment("The chance, every 10 seconds at night or round villages, per player, of a Proxy of the Index walking by with five or six Proselytes. They leave you alone if you leave them alone (mostly).").defineInRange("indexWalkChance", 0.06, 0.0, 1.0);
    static { C.pop(); }
    public static final ModConfigSpec COMMON_SPEC = C.build();

    // ---------------- CLIENT (visuals) ----------------
    private static final ModConfigSpec.Builder K = new ModConfigSpec.Builder();

    static { K.push("visuals"); }
    public static final ModConfigSpec.BooleanValue SCREEN_SHADERS = K
            .comment("Full-screen post-processing for the effects. Turn off if a shader pack (Iris/Oculus) conflicts.")
            .define("screenShaders", true);
    public static final ModConfigSpec.DoubleValue CAMERA_SHAKE = K
            .comment("Camera shake strength multiplier (0 = off).")
            .defineInRange("cameraShake", 1.0, 0.0, 3.0);
    public static final ModConfigSpec.BooleanValue HIT_STOP = K
            .comment("Brief freeze-frame when big hits land.")
            .define("hitStop", true);
    public static final ModConfigSpec.BooleanValue IMPACT_FRAMES = K
            .comment("Anime-style two-tone impact frames on huge hits.")
            .define("impactFrames", true);
    public static final ModConfigSpec.BooleanValue CINEMATICS = K
            .comment("Furioso and the E.G.O play cinematic camera sequences. Off = you keep control of your camera.")
            .define("cinematics", true);
    static { K.pop(); }
    public static final ModConfigSpec CLIENT_SPEC = K.build();
}
