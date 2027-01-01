package com.slop.projectminecraft.index;

import com.slop.projectminecraft.index.Prescript.Kind;
import com.slop.projectminecraft.index.Prescript.Step;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What the margin of a slip lets on as the time runs out: first what's amiss with how they're going about it, then (if it was put
 * sideways) what it plainly asks, over the riddle, and near the end what counts as that. An Unreadable never says. No game in here, like the grammar.
 */
public final class PrescriptHints {
    private PrescriptHints() {}

    /** How much of the time has to be gone for each. */
    public static final double AMISS = 0.35, PLAINLY = 0.6, COUNTS = 0.8;

    static final Map<String, String> MEANS = new HashMap<>();

    /** Acts, things ("act:thing" where it matters which act) and conditions: what the game takes for it. */
    static {
        for (String row : """
                greet | Crouch twice, quickly, facing them. Or face them and say hello in chat.
                kill | The last blow has to be yours.
                strike | One hit, with anything. The same one twice only counts once.
                feed | Food it likes, when it is hungry for it.
                shear | Shears, on one that still has its wool.
                milk | An empty bucket, on a grown one.
                trade | Any finished trade counts.
                mount | Right-click it and sit.
                tame | Wolves want bones. Cats want raw fish.
                breed | Feed both, then wait for the little one.
                pelt | The throw has to hit.
                eat | To the last bite.
                drink | To the last drop.
                break | Break it with your own hands, or a tool in them.
                place | Set it down yourself.
                drop | Throw it on the ground.
                give | Throw it down within four blocks of a villager.
                burn | Throw it in, and let it burn.
                fish | With a fishing rod.
                sleep | Lie down at night, and let morning come.
                craft | You have to make it yourself.
                smelt | Take it out of the furnace yourself.
                loose | Draw a bow and aim well above the horizon.
                knock | Left-click the door.
                use | Right-click it. The same one twice only counts once.
                say | Type it in chat, those words.
                jump | Every jump counts.
                bow | Crouch. Every time you go down counts.
                spin | All the way round, the same way.
                nod | Look down and up again.
                shake | Look one way and back again.
                fall | One fall, onto solid ground.
                walk | On your own feet. Nothing that carries you.
                keep | It counts while you do it, and slips back while you do not.
                go | Being there is enough.
                push | Hit or shove them over the edge. They have to land on solid ground.
                gift | Throw it to them. It counts when they pick it up.
                take | They throw it down, you pick it up.
                walk:swim | In the water, moving.
                walk:back | Face away from where you are going.
                first | The one who was nearest when you began. It has to be that one.
                thing | The one that was nearest when you began. It has to be that one.
                greeted | The one you bowed to.
                pet | One you tamed yourself.
                prized | Whatever you carry that is worth the most.
                enchanted | Anything with an enchantment on it.
                iron | Anything with iron in its name.
                gold | Anything with gold in its name.
                sweet | A cookie, pumpkin pie, berries, honey or melon.
                break:red | A poppy will do. So will anything dyed red.
                place:red | A poppy will do. So will anything dyed red.
                break:white | Snow will do. So will bone, quartz or anything dyed white.
                place:white | Snow will do. So will bone, quartz or anything dyed white.
                break:black | Obsidian, blackstone, a block of coal or anything dyed black.
                place:black | Obsidian, blackstone, a block of coal or anything dyed black.
                break:yellow | A dandelion will do. So will hay, or anything dyed yellow.
                place:yellow | A dandelion will do. So will hay, or anything dyed yellow.
                house | Any full block within nine blocks of your bed.
                on:road | A road is a dirt path, gravel, cobblestone, bricks or polished stone.
                on:planks | Planks, or stairs and slabs made of them, under your feet.
                on:stone | Stone, deepslate or cobblestone, under your feet.
                on:sand | Sand, any colour.
                on:grass | A block of grass.
                tree | Leaves over your head, not more than fourteen blocks up.
                roof | Something solid over your head, not more than fourteen blocks up.
                sky | Nothing at all over your head.
                water | Your feet have to be in the water.
                doorway | In a door, or a gap one block wide with a block over it.
                fire | Within three blocks of a fire, a torch, lava or a lit furnace.
                home | Within sixteen blocks of your bed.
                away | Two hundred blocks from your bed, in any direction.
                underground | Well below the sea, where no daylight gets in.
                high | At height 100 or more.
                village | Among its houses.
                forest | A forest, a taiga or a jungle.
                river | A real river, not a lake.
                dawn | Around sunrise.
                noon | While the sun is at its highest.
                dusk | Around sunset.
                night | Night lasts from dark until sunrise.
                midnight | While the moon is at its highest.
                rain | Stand where the rain falls on you.
                look:up | Look all the way up.
                look:down | Look all the way down.
                look:sky45 | Halfway between straight ahead and straight up.
                look:north | The sun rises in the east. North is to the left of it.
                look:south | The sun rises in the east. South is to the right of it.
                look:east | The sun rises in the east.
                look:west | The sun sets in the west.
                look:sun | Out in the open, in clear weather, right at it.
                look:moon | Out in the open, in clear weather, right at it.
                look:animal | Keep your eyes right on it, no further off than twenty-four blocks.
                look:monster | Keep your eyes right on it, no further off than twenty-four blocks.
                look:villager | Keep your eyes right on them, no further off than twenty-four blocks.
                look:friend | Keep your eyes right on them, no further off than twenty-four blocks.
                near:animal | Within four blocks.
                near:monster | Within four blocks.
                near:villager | Within four blocks.
                near:friend | Within four blocks.
                behind:friend | Within five blocks, where their back is.
                hidden:friend | Within thirty-two blocks, with something solid between you.
                waving | Swing your arm, and keep swinging.
                wave45 | Look halfway up the sky and keep swinging your arm.
                waveup | Look straight up and keep swinging your arm.
                wavedown | Look at the ground and keep swinging your arm.
                sneaking | Hold crouch.
                still | Not one step.
                empty | Nothing in your main hand.
                held: | Hold it in your main hand.
                barefoot | Take your boots off.
                wet | In water, or out in the rain.
                hungry | Six drumsticks or fewer.
                alone | No villager and no player within sixteen blocks.
                watched | An animal within eight blocks that can see you.
                unbroken | If you stop, it starts again from nothing.
                """.strip().split("\n")) {
            String[] c = row.strip().split("\\s*\\|\\s*");
            MEANS.put(c[0], c[1]);
        }
    }

