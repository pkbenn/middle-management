#!/usr/bin/env python3
"""
Writes the Middle Management chapter for FTB Quests (as used by All the Mods 10).

    python3 tools/quests.py

Output goes to extras/ftbquests/. See extras/ftbquests/README.md for where the files go in a modpack.
Items and basics only: nothing here hints at the story.
"""
import os

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'extras', 'ftbquests')
CHAPTER_ID = '4D4D4D0000000001'
_n = [0x100]


def nid():
    _n[0] += 1
    return '4D4D4D%010X' % _n[0]


def snbt(v, indent=0):
    tab = '\t' * indent
    if isinstance(v, dict):
        if not v:
            return '{ }'
        lines = ['{']
        for k in sorted(v):
            lines.append('\t' * (indent + 1) + k + ': ' + snbt(v[k], indent + 1))
        lines.append(tab + '}')
        return '\n'.join(lines)
    if isinstance(v, list):
        if not v:
            return '[ ]'
        if all(isinstance(x, str) for x in v):
            return '[' + ', '.join(snbt(x) for x in v) + ']'
        return '[\n' + '\n'.join('\t' * (indent + 1) + snbt(x, indent + 1) for x in v) + '\n' + tab + ']'
    if isinstance(v, bool):
        return 'true' if v else 'false'
    if isinstance(v, float):
        return repr(v) + 'd'
    if isinstance(v, int):
        return str(v)
    s = str(v).replace('\\', '\\\\').replace('"', '\\"')
    return '"' + s + '"'


QUESTS = []
LANG = {}


def quest(key, x, y, title, desc, item=None, check=False, deps=(), icon=None, xp=50, subtitle=None, shape=None):
    qid = nid()
    q = {'id': qid, 'x': float(x), 'y': float(y), 'dependencies': [QIDS[d] for d in deps]}
    if item and not check:
        q['tasks'] = [{'id': nid(), 'type': 'item', 'item': {'count': 1, 'id': 'middlemanagement:' + item}}]
    else:
        q['tasks'] = [{'id': nid(), 'type': 'checkmark'}]
    if icon or (check and item):
        q['icon'] = {'id': 'middlemanagement:' + (icon or item)}
    if shape:
        q['shape'] = shape
    q['rewards'] = [{'id': nid(), 'type': 'xp', 'xp': xp}]
    QUESTS.append(q)
    QIDS[key] = qid
    LANG['quest.%s.title' % qid] = title
    LANG['quest.%s.quest_desc' % qid] = desc
    if subtitle:
        LANG['quest.%s.quest_subtitle' % qid] = subtitle


QIDS = {}

# ---- Getting hired
quest('hired', 0, 0, 'Middle Management',
      ['Somewhere out there is a company tower: a tall, beige office building, about as rare as a woodland mansion. They also appear in the End.',
       '', 'Walk up to the &eHiring Terminal&r at reception, answer its questions honestly, and you\'ll be offered a job with a desk of your own.',
       '', 'Tick this off once you\'re hired.'],
      item='hiring_terminal', check=True, shape='gear', xp=100, subtitle='Get hired')
quest('pager', 2, -1.5, 'Company Pager',
      ['New hires get a &ePager&r. It shows your tasks anywhere, and lets you file most of them without walking back to your desk.',
       '', 'Delivery tasks still need to be handed in at your desk or an Inbox Chute.'],
      item='company_pager', deps=['hired'], subtitle='Your tasks, anywhere')
quest('keycard', 2, 1.5, 'Keycard',
      ['Your &eKeycard&r opens the doors past the lobby. Each floor of the tower needs a little more clearance.',
       '', 'You keep it when you die. Lost it? The Hiring Terminal will print a new one.'],
      item='keycard', deps=['hired'], subtitle='Clearance')
