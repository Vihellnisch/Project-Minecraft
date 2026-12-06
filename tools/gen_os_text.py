"""
LC-OS's text (the facility PC's screen) and the names for the PC, the tap, the drink and its effect, written into
lang/en_us.json under os.projectminecraft.* and the usual keys.

Text marks, one per paragraph: "#" a heading, "!" a warning, ">" dim, "-" a bullet. "{}" is a value filled in by the
screen; a plain "%" is written as itself (escaped here for the formatter).

Run: python tools/gen_os_text.py
"""
import json
import os

LANG = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'projectminecraft', 'lang', 'en_us.json')
P = 'os.projectminecraft.'

T = {}


def put(key, text):
    T[P + key] = text.strip('\n').replace('%', '%%').replace('{}', '%s')


# ------------------------------------------------------------------ the shell
for i, line in enumerate([
    'LOBOTOMY CORPORATION  -  BRANCH TERMINAL',
    'LC-OS v3.1.7  (c) L Corp. Unauthorised access is recorded.',
    'Memory check ........ 4096K OK',
    'Qliphoth monitor .... OK',
    'Enkephalin line ..... OK',
    'Containment net ..... DEGRADED (3 of 9 sensors)',
    'Records ............. MOUNTED READ-ONLY',
    'Sephirah link ....... NO RESPONSE',
    'Starting desktop...',
]):
    put(f'boot.{i}', line)

for k, v in {'abnos': 'Abnormalities', 'manual': 'Work Manual', 'ego': 'E.G.O', 'upgrades': 'Upgrades', 'logs': 'Logs', 'facility': 'Facility', 'cams': 'Cameras'}.items():
    put('folder.' + k, v)

put('unknown', 'NO RECORD')
put('unknown.unit', 'No work has been logged with this abnormality. Work with it once and its file opens.')
put('unknown.tool', 'A tool abnormality with no logged use. Use it once and its file opens.')
put('unknown.siltcurrent', 'Something out at sea. No encounter on file.')
put('unknown.fluchschutze', 'Something on a red war front, far inland. No encounter on file.')
put('unknown.blubbering_toad', 'Something crying deep underground. No encounter on file.')
put('risk', 'Risk:')
put('damage', 'Damage: {} ({})')
put('qliphoth.max', 'Qliphoth: {}')
put('observation', 'Observation')
put('works', '{} works')
put('card.qliphoth', 'Qliphoth')
put('card.damage', 'Damage')
put('card.rates', 'SUCCESS RATES')
put('card.locked', 'LOCKED')
put('observation.max', 'complete')
put('observation.next', 'next at {}')
put('beaten', 'Suppressed at least once.')
put('redacted', '[REDACTED: Observation Level {}]')
for k, v in {'what': 'Overview', 'work': 'Work', 'materials': 'Materials', 'qliphoth': 'Qliphoth & Breach', 'suppression': 'Suppression', 'notes': 'Field Notes'}.items():
    put('section.' + k, v)
for k, v in {'what': 'Info', 'work': 'Work', 'materials': 'Items', 'qliphoth': 'Breach', 'suppression': 'Suppress', 'notes': 'Notes'}.items():
    put('tab.' + k, v)
for k, v in {'none': 'None', 'very_low': 'Very Low', 'low': 'Low', 'common': 'Common', 'high': 'High', 'very_high': 'Very High'}.items():
    put('rate.' + k, v)
put('recall', 'RECALL')

