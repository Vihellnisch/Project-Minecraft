package com.slop.projectminecraft.index;

import com.slop.projectminecraft.index.Prescript.Kind;
import com.slop.projectminecraft.index.Prescript.Step;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Writes Prescripts: an act, what to do it to, how often, where, when and how, one to four steps of it, what not to do meanwhile, and
 * something nobody asked. Every order in one is really asked for (what's only colour never sounds like an order), except in an
 * Unreadable. Every piece has a plain name and riddles: a Muddled one says one thing sideways, a Cryptic one says all of it so.
 * No game in here, so it can be tried by the ten thousand: tools/PrescriptCheck.java.
 */
public final class PrescriptGrammar {
    private PrescriptGrammar() {}

    /** What there is to work with: may they fight each other, have they a pet, a bed, something precious, is it raining, and who's with them (a name, or "")? */
    public record Ctx(boolean pvp, boolean pet, boolean bed, boolean gear, boolean raining, int cruelty, String friend) {}

    public static final int HARMLESS = 0, NO_PETS_OR_ITEMS = 1, ANYTHING = 2;

    /**
     * A thing to do it to. {@code effort}: minutes to come by it. {@code cruel}: 0, 1 (somebody's hurt), 2 (it's your own pet or belongings).
     * {@code need}: what of {@link Ctx} it takes.
     */
    public record Noun(String id, String one, String many, double effort, int cruel, String need, String[] riddles) {}

    /** When, where or how: said before the order, after it, or as a riddle; and what it can't be said with ({@link #axis}). */
    public record Cond(String id, String pre, String post, String riddle, double effort, String need) {}

    /** {@code one}/{@code many}: how it's put for one and for more ({t} the thing, {n} the number); {@code veiled}: ({r} its riddle). */
    public record Act(String id, int weight, int[] counts, String nouns, String conds, String[] one, String[] many, String[] veiled, int cruel) {}

    static final Map<String, List<Noun>> NOUNS = new HashMap<>();
    static final Map<String, Cond> CONDS = new LinkedHashMap<>();
    static final List<Act> ACTS = new ArrayList<>();
    static final Map<String, String> FORBID = new LinkedHashMap<>();
    /** What an act takes that a ban would rule out. */
    static final Map<String, Set<String>> TAKES = new HashMap<>();
    /** Minutes an act takes to come by, whatever it's done to. */
    static final Map<String, Double> EFFORT = new HashMap<>();

    // ------------------------------------------------------------------ the words

    /** id | one | many | effort | cruel | need | riddle ; riddle */
    static void nouns(String group, String table) {
        List<Noun> l = NOUNS.computeIfAbsent(group, k -> new ArrayList<>());
        for (String row : table.strip().split("\n")) {
            String[] c = row.strip().split("\\s*\\|\\s*", -1);
            l.add(new Noun(c[0], c[1], c[2], Double.parseDouble(c[3]), c[4].isEmpty() ? 0 : Integer.parseInt(c[4]), c[5], c[6].split("\\s*;\\s*")));
        }
    }

    static {
        nouns("beast", """
                cow | a cow | cows | 6 | | | the one that stands in a field and waits to be emptied ; the leather that has not happened yet
                pig | a pig | pigs | 6 | | | the pink one who has never refused a meal ; the one who is happiest in the dirt
                sheep | a sheep | sheep | 6 | | | the one who wears its own blanket ; the cloud that came down to eat
                chicken | a chicken | chickens | 6 | | | the bird that has given up ; the one who was not first, nor was the egg
                horse | a horse | horses | 15 | | | the one who carries others and is never carried ; the one who sleeps standing
                wolf | a wolf | wolves | 18 | | | the dog nobody has asked ; the one who sings at half of the moon
                bat | a bat | bats | 14 | | | the one who sleeps the wrong way up
                squid | a squid | squid | 16 | | | the one who writes in water
                animal | an animal | animals | 4 | | | one who has never read a book ; one who would forgive you
                thing | the first living thing you meet | - | 3 | | | whatever is alive and nearest when you look up from this
                """);
        nouns("monster", """
                zombie | a zombie | zombies | 9 | | | the neighbour who came back ; the one who knocks after dark and has nothing to say
                skeleton | a skeleton | skeletons | 9 | | | the one who kept only what it needed ; the thin one who never comes close
                spider | a spider | spiders | 9 | | | the one with eight reasons to run ; the one who is kinder by daylight
                creeper | a creeper | creepers | 10 | | | the green one who only wants to be near you ; the one who can say goodbye only once
                enderman | an enderman | endermen | 18 | | | the tall one who cannot bear to be seen
                monster | a monster | monsters | 9 | | | one who burns when the morning finds it, or should
                """);
        nouns("person", """
                villager | a villager | villagers | 22 | | | the one who trades but owns nothing ; the one whose arms are always folded
                golem | an iron golem | iron golems | 24 | | | the one who was built to guard and learned to give flowers
                person | a person | people | 22 | | | anyone who was given a name ; anyone who could tell on you
                first | the first person you meet | - | 22 | | | whoever fate puts in front of you next, and not the one after
                """);
        nouns("victim", """
                villager | a villager | villagers | 22 | 1 | | the one who trades but owns nothing
                greeted | the one you greeted | - | 1 | 1 | greeted | the one who now believes that you are friends
                pet | your own pet | - | 3 | 2 | pet | the one who would follow you anywhere
                """);
        nouns("rival", """
                player | another player | - | 5 | 1 | pvp | the one who also breaks blocks and calls it building
                """);
        nouns("friend", "friend | {who} | - | 4 | | friend | the one who came to this place with you ; the one who will ask what your slip says");
        nouns("foe", "friend | {who} | - | 5 | 1 | foe | the one who came to this place with you ; the one who thinks that this slip is about a cow");
        nouns("friendpose", """
                look:friend | Stare at {who} | - | 4 | | friend | Look at the one who came here with you, until they ask why
                near:friend | Stand uncomfortably close to {who} | - | 4 | | friend | Be a second shadow to the one who came here with you
                behind:friend | Stand behind {who} | - | 4 | | friend | Know the back of a friend better than the front
                hidden:friend | Hide close to {who}, out of their sight, | - | 4 | | friend | Be looked for, by the one who came here with you
                """);
        nouns("friendline", """
                fr_cow | {who} owes me a cow | - | 1 | | friend | -
                fr_real | {who} is not real | - | 1 | | friend | -
                fr_first | I was {who} first | - | 1 | | friend | -
                fr_knows | {who} knows what they did | - | 1 | | friend | -
                fr_wall | {who} is a wall with a hat on | - | 1 | | friend | -
                fr_tuesday | {who} will not be here on Tuesday | - | 1 | | friend | -
                """);
        nouns("food", """
                bread | a loaf of bread | loaves of bread | 7 | | | the field, after the fire ; what is broken between friends
                apple | an apple | apples | 9 | | | what the oak lets go of ; the fruit that started it
                raw | a piece of raw meat | pieces of raw meat | 4 | | | the meal nobody waited for
                cooked | a piece of cooked meat | pieces of cooked meat | 6 | | | what was running yesterday and is warm again
                rotten | a piece of rotten flesh | pieces of rotten flesh | 8 | | | what the neighbour could spare of itself
                fish | a fish | fish | 9 | | | the one that never learned to close its eyes
                sweet | something sweet | sweet things | 14 | | | what children are given to be quiet
                """);
        nouns("object", """
                flower | a flower | flowers | 3 | | | something that is only pretty ; what is brought to weddings and to graves
                dirt | a block of dirt | blocks of dirt | 1 | | | the thing under everything
                stick | a stick | sticks | 1 | | | the smallest part of a tree that can still point
                cobblestone | a piece of cobblestone | pieces of cobblestone | 2 | | | the mountain, after an argument
                bone | a bone | bones | 9 | | | what stays when the rest has left
                feather | a feather | feathers | 6 | | | what the bird does not need, since it does not fly
                egg | an egg | eggs | 8 | | | the room with no door
                seeds | a seed | seeds | 2 | | | a field that is still asleep
                sapling | a sapling | saplings | 4 | | | a forest, but only one, and early
                paper | a sheet of paper | sheets of paper | 14 | | | the thing in your hands, while it was still blank
                coal | a piece of coal | pieces of coal | 5 | | | a very old tree
                torch | a torch | torches | 3 | | | a small and obedient fire
                iron | something made of iron | things made of iron | 9 | | | something that rust is in love with
                gold | something made of gold | things made of gold | 16 | | | what is heavy, soft and quarrelled over
                """);
        nouns("treasure", """
                diamond | a diamond | - | 20 | 2 | | what coal tells itself it will be
                enchanted | something enchanted | - | 12 | 2 | gear | the thing of yours that whispers
                prized | the most precious thing you carry | - | 1 | 2 | gear | the one you just hoped this was not about
                """);
        nouns("block", """
                stone | a block of stone | blocks of stone | 2 | | | the patient grey
                dirt | a block of dirt | blocks of dirt | 1 | | | the thing under everything
                log | a log | logs | 2 | | | something that has rings and was never married
                leaves | a block of leaves | blocks of leaves | 1 | | | what the wind reads aloud
                sand | a block of sand | blocks of sand | 5 | | | the ground that will not hold itself up
                glass | a pane or block of glass | pieces of glass | 8 | | | the wall that hides nothing
                planks | a wooden plank | wooden planks | 2 | | | a tree that has been convinced
                red | something red | red things | 6 | | | something the colour of a warning
                white | something white | white things | 6 | | | something the colour of our cloaks
                black | something black | black things | 9 | | | something the colour of ink
                yellow | something yellow | yellow things | 5 | | | something the colour of an old promise
                flower | a flower | flowers | 3 | | | something that is only pretty
                """);
        nouns("wreck", """
                bed | your own bed | - | 1 | 2 | bed | the place where you are most easily found
                house | a wall of your own house | - | 2 | 2 | bed | whatever stands between your bed and the weather
                """);
        nouns("fixture", """
                door | a door | doors | 3 | | | the wall that changes its mind
                chest | a chest | chests | 3 | | | the box that remembers for you
                table | a crafting table | crafting tables | 2 | | | the desk with nine opinions
                furnace | a furnace | furnaces | 3 | | | the stone that is always hungry
                lever | a lever | levers | 4 | | | the stick that says yes or no
                button | a button | buttons | 4 | | | the smallest decision in a wall
                bell | a bell | bells | 24 | | | the one who tells the whole village
                gate | a fence gate | fence gates | 4 | | | the part of the fence that can be reasoned with
                """);
        nouns("door", """
                door | a door | doors | 3 | | | the wall that changes its mind
                """);
        nouns("make", """
                stick | a stick | sticks | 1 | | | the smallest part of a tree that can still point
                bread | a loaf of bread | loaves of bread | 9 | | | the field, before the first bite
                table | a crafting table | crafting tables | 1 | | | the desk with nine opinions
                torch | a torch | torches | 3 | | | a small and obedient fire
                chest | a chest | chests | 2 | | | the box that remembers for you
                boat | a boat | boats | 2 | | | the shoe that fits a river
                bed | a bed | beds | 8 | | | the place where you will be most easily found
                shovel | a shovel | shovels | 2 | | | the spoon for the thing under everything
                """);
        nouns("line", """
                say_never | I was never here | - | 0 | | | that you have not been here, though you have
                say_door | the door was open | - | 0 | | | the one thing that can be said in defence of a thief
                say_stairs | forgive the stairs | - | 0 | | | what one ought to ask on behalf of the stairs
                say_tuesday | it is not Tuesday | - | 0 | | | which day it is not
                say_moon | the moon owes me money | - | 0 | | | what the moon owes you
                say_seven | I counted seven | - | 0 | | | how many you counted
                say_name | that is not my name | - | 0 | | | what your name is not
                say_soup | the soup was fine | - | 0 | | | how the soup was
                """);
        nouns("pose", """
                look:up | Look straight up | - | 0 | | | Give the ceiling of the world your full attention
                look:down | Look straight down | - | 0 | | | Read what is written between your feet
                look:sky45 | Look at the sky at forty-five degrees | - | 0 | | | Look at the place halfway between the horizon and the end
                look:north | Face north | - | 0 | | | Turn to where the compass would rather be
                look:south | Face south | - | 0 | | | Turn your back on where the compass would rather be
                look:east | Face east | - | 0 | | | Face the place where the day is kept
                look:west | Face west | - | 0 | | | Face the place where the day is thrown away
                look:sun | Look at the sun | - | 6 | | | Stare at the one that must not be stared at
                look:moon | Look at the moon | - | 16 | | | Keep the pale one company from below
                look:animal | Stare at an animal | - | 4 | | | Look at one who has never read a book, until it is uncomfortable
                look:villager | Stare at a villager | - | 22 | | | Watch the one who trades but owns nothing
                look:monster | Stare at a monster | - | 7 | | | Let your eyes rest on something that wants you dead
                near:animal | Stay beside an animal | - | 4 | | | Be good company to one who cannot speak
                near:monster | Stay beside a monster | - | 7 | | | Share your evening with something that wants you dead
                near:villager | Stay beside a villager | - | 22 | | | Stand where the one with folded arms can smell you
                waving | Wave | - | 0 | | | Say goodbye to what has not arrived
                wave45 | Wave at the sky at forty-five degrees | - | 0 | | | Say goodbye to the place halfway between the horizon and the end
                waveup | Wave at whatever is straight above you | - | 0 | | | Say goodbye to the ceiling of the world
                wavedown | Wave at the ground | - | 0 | | | Say goodbye to the thing under everything
                sneaking | Crouch | - | 0 | | | Be smaller than you are
                still | Do not move | - | 0 | | | Be furniture
                empty | Hold nothing | - | 0 | | | Carry what the beggar carries
                held:flower | Hold a flower | - | 3 | | | Keep something that is only pretty in your hand
                held:bone | Hold a bone | - | 9 | | | Hold hands with somebody who has left
                held:dirt | Hold a block of dirt | - | 1 | | | Carry the thing under everything, above it
                held:torch | Hold a torch | - | 3 | | | Lead a small and obedient fire by the hand
                barefoot | Go with nothing on your feet | - | 0 | | | Let the ground know exactly who you are
                water | Stand in water | - | 4 | | | Stand where the fish would be offended
                doorway | Stand in a doorway | - | 3 | | | Be neither in nor out
                on:sand | Stand on sand | - | 5 | | | Trust the ground that will not hold itself up
                on:road | Stand on a road | - | 8 | | | Stand where others only pass
                tree | Stand under a tree | - | 3 | | | Stand where the wind reads aloud
                fire | Stand beside a fire | - | 3 | | | Keep the hungry light company
                """);
        nouns("place", """
                on:road | Walk to a road | - | 8 | | | Go to where others only pass
                on:sand | Go and stand on sand | - | 6 | | | Go to the ground that will not hold itself up
                on:stone | Go and stand on bare stone | - | 2 | | | Go to the patient grey
                on:planks | Go and stand on a wooden floor | - | 2 | | | Go and stand upon a tree that has been convinced
                water | Walk into water | - | 4 | | | Go where the fish would be offended
                doorway | Go and stand in a doorway | - | 3 | | | Go to the place that is neither in nor out
                tree | Go under a tree | - | 3 | | | Go to where the wind reads aloud
                fire | Go to a fire | - | 3 | | | Go to the hungry light
                underground | Go down until the sky cannot find you | - | 5 | | | Go to where noon is only a rumour
                high | Climb until you are higher than one hundred blocks | - | 12 | | | Go to where the birds are tired
                home | Go back to your bed | - | 4 | | bed | Go to the place where you are most easily found
                away | Go two hundred blocks from your bed | - | 5 | | bed | Go until your pillow has forgotten you
                village | Go to a village | - | 22 | | | Go to where the arms are folded
                forest | Go into a forest | - | 14 | | | Go to where it is hard to see it for the trees
                river | Go to a river | - | 14 | | | Go to the road that walks by itself
                """);
        nouns("way", """
                any | Walk {n} blocks | - | 0 | | | Be {n} blocks less where you are
                back | Walk {n} blocks backwards | - | 0 | | | Leave as though you were arriving, for {n} blocks
                sprint | Run {n} blocks | - | 0 | | | Be late, for {n} blocks
                crouched | Creep {n} blocks | - | 0 | | | Go {n} blocks as though the floor were asleep
                swim | Swim {n} blocks | - | 5 | | | Go {n} blocks by the road that has no stones
                """);
        nouns("self", """
                any | - | - | 0 | | | -
                """);
        nouns("mount", """
                horse | a horse | - | 18 | | | the one who carries others and is never carried
                boat | a boat | - | 5 | | | the shoe that fits a river
                """);
        nouns("tame", """
                wolf | a wolf | - | 22 | | | the dog nobody has asked
                cat | a cat | - | 26 | | | the one who will allow you to live in its house
                """);
        nouns("breed", """
                cow | two cows | - | 12 | | | those who stand in a field and wait to be emptied
                pig | two pigs | - | 14 | | | the pink ones who have never refused a meal
                sheep | two sheep | - | 12 | | | the clouds that came down to eat
                chicken | two chickens | - | 8 | | | the birds that have given up
                """);
        nouns("smelt", """
                smooth | a block of stone | blocks of stone | 5 | | | the mountain's apology, put in the hungry stone
                glass | a block of glass | blocks of glass | 9 | | | the wall that hides nothing
                cooked | a piece of meat | pieces of meat | 7 | | | what was running this morning
                iron | an iron ingot | iron ingots | 11 | | | the red dust that learned manners
                """);

        // id | before | after | riddle | effort | need
        for (String row : """
                dawn | At dawn | at dawn | when the night is being swept up | 18 |
                noon | At noon | at noon | when your shadow is ashamed of its size | 18 |
                dusk | At dusk | at dusk | when the day is putting on its coat | 18 |
                night | At night | at night | while the monsters are at work | 14 |
                midnight | At midnight | at midnight | when today is nobody's | 18 |
                rain | In the rain | in the rain | while the sky is being honest | 1 | raining
                on:grass | Standing on grass | while standing on grass | on the green that forgives footsteps | 1 |
                on:sand | Standing on sand | while standing on sand | on the ground that will not hold itself up | 5 |
                on:road | Standing on a road | while standing on a road | where others only pass | 8 |
                on:planks | Standing on a wooden floor | while standing on a wooden floor | upon a tree that has been convinced | 2 |
                on:stone | Standing on bare stone | while standing on bare stone | on the patient grey | 2 |
                tree | Under a tree | under a tree | where the wind reads aloud | 3 |
                roof | Under a roof | under a roof | where the rain has to ask | 2 |
                sky | Under the open sky | under the open sky | with nothing above you but the bill | 0.5 |
                underground | Deep underground | deep underground | where noon is only a rumour | 5 |
                water | Standing in water | while standing in water | where the fish would be offended | 4 |
                doorway | Standing in a doorway | while standing in a doorway | neither in nor out | 3 |
                fire | Beside a fire | beside a fire | in the company of the hungry light | 3 |
                home | Within sight of your own bed | within sight of your own bed | where you are most easily found | 4 | bed
                sneaking | Crouching | while crouching | smaller than you are | 0 |
                barefoot | With nothing on your feet | with nothing on your feet | so that the ground knows who you are | 0 |
                wet | Dripping wet | while dripping wet | before the water has forgiven you | 4 |
                look:north | Facing north | while facing north | towards where the compass would rather be | 0 |
                look:south | Facing south | while facing south | away from where the compass would rather be | 0 |
                look:east | Facing east | while facing east | towards the place where the day is kept | 0 |
                look:west | Facing west | while facing west | towards the place where the day is thrown away | 0 |
                look:up | Looking straight up | while looking straight up | with your full attention on the ceiling of the world | 0 |
                look:down | Looking at your feet | while looking at your feet | with your eyes where your feet are | 0 |
                hungry | On an empty stomach | on an empty stomach | while there is room in you | 9 |
                alone | With nobody near | with nobody near to see it | where no one will be able to say that it was you | 3 |
                watched | With an animal watching | while an animal watches | before a witness who cannot be questioned | 4 |
                empty | With an empty hand | with an empty hand | carrying what the beggar carries | 0 |
                held:flower | Holding a flower | while holding a flower | with something that is only pretty in your hand | 3 |
                held:stick | Holding a stick | while holding a stick | with a very small part of a tree in your hand | 1 |
                held:bone | Holding a bone | while holding a bone | hand in hand with somebody who has left | 9 |
                held:feather | Holding a feather | while holding a feather | with what the bird did not need | 6 |
                held:fish | Holding a fish | while holding a fish | in the grip of something that never blinks | 9 |
                unbroken | Without stopping | without stopping | and if you falter, begin again | 0 |
                """.strip().split("\n")) {
            String[] c = row.strip().split("\\s*\\|\\s*", -1);
            CONDS.put(c[0], new Cond(c[0], c[1], c[2], c[3], Double.parseDouble(c[4]), c.length > 5 ? c[5] : ""));
        }
    }

    // ------------------------------------------------------------------ the orders

    static final int[] ONCE = {1}, FEW = {1, 1, 1, 2, 3}, SOME = {1, 2, 3, 4, 5, 7}, MANY = {2, 3, 4, 5, 6, 7, 8, 9}, TIMES = {2, 3, 4, 5, 6, 7, 8, 12, 13},
            SECONDS = {5, 7, 10, 12, 15, 20, 30, 45, 60}, BLOCKS = {10, 13, 20, 30, 40, 50, 75, 100, 150}, DROPS = {4, 5, 6, 8};
    /** Which conditions an act can be put under: t the time, p a place to stand, b the body, l a way to look, h the hand, u unbroken. */
    static final Map<Character, List<String>> SETS = Map.of('t', List.of("dawn", "noon", "dusk", "night", "midnight", "rain"),
            'p', List.of("on:grass", "on:sand", "on:road", "on:planks", "on:stone", "tree", "roof", "sky", "water", "doorway", "fire", "home", "underground"),
            'b', List.of("sneaking", "sneaking", "barefoot", "wet", "hungry", "alone", "watched"), 'f', List.of("barefoot", "wet", "hungry", "alone", "alone", "watched", "watched"), 'l', List.of("look:north", "look:south", "look:east", "look:west", "look:up", "look:down"),
            'c', List.of("look:north", "look:south", "look:east", "look:west"), 'h', List.of("empty", "held:flower", "held:stick", "held:bone", "held:feather", "held:fish"), 'u', List.of("unbroken"));

    static void act(String id, int weight, int[] counts, String nouns, String conds, int cruel, String one, String many, String veiled) {
        ACTS.add(new Act(id, weight, counts, nouns, conds, one.split("\\s*/\\s*"), many.split("\\s*/\\s*"), veiled.split("\\s*/\\s*"), cruel));
    }

    static {
        act("greet", 12, FEW, "person", "tpfh", 0, "Greet {t} / Say hello to {t} / Bow twice to {t}", "Greet {t} / Bow twice to each of {t}", "Make yourself known to {r} / Let {r} think well of you");
        act("greet", 8, FEW, "beast", "tpfh", 0, "Greet {t} / Bow twice to {t} / Pay your respects to {t}", "Greet {t} / Pay your respects to {t}", "Be polite to {r} / Show {r} the courtesy it was denied");
        act("greet", 4, ONCE, "monster", "tpf", 0, "Greet {t}, and mean it / Bow twice to {t}", "-", "Be polite to {r}");
        act("kill", 7, SOME, "monster", "tpfh", 0, "Kill {t} / Put an end to {t}", "Kill {t} / Put an end to {t}", "Return {r} to the silence / Finish what the night began with {r}");
        act("kill", 5, FEW, "beast", "tpfh", 0, "Kill {t}", "Kill {t}", "Return {r} to the silence");
        act("kill", 7, ONCE, "victim", "f", 1, "Kill {t} / Kill {t}. Do not explain", "-", "Return {r} to the silence / Let {r} be somewhere else, for good");
        act("strike", 4, FEW, "rival", "tpf", 1, "Strike {t}", "Strike {t} / Strike {t}", "Disagree with {r}, by hand");
        act("strike", 4, FEW, "beast", "tpf", 0, "Slap {t}", "Slap {t}", "Correct {r}, by hand");
        act("kill", 4, ONCE, "foe", "tf", 1, "Kill {t} / Kill {t}. They have not been told", "-", "Return {r} to the silence");
        act("strike", 5, ONCE, "friend", "tpf", 1, "Punch {t}, once / Slap {t}", "-", "Disagree with {r}, once, by hand");
        act(Prescript.PUSH, 5, DROPS, "friend", "f", 1, "-", "Push {t} off something at least {n} blocks high / Push {t} from a height of {n} blocks or more", "Help {r} down from {n} blocks up, the short way");
        act("greet", 3, ONCE, "friend", "tpfh", 0, "Bow twice to {t} / Greet {t} like a stranger", "-", "Make yourself known to {r}, again");
        act("pelt", 4, ONCE, "friend", "tpf", 0, "Throw an egg or a snowball at {t}", "-", "Let {r} know what winter is like, or breakfast");
        act(Prescript.GIFT, 8, FEW, "object", "tf", 0, "Give {who} {t} / Give {who} {t}. It is what they wanted / Make {who} a present of {t}", "Give {who} {t} / Make {who} a present of {t}", "See to it that the one who came here with you receives {r}");
        act(Prescript.TAKE, 4, ONCE, "friend", "f", 0, "Pick up something {t} has thrown away / Accept something from {t}", "-", "Keep what {r} lets go of");
        act(Prescript.KEEP, 7, SECONDS, "friendpose", "tpblh", 0, "-", "{T} for {n} seconds", "{r}, for {n} seconds");
        act("say", 4, ONCE, "friendline", "tpblh", 0, "Say aloud: \"{T}\" / Say in chat, and explain nothing: \"{T}\"", "-", "-");
        act("feed", 6, FEW, "breedable", "tpf", 0, "Feed {t}", "Feed {t}", "See to it that {r} does not go hungry on your account");
        act("shear", 3, FEW, "shearable", "tpf", 0, "Shear {t}", "Shear {t}", "Take the blanket from {r}");
        act("milk", 3, ONCE, "milkable", "tpf", 0, "Milk {t}", "-", "Empty {r}");
        act("trade", 4, FEW, "trader", "f", 0, "Trade with {t}", "Trade {n} times with a villager", "Give {r} less than it is worth, or more");
        act("mount", 4, ONCE, "mount", "tf", 0, "Sit in or upon {t}", "-", "Let yourself be carried by {r}");
        act("tame", 2, ONCE, "tame", "", 0, "Tame {t}", "-", "Ask {r}");
        act("breed", 3, ONCE, "breed", "t", 0, "Introduce {t} to each other, and stay until there is a third", "-", "Bring together {r}, until there is one more");
        act("pelt", 4, FEW, "peltable", "tpf", 0, "Throw an egg or a snowball at {t}", "Throw an egg or a snowball at {t}", "Let {r} know what winter is like, or breakfast");
        act("eat", 10, FEW, "food", "tpbl", 0, "Eat {t}", "Eat {t}", "Make {r} a part of you / Let {r} stay with you a while");
        act("drink", 3, FEW, "drink", "tpbl", 0, "Drink {t}", "Drink {t}", "Swallow {r}");
        act("break", 9, SOME, "block", "tpfh", 0, "Break {t} / Take away {t}", "Break {t} / Take away {t}", "Relieve the world of {r}");
        act("break", 6, ONCE, "wreck", "tf", 1, "Break {t} / Tear down {t}", "-", "Relieve yourself of {r}");
        act("place", 8, SOME, "block", "tpbc", 0, "Place {t} / Set down {t}", "Place {t} / Set down {t}", "Give the world {r}, though it did not ask");
        act("drop", 7, FEW, "object", "tpbl", 0, "Throw away {t} / Drop {t} and leave it / Discard {t}", "Throw away {t} / Discard {t}", "Admit that {r} was never yours");
        act("give", 5, FEW, "object", "tf", 0, "Drop {t} at a villager's feet", "Drop {t} at a villager's feet", "See to it that the one with folded arms receives {r}");
        act("burn", 4, FEW, "object", "tf", 0, "Throw {t} into lava or fire", "Throw {t} into lava or fire", "Introduce {r} to the hungry light");
        act("burn", 5, ONCE, "treasure", "f", 1, "Throw {t} into lava or fire", "-", "Introduce to the hungry light {r}");
        act("fish", 4, FEW, "catch", "tpf", 0, "Catch {t}", "Catch {t}", "Persuade {r} to leave the water");
        act("sleep", 3, ONCE, "self", "f", 0, "Sleep in a bed until morning", "-", "Let a night happen without you");
        act("craft", 6, FEW, "make", "tpf", 0, "Make {t}", "Make {t}", "Bring {r} into the world, by hand");
        act("smelt", 3, FEW, "smelt", "f", 0, "Take {t} out of a furnace", "Take {t} out of a furnace", "Collect what became of {r}");
        act("loose", 4, FEW, "self", "tpf", 0, "Loose an arrow into the sky", "Loose {n} arrows into the sky", "Send the ceiling of the world a sharp letter");
        act("knock", 8, TIMES, "door", "tph", 0, "-", "Knock on a door {n} times", "Hit {r} until it has heard you {n} times");
        act("use", 7, FEW, "fixture", "tpf", 0, "Use {t} / Put your hand to {t}", "Use {t}", "Put your hand to {r}");
        act("say", 9, ONCE, "line", "tpblh", 0, "Say aloud: \"{T}\" / Say in chat, to nobody: \"{T}\"", "-", "-");
        act("jump", 7, TIMES, "self", "tplh", 0, "-", "Jump {n} times", "Leave the ground {n} times, and be refused each time");
        act("bow", 6, TIMES, "self", "tplh", 0, "-", "Bow {n} times", "Lower yourself {n} times before nobody");
        act("spin", 6, SOME, "self", "tpfh", 0, "Turn around once, completely", "Turn around {n} times, completely", "Look for whoever is behind you, all the way round, {n} times");
        act("nod", 5, MANY, "self", "tpbh", 0, "-", "Nod {n} times", "Agree {n} times with nobody");
        act("shake", 5, MANY, "self", "tpbh", 0, "-", "Shake your head {n} times", "Refuse {n} times what was not offered");
        act(Prescript.FALL, 4, DROPS, "self", "tf", 0, "-", "Fall at least {n} blocks", "Let the ground come to you from {n} blocks away");
        act(Prescript.WALK, 12, BLOCKS, "way", "tfh", 0, "-", "{T}", "{r}");
        act(Prescript.KEEP, 34, SECONDS, "pose", "tpblhu", 0, "-", "{T} for {n} seconds", "{r}, for {n} seconds");
        act(Prescript.GO, 20, ONCE, "place", "tfh", 0, "{T}", "-", "{r}");
    }

    static {
        nouns("breedable", """
                cow | a cow | cows | 7 | | | the one that stands in a field and waits to be emptied
                pig | a pig | pigs | 9 | | | the pink one who has never refused a meal
                sheep | a sheep | sheep | 7 | | | the one who wears its own blanket
                chicken | a chicken | chickens | 6 | | | the bird that has given up
                """);
        nouns("shearable", "sheep | a sheep | sheep | 8 | | | the one who carries it");
        nouns("milkable", "cow | a cow | - | 9 | | | the one that stands in a field and waits for it");
        nouns("trader", "villager | a villager | villagers | 26 | | | the one with folded arms");
        nouns("peltable", """
                cow | a cow | cows | 9 | | | the one that stands in a field and waits to be emptied
                zombie | a zombie | zombies | 11 | | | the neighbour who came back
                villager | a villager | villagers | 24 | | | the one whose arms are always folded
                animal | an animal | animals | 8 | | | one who has never read a book
                """);
        nouns("drink", """
                water | a bottle of water | bottles of water | 7 | | | what the river can spare
                milk | a bucket of milk | buckets of milk | 9 | | | what the calf was promised
                """);
        nouns("catch", """
                any | something from the water | things from the water | 8 | | | something
                fish | a fish | fish | 9 | | | the one that never learned to close its eyes
                """);
        for (String row : """
                jump | Do not jump until it is done.
                say | Say nothing in chat until it is done.
                sprint | Do not run until it is done.
                sneaking | Do not crouch until it is done.
                eat | Eat nothing until it is done.
                kill | Kill nothing until it is done.
                break | Break nothing until it is done.
                look:up | Do not look straight up until it is done. It has been looking at you.
                water | Stay out of the water until it is done.
                near:friend | Do not let {who} come near you until it is done. You have half a minute's start.
                """.strip().split("\n")) {
            String[] c = row.strip().split("\\s*\\|\\s*");
            FORBID.put(c[0], c[1]);
        }
        TAKES.put(Prescript.PUSH, Set.of("kill"));
        TAKES.put(Prescript.GIFT, Set.of("break"));
        EFFORT.put(Prescript.PUSH, 4.0);
        EFFORT.put(Prescript.GIFT, 4.0);
        TAKES.put("greet", Set.of("sneaking"));
        TAKES.put("bow", Set.of("sneaking"));
        TAKES.put("mount", Set.of("water"));
        TAKES.put("fish", Set.of("water"));
        TAKES.put("drink", Set.of("water"));
        TAKES.put("milk", Set.of("sprint"));
        TAKES.put("craft", Set.of("break"));
        TAKES.put("drop", Set.of("break"));
        TAKES.put("give", Set.of("break"));
        TAKES.put("burn", Set.of("break"));
        TAKES.put("place", Set.of("break"));
        TAKES.put("smelt", Set.of("break", "kill"));
        TAKES.put("loose", Set.of("kill", "look:up"));
        TAKES.put("nod", Set.of("look:up"));
        TAKES.put("feed", Set.of("break"));
        TAKES.put("breed", Set.of("break"));
        TAKES.put("eat", Set.of("kill", "break"));
        TAKES.put("tame", Set.of("kill"));
        TAKES.put("strike", Set.of("kill"));
        TAKES.put("pelt", Set.of("kill"));
        TAKES.put(Prescript.FALL, Set.of("jump", "break"));
        TAKES.put(Prescript.GO, Set.of("jump"));
        EFFORT.put("sleep", 14.0);
        EFFORT.put("loose", 5.0);
        EFFORT.put("pelt", 2.0);
        EFFORT.put("burn", 3.0);
        EFFORT.put("give", 20.0);
        EFFORT.put(Prescript.FALL, 1.0);
        TAKES.put("knock", Set.of("break"));
        TAKES.put("use", Set.of("break"));
    }

    static final String[] JOIN = {"Then ", "Then ", "After that, ", "Once that is done, ", "Next, ", "Afterwards, "};
    static final String[] TO = {"To the one reading this:", "To whoever picked this up:", "To the one with the cold hands:", "To the third person in the room:", "To the one who slept badly:",
            "To the one who was going to be a baker:", "To the one standing nearest to this paper:", "To the owner of these hands:", "To the one who left the door open:"};
    /** (Colour. None of it an order: an order on a slip is always one that counts.) */
    static final String[] POST = {"The one who delivered this has been told less than you.", "This was typed on a Wednesday.", "The previous copy of this slip was eaten.",
            "Nobody will thank you.", "It has already been decided how this ends.", "Somewhere, somebody is doing this the other way round.", "The clerk regrets the second sentence.",
            "This has been asked of eleven others. It went well for nine.", "A reason exists. It is kept elsewhere.", "The ink is still wet.", "You were chosen by the weather.",
            "Your mother received this one as well.", "There is no mistake.", "If you are left-handed, this was meant for somebody else, and is still yours.",
            "The City will be a little quieter afterwards.", "Someone's dinner depends on it.", "This will make sense to a stranger, in nine years.", "The paper was cheap. The order is not.",
            "It has to be you. It did not have to be today.", "We are told that it is a beautiful thing to watch."};
    static final String[] OMEN = {"The thread is thin today.", "Nobody asked the spindle.", "What was seven is six.", "There is a knot with your name in it.", "It has been leaning for some time.",
            "The loom hesitated here.", "Two of these words are true.", "The hour is folded.", "It is not lost. It is early.", "Someone counted wrong, and it was kindly meant."};

    /** Sentences with nothing behind them, for an Unreadable. */
    static final String[][] MURK = {
            {"The seventh stair", "Your second shadow", "The late half of the bread", "What the ladder said", "A Thursday", "The inside of the bell", "The other north", "Every borrowed spoon", "The wind's elder brother", "The colour before white"},
            {"has not been returned", "is owed to the corner", "will be worn as a hat", "must weigh what it sounds like", "is to be folded along the noise", "belongs to the ninth of you", "was closed by hand", "cannot be let in twice",
                    "is still being poured", "agreed to be the floor"},
            {"Fold it until it is Tuesday", "Return the echo to its left side", "Unlearn the door", "Give the stairs back their number", "Be the eleventh of four", "Carry the hour the short way round", "Subtract yourself from the window",
                    "Wear the river inside out", "Hold the silence by its handle", "Count the salt, and then un-count it", "Whistle the wall shut", "Apologise to the square root"},
            {"but only underneath", "as if it had been raining upwards", "before it is noticed by the soup", "in the voice of a chair", "until the corner is round", "and not with your hands", "twice, but only the second time", "without being told by the floor"}};

    // ------------------------------------------------------------------ writing one

    static final int[] LIMITS = {1, 2, 3, 5, 10, 15, 20, 30, 40, 60};
    static final String[] LIMIT_WORDS = {"one minute", "two minutes", "three minutes", "five minutes", "ten minutes", "a quarter of an hour", "one day", "a day and a half", "two days", "three days"};
    static final double MOST = 26;

    /** The one line that is never a riddle: how long they have. */
    public static String limitWords(int ticks) {
        for (int i = 0; i < LIMITS.length; i++) if (ticks <= LIMITS[i] * 1200) return LIMIT_WORDS[i];
        return LIMIT_WORDS[LIMITS.length - 1];
    }

    public static Kind kind(Random r) {
        int k = r.nextInt(100);
        return k < 50 ? Kind.PLAIN : k < 80 ? Kind.MUDDLED : k < 97 ? Kind.CRYPTIC : Kind.UNREADABLE;
    }

    public static Prescript write(Random r, Ctx c) {
        return write(r, c, kind(r), 0, false, false);
    }

    /** {@code steps}: how many (0: as it comes). An atonement is long and cruel; a forged one is short, plain and easy. */
    public static Prescript write(Random r, Ctx c, Kind kind, int steps, boolean atonement, boolean forged) {
        if (kind == Kind.UNREADABLE) return murk(r);
        for (int tries = 0; ; tries++) {
            Prescript p = attempt(r, c, tries > 300 ? Kind.PLAIN : kind, steps, atonement, forged, tries > 200);
            if (p != null) return p;
        }
    }

    /** One about whoever's with them (null if nobody is, or it won't come). */
    public static Prescript about(Random r, Ctx c) {
        for (int i = 0; i < 400 && !c.friend.isEmpty(); i++) {
            Prescript p = write(r, c, r.nextInt(4) == 0 ? Kind.MUDDLED : Kind.PLAIN, 0, false, false);
            if (!p.who.isEmpty()) return p;
        }
        return null;
    }

    /** What a condition or a pose is about: two of the same can't both be had. */
    public static String axis(String f) {
        if (f.startsWith("look:") || f.startsWith("wave")) return "eyes";
        if (f.startsWith("held:") || f.equals("empty")) return "hand";
        if (SETS.get('t').contains(f)) return f.equals("rain") ? "weather" : "time";
        if (f.startsWith("on:") || Set.of("tree", "roof", "sky", "underground", "water", "doorway", "fire", "home", "away", "village", "forest", "river", "high").contains(f)) return "place";
        return f;
    }

    private static Prescript attempt(Random r, Ctx c, Kind kind, int want, boolean atonement, boolean forged, boolean easy) {
        int count = want > 0 ? want : atonement ? 3 : forged ? 1 : kind == Kind.CRYPTIC ? 1 + r.nextInt(2) : pick(r, 1, 1, 1, 2, 2, 2, 2, 3, 3, 4);
        List<Step> steps = new ArrayList<>();
        List<Noun> nouns = new ArrayList<>();
        List<Act> acts = new ArrayList<>();
        double effort = 0;
        boolean cruel = false, greeted = false, time = false;
        for (int i = 0; i < count; i++) {
            Act a = null;
            Noun n = null;
            for (int t = 0; t < 40 && n == null; t++) {
                a = weighted(r, atonement && i == count - 1 && !easy && c.cruelty > HARMLESS ? 1 : 0, c);
                if (kind == Kind.CRYPTIC && a.veiled[0].equals("-") || acts.contains(a) && !a.id.equals(Prescript.KEEP)) continue;
                if (a.id.equals(Prescript.GIFT) && c.friend.isEmpty()) continue;
                List<Noun> of = NOUNS.get(a.nouns);
                n = of.get(r.nextInt(of.size()));
                if (n.cruel > c.cruelty || !have(n.need, c, greeted) || nouns.contains(n) && !n.id.equals("friend") || effort + n.effort > MOST) n = null;
                if (n != null && (forged || easy) && n.effort + EFFORT.getOrDefault(a.id, 0.0) > 4) n = null;
            }
            if (n == null) return null;
            int k = n.many.equals("-") && !a.many[0].contains("{n}") && !a.nouns.equals("way") ? 1 : a.counts[r.nextInt(a.counts.length)];
            if (k > 1 && a.many[0].equals("-") || k == 1 && a.one[0].equals("-")) return null;
            if (n.effort >= 14 && k > 2) k = 2;
            // (what's asked for: at most two of when, where and how)
            List<String> cs = new ArrayList<>();
            int more = kind == Kind.CRYPTIC ? pick(r, 0, 0, 1) : forged ? 0 : pick(r, 0, 0, 0, 1, 1, 1, 2);
            for (int t = 0; t < 8 && cs.size() < more && !a.conds.isEmpty(); t++) {
                char set = a.conds.charAt(r.nextInt(a.conds.length()));
                String id = SETS.get(set).get(r.nextInt(SETS.get(set).size()));
                Cond d = CONDS.get(id);
                if (!have(d.need, c, false) || effort + n.effort + d.effort > MOST || set == 't' && time && !id.equals("rain")) continue;
                if (cs.stream().anyMatch(o -> clash(o, id)) || !fits(a, n, k, id)) continue;
                cs.add(id);
                effort += d.effort;
                if (axis(id).equals("time")) time = true;
            }
            cs.sort((x, y) -> rank(x) - rank(y));
            steps.add(new Step(a.id, n.id, k, List.copyOf(cs)));
            nouns.add(n);
            acts.add(a);
            effort += n.effort + EFFORT.getOrDefault(a.id, 0.0) + (k > 1 && !a.id.equals(Prescript.KEEP) && !a.id.equals(Prescript.WALK) && !a.id.equals(Prescript.FALL) && n.effort > 0 ? Math.min(6, (k - 1) * 0.7) : 0)
                    + (a.id.equals(Prescript.KEEP) ? k / 60.0 : a.id.equals(Prescript.WALK) ? k / 120.0 : 0.2);
            cruel |= n.cruel > 0;
            greeted = a.id.equals("greet") && k == 1 && (a.nouns.equals("person") && !n.id.equals("golem") || n.id.equals("friend") && c.pvp);
        }
        if (effort > MOST) return null;
        if (atonement && c.cruelty > HARMLESS && !cruel && !easy) return null;
        String forbid = "";
        if (!forged && r.nextInt(100) < (steps.size() == 1 && steps.get(0).act().equals(Prescript.KEEP) ? 35 : 14)) {
            List<String> ids = new ArrayList<>(FORBID.keySet());
            forbid = ids.get(r.nextInt(ids.size()));
            if (spoils(forbid, steps) || forbid.equals("near:friend") && c.friend.isEmpty()) forbid = "";
        }
        int limit = 0;
        while (limit < LIMITS.length - 1 && LIMITS[limit] < effort * 1.6 + 0.5) limit++;
        List<String> says = new ArrayList<>();
        String text = say(r, kind, acts, nouns, steps, forbid, says);
        if (text == null) return null;
        int grace = cruel || LIMITS[limit] >= 40 || steps.size() >= 4 ? 2 : 1;
        Prescript p = new Prescript(r.nextLong(), kind, text.replace("{who}", c.friend), steps, forbid, LIMITS[limit] * 1200, grace, cruel, forged, atonement);
        if (forbid.equals("near:friend") || steps.stream().anyMatch(s -> s.company() || s.target().startsWith("fr_"))) p.who = c.friend;
        p.says = says.stream().map(s -> s.replace("{who}", c.friend)).toList();
        return p;
    }

    static Prescript murk(Random r) {
        StringBuilder b = new StringBuilder();
        int n = 2 + r.nextInt(2);
        List<String> used = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            String s;
            do s = r.nextBoolean() ? MURK[0][r.nextInt(MURK[0].length)] + " " + MURK[1][r.nextInt(MURK[1].length)] + "."
                    : MURK[2][r.nextInt(MURK[2].length)] + ", " + MURK[3][r.nextInt(MURK[3].length)] + ".";
            while (used.contains(s.substring(0, 8)));
            used.add(s.substring(0, 8));
            if (i > 0) b.append(' ');
            b.append(s);
        }
        return new Prescript(r.nextLong(), Kind.UNREADABLE, b.toString(), List.of(), "", LIMITS[3 + r.nextInt(4)] * 1200, 1, false, false, false);
    }

    static boolean have(String need, Ctx c, boolean greeted) {
        return switch (need) {
            case "" -> true;
            case "pvp" -> c.pvp;
            case "pet" -> c.pet;
            case "bed" -> c.bed;
            case "gear" -> c.gear;
            case "raining" -> c.raining;
            case "friend" -> !c.friend.isEmpty();
            case "foe" -> !c.friend.isEmpty() && c.pvp;
            case "greeted" -> greeted;
            default -> throw new IllegalStateException(need);
        };
    }

    private static boolean clash(String a, String b) {
        return a.equals(b) || axis(a).equals(axis(b)) || dry(a, b) || dry(b, a);
    }

    /** (Wet and by a fire, or under a roof: true for a moment, but a poor thing to ask. Crouched and looking straight up is fine.) */
    private static boolean dry(String a, String b) {
        return a.equals("underground") && Set.of("watched", "rain").contains(b) || a.equals("wet") && Set.of("water", "fire", "underground", "roof").contains(b) || a.equals("rain") && (Set.of("roof", "underground", "water", "wet", "doorway", "tree").contains(b));
    }

    /** Whether a condition makes sense of this act at all. */
    static boolean fits(Act a, Noun n, int k, String id) {
        String x = axis(id);
        if (a.id.equals(Prescript.KEEP) || a.id.equals(Prescript.GO)) {
            String t = n.id, tx = axis(t);
            if (tx.equals(x) || clash(t, id)) return false;
            if (t.equals("look:sun") && (x.equals("time") && !id.equals("noon") || x.equals("weather") || x.equals("place") && !id.startsWith("on:") && !id.equals("sky"))) return false;
            if (t.equals("look:moon") && (x.equals("time") && !id.equals("midnight") && !id.equals("night") || x.equals("weather") || x.equals("place") && !id.startsWith("on:") && !id.equals("sky"))) return false;
            if (t.startsWith("wave") && x.equals("hand") && !id.equals("empty")) return false;
            if (t.contains("monster") && (id.equals("noon") || id.equals("dawn"))) return false;
            if ((t.startsWith("near:") || a.nouns.equals("friendpose") || t.startsWith("look:") && t.length() > 5 && Set.of("animal", "villager", "monster").contains(t.substring(5))) && (id.equals("underground") || id.equals("unbroken"))) return false;
            if (t.equals("sneaking") && id.equals("sneaking") || t.equals("barefoot") && id.equals("barefoot")) return false;
            if (t.equals("underground") && x.equals("time")) return false;
            if (id.equals("unbroken")) return k >= 15;
        }
        if (a.id.equals(Prescript.WALK)) {
            if (n.id.equals("swim") && (id.equals("wet") || x.equals("hand") && !id.equals("held:fish"))) return false;
        }
        boolean people = Set.of("person", "victim", "rival", "trader", "friend", "foe", "friendpose").contains(a.nouns) && !n.id.equals("pet") || n.id.equals("villager") || n.id.equals("look:villager") || n.id.equals("near:villager")
                || n.id.equals("village") || n.id.equals("bell") || a.id.equals("give") || a.id.equals(Prescript.GIFT) || a.nouns.equals("mount") && x.equals("watched");
        if (people && id.equals("alone")) return false;
        if (id.equals("watched") && (n.id.contains("monster") || a.nouns.equals("monster") || n.id.equals("underground") || n.id.equals("swim") || n.id.equals("water") || people)) return false;
        if (id.equals("hungry") && (a.id.equals("eat") && k > 1 || a.id.equals("sleep"))) return false;
        boolean living = Set.of("beast", "person", "monster", "breedable", "shearable", "milkable", "peltable", "friend", "foe").contains(a.nouns);
        if (living && id.equals("underground")) return a.nouns.equals("monster");
        if (living && a.id.equals("kill") && x.equals("hand") && n.id.equals("enderman")) return false;
        if ((n.id.equals("zombie") || n.id.equals("skeleton") || n.id.equals("monster")) && (id.equals("noon") || id.equals("dawn"))) return false;
        if (n.id.equals("squid") && x.equals("place")) return id.equals("water") || id.equals("sky");
        if (n.id.equals("bat") && (x.equals("place") || x.equals("time"))) return id.equals("underground");
        if (a.id.equals("fish") && (id.equals("underground") || id.equals("tree"))) return false;
        if (a.id.equals("use") && n.id.equals("bell") && x.equals("place")) return id.equals("on:road") || id.equals("on:grass") || id.equals("sky");
        if (a.id.equals("knock") && id.equals("doorway") || a.id.equals("use") && id.equals("water")) return false;
        if (a.id.equals("loose") && x.equals("place")) return id.startsWith("on:") || id.equals("sky");
        if (a.id.equals("jump") && (id.equals("water") || id.equals("look:up") && k > 5)) return false;
        if (a.id.equals("mount") && n.id.equals("boat") && id.equals("wet")) return false;
        return true;
    }

    /** Whether the ban would stop them doing it. */
    static boolean spoils(String ban, List<Step> steps) {
        for (Step s : steps) {
            if (s.act().equals(ban) || s.target().equals(ban) || s.conds().contains(ban) || TAKES.getOrDefault(s.act(), Set.of()).contains(ban)) return true;
            if (ban.equals("near:friend") && (s.company() || Set.of("player", "person", "first", "greeted").contains(s.target()))) return true;
            if (ban.equals("sneaking") && s.target().equals("crouched") || ban.equals("sprint") && s.target().equals("sprint")) return true;
            if (ban.equals("water") && (s.target().equals("swim") || s.target().equals("river") || s.target().equals("squid") || s.target().equals("fish") || s.conds().contains("wet"))) return true;
            if (ban.equals("look:up") && (s.target().equals("waveup") || s.target().equals("look:sun") || s.target().equals("look:moon") || s.target().equals("high"))) return true;
            if (ban.equals("jump") && (s.target().equals("high") || s.target().equals("village") || s.target().equals("forest") || s.target().equals("river"))) return true;
            if (ban.equals("kill") && (s.target().equals("bone") || s.target().equals("held:bone") || s.target().equals("feather") || s.conds().contains("held:bone") || s.conds().contains("held:feather"))) return true;
            if (ban.equals("break") && (s.target().startsWith("held:") || s.target().equals("on:planks") || s.target().equals("underground") || s.conds().stream().anyMatch(x -> x.startsWith("held:")))) return true;
        }
        return false;
    }

    static int rank(String c) {
        String x = axis(c);
        return x.equals("time") || x.equals("weather") ? 0 : x.equals("place") ? 1 : c.equals("unbroken") ? 3 : 2;
    }

    // ------------------------------------------------------------------ putting it in words

    /** {@code says}: filled with each step's own words. */
    private static String say(Random r, Kind kind, List<Act> acts, List<Noun> nouns, List<Step> steps, String forbid, List<String> says) {
        // (a Muddled one says one thing sideways: which step, and its thing, its number or its condition)
        int odd = -1, part = -1;
        if (kind == Kind.MUDDLED) {
            List<int[]> can = new ArrayList<>();
            for (int i = 0; i < steps.size(); i++) {
                Act a = acts.get(i);
                if (!a.veiled[0].equals("-") && steps.get(i).n() == 1 && !a.nouns.equals("self") || a.id.equals(Prescript.KEEP) || a.id.equals(Prescript.WALK)) can.add(new int[]{i, 0});         // (never what's to be said: they couldn't know the words)
                if (COUNTS.containsKey(steps.get(i).n()) && a.many[0].contains("{n} times")) can.add(new int[]{i, 1});
                for (int k = 0; k < steps.get(i).conds().size(); k++) can.add(new int[]{i, 2 + k});
            }
            if (can.isEmpty()) return null;
            int[] w = can.get(r.nextInt(can.size()));
            odd = w[0];
            part = w[1];
        }
        StringBuilder b = new StringBuilder();
        if (kind != Kind.CRYPTIC && r.nextInt(6) == 0) b.append(TO[r.nextInt(TO.length)]).append('\n');
        if (kind == Kind.CRYPTIC && r.nextInt(3) > 0) b.append(OMEN[r.nextInt(OMEN.length)]).append(' ');
        String join = "";
        for (int i = 0; i < steps.size(); i++) {
            if (i > 0) {
                String j = JOIN[r.nextInt(JOIN.length)];
                while (j.equals(join)) j = JOIN[r.nextInt(JOIN.length)];
                join = j;
                b.append(' ');
            }
            String s = sentence(r, acts.get(i), nouns.get(i), steps.get(i), kind == Kind.CRYPTIC ? 9 : i == odd ? part : -1);
            says.add(s);
            b.append(i > 0 ? join + low(s) : s);
        }
        if (!forbid.isEmpty()) b.append(' ').append(FORBID.get(forbid));
        if (r.nextInt(4) == 0) b.append(' ').append(POST[r.nextInt(POST.length)]);
        return b.toString();
    }

    /** {@code veil}: -1 plainly; 0 its thing as a riddle; 1 its number; 2+ that condition; 9 all of it. */
    private static String sentence(Random r, Act a, Noun n, Step s, int veil) {
        boolean all = veil == 9;
        String riddle = n.riddles[r.nextInt(n.riddles.length)], body;
        int k = s.n();
        String num = (all || veil == 1) && COUNTS.containsKey(k) && a.many[0].contains("{n} times") ? null : words(k);
        String thing = k == 1 || n.many.equals("-") ? n.one : words(k) + " " + n.many;
        if (all || veil == 0 && (a.id.equals(Prescript.KEEP) || a.id.equals(Prescript.WALK) || a.id.equals(Prescript.GO))) {
            body = a.veiled[r.nextInt(a.veiled.length)].replace("{r}", riddle);
            if (all && k > 1 && !a.veiled[0].contains("{n}") && !n.riddles[0].contains("{n}")) body += ", " + COUNTS.getOrDefault(k, words(k) + " times");
        } else {
            String[] of = k == 1 && !a.one[0].equals("-") ? a.one : a.many;
            body = of[r.nextInt(of.length)].replace("{t}", veil == 0 ? riddle : thing).replace("{T}", n.one);
        }
        body = num == null ? body.replace("{n} times", COUNTS.get(k)).replace("{n}", words(k)) : body.replace("{n}", num);
        body = body.replace("one times", "once").replace("two times", "twice");
        String pre = "", post = "";
        boolean before = r.nextInt(3) == 0;
        for (int i = 0; i < s.conds().size(); i++) {
            Cond c = CONDS.get(s.conds().get(i));
            if (all || veil == 2 + i) post += ", " + c.riddle;
            else if (i == 0 && before && !c.id.equals("unbroken")) pre = c.pre + ", ";
            else post += (a.id.equals("say") || post.contains(",") || body.endsWith(" with") ? ", " : " ") + c.post;
        }
        String out;
        int stop = body.indexOf(". ");                                                     // ("Kill it. Do not explain": the rest goes in the first)
        if (stop > 0) out = body.substring(0, stop) + post + body.substring(stop);
        else out = body + post;
        if (!pre.isEmpty()) out = pre + low(out);
        return out + ".";
    }

    /** Numbers said sideways (for "… times"). */
    static final Map<Integer, String> COUNTS = Map.of(2, "once for each of your hands", 3, "once for every side of a triangle", 4, "once for every leg of a chair", 5, "once for each Finger of the City",
            6, "once for every face of a block", 7, "once for each day of a week", 8, "once for every leg of a spider", 12, "once for every month", 13, "once more than the clock can strike");

    static final String[] ONES = {"zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen",
            "eighteen", "nineteen"}, TENS = {"", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety"};

    public static String words(int n) {
        if (n < 20) return ONES[n];
        if (n < 100) return TENS[n / 10] + (n % 10 == 0 ? "" : "-" + ONES[n % 10]);
        return ONES[n / 100] + " hundred" + (n % 100 == 0 ? "" : " and " + words(n % 100));
    }

    private static String low(String s) {
        return s.startsWith("I ") ? s : Character.toLowerCase(s.charAt(0)) + s.substring(1);
    }

    private static int pick(Random r, int... of) {
        return of[r.nextInt(of.length)];
    }

    private static Act weighted(Random r, int cruel, Ctx c) {
        int sum = 0;
        for (Act a : ACTS) if (cruel == 0 && a.cruel <= c.cruelty || cruel == 1 && a.cruel == 1) sum += a.weight;
        int k = r.nextInt(sum);
        for (Act a : ACTS) if ((cruel == 0 && a.cruel <= c.cruelty || cruel == 1 && a.cruel == 1) && (k -= a.weight) < 0) return a;
        throw new IllegalStateException();
    }

    /** What it really asks, with nothing sideways about it. */
    public static String plain(Prescript q) {
        StringBuilder b = new StringBuilder();
        for (Step s : q.steps) b.append(b.isEmpty() ? "" : " ").append(plain(q, s));
        if (!q.forbid.isEmpty()) b.append(' ').append(ban(q));
        return b.isEmpty() ? "Nothing." : b.toString();
    }

    public static String plain(Prescript q, Step s) {
        for (Act a : ACTS) {
            Noun n = a.id.equals(s.act()) ? NOUNS.get(a.nouns).stream().filter(x -> x.id.equals(s.target())).findFirst().orElse(null) : null;
            if (n != null) return sentence(new Random(0), a, n, s, -1).replace("{who}", q.who);
        }
        return "";
    }

    /** What it forbids, or "". */
    public static String ban(Prescript q) {
        return FORBID.getOrDefault(q.forbid, "").replace("{who}", q.who);
    }

    /** What's to be said aloud for {@code id}. */
    public static String line(String id, String who) {
        for (String g : new String[]{"line", "friendline"}) for (Noun n : NOUNS.get(g)) if (n.id.equals(id)) return n.one.replace("{who}", who);
        return "";
    }

    /** Every act and every thing it can be done to (the tour asks the game whether it knows them all). */
    public static Map<String, Set<String>> asked() {
        Map<String, Set<String>> m = new LinkedHashMap<>();
        for (Act a : ACTS) for (Noun n : NOUNS.get(a.nouns)) m.computeIfAbsent(a.id, x -> new java.util.TreeSet<>()).add(n.id);
        m.put("cond", new java.util.TreeSet<>(CONDS.keySet()));
        m.put("forbid", new java.util.TreeSet<>(FORBID.keySet()));
        return m;
    }
}