quest('desk', 4, 0, 'Your Desk',
      ['Your &eDesk Computer&r hands out tasks every Minecraft day: collecting specimens, surveying places, renovations, paperwork and more.',
       '', 'Finishing tasks earns points toward promotions. There are twelve levels, and your office moves one floor up each time.',
       '', 'From level 4 tasks pay &ecredits&r, which buy almost anything.'],
      item='desk_computer', check=True, deps=['pager', 'keycard'], subtitle='Tasks and promotions')

# ---- Goop
quest('goop', 4, -3, 'Company Goop',
      ['The company\'s food. About as filling as a baked potato. The &eGoop Dispenser&r in the cafeteria gives you a free ration every day.',
       '', 'Goop is also the company\'s fuel and currency for machines, so don\'t eat all of it.'],
      item='company_goop', deps=['hired'], subtitle='Lunch, fuel and currency')
quest('goop_block', 6, -4, 'Goop Block',
      ['Nine goop make a &eGoop Block&r. It\'s sticky like honey and digests any mob standing on it. Players are safe.',
       '', 'Digested mobs leave &eGoop Blobs&r instead of their drops, more for bigger mobs. Nine blobs make one goop, so a mob farm over Goop Blocks becomes a goop farm.'],
      item='goop_block', deps=['goop'], subtitle='Sticky')
quest('enricher', 8, -4, 'Goop Enricher',
      ['Feed it power (any mod\'s cables or generators) and goop, and it presses four goop into one &eEnriched Goop&r, worth six as fuel.',
       '', 'Hoppers can feed it and pull the results out.'],
      item='goop_enricher', deps=['goop_block'], subtitle='4 in, 6 out')
quest('goop_power', 8, -2.5, 'Goop Power',
      ['Goop burns in anything that takes furnace fuel, including most solid-fuel generators. Enriched Goop and Goop Blocks burn longer.',
       '', 'A crusher that makes bio fuel will happily take goop too.'],
      item='enriched_goop', check=True, deps=['enricher'], subtitle='Burn it')

# ---- Machines
quest('reclamation', 6, 1.5, 'Reclamation Unit',
      ['Turns items you don\'t need into goop, at a tenth of their value. Works from level 3. Hoppers can feed it.'],
      item='reclamation_unit', deps=['desk'], subtitle='Items into goop')
quest('synthesizer', 8, 1.5, 'Synthesizer',
      ['Turns goop (and power) back into useful materials. Which materials depends on your level.'],
      item='synthesizer', deps=['reclamation'], subtitle='Goop into materials')
quest('scanner', 6, 3, 'Company Scanner',
      ['Everything from the base game is in the company shop. Items from elsewhere have to be scanned once before the shop sells them. &eScanning an item adds it to your company credit store&r: the scanner reads it and hands it straight back, and one scan files the whole material (ingot, ore, nugget, dust, block).',
       '', 'The &ePocket Scanner&r also scans creatures, for Field Scan tasks.'],
      item='company_scanner', deps=['desk'], subtitle='Unlock items for the shop')
quest('pocket', 8, 3, 'Pocket Computer',
      ['Your desk in your pocket: tasks, the shop and sample sales. Issued once surveying begins at level 4.'],
      item='pocket_computer', deps=['scanner'], subtitle='Shop anywhere')
quest('reassembler', 10, 3, 'Temporal Reassembler',
      ['A pocket teleporter, sold in the shop from level 4. Save up to eight locations, then travel to any of them for credits. The farther you go, the more it costs.',
       '', 'Hold still for three seconds while it catalogues your cells.'],
      item='temporal_reassembler', deps=['pocket'], subtitle='Cellular commuting')

# ---- Getting around
quest('transit', 4, 3, 'Transit Pad',
      ['Craft one and place it anywhere: it\'s a public pad, open to everyone. Right-click it to pick a destination.',
       '', 'Each trip from a public pad burns &eone goop&r from a Goop Canister touching it, however far you go. Company pads (tower lobbies, village kiosks) and your branch office pad are free.'],
      item='transit_pad', deps=['desk'], subtitle='Commute in style')