# ------------------------------------------------------------------ the abnormalities
ABNOS = {
    'onesin': {
        'name': 'One Sin and Hundreds of Good Deeds', 'code': 'O-03-03', 'risk': 'ZAYIN',
        'what': '''
A skull in a crown of thorns, nailed to a cross, floating in the chapel of the first unit. The first abnormality this company ever contained. It has never breached.
>It seems to listen. Employees report feeling lighter after a session.''',
        'work': '''
Insight and Attachment take best. A Good result brings its benediction: bad effects lifted and a short Regeneration. A perfect work blesses everyone in the ruin.
Now and then a choir chants in the chapel. Nothing to worry about.''',
        'materials': '''
- Spoken Sin: Good work 30%, Normal 12.5%.
- Thorn of the Crown: only a perfect work (15 of 15 boxes), 34%. That's why Sins pile up and Thorns don't: aim for perfect Insight or Attachment.
- Crown of Thorns (gift): Good work from Observation 1, 10%.
>Fifteen Good works in a row without a gift and the next one brings it.
#Recipes
- Display figure (terminal, Obs 1): 1 Thorn
- Trousers (machine, Obs 2): 4 Sins
- Suit (machine, Obs 2): 5 Sins, 1 Thorn
- Penitence (machine, Obs 3): 4 Sins, 2 Thorns
>Material Recovery (Upgrades) raises every chance here by a quarter per level.''',
        'qliphoth': '''
It has no counter and does not breach.
#Confess
While another abnormality is loose in the ruin, its works turn into Confess. A Confess always succeeds and purges the breach: Scorched Girl calms, the Mountain loses a ball and takes more damage.''',
        'suppression': '''
Nothing to suppress: it never leaves the chapel.
>Its E.G.O comes from its materials: see Materials.''',
        'notes': '''
!A perfect Insight work, very rarely, confesses something that should have stayed buried. The lights go out and the confessor forgets six levels of experience.
>If you're carrying levels you can't afford to lose, take Attachment instead.''',
    },
    'scorched': {
        'name': 'Scorched Girl', 'code': 'F-01-02', 'risk': 'TETH',
        'what': '''
A girl burnt to charcoal with a lit match through her chest, cowering in the corner of unit 4. She cries while you work.''',
        'work': '''
Insight takes best, then Repression and Instinct. Attachment is the worst and gets worse the better you know her. A failed box burns you.
>Her scribbles on the walls grow wilder as her counter drops.''',
        'materials': '''
- Burnt Match: Good work 30%, Normal 12.5%; 2 to 3 more when she's suppressed.
- Ashes of Warmth: only from suppressing her, 35%. You'll have to let her out.
- A lit match (gift): Good work from Observation 2, 10%.
>Fifteen Good works in a row without a gift and the next one brings it.
#Recipes
- Display figure (terminal, Obs 1): 2 Matches
- Trousers (machine, Obs 3): 5 Matches
- Suit (machine, Obs 3): 6 Matches, 1 Ashes
- Fourth Match Flame (machine, Obs 4): 6 Matches, 2 Ashes
>Material Recovery (Upgrades) raises every chance here by a quarter per level.''',
        'qliphoth': '''
Counter 2. A Normal result lowers it half the time, a Bad one 70% of the time.
#Breach
She marks someone in the ruin (a burning match over their head, never someone at work) and walks slowly to them. About five blocks away she ignites for five seconds and then explodes: heavy Red damage in six blocks, other loose abnormalities included. With no one to mark she explodes in the main room.''',
        'suppression': '''
She has 60 health and is frail: magic and armour-piercing hurt her double, plain blows half. Kill her before she reaches her mark for 100 PE and her drops.
One Sin's Confess calms her.''',
        'notes': '''
Run away from her mark, not toward the main room: the explosion doesn't break blocks, but walls do stop it.
>Someone scratched four matches into unit 4's door. Three of them are struck.''',
    },
    'freischutz': {
        'name': 'Der Freischütz', 'code': 'F-01-69', 'risk': 'HE',
        'what': '''
The sealed unit holds a hunter in a long coat who always hits what he aims at. He will make a deal with anyone who pays.''',
        'work': '''
Repression takes best once you know him; Insight is steady.
#Request
Pay PE, look through his scope and name a target: his bullet comes out of a magic circle and pierces it. Every seventh Request goes where he pleases (anywhere in the ruin) and costs a Qliphoth point.''',
        'materials': '''
Work gives nothing to extract from: everything comes from beating him (Suppress at his console).
- Magic Bullet Shell: 3 to 5 each time he's beaten.
- Dark Flame Ember: 1 to 2 each time.
- Darkflame Pipe (gift): your first seventh Request; after that Good work from Observation 2, 10% (15% at Observation 4).
>Fifteen Good works in a row without a gift and the next one brings it.
#Recipes
- Display egg (terminal, once beaten): 1 Shell
- Suit (machine): 3 Shells
- Magic Bullet (machine): 4 Shells, 2 Embers
>Material Recovery adds a Shell per level.''',
        'qliphoth': '''
Counter 3, lowered by Bad results. At 0 he fires a shot straight across the ruin along a line you can see coming: get off it.''',
        'suppression': '''
Use Suppress at his console (twice to confirm). The doors lock and the lamps go blue while he fires his eight bullets in turn across the ruin from magic circles. Hit him in his windows to fill his stagger bar (seven segments). Down to three, his Dark Flame burns everyone in the ruin.
Beaten: his egg, PE and his materials. He stands again after a few days.''',
        'notes': '''
A player's first seventh Request earns his pipe, the Darkflame Pipe gift.
>His other self walks a red war front far from here. The records call it Der Fluchschütze. Bring a shield.''',
    },
    'dreaming': {
        'name': 'The Dreaming Current', 'code': 'T-02-71', 'risk': 'WAW',
        'what': '''
A little shark the size of a great white, who sees the ocean only through candy. He sits on a rug in a child's room painted with the sea.''',
        'work': '''
Instinct and Attachment work. Insight always fails. Hold a candy during Attachment (grape is his favourite).''',
        'materials': '''
- Candy Wrapper: Good work 25%, Normal 12.5%.
- Dream Bubble: Good work 6.25%. Rare: suppressing him is faster.
- Bent Needle: only from suppressing him, 2 to 4.
- Suppressed, he also drops 3 to 5 Wrappers and 1 to 3 Bubbles.
- A rainbow bubble (gift): Good work from Observation 2, 10% (15% at Observation 4).
>Fifteen Good works in a row without a gift and the next one brings it.
#Recipes
- Display figure (terminal, Obs 1): 1 Bubble
- Trousers (machine, Obs 3): 5 Wrappers, 1 Needle
- Suit (machine, Obs 3): 6 Wrappers, 1 Bubble
- Ecstasy (machine, Obs 4): 4 Needles, 2 Bubbles, 3 Wrappers
>Material Recovery (Upgrades) raises every chance here by a quarter per level.''',
        'qliphoth': '''
Counter 2, lowered by Bad results, and by finishing a work on low health or hungry.
#Breach
He swims out into the ruin, casting, then charges in straight lines down the halls, leaving a rainbow sea that spreads until the facility drowns. Its pools drug you: slowed, hurt, and fed.''',
        'suppression': '''
600 health. Weak to melee and arrows, resists magic.
Suppressed: 400 PE and his drops.''',
        'notes': '''
Stay out of the lanes when he winds up. Keep fed before you work with him.''',
    },
    'mountain': {
        'name': 'Mountain of Smiling Bodies', 'code': 'T-01-75', 'risk': 'ALEPH',
        'what': '''
A ball of fused, smiling bodies curled up at the bottom of unit 5, an eight-deep pit. Anything that dies in this ruin leaves a heap of remains for five minutes. It wants them.''',
        'work': '''
Only the experienced can work with it. Under experience level 15 every box fails; 15+ is 40%, 25+ 50%, 35+ 55%. Only Instinct and Repression. A failed box withers you.''',
        'materials': '''
- Melted Face: Good work 30%, Normal 12.5%; 2 to 3 more when it's suppressed.
- Sorrowful Smile: only from suppressing it, 35%.
- A white melted face (gift): Good work from Observation 3, 5%.
>Fifteen Good works in a row without a gift and the next one brings it.
#Recipes
- Display figure (terminal, Obs 1): 2 Faces
- Trousers (machine, Obs 4): 5 Faces
- Suit (machine, Obs 4): 6 Faces, 1 Smile
- Smile (machine, Obs 4): 8 Faces, 2 Smiles
>Material Recovery (Upgrades) raises every chance here by a quarter per level.''',
        'qliphoth': '''
Counter 2, lowered by a Bad result, by starting a work hurt, by a worker dying at its console, and by every 10 deaths in the ruin. At 1 it stirs and murmurs.
#Breach
It grows its first ball, bursts out through the window and hunts the remains. Every three it eats it grows another ball (healed, stronger, slower), up to three. One ball bites; two roar at everything in sight; three slam, sweep their tail and climb into a tower to vomit acid. At dawn it crawls home.''',
        'suppression': '''
Only its front ball can be hurt (plain blows +20%, magic and wither -20%). Hurt below the level under it, it loses a ball; at its last it collapses: 600 PE and its drops, and it reforms in its pit.
One Sin's Confess tears a ball off.''',
        'notes': '''
Clear the remains before it breaches. Every corpse you leave is food.''',
    },
    'siltcurrent': {
        'name': 'Dream-Devouring Siltcurrent', 'code': 'T-02-21-06', 'risk': 'WAW',
        'what': '''
A blind abyssal fish the size of a whale, a fan of fluorescent tubes in its back. It has no unit. It sleeps under the Siltcurrent Reef, an island of blue silt out at sea.''',
        'work': '''
No work: it is met in the field. Step into the reef's arena and it surfaces.''',
        'materials': '''
All from beating it at the reef:
- Siltcurrent Scale: 5 to 8.
- Fluorescent Shard: 5 to 9.
- Abyssal Tube: always the first time, then 35%.
#Recipes (once beaten)
- Display egg (terminal): 1 Scale
- Cap (machine): 3 Scales, 1 Shard
- Coat (machine): 5 Scales, 2 Shards
- Trousers (machine): 4 Scales
- Blind Obsession (machine): 6 Scales, 1 Tube, 4 Shards
- Gift, six tubes (machine): 2 Tubes, 6 Shards
>Material Recovery (Upgrades) raises every chance here by a quarter per level.''',
        'qliphoth': '''
It floods the arena; without a way to breathe you run out of air, slow and Sink (five stacks burst). It swims through the ground (only its tubes show) and surfaces to headbutt, pound and sweep. The sweep throws up flotsam that only a heavy blow breaks.''',
        'suppression': '''
Break its tubes for Expanding Oxygen (everyone breathes and crits). Every third surfacing it charges: put flotsam in its way and it crashes; three crashes stagger it. 800 health.
Beaten: its egg, scales and shards. It hatches again after three days.''',
        'notes': '''
>Ishmael's anchor, Blind Obsession, is in the E.G.O folder.''',
    },
    'fluchschutze': {
        'name': 'Der Fluchschütze', 'code': 'F-01-69 (other)', 'risk': 'WAW',
        'what': '''
The hunter's other self: a soldier on his mound in the middle of the Smoke War Front, a trench-cut plain under a red sky, far from any ruin. He has no unit and never had one.''',
        'work': '''
No work: he is met in the field. Step into the ring round his mound and he turns to you.''',
        'materials': '''
All from beating him:
- Spent Fell Cartridge: 4 to 7.
- Scorched Uniform Scrap: 2 to 4.
- Crimson Flame Wisp: 1 to 2.
- Torn Memory: always the first time, then 35%.
- G Corp. Dog Tag: from his old soldiers, when you kill them yourself (not him).
- His pendant, and the Torn Bandolier if the pendant never opened.
#Recipes (once beaten)
- Display egg (terminal): 1 Wisp
- Scarf (machine): 2 Wisps, 2 Scraps
- Greatcoat (machine): 4 Scraps, 3 Dog Tags
- Fell Bullet (machine): 5 Cartridges, 1 Torn Memory, 2 Wisps''',
        'qliphoth': '''
Every shot shows a red aim line first: it follows you, then locks just before he fires. Step off it. Blocks and sandbags stop his rounds, except his heavy shots.
#His soldiers
At three quarters he calls old G Corp. soldiers out of the mud and raises a shield with five Targeting Settings. He marks his own soldiers and shoots through them: a soldier killed by his hand bursts.''',
        'suppression': '''
Win clashes (hit him hard while he aims See Through Defenses) and kill his marks yourself to strip his settings. With none left he staggers and his shield breaks.
Paralysed or staggered, use him empty-handed to show him his pendant.
Beaten: he burns down and stands again some days later.''',
        'notes': '''
>Fight from cover. Bring friends: the closest takes his spread, the farthest his long shot.''',
    },
    'blubbering_toad': {
        'name': 'Blubbering Toad', 'code': 'T-01-23-04', 'risk': 'ZAYIN',
        'what': '''
A toad the size of a house, stone-skinned and crystal-backed, its eyes hung on bundles of cords. It has no unit. It sits crying in a dark dome deep under the land; a winding tunnel climbs from it to a resin-rimmed hole in the ground.''',
        'work': '''
No work: it is met in the field. Come within 16 blocks, or hit it, and it wakes.
#Sit and wait
Sneak up empty-handed and stay crouched beside it for 10 s instead: it wakes, weeps, and offers you a Melted Eyeball, once.''',
        'materials': '''
All from beating it in its cave:
- Gloom Resin: 4 to 7.
- Crystal Wart: 2 to 4.
- Venomous Skin: 2 to 3.
- Melted Eyeball (its gift): always the first time, then 35%.
#Recipes (once beaten)
- Display egg (terminal): 1 Crystal Wart
- Crown (machine): 2 Skins, 1 Wart
- Suit (machine): 3 Skins, 3 Resin
- Leggings (machine): 3 Skins, 1 Resin
- Boots (machine): 2 Skins
- Cavernous Wailing (machine): 6 Resin, 3 Warts, 2 Skins''',
        'qliphoth': '''
Its body shrugs off blows while its eyes are up (half with both, three quarters with one). It lashes its tongue up to 10 blocks, smashes an eye down ahead (harder for every Sinking on you), gushes resin at whoever sinks deepest, sweeps, or grabs you with its tongue, gulps and spits you out.
#Eyeball Weight
Both eyes rise trembling, then slam a wide circle and double everyone's Sinking. Hit it hard enough in the wind-up and it fails: Fragile 8 s.
#Croohoo
Hurt quickly, it cries: guarded 3 s, everyone near nauseous. With no eyes left it rears and wails every 45 s: deal 40 damage in 5 s to stagger it, or everyone Sinks 5 and the dark closes in.''',
        'suppression': '''
Break its eyes first: each has 90 health of its own, and a broken one splashes Blue Resin (everyone Sinks 2) and makes it reel 4 s. Its body has 500.
Leave it alone 30 s and it heals, grows its eyes back and sleeps.
Beaten: it shrinks into its egg, still crying, and hatches again after three days.''',
        'notes': '''
>Sinking is what kills you here: keep it low before Eyeball Weight lands.
>Its E.G.O, Cavernous Wailing, is in the E.G.O folder.''',
    },
    'old_faith': {
        'name': 'Old Faith and Promise', 'code': 'T-09-97', 'risk': 'ZAYIN',
        'what': '''
A marble orb on ropes, two jigsaw lizards clinging to it. Unit 6. A tool: it has no console.''',
        'work': '''
Right-click it with a weapon, tool or armour piece to load it, then shift-right-click to begin. It costs 3 levels (5 for every try after, 10 if an enchantment is already past its limit).
Faith kept: the item comes back a tier higher, or one enchantment a level higher, past the vanilla limit too. Betrayed: the item is gone.''',
        'qliphoth': '''
Odds: 75%, 60%, 45%, 30%, 18%, then 10% for every try after that (10% less past the limit). Every success adds Faith to the item.''',
        'materials': '''
No materials of its own. Its portable copy is made from ordinary things:
- Portable copy (terminal, used 5 times): 2 lapis blocks, 6 gold ingots, 4 amethyst shards, 1 lead, 300 PE''',
        'suppression': '''
Nothing to suppress: a tool never breaches.''',
        'notes': '''
!Never load something you can't bear to lose.''',
    },
    'backward_clock': {
        'name': 'Backward Clock', 'code': 'D-09-104', 'risk': 'WAW',
        'what': '''
A clock that runs the wrong way. Unit 7. A tool: it has no console.''',
        'work': '''
Wind it to rewind every breach in the world at once: no reward, as if they never happened. The portable copy also undoes a raid near it.''',
        'qliphoth': '''
Once a day. It costs half your health, 5 levels and two minutes of Rewound (no natural regeneration).''',
        'materials': '''
No materials of its own. Its portable copy is made from ordinary things:
- Portable copy (terminal, wound once): a clock, 8 copper ingots, 6 mangrove planks, 4 redstone, 500 PE''',
        'suppression': '''
Nothing to suppress: a tool never breaches.''',
    },
}
for a, d in ABNOS.items():
    for k, v in d.items():
        put(f'abno.{a}.{k}', v)