    /** What they're told by now about the step they're on, as things stand ({@code facts}). */
    public static List<String> of(Prescript q, Set<String> facts) {
        List<String> l = new ArrayList<>();
        Step s = q.step();
        if (!q.open() || s == null || q.kind == Kind.UNREADABLE) return l;
        double gone = 1 - q.left / (double) q.limit;
        boolean veiled = q.kind != Kind.PLAIN;
        if (gone >= AMISS) l.add(amiss(s, facts));
        if (gone >= (veiled ? COUNTS : PLAINLY)) l.add(counts(s));
        l.removeIf(String::isEmpty);
        return l;
    }

    /** Each step as the slip has it; but the one they're on, if it's put sideways, is written over in plain words once there's little time left. */
    public static List<String> steps(Prescript q) {
        List<String> l = new ArrayList<>(q.says);
        if (q.step() != null && q.at < l.size() && plainly(q)) l.set(q.at, PrescriptGrammar.plain(q, q.step()));
        return l;
    }

    /** Whether the step they're on has been written over ({@link #steps}). */
    public static boolean plainly(Prescript q) {
        return q.kind != Kind.PLAIN && q.step() != null && 1 - q.left / (double) q.limit >= PLAINLY;
    }

    /** The first thing that isn't as it should be, without saying what it should be. */
    public static String amiss(Step s, Set<String> facts) {
        List<String> want = new ArrayList<>(s.conds());
        if ((s.act().equals(Prescript.KEEP) || s.act().equals(Prescript.GO)) && !s.target().equals("any")) want.add(0, s.target());
        for (String w : want) if (!w.equals(Prescript.UNBROKEN) && !facts.contains(w)) return wrong(w);
        return s.act().equals(Prescript.KEEP) ? "Yes. Like that. Go on." : want.isEmpty() || want.equals(List.of(Prescript.UNBROKEN)) ? "Nothing stands in the way of it." : "You are as you should be. Do it now.";
    }

    static String wrong(String w) {
        if (w.endsWith("friend") || w.startsWith("near:") || Set.of("alone", "watched").contains(w)) return "It is about who is near you, and where.";
        return switch (PrescriptGrammar.axis(w)) {
            case "time" -> "It is not the hour for it.";
            case "weather" -> "The sky is not doing its part.";
            case "place" -> "You are not standing where it wants you.";
            case "hand" -> "It is about what is in your hand.";
            case "eyes" -> w.startsWith("wave") ? "It is about your eyes, and your arm." : "Your eyes are in the wrong place.";
            default -> w.equals("waving") ? "It is about your arm." : "The place is right. It is how you are that is wrong.";
        };
    }

    /** What counts as doing it, piece by piece. */
    public static String counts(Step s) {
        List<String> l = new ArrayList<>();
        add(l, s.act().equals(Prescript.KEEP) && !s.target().equals("any") ? means(s, s.target()) : MEANS.getOrDefault(s.act() + ":" + s.target(), MEANS.getOrDefault(s.act(), "")));
        if (!s.act().equals(Prescript.KEEP) && !Set.of("drink", Prescript.WALK, "knock").contains(s.act())) add(l, means(s, s.target()));
        for (String c : s.conds()) add(l, means(s, c));
        return String.join(" ", l);
    }

    private static void add(List<String> l, String m) {
        if (!m.isEmpty() && !l.contains(m)) l.add(m);
    }

    static String means(Step s, String w) {
        String m = MEANS.get(s.act() + ":" + w);
        return m != null ? m : w.startsWith("held:") ? MEANS.get("held:") : MEANS.containsKey(w) && !PLAIN_WORDS.contains(w) ? MEANS.get(w) : "";
    }

    /** (Things called as an act is: a fish is a fish.) */
    private static final Set<String> PLAIN_WORDS = Set.of("fish");
}
