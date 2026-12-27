"""The Fingers' advancement tabs: data/projectminecraft/advancement/<finger>/*.json, their words in en_us.json, and each tab's background.
All given from code (finger/FingerAdvancements), so every one's criterion is "done"; HAS: these also come with the thing itself."""
import json, os, random, re
from PIL import Image

RES = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources")
OUT = os.path.join(RES, "data", "projectminecraft", "advancement")
LANG = os.path.join(RES, "assets", "projectminecraft", "lang", "en_us.json")
BACK = os.path.join(RES, "assets", "projectminecraft", "textures", "gui", "advancements")

M = "projectminecraft:"
SLIP = lambda state: {"id": M + "index_slip", "components": {"minecraft:custom_data": {"state": state}}}
COILS = lambda n: {"id": M + "the_ring", "components": {"minecraft:custom_data": {"coils": n}}}
HAS = {
    "index/root": [M + "index_blindfold"],
    "middle/root": [M + "gold_chain_link"],
    "thumb/root": [M + "thumb_badge_1", M + "thumb_badge_2", M + "thumb_badge_3", M + "thumb_badge_capo"],
    "thumb/rifle": [M + "soldato_rifle"],
    "ring/root": [M + "blood_brush"],
}
# name: (parent, icon, frame, hidden, title, what it takes)
MIDDLE = {
    "root": (None, M + "gold_chain_link", "task", False, "The Middle", "Come by a link of their chain, or have your name written down."),
    "written": ("root", "minecraft:writable_book", "task", False, "Neatly, in Ink", "Give a Little Brother a reason to write your name down."),
    "tag": ("written", "minecraft:purple_dye", "task", False, "They Know Where You Sleep", "Have the Middle's tag sprayed on a wall by your bed."),
    "five": ("written", "minecraft:clock", "goal", False, "Handled Personally", "Reach a grudge of 5. Ricardo comes himself."),
    "ricardo": ("five", M + "middle_thread", "challenge", False, "Struck Out", "Beat Big Brother Ricardo."),
    "again": ("ricardo", "minecraft:shears", "task", False, "Over a Haircut", "Beat Ricardo again. A coupon of his calls him back."),
    "coupon": ("root", M + "hair_coupon", "task", False, "That Isn't Yours", "Pick a Hair Salon Coupon up off the ground."),
    "chain": ("root", "minecraft:gold_nugget", "task", False, "First Links", "Wind a stage of chain round your arm."),
    "full": ("chain", "minecraft:gold_block", "goal", False, "All One Person Can Carry", "Wind four stages of chain."),
    "ink": ("root", M + "enhancement_ink", "task", False, "Under the Skin", "Have a tattoo inked, from the chart."),
    "inked": ("ink", "minecraft:glow_ink_sac", "challenge", False, "Nowhere Left to Write", "Have all nine tattoos."),
    "book": ("root", M + "book_of_vengeance", "task", False, "Keeping Count", "Have a name go into your own Book of Vengeance."),
    "filled": ("book", "minecraft:enchanted_book", "goal", False, "Ten Times Over", "Bring a name in your Book to 10 stacks."),
    "brother": ("ricardo", M + "lcb_pda", "goal", True, "One of the Family", "Sync the Middle Big Brother into your LCB-PDA."),
    "six": ("brother", "minecraft:golden_leggings", "task", True, "Down to the Shins", "As the Big Brother, wind all six stages of chain."),
    "exterm": ("brother", "minecraft:mace", "challenge", True, "Complete, and Total", "As the Big Brother, use COMPLETE AND TOTAL EXTERMINATION!!!"),
}
THUMB = {
    "root": (None, M + "thumb_badge_1", "task", False, "The Thumb", "Come by a Thumb Badge, or to the Thumb's notice."),
    "bow": ("root", M + "thumb_fedora", "task", False, "Good Manners", "Crouch facing a Soldato, and have him tip his hat."),
    "salute": ("bow", M + "thumb_badge_3", "task", False, "As You Were", "Outrank a Soldato, and have him salute you."),
    "suit": ("salute", M + "thumb_coat", "goal", False, "Not a Crease", "Wear the whole Thumb suit."),
    "rifle": ("root", M + "soldato_rifle", "task", False, "Standard Issue", "Come by a Soldato's Rifle."),
    "brawl": ("root", "minecraft:shield", "task", False, "Not Your Quarrel", "Come across the Middle and the Thumb fighting."),
    "slight": ("root", "minecraft:feather", "task", False, "In the Ledger", "Get an Infraction to your name."),
    "sight": ("slight", "minecraft:spyglass", "task", False, "Known by Sight", "Reach 3 Infractions. Every Soldato comes for you."),
    "five": ("sight", "minecraft:campfire", "goal", False, "Come to Collect", "Reach 5 Infractions. Lei Heng comes himself."),
    "finish": ("five", M + "thumb_badge_capo", "challenge", False, "An Empty Seat", "Beat Lei Heng, and finish him."),
    "spare": ("five", "minecraft:poppy", "challenge", False, "Walk Away", "Beat Lei Heng, and spare him."),
    "debt": ("spare", "minecraft:gold_ingot", "goal", False, "Paid in Full", "Have Lei Heng pay back what he owes you."),
    "round": ("five", M + "tigermark_round", "task", False, "Fired at the Sky", "Beat Lei Heng again. A Tigermark Round calls him."),
    "capo": ("five", M + "lcb_pda", "goal", True, "Four Strokes", "Sync the Thumb East Capo IIII into your LCB-PDA."),
    "savage": ("capo", "minecraft:fire_charge", "task", True, "The Good Rounds", "As the Capo, load the Savage rounds."),
    "flurry": ("capo", M + "tiantui_blade", "challenge", True, "Perfected", "As the Capo, use the Perfected Flurry of Blades."),
}
RING = {
    "root": (None, M + "blood_brush", "task", False, "The Ring", "Come by a Blood Brush."),
    "blood": ("root", "minecraft:red_dye", "task", False, "Wet Paint", "Take something's blood on your brush."),
    "signed": ("blood", M + "blood_canvas", "task", False, "Somebody Has Noticed", "Paint a Canvas, and sign it."),
    "fail": ("signed", "minecraft:dead_bush", "task", False, "Derivative", "Get an F from the Students."),
    "copy": ("fail", "minecraft:map", "task", False, "Seen It Before", "Hand in a piece that's been judged already."),
    "third": ("fail", "minecraft:stone_sword", "task", False, "No Fourth Attempt", "Get three F's in a row. They don't come to talk."),
    "pass": ("signed", M + "corridor_pass", "task", False, "Good for One Walk", "Get a B+ or better from the Students."),
    "student": ("pass", COILS(1), "goal", False, "One Coil", "Get an A- or better, and be made a Student."),
    "suit": ("student", M + "ring_jacket", "task", False, "So Every Stain Shows", "Wear the whole Ring suit."),
    "docent": ("student", COILS(2), "goal", False, "Two Coils", "Take Rufo a new piece, and be made a Docent."),
    "maestro": ("docent", COILS(3), "challenge", False, "Three Coils", "Take her another, and be made a Maestro."),
    "corridor": ("pass", "minecraft:birch_door", "task", False, "Mind the Exhibits", "Go through a white door, into the Corridor."),
    "alarm": ("corridor", "minecraft:bell", "task", False, "Please Do Not Touch", "Set off the Corridor's alarm."),
    "rufo": ("corridor", M + "ring_thread", "challenge", False, "Out of the Frame", "Beat Rufo."),
    "invited": ("rufo", M + "gallery_invitation", "task", False, "Every One, Personally", "Call Rufo with a Gallery Invitation, and beat her."),
    "cracked": ("rufo", "minecraft:amethyst_shard", "task", True, "Hairline", "Beat Rufo while you wear her ring. It cracks."),
    "teacher": ("rufo", M + "lcb_pda", "goal", True, "Take the Class", "Sync the Ring Fauvist Docent into your LCB-PDA."),
    "palette": ("teacher", "minecraft:magenta_dye", "task", True, "All Three at Once", "Run Rouge, Bleu and Touche Hardie together on a foe."),
    "burst": ("teacher", M + "rufo_claw", "challenge", True, "What Runs Underneath", "As the Docent, use Burst Forth the Pulsing Crimson."),
}
PINKY = {
    "root": (None, M + "pinky_thread", "task", False, "The Pinky", "Finish Lei Heng. Someone writes your name down."),
    "hare": ("root", "minecraft:rabbit_foot", "task", False, "Something in the Grass", "Cut down a Mao Branch Hare."),
    "orders": ("hare", M + "mao_orders", "task", False, "Not Addressed to You", "Read the orders a beaten pack leaves."),
    "gossip": ("orders", "minecraft:emerald", "task", True, "Village Talk", "Hear a villager out about the new teacher."),
    "teacher": ("orders", "minecraft:book", "task", True, "A Quiet Life", "Find the new teacher, and speak with him."),
    "heard": ("teacher", "minecraft:lectern", "task", True, "Office Hours", "Hear his questions out to the end."),
    "challenge": ("teacher", "minecraft:red_carpet", "task", True, "Class Dismissed", "Challenge him for the Tiantui seat."),
    "zilu": ("challenge", "minecraft:bamboo", "task", True, "His Other Student", "Make Zilu fall back."),
    "yield": ("challenge", M + "tiangang_staff", "challenge", True, "An Answer That Holds", "Have Jia Qiu yield to you."),
    "again": ("yield", M + "unanswered_question", "task", True, "One More Question", "Have Jia Qiu yield again. An Unanswered Question calls him."),
    "staff": ("yield", "minecraft:paper", "task", True, "Rooted to the Spot", "Plant the Tiangang Star's Staff, and Bind a foe."),
    "bolus": ("yield", M + "jin_gang_bolus", "goal", True, "Bitter Roots", "Eat the Jin Gang Bolus."),
    "jingang": ("bolus", M + "jin_gang_case", "challenge", True, "Zhi, Yong and Ren", "Bring the Jin Gang Bolus to tier V."),
    "lord": ("yield", M + "lcb_pda", "goal", True, "Come Home", "Sync the Lord of Hongyuan into your LCB-PDA."),
    "blood": ("lord", "minecraft:redstone", "task", True, "Not Yet", "As the Lord, live through a blow that would kill you."),
    "four": ("lord", "minecraft:wheat", "goal", True, "Every Pack Answers", "Have the Mao, Wu, You and Si Adepts each answer you."),
    "carve": ("lord", M + "lord_guandao", "challenge", True, "In Petals", "As the Lord at tier III, Carve the Path at 2 Contamination."),
}
INDEX = {
    "root": (None, M + "index_blindfold", "task", False, "The Index", "Come by a Proselyte's Blindfold."),
    "favour": ("root", "minecraft:paper", "task", False, "A Favour for a Stranger", "Do what a lone Proselyte's slip says, for their sake."),
    "worn": ("root", "minecraft:ender_eye", "task", False, "You Can See Perfectly Well", "Put the blindfold on. You are one of them now."),
    "obeyed": ("worn", SLIP(1), "task", False, "To the Letter", "Obey a Prescript."),
    "unreadable": ("obeyed", "minecraft:ink_sac", "task", False, "You Do Not Know Why", "Obey a Prescript that nobody can read."),
    "cloak": ("obeyed", "minecraft:white_wool", "goal", False, "Ink at the Hem", "Obey 25 Prescripts, for the longest cloak."),
    "grace": ("obeyed", "minecraft:lapis_lazuli", "goal", False, "Nine Seals", "Reach 9 Grace."),
    "torn": ("worn", SLIP(2), "task", False, "Refused", "Tear up a Prescript."),
    "noticed": ("worn", SLIP(3), "task", False, "Hold Out Your Hand", "Reach 20 Karma. It has been noticed."),
    "atoned": ("noticed", "minecraft:candle", "task", False, "Back Where It Was", "Obey an atonement, and all of it is forgiven."),
    "proxy": ("noticed", "minecraft:iron_sword", "goal", False, "Written That Way Round", "Beat a Proxy who was sent for you."),
    "pattern": ("noticed", "minecraft:bell", "task", False, "Out of the Pattern", "Reach 100 Karma. All three Proxies are coming."),
    "three": ("pattern", "minecraft:netherite_sword", "challenge", False, "As Many Nights as It Takes", "At 100 Karma, beat Esther, Hubert and Gloria."),
    "loom": ("grace", "minecraft:deepslate_brick_stairs", "task", True, "Do Not Mention It to the Ground", "Take the stairs that were not there before."),
    "yan": ("loom", M + "index_card", "challenge", True, "For a Moment, Nothing Is Written", "Beat Yan."),
    "again": ("yan", M + "unsent_prescript", "task", True, "Return to Sender", "Call Yan back with an Unsent Prescript, and beat him again."),
    "forged": ("yan", M + "forgers_stamp", "task", True, "Very Nearly Right", "Forge yourself a Prescript."),
    "messenger": ("yan", M + "lcb_pda", "goal", True, "You Never Once Asked", "Sync the Index Messenger into your LCB-PDA."),
    "lock": ("messenger", M + "locked_greatsword", "task", True, "Four of Six", "Open the Locked Greatsword."),
    "distort": ("messenger", "minecraft:heart_of_the_sea", "challenge", True, "Nobody Orders You Now", "At 9 Grace, let a killing blow distort you."),
}
TABS = {"index": INDEX, "middle": MIDDLE, "thumb": THUMB, "ring": RING, "pinky": PINKY}