EGO = {
    'onesin': '''
#Penitence (weapon)
A mace, his cross and skull on a haft. Mostly White blows that build Penitence. Right-click for Skullbuster, an overhead smash that spends it on healing you and your allies (Serious Skullbuster at 15+).
#Suit and trousers
Less White, Red and Black damage, more Pale. The coat sometimes heals you when hit.
#Gift: Crown of Thorns
Slow healing, better work with him.
#Resonance (all of it)
Confession on B, a great white flash on Serious Skullbuster, and whoever strikes you is marked a Sinner.''',
    'scorched': '''
#Fourth Match Flame (weapon)
The cannon, in both hands: one blazing match-shot down your aim that bursts where it strikes and sets everything alight. Reloads in 3 s.
#Suit and trousers
A black suit and red tie under a burnt white jacket. Less Red, more Black and Pale; with the coat, fire hurts half as much.
#Gift: a lit match
Held in the teeth. +2 hearts.
#Resonance
Mark of the Match, Warmth, and Strike the Match on B: three burning strikes.''',
    'freischutz': '''
#Magic Bullet (weapon)
A rifle: butt-stroke, shots, and charged Magic Bullets that set Dark Flame. The count goes 1 to 7, and the seventh is his.
#Suit
His long coat.
#Gift: Darkflame Pipe
From your first seventh Request.
#Together
Suit, pipe and rifle: his E.G.O.''',
    'dreaming': '''
#Ecstasy (weapon)
His head worn as a gauntlet, spitting candy bubbles (6 shots, then a reload). Every 5th is a Grape, every 6th leaves a Rainbow Sea.
#Suit and trousers: Seeing the Ocean
A blow that would leave you under 30% makes it dream: 5 s of half damage and homing bubbles, then a crash.
#Gift: a rainbow bubble
No Nausea, slow saturation.
#Resonance
Bubbles sometimes curse what they hit; B dashes 5 blocks through everything.''',
    'mountain': '''
#Smile (weapon)
A hammer with the Mountain's head. Blows slow; 30% of them slam the ground. Each kill feeds you, up to 10 a day.
#Suit and trousers
A heavy black coat studded with faces. Black -80%, Red and White -50%. It eats the remains you walk over.
#Gift: a melted face
+2 hearts and a little food now and then.
#Resonance
Consume corpses to grow up to three stages a day: Horrid Screech on B, then Putrid Vomit.''',
    'siltcurrent': '''
#Blind Obsession (weapon)
Ishmael's anchor. A heavy sweeping swing; right-click throws it to hook a creature or a block. Hits build Charge; at 10 you light up and Sink what you hit.
#Uniform (cap, coat, trousers)
An admiral's jacket. Born of the Deep: under water you breathe, see and move as on land.
#Gift: six tubes
You and your allies breathe under water; a heavy blow shatters a tube instead of hurting you.
#Resonance
Ishmael's E.G.O on B: tubes grow out of every enemy near, then the anchor comes round.''',
    'fluchschutze': '''
#Fell Bullet (weapon)
His rifle and his curse, from his materials at the Extraction machine.
#Scarf and Greatcoat
His uniform, scorched.
#Display egg
At the Extraction terminal.''',
    'blubbering_toad': '''
#Cavernous Wailing (weapon)
A long maul, a boulder of its rock in resin. Each blow adds Tremor. Right-click (Hong Lu's): your next blow sets a resin bubble on what you hit; strike it again and it bursts. Sneak + right-click (Sinclair's): a bubble swells round you and bursts outward.
#Crown, suit, leggings and boots
Each piece: -15% White, -10% Red, -8% Black. Tear Film (the suit): while something shields you, blows hurt a quarter less.
#Gift: Melted Eyeball
A heavy blow steels you and weakens what struck you. Your blows add a Tremor.
#Resonance
Endless Croohoo: hostile things near you dig and move slower. Reverb on B: every Tremor near bursts and the croak strikes them (true damage, more for each debuff), then stuns them.
#Display egg
At the Extraction terminal.''',
    'old_faith': '''
#Portable copy
Carry the orb with you. It keeps every rule of the one in unit 6.''',
    'backward_clock': '''
#Portable copy
Wind it anywhere. It also undoes a raid near it.''',
}
for a, v in EGO.items():
    put('ego.' + a, v)