quest('canister', 2.5, 4.5, 'Goop Canister',
      ['Holds 576 goop. Put it next to a Transit Pad, on any side, and the pad draws one goop per trip.',
       '', 'Right-click with goop to fill it (sneak to pour the whole stack). Hoppers can fill it too.'],
      item='goop_canister', deps=['transit'], subtitle='Fuel for pads')
quest('privacy', 0.75, 5.75, 'Privacy Module',
      ['Fit it to a Transit Pad you placed. The pad then asks for a code, and lists only the pads that share that code.',
       '', 'Anyone can type a code at a pad or the Territory Terminal to add that network to their list. Sneak and right-click with an empty hand to take the module back out.'],
      item='privacy_module', deps=['canister'], subtitle='Members only')
quest('territory', 4, 4.5, 'Territory Terminal',
      ['In the lobby. Lists every company tower, every Transit Pad you can travel to, and the company\'s partner villages. Trips from the terminal are free.'],
      item='territory_terminal', deps=['transit'], subtitle='The map room')
quest('speeder', 2, 3, 'Company Speeder',
      ['A one-seat hover bike, issued at level 3. WASD to fly, Space to climb, Ctrl to descend. Sneak and right-click to pick it up.',
       '', 'A full tank is 15 minutes of flight. Right-click it holding fuel to open the tank: goop, Bio Fuel or Enriched Goop.'],
      item='speeder', deps=['desk'], subtitle='15 minutes per tank')
quest('carrier', -1.5, 1.5, 'Company Carrier',
      ['Eight seats, issued at level 5. The driver needs a level 5 keycard; anyone can ride along.',
       '', 'Slower than the speeder, same tank and fuels.'],
      item='carrier', deps=['speeder'], subtitle='Room for the team')
quest('freighter', -1.5, 3, 'Company Freighter',
      ['Two seats and a 54-slot cargo hold, issued at level 6. Right-click the cargo bed to open the hold.',
       '', 'Pick it up and the cargo stays aboard.'],
      item='freighter', deps=['carrier'], subtitle='Moving day')

# ---- Community outreach
quest('access', 3, 5.25, 'Company Access Terminal',
      ['Issued with your first outreach assignment. Place it in a village and name it: the village is on file under your name, and nobody else can claim it.',
       '', 'Cameras and company bookshelves only count within 50 blocks of your own terminal, and each spot counts once. You can keep one community on file per level.',
       '', 'With a raid assignment open, the terminal can schedule a &ecommunity preparedness drill&r once a day.'],
      item='access_terminal', deps=['territory'], subtitle='On file')
quest('camera', 2, 6, 'Company Camera',
      ['Place one facing the way you want it to look. You can watch any of your cameras from the CAMERAS tab at your desk, free, for two minutes at a time.',
       '', 'The company\'s Neighborhood Watch program starts with villages.'],
      item='company_camera', deps=['access'], subtitle='Neighborhood Watch')
quest('bookshelf', 4, 6, 'Company Bookshelf',
      ['A bookshelf stocked with company-approved reading. Same enchanting power as a regular one.'],
      item='company_bookshelf', deps=['access'], subtitle='Reading material')
quest('charter', 3, 7.5, 'Community Partnership',
      ['At level 5 your desk may offer a &ePartnership Charter&r. Use it on the bell of a village you have on file, once it has three Company Cameras and a Company Bookshelf.',
       '', 'Partner villages get a mayor, company guards, a kiosk with a Goop Dispenser and a Transit Pad, and their villagers trade in goop.'],
      item='partnership_charter', deps=['camera', 'bookshelf'], subtitle='Partner communities')
quest('key', 3, 9, 'Key to the Village',
      ['Every partner village\'s mayor has a few errands for every employee. Each one done makes that village\'s traders cheaper for you. Finish them all for the key to that village.'],
      item='key_to_the_village', deps=['charter'], subtitle='Mayor\'s errands', xp=100)