def files(tab, all):
    out = os.path.join(OUT, tab)
    os.makedirs(out, exist_ok=True)
    for old in os.listdir(out):
        if old[:-5] not in all:
            os.remove(os.path.join(out, old))
    for name, (parent, icon, frame, hidden, _, _) in all.items():
        key = "advancements.projectminecraft." + tab + "." + name
        d = {"icon": icon if isinstance(icon, dict) else {"id": icon}, "title": {"translate": key + ".title"}, "description": {"translate": key + ".description"}}
        a = {}
        if parent:
            assert parent in all, (tab, name)
            a["parent"] = M + tab + "/" + parent
        else:
            d["background"] = M + "textures/gui/advancements/" + tab + ".png"
            d["show_toast"] = d["announce_to_chat"] = False
        if frame != "task":
            d["frame"] = frame
        if hidden:
            d["hidden"] = True
        a["display"] = d
        a["criteria"] = {"done": {"trigger": "minecraft:impossible"}}
        has = HAS.get(tab + "/" + name)
        if has:
            a["criteria"]["has"] = {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": has if len(has) > 1 else has[0]}]}}
            a["requirements"] = [["done", "has"]]
        if frame == "challenge":
            a["rewards"] = {"experience": 100}
        with open(os.path.join(out, name + ".json"), "w", encoding="utf-8", newline="\n") as f:
            json.dump(a, f, indent=2)
            f.write("\n")


def words():
    with open(LANG, encoding="utf-8", newline="") as f:
        s = f.read()
    nl = "\r\n" if "\r\n" in s else "\n"
    s = s.replace("\r\n", "\n")
    s = re.sub(r'  "advancements\.projectminecraft\.(%s)\.[^\n]*\n' % "|".join(TABS), "", s)
    new = "".join(f'  "advancements.projectminecraft.{t}.{n}.{k}": {json.dumps(v, ensure_ascii=False)},\n' for t, all in TABS.items() for n, x in all.items()
                  for k, v in (("title", x[4]), ("description", x[5])))
    at = s.index('  "screen.projectminecraft.index.pick":')
    s = s[:at] + new + s[at:]
    json.loads(s)
    with open(LANG, "w", encoding="utf-8", newline="") as f:
        f.write(s.replace("\n", nl))


def cloth(tab, seed, base, coarse, dye):
    """A 32x32 weave that tiles: {@code dye(x, y, over)} gives a thread's own colour, or None for the cloth's."""
    n, r = 32, random.Random(seed)
    im = Image.new("RGB", (n, n))
    for y in range(n):
        for x in range(n):
            over = (x // coarse + y // coarse) % 2 == 0
            v = (1.12 if over else 0.86) * (0.95 + 0.1 * r.random()) * (1.08 if (x if over else y) % 2 == 0 else 0.94)
            c = dye(x, y, over) or base
            im.putpixel((x, y), tuple(min(255, int(k * v)) for k in c))
    os.makedirs(BACK, exist_ok=True)
    im.save(os.path.join(BACK, tab + ".png"))


def index(x, y, over):
    """Blue-black, with the loom's pale threads let into it."""
    if y == 14 and not over:
        return 34, 52, 92
    if x in (6, 22):
        return (44, 70, 122) if over else (26, 40, 72)
    if x in (7, 23):
        return 11, 14, 24


def middle(x, y, over):
    """Purple-black, a fine gold chain hung down it."""
    k, s = y % 8, x - 11
    if (k in (0, 5) and s in (1, 2)) or (k in (1, 2, 3, 4) and s in (0, 3)):
        return (168, 128, 48) if s < 2 else (112, 80, 30)
    if k in (6, 7) and s in (1, 2):
        return (196, 156, 70) if s == 1 else (124, 90, 34)
    if (k in (1, 2, 3, 4) and s in (1, 2, 4)) or (k in (6, 7) and s in (0, 3)):
        return 18, 10, 26


def thumb(x, y, over):
    """Dark red suiting, a gold pinstripe and a shadow by it."""
    if x % 16 == 5:
        return (150, 110, 52) if y % 4 else (96, 66, 34)
    if x % 16 == 6:
        return 32, 8, 10


SPOTS = [(6, 7, 3.1, (134, 30, 34)), (9, 11, 1.4, (134, 30, 34)), (22, 20, 2.7, (36, 74, 112)), (25, 16, 1.2, (36, 74, 112)), (14, 26, 1.8, (158, 122, 44)), (28, 4, 1.0, (134, 30, 34))]


def ring(x, y, over):
    """Unbleached canvas, spotted."""
    for cx, cy, r, c in SPOTS:
        dx, dy = min(abs(x - cx), 32 - abs(x - cx)), min(abs(y - cy), 32 - abs(y - cy))
        if dx * dx + dy * dy < r * r:
            return c


def pinky(x, y, over):
    """Black lacquer red cloth with a gold fret."""
    k, l = x % 16, y % 16
    if (l == 2 and 2 <= k <= 13) or (k == 2 and 2 <= l <= 13) or (l == 13 and 2 <= k <= 10) or (k == 10 and 6 <= l <= 13) or (l == 6 and 6 <= k <= 10) or (k == 6 and 6 <= l <= 9):
        return 96, 66, 30


for t, all in TABS.items():
    files(t, all)
    assert len({json.dumps(x[1]) for x in all.values()}) == len(all), "two the same icon in " + t
words()
cloth("index", 9, (17, 22, 36), 2, index)
cloth("middle", 4, (36, 20, 50), 2, middle)
cloth("thumb", 5, (58, 16, 18), 1, thumb)
cloth("ring", 6, (112, 104, 92), 1, ring)
cloth("pinky", 7, (44, 12, 14), 2, pinky)
print({t: len(a) for t, a in TABS.items()})
for t, all in TABS.items():
    for n, x in all.items():
        if len(x[5]) > 62:
            print(len(x[5]), t, n)
