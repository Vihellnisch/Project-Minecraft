"""The four Heishou Adepts who answer the Lord of Hongyuan's call by turns. Each has a file of its own, built after the user's
pictures and the standing sprites (_ref/heishou, references only: never shipped); this writes what the mod loads. Their moves:
gen_adept_anim.py.

  mao_adept   the hare (gen_mao_adept.py): a ragged black hat bound in grey with yellow-stained streamers, white hair, a wound
              scarf, a black pleated dress; the bound long blade in her right hand, the Butcherblade in its case on her back
  wu_adept    the horse (gen_wu_adept.py): a wide lacquered hat of torn black sheets with a horse's ear on the crown, long hair,
              a riveted mask, a plated scarf, fins of plate down each arm, long lapels over a pleated skirt, hooves, a horse's
              tail; a guandao of thorny shaft, plume and great riveted blade in his left hand
  you_adept   the rooster (gen_you_adept.py): a torn straw hat drawn out into a black beak, a swept-back crest of red feathers,
              a bound face and scarf, a brown feather mantle, a torn robe with the rooster sign, a red cord, red and black ribbon
              tails, talons; a long black-wrapped sword in his left hand, its end red with a wave line
  si_adept    the snake (gen_si_adept.py): a shaggy black straw hat tied with a grey serpent and purple cords, a bound mouth, a
              purple scarf streaming to both sides, a cape of black straw, a robe lined purple with the snake sign, a grey
              serpent wound round him; a tall spear with a forked purple head in his left hand

python -E tools/gen_adept_models.py [--preview] [--only=wu_adept]
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_pinky_models as gp  # noqa: E402
import gen_mao_adept as mao  # noqa: E402
import gen_si_adept as si  # noqa: E402
import gen_wu_adept as wu  # noqa: E402
import gen_you_adept as ya  # noqa: E402


def wide(quads, out):
    import preview_humanoid as ph
    from PIL import Image
    views = [(0, 6), (35, 10), (90, 4), (180, 6), (240, 10)]
    sheet = Image.new('RGB', (640 * len(views), 760))
    for i, (yaw, pitch) in enumerate(views):
        im = ph.render(quads, yaw, pitch, size=720, scale=8.6, center=(0, 3, 0))
        sheet.paste(im.crop((40, 90, 680, 850)), (640 * i, 0))
    sheet.save(out)
    return out


FIGURES = {'mao_adept': (mao.skin, mao.parts), 'wu_adept': (wu.skin, wu.parts), 'you_adept': (ya.skin, ya.parts), 'si_adept': (si.skin, si.parts)}


def main(preview_on, only):
    dst = os.path.join(gp.ROOT, 'run-tour', 'gifs')
    os.makedirs(dst, exist_ok=True)
    for name, (skin_fn, parts_fn) in FIGURES.items():
        if only and only != name:
            continue
        skin = skin_fn().save(os.path.join(gp.TEX, name + '.png'))
        ps, parts = parts_fn()
        ppath = gp.write_spec(name, ps, parts)
        print('wrote', name, len(parts), 'parts')
        if preview_on:
            spec = os.path.join(gp.A, 'models', 'entity', name + '_parts.json')
            wide(gp.quads_of(skin, ppath, spec), os.path.join(dst, 'pinky_' + name + '.png'))
            if '--gif' in sys.argv:
                gp.turntable(gp.quads_of(skin, ppath, spec), os.path.join(dst, 'pinky_' + name + '.gif'), size=480, scale=6.0)


if __name__ == '__main__':
    main('--preview' in sys.argv, next((a[7:] for a in sys.argv if a.startswith('--only=')), None))