# ---- Benefits and services
quest('benefits', 6, 6, 'Benefits Package',
      ['Your desk\'s BENEFITS tab sells Life Insurance (each policy keeps everything on one death; hold up to three), a Wellness Plan, a Commuter Pass (half-price Reassembler trips) and Flexible Hours.',
       '', 'It also lists company services: guard contracts, a branch office and a field drone.'],
      icon='keycard', check=True, deps=['desk'], subtitle='Perks')
quest('guard_post', 8, 5.5, 'Guard Post',
      ['Hire up to three company guards with Guard Contracts. They guard the post and defend you. Keep goop in the post: it heals them, 2 hearts a goop.'],
      item='guard_post', deps=['benefits'], subtitle='Private security')
quest('drone', 8, 7, 'Field Drone',
      ['Follows you, collects dropped items, and scans creatures for your Field Scan tasks. Runs on goop. Sneak and right-click to park it, then watch it from your desk.'],
      item='field_drone', deps=['benefits'], subtitle='A helping hand')
quest('branch', 6, 7.5, 'Branch Office',
      ['A charter that builds a small company office wherever you like, with your own working desk, a Goop Dispenser and a Transit Pad.'],
      item='branch_charter', deps=['benefits'], subtitle='Work from home')
quest('vending', 6, 4.5, 'Break Room',
      ['Vending machines in the cafeteria and kitchenettes sell coffee, energy bars and other snacks. Goop also goes into sushi, smoothies and pie.'],
      item='coffee', deps=['desk'], subtitle='Snacks')
quest('eotm', 10, 6.5, 'Employee of the Month',
      ['Whoever files the most tasks in a week wins a plaque, a server-wide shout-out and 10% extra pay for the next week.'],
      item='eotm_plaque', deps=['benefits'], subtitle='Be the best', xp=200, shape='hexagon')

# ---- Security
quest('jammer', 0, 3, 'Signal Jammer',
      ['Fuelled with goop, it hides everyone within a 240 x 240 area from player trackers. Anyone can craft one.'],
      item='signal_jammer', deps=['hired'], subtitle='Privacy, please')
quest('detector', 0, 4.5, 'Detector Module',
      ['Install it in a Signal Jammer to be told whenever someone walks into its area. It also gives off a redstone signal.'],
      item='detector_module', deps=['jammer'], subtitle='Who goes there')

# ---- Field staff (round 12)
quest('field_staff', -2, -1, 'Colleagues in the Field',
      ['Company staff work out in the world, up to a thousand blocks from an office tower. Between &e9 and 5&r (Minecraft time) they\'re busy, and they\'ll tell you so.',
       '', 'After five they\'re off the clock and trade like villagers, for goop. Lost? Press &eWhere\'s your office?&r on the trade screen and they\'ll tell you where their branch is.',
       '', 'They can be hurt, and they hit back. They never start it.',
       '', 'Tick this off once you\'ve traded with one.'],
      item='coffee', check=True, deps=['hired'], subtitle='After five')

# ---- Handbook and company gear (round 10)
quest('handbook', 0, -2, 'Employee Handbook',
      ['New hires get an &eEmployee Handbook&r: an illustrated manual with chapters, pictures and recipes for everything in the company. Pages are marked with the level they apply to.',
       '', 'Lost it? A book and one Company Goop make a new one.'],
      item='employee_handbook', deps=['hired'], subtitle='Read it')
quest('id_badge', 12, -2, 'Employee ID Badge',
      ['Issued at hire. Wear it in a &enecklace&r curio slot for extra max health. It gets stronger at levels 4, 7 and 10.'],
      item='id_badge', deps=['hired'], subtitle='Necklace slot')
quest('pedometer', 13.5, -2, 'Company Pedometer',
      ['Issued at level 3. Wear it in a &ebelt&r slot to walk faster. Stronger at levels 6, 9 and 12.'],
      item='pedometer', deps=['id_badge'], subtitle='Belt slot')
quest('wristwatch', 15, -2, 'Company Wristwatch',
      ['Issued at level 5. Wear it in a &ebracelet&r slot to earn more experience. Stronger at levels 8 and 11.'],
      item='wristwatch', deps=['pedometer'], subtitle='Bracelet slot')