# ------------------------------------------------------------------ the work manual
MANUAL = {
    'works': ('01 Work types', '''
#The four works
- Instinct: food, cleaning, the body's needs.
- Insight: tidying the unit, checking the equipment.
- Attachment: company, conversation, play.
- Repression: discipline. Sometimes the only thing it respects.
Each abnormality takes each work differently. Its file lists the rates you've learned.
#Doing a work
Pick a work at the console beside its unit and stay within a few blocks while the boxes fill. Walk away and the rest of the work fails.'''),
    'results': ('02 Boxes, results, PE', '''
A work is 15 boxes. Each box rolls the work's success rate. A failed box hurts.
- Good: 12 or more boxes. Normal: 7 to 11. Bad: fewer.
Every good box puts Enkephalin (PE) in the tanks and gives you a little experience; a Good result gives a bonus.
PE is the whole world's. Every tank shows it and every terminal spends it.'''),
    'qliphoth': ('03 The Qliphoth counter', '''
Each abnormality has a Qliphoth counter, shown on its console. Bad results lower it (each has its own rules). At 0 it breaches, or worse.
After a breach is dealt with the counter is full again.
>The Qliphoth Stabilizer upgrade can keep a counter from dropping.'''),
    'observation': ('04 Observation levels', '''
Every work done on an abnormality, by anyone in the world, raises its observation:
- Level 1 at 2 works, 2 at 5, 3 at 9, 4 at 14.
Higher levels reveal its work rates, improve them (+5% at levels 2 and 4), speed the boxes up and open its file here. Extraction needs them too.'''),
    'breaches': ('05 Breaches & suppression', '''
A breached abnormality leaves its unit. Each one breaches its own way: read its file.
Suppress it (kill it, or whatever it needs) for PE and its materials. It reforms in its unit after a while.
#Breaching on purpose
Every console of an abnormality with a counter has a Suppress button. Press it twice and it breaches right away, as if its counter hit 0: the way to farm the materials only a suppression drops.
One Sin's Confess works on most breaches. The Backward Clock rewinds them all.
!Lamps going blue means a suppression is under way. Don't leave the ruin mid-fight: it counts as a loss.'''),
    'extraction': ('06 Extraction', '''
E.G.O is made from an abnormality's materials and PE:
- Weapons and suits: the Extraction machine in the Extraction Department. Load the materials, pump the PE, wait.
- Display figures, eggs and the tools' portable copies: the Extraction terminal facing the tank.
Each needs an observation level, the abnormality beaten, or a tool used enough. Its file's Materials section says where each part comes from.
>Material Recovery (Upgrades) makes materials drop more often.'''),
    'requests': ('07 Requests', '''
Some abnormalities grant Requests instead of work. Der Freischütz takes PE for a bullet aimed at anything you name through his scope.
The price is a tenth of the world's PE (at least 10).'''),
    'tap': ('08 Enkephalin for staff', '''
The tap beside this terminal fills a glass bottle with refined Enkephalin from the tanks.
- The first drink heals a lot, with Regeneration and Absorption. Each one after heals less.
- Each drink adds a stack of Intoxication. One wears off every two minutes.
- 3 stacks: nausea. 4: slowness and weakness. 6: blackouts and a pounding heart.
!8 stacks stop your heart. Milk does nothing for it.
>The Refinery upgrade makes it cleaner.'''),
}
for k, (title, body) in MANUAL.items():
    put(f'manual.{k}.title', title)
    put(f'manual.{k}.body', body)

