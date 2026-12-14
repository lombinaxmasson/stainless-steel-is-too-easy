"""Generate native block models, states and crafting recipes for SSITE logistics."""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / 'common/src/main/resources'
ASSETS = ROOT / 'assets/ssite'
MATERIALS = {
    'steel': 'polished_andesite', 'bronze': 'cut_copper',
    'stainlesssteel': 'iron_block', 'titanium': 'purpur_block',
}
DARK, BODY, EDGE = 'polished_deepslate', 'iron_block', 'smooth_stone'
BLUE, AMBER, RED, GREEN = 'light_blue_concrete', 'yellow_concrete', 'red_concrete', 'lime_concrete'


def save(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + '\n', encoding='utf-8', newline='\n')


def model(name, material, active):
    elements = []
    textures = {'particle': 'minecraft:block/' + material}

    def box(tex, x, y, z, a, b, c):
        textures[tex] = 'minecraft:block/' + tex
        elements.append({'from': [x, y, z], 'to': [a, b, c],
                         'faces': {f: {'texture': '#' + tex}
                                   for f in ('north', 'south', 'west', 'east', 'up', 'down')}})

    if name == 'process_interlock':
        box(DARK, 1, 1, 2, 15, 15, 15)
        box(EDGE, 2, 2, 1.5, 14, 14, 2)
        box(DARK, 3, 7, 1, 13, 13, 1.5)
        for i, color in enumerate((GREEN, AMBER, BLUE, RED)):
            x = 3.5 + i * 2.4
            box(color, x, 8, 0.8 if active != i + 1 else 0.4, x + 1.8, 12, 1)
            if active != i + 1:
                box('black_terracotta', x, 8, 0.6, x + 1.8, 11.5, 0.8)
        box(DARK, 4, 3, 1, 7, 6, 1.5)
        box(RED, 4.5, 3.5, 0.25, 6.5, 5.5, 1)
        box('gold_block', 9, 4, 1, 12, 5, 1.5)
        box(DARK, 5, 5, 15, 11, 11, 16)
        return textures, elements

    buffer = name.startswith('process_buffer')
    pump = name.startswith('metering_pump')
    tee = name == 'batch_diverter'
    for x, color in ((0, AMBER if tee or buffer else BLUE), (15, 'cyan_concrete')):
        box(DARK, x, 5, 5, x + 1, 11, 11)
        k = 1 if x == 0 else 14
        box(color, k, 5.5, 5.5, k + 1, 10.5, 10.5)
    box(material, 2, 6, 6, 14, 10, 10)
    if buffer:
        box(material, 3, 1.25, 1.5, 13, 14.75, 14.5)
        box(material, 1.5, 1.25, 3, 14.5, 14.75, 13)
        for y in (1, 13.5):
            box(DARK, 2, y, 1, 14, y + 1.5, 15)
            box(DARK, 1, y + 0.1, 2, 15, y + 1.4, 14)
        box(BLUE, 5, 0, 5, 11, 1, 11)
        box('cyan_concrete', 5, 15, 5, 11, 16, 11)
        box(DARK, 6, 3, 1, 10, 13, 1.5)
        box(BLUE if active else EDGE, 7, 3.5, 0.6, 9, 12.5, 1)
        for y in range(4, 13, 2):
            box(BODY, 5.5, y, 0.4, 7.5, y + 0.3, 1)
    elif pump:
        box(DARK, 2, 0, 2, 14, 2, 14)
        box(material, 3, 2, 3, 13, 6, 13)
        box(EDGE, 4, 6, 4, 12, 10, 12)
        for x in (4, 11):
            box(DARK, x, 10, 5, x + 1, 13, 11)
        box(material, 4, 13, 5, 12, 14, 11)
        box(DARK, 7, 10, 7, 9, 13, 9)
        y = 10 if active else 11.5
        box('gold_block', 5.5, y, 5, 10.5, y + 1.5, 11)
        for x in (4, 6, 8):
            box(DARK, x, 3, 2.75, x + 1, 5, 3)
        box(GREEN if active else RED, 10, 3, 2.5, 12, 5, 3)
    else:
        box(material, 4, 4, 4, 12, 12, 12)
        box(DARK, 3.5, 5, 3, 12.5, 11, 4)
        if tee:
            box(BODY, 6, 12, 6, 10, 15, 10)
            box(BLUE, 5, 15, 5, 11, 16, 11)
            for x in (5, 7.25, 9.5):
                box(EDGE, x, 7, 2.75, x + 1.5, 10, 3)
            box(GREEN if active else AMBER, 5, 5.5, 2.75, 11, 6.5, 3)
        else:
            box('gold_block', 7, 12, 7, 9, 14, 9)
            for k in (4, 10.5):
                box(RED, k, 14, 4, k + 1.5, 15, 12)
                box(RED, 5.5, 14, k, 10.5, 15, k + 1.5)
            box(RED, 5.5, 14, 7, 10.5, 15, 9)
            box(GREEN if active else RED, 5, 7, 2.5, 11, 9, 3)
    return textures, elements