quest('pocket_protector', 16.5, -2, 'Pocket Protector',
      ['Issued at level 7. Wear it in a &echarm&r slot to take less damage from arrows and other projectiles. Stronger at level 10.'],
      item='pocket_protector', deps=['wristwatch'], subtitle='Charm slot')
quest('cufflinks', 18, -2, 'Executive Cufflinks',
      ['Issued at level 9. Wear them in a &ering&r slot for luck and extra attack damage. Stronger at level 12.'],
      item='executive_cufflinks', deps=['pocket_protector'], subtitle='Ring slot', shape='hexagon')
quest('security', 12, 0, 'Security Uniform',
      ['Issued at level 3: the same kit the guards wear, about as strong as iron. Riot Gear (diamond strength) is in the shop from level 5, Asset Protection (netherite strength) from level 8.',
       '', 'Tower guards wear these too, and upgrade as the people at their tower are promoted.'],
      item='security_chestplate', deps=['desk'], subtitle='Company armor')
quest('riot', 13.5, 0, 'Riot Gear',
      ['Diamond-strength company armor, in the shop from level 5.'],
      item='riot_chestplate', deps=['security'], subtitle='Level 5')
quest('asset', 15, 0, 'Asset Protection',
      ['Netherite-strength company armor, fire resistant, in the shop from level 8.'],
      item='asset_protection_chestplate', deps=['riot'], subtitle='Level 8')
quest('synergy_boots', 13.5, 1.5, 'Prototype Program',
      ['From level 4, Research & Development in the tower cafeteria runs five field tests. Each one earns a piece of the &eSynergy Suit&r: a light frame that never breaks, holds two modules and takes on the protection of any armor you infuse into it.',
       '', 'The first test: wear four pieces of company armor and talk to R&D.'],
      item='synergy_boots', deps=['security'], subtitle='Talk to R&D', shape='gear')
quest('synergy_leggings', 15, 1.5, 'Synergy Leggings',
      ['Field test 2 (level 5): defeat 30 hostile creatures while wearing the Synergy Boots.'],
      item='synergy_leggings', deps=['synergy_boots'], subtitle='Test 2')
quest('synergy_helmet', 16.5, 1.5, 'Synergy Helmet',
      ['Field test 3 (level 6): bring R&D an Echo Shard and a Heart of the Sea.'],
      item='synergy_helmet', deps=['synergy_leggings'], subtitle='Test 3')
quest('synergy_chestplate', 18, 1.5, 'Synergy Chestplate',
      ['Field test 4 (level 8): defeat an Elder Guardian while wearing three Synergy pieces. A teammate\'s kill nearby counts.'],
      item='synergy_chestplate', deps=['synergy_helmet'], subtitle='Test 4')
quest('flight', 19.5, 1.5, 'Executive Flight',
      ['Field test 5 (level 10): defeat the Wither in the full suit. The reward is a module that lets you fly. Flight draws 4 charge a minute, only while you\'re in the air.',
       '', 'Modules fit two to a piece: install them at the Armor Station, or use one while wearing the matching piece. R&D sells spares.'],
      item='module_executive_flight', deps=['synergy_chestplate'], subtitle='Test 5', xp=500, shape='hexagon')
quest('armor_station', 13.5, 2.5, 'Armor Station',
      ['R&D hands you an &eArmor Station&r with the boots (you can build more). It needs no power.',
       '', 'Slots for a Synergy piece, donor armor, a module and fuel. Fuel burns into the station\'s tank, and the tank charges the piece.'],
      item='armor_station', deps=['synergy_boots'], subtitle='Suit service')
quest('infusion', 15, 2.5, 'Infusion',
      ['Put a Synergy piece and any armor piece for the same slot in the Armor Station and press &eINFUSE&r. The donor is used up and the Synergy piece takes on its armor and toughness, on top of the frame.',
       '', 'A new infusion replaces the old one, so two diamond chestplates still make a diamond-strength piece. Infuse netherite and you beat netherite.'],
      icon='synergy_chestplate', check=True, deps=['armor_station'], subtitle='Make it tough')