# ------------------------------------------------------------------ logs
put('log.live.title', 'facility.log')
put('log.live.empty', 'Nothing logged yet.')
LOGS = {
    'memo': ('memo_records.txt', '''
#MEMO - Records Team
To all departments.
The records room's terminal is now the only working link to the branch network. Please stop leaving coffee on the keyboard.
Paper records have been moved to the shelves on the south wall. Several boxes were found empty. If you took them, return them. We will not ask why.
>- R.'''),
    'incident': ('incident_T-01-75.txt', '''
#INCIDENT REPORT  T-01-75
Classification: ALEPH. Status: contained (pit, unit 5).
Twelve employees were lost in the main room during the last breach. Their remains were not recovered in time.
The Mountain returned to its pit at dawn with a third ball.
Recommendation: remains are to be cleared from the floor within five minutes of any death. No exceptions.
!Addendum: no one has been assigned to clear them.'''),
    'notice': ('notice_enkephalin.txt', '''
#NOTICE - Personnel
Drinking from the Enkephalin line is strictly forbidden.
We are aware the tap in the records room "only takes the edge off". We are aware of what it does to a migraine.
Three employees were found at their desks last week. They were smiling.
Report any staff showing tremors, slurred speech or an interest in the tank.'''),
    'note': ('handwritten_note.txt', '''
#(scanned, handwritten)
if anyone finds this:
the hunter in the sealed unit keeps his word. that's the worst part.
don't make a seventh deal you aren't ready for.
the girl in four is scared, not angry. don't let her get close anyway.
the shark likes grape.
the chapel is the only quiet place left. go there when it's bad.'''),
}
for k, (title, body) in LOGS.items():
    put(f'log.{k}.title', title)
    put(f'log.{k}.body', body)