def generate(name, material, pattern, parts):
    mineable.append('ssite:' + name)
    save(ROOT / 'data/ssite/loot_tables/blocks' / (name + '.json'), {
        'type': 'minecraft:block',
        'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': 'ssite:' + name}],
                   'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
    keys = {'M': 'casing_machine_' + material, 'P': 'plate_' + material,
            'T': 'pipe_small_' + ('stainless_steel' if material == 'stainlesssteel' else material),
            'G': 'gear_gt_' + material, **parts}
    save(ROOT / 'data/ssite/recipes' / (name + '.json'), {
        'type': 'minecraft:crafting_shaped', 'pattern': pattern,
        'key': {k: {'item': v if ':' in v else 'gt6ce:' + v}
                for k, v in keys.items() if k in ''.join(pattern)},
        'result': {'item': 'ssite:' + name, 'count': 1}})
    prefix = 'block/machine/parts/' + name
    save(ASSETS / 'models/item' / (name + '.json'), {'parent': 'ssite:' + prefix})
    monitor = name == 'process_interlock'
    variants = {}
    for active in range(5 if monitor else 2):
        suffix = '' if not active else '_lamp_' + str(active) if monitor else '_running'
        textures, elements = model(name, MATERIALS[material], active)
        path = ASSETS / 'models' / (prefix + suffix + '.json')
        path.parent.mkdir(parents=True, exist_ok=True)
        rows = ',\n    '.join(json.dumps(element, separators=(',', ':')) for element in elements)
        path.write_text('{\n  "parent": "minecraft:block/block",\n  "textures": ' + json.dumps(textures)
                        + ',\n  "elements": [\n    ' + rows + '\n  ]\n}\n', encoding='utf-8', newline='\n')
        for i, facing in enumerate(('north', 'east', 'south', 'west')):
            selector = 'lamp=' + str(active) if monitor else 'lit=' + str(bool(active)).lower()
            variants[f'facing={facing},{selector}'] = {'model': 'ssite:' + prefix + suffix, 'y': i * 90}
    save(ASSETS / 'blockstates' / (name + '.json'), {'variants': variants})


if __name__ == '__main__':
    mineable = []
    generate('batch_diverter', 'stainlesssteel', ['PTP', 'TGT', 'FCF'],
             {'G': 'gear_gt_brass', 'F': 'plate_teflon', 'C': 'minecraft:clock'})
    generate('level_valve', 'stainlesssteel', ['PRP', 'TGT', 'FCF'],
             {'F': 'plate_teflon', 'R': 'minecraft:redstone_torch', 'C': 'minecraft:comparator'})
    for metal in ('bronze', 'stainlesssteel', 'titanium'):
        generate('metering_pump_' + metal.replace('stainlesssteel', 'stainless_steel'), metal,
                 ['PHP', 'TMT', 'GCG'], {'H': 'minecraft:piston', 'C': 'circuit_basic' if metal == 'titanium'
                                       else 'minecraft:repeater'})
    for size, metal in zip(('small', 'medium', 'large'), ('steel', 'stainlesssteel', 'titanium')):
        generate('process_buffer_' + size, metal, ['PTP', 'TMT', 'WCW'],
                 {'W': 'tank_wall', 'C': 'minecraft:comparator'})
    generate('process_interlock', 'steel', ['RLR', 'CMC', 'PWP'],
             {'R': 'minecraft:comparator', 'L': 'minecraft:redstone_lamp',
              'C': 'circuit_basic', 'W': 'wire_01_copper'})
    save(ROOT / 'data/minecraft/tags/blocks/mineable/pickaxe.json', {'replace': False, 'values': mineable})