quest('suit_power', 16.5, 2.5, 'Suit Power',
      ['Modules run on charge: 1 a minute each, 4 a minute for flight while flying. Each piece holds 240.',
       '', 'Fuel, cheapest first: &eEnriched Goop&r (40 charge), goop (5), bio fuel (0.5), then credits (300 CR a charge, billed when a piece runs dry). Switch credit backup off at the station if you\'d rather the modules just stop. Armor protection never needs charge.'],
      item='enriched_goop', deps=['armor_station'], subtitle='Keep it charged')
quest('requisitions', 10, 4.5, 'Requisitions',
      ['Some things can\'t be made by anyone. Those are &erequisitions&r: no scan needed. Order them from your desk or Pocket Computer (search &e@req&r), or at the Hiring Terminal in any branch lobby from level 4.'],
      icon='hiring_terminal', check=True, deps=['pocket'], subtitle='Order the unmakeable')
quest('projects', 12, 3.5, 'Special Projects',
      ['The &eSPECIAL&r tab on your desk lists one-time bonuses for remarkable feats: defeating the Ender Dragon, the Wither or a Warden, defending a village, opening an ominous vault, finding an elytra and more.',
       '', 'Bonuses pay out automatically, and feats you did before you were hired still count.'],
      icon='hazmat_badge', check=True, deps=['desk'], subtitle='Go do something remarkable')
quest('hazmat', 13.5, 3.5, 'Hazmat Badge',
      ['The Wither project\'s reward. Wear it in a body curio slot and Wither and Poison can\'t touch you.'],
      item='hazmat_badge', deps=['projects'], subtitle='The Wither')
quest('headphones', 15, 3.5, 'Noise-Cancelling Headphones',
      ['The Warden project\'s reward. Wear them in a head curio slot to ignore Darkness.'],
      item='noise_cancelling_headphones', deps=['projects'], subtitle='The Warden')
quest('dosimeter', 18, 3.5, 'Dosimeter Badge',
      ['The radiation exposure project\'s reward, for anyone who has suffered radiation poisoning. Wear it in a charm, belt or necklace curio slot and radiation can\'t touch you; any dose you already carry clears while you wear it.'],
      item='dosimeter_badge', deps=['projects'], subtitle='Radiation exposure')
quest('upward', 16.5, 3.5, 'Upward Mobility',
      ['The Ender Dragon project\'s reward: a Synergy Boots module that steps up full blocks and moves freely through water.'],
      item='module_upward_mobility', deps=['projects'], subtitle='The Ender Dragon')

chapter = {
    'default_hide_dependency_lines': False,
    'default_quest_shape': '',
    'filename': 'middle_management',
    'group': '',
    'icon': {'id': 'middlemanagement:company_goop'},
    'id': CHAPTER_ID,
    'images': [],
    'order_index': 0,
    'progression_mode': 'flexible',
    'quest_links': [],
    'quests': QUESTS,
}

os.makedirs(os.path.join(OUT, 'chapters'), exist_ok=True)
os.makedirs(os.path.join(OUT, 'lang', 'en_us', 'chapters'), exist_ok=True)
with open(os.path.join(OUT, 'chapters', 'middle_management.snbt'), 'w') as f:
    f.write(snbt(chapter) + '\n')
lines = ['{']
for k in sorted(LANG):
    v = LANG[k]
    lines.append('\t' + k + ': ' + snbt(v if isinstance(v, list) else str(v)))
lines.append('}')
with open(os.path.join(OUT, 'lang', 'en_us', 'chapters', 'middle_management.snbt'), 'w') as f:
    f.write('\n'.join(lines) + '\n')
with open(os.path.join(OUT, 'chapter_title_line.txt'), 'w') as f:
    f.write('\tchapter.%s.title: "Middle Management"\n' % CHAPTER_ID)
print(len(QUESTS), 'quests written to', os.path.normpath(OUT))