# ------------------------------------------------------------------ upgrades and status
UPG = {
    'work_speed': ('Work Speed', 'Work boxes fill 15% faster per level.'),
    'work_accuracy': ('Work Accuracy', '+4% success per box per level.'),
    'qliphoth_stabilizer': ('Qliphoth Stabilizer', '25% per level that a result spares the counter.'),
    'enkephalin_tank': ('Enkephalin Tank', '+25% tank capacity per level.'),
    'suppression_protocol': ('Suppression Protocol', 'Breached abnormalities take +10% per level.'),
    'medical_bay': ('Medical Bay', 'Regeneration near any PC when nothing is loose.'),
    'refinery': ('Refinery', 'Drinks heal more; II: half the stacks, -25% PE.'),
    'material_recovery': ('Material Recovery', '+25% material drop chance per level.'),
    'emergency_recall': ('Emergency Recall', 'Teleport between PCs. 5 min charge.'),
}
for k, (n, d) in UPG.items():
    put(f'upgrade.{k}', n)
    put(f'upgrade.{k}.desc', d)
put('upgrade.max', 'MAX')
put('upgrade.buy', 'INSTALL')
put('upgrade.nope', 'NO PE')

put('facility.pe', 'ENKEPHALIN RESERVE')
put('facility.units', 'CONTAINMENT')
put('facility.network', 'PCs on the network: {}')
put('facility.tap', 'A bottle at the tap: {} PE')
put('facility.upgrades', 'INSTALLED')
put('status.tool', 'tool')
put('status.siltcurrent', 'at sea')
put('status.siltcurrent_beaten', 'at sea (beaten)')
put('status.fluchschutze', 'war front')
put('status.fluchschutze_beaten', 'war front (beaten)')
put('status.blubbering_toad', 'underground')
put('status.blubbering_toad_beaten', 'underground (beaten)')
put('cam.title', 'CAM {}')
put('cam.prev', '< PREV')
put('cam.next', 'NEXT >')
put('cam.exit', 'EXIT')
put('cam.no_signal', 'NO SIGNAL')
put('cam.none', 'NO CAMERAS ON LINE')
put('status.contained', 'contained  Q {}/{}')
put('status.working', 'work in progress  Q {}/{}')
put('status.breached', '!! BREACHED !!')
put('status.reforming', 'reforming')
put('status.no_signal', 'no signal')
put('status.contained_safe', 'contained')
put('status.working_safe', 'work in progress')
for k, v in {'onesin': 'One Sin', 'dreaming': 'Dreaming Current', 'mountain': 'Smiling Bodies', 'siltcurrent': 'Siltcurrent', 'fluchschutze': 'Fluchschütze', 'blubbering_toad': 'Blubbering Toad', 'old_faith': 'Old Faith'}.items():
    put(f'abno.{k}.short', v)

# ------------------------------------------------------------------ names
NAMES = {
    'block.projectminecraft.facility_pc': 'Facility PC',
    'block.projectminecraft.enkephalin_tap': 'Enkephalin Tap',
    'item.projectminecraft.bottled_enkephalin': 'Bottled Enkephalin',
    'item.projectminecraft.bottled_enkephalin.desc1': 'Heals. Less every time.',
    'item.projectminecraft.bottled_enkephalin.desc2': 'Each drink adds Intoxication. Eight stops your heart.',
    'effect.projectminecraft.enkephalin_high': 'Intoxication',
    'death.attack.projectminecraft.overdose': '%1$s overdosed on Enkephalin',
    'death.attack.projectminecraft.overdose.player': '%1$s overdosed on Enkephalin',
}

L = json.load(open(LANG, encoding='utf8'))
for k in [k for k in L if k.startswith(P)]:
    del L[k]
L.update(T)
L.update(NAMES)
with open(LANG, 'w', encoding='utf8') as f:
    json.dump(L, f, indent=2, ensure_ascii=False)
    f.write('\n')
print(len(T), 'os keys')
