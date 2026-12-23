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


_seed = ['']


def nid():
    # Stable ids: hashed from the quest's key, so adding or moving quests later keeps everyone's progress.
    _n[0] += 1
    import hashlib
    return '4D4D4D' + hashlib.md5(('%s/%d' % (_seed[0], _n[0])).encode()).hexdigest()[:10].upper()


def seed(key):
    _seed[0], _n[0] = key, 0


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


def item_reward(item, count):
    full = item if ':' in item else 'middlemanagement:' + item
    return {'id': nid(), 'type': 'item', 'count': count, 'item': {'count': 1, 'id': full}}

LANG = {}


def quest(key, x, y, title, desc, item=None, check=False, deps=(), icon=None, xp=50, subtitle=None, shape=None):
    seed(key)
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
    # A little goop on every quest, more for the big ones: lunch money, not a shortcut past the Synthesizer.
    q['rewards'] = [{'id': nid(), 'type': 'xp', 'xp': xp}, item_reward('company_goop', max(2, xp // 25))]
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
       '', 'Anything a task asks you to bring back is handed in at your desk, an Inbox Chute or your Pocket Computer.'],
      item='company_pager', deps=['hired'], subtitle='Your tasks, anywhere')
quest('keycard', 2, 1.5, 'Keycard',
      ['Your &eKeycard&r opens the doors past the lobby. Each floor of the tower needs a little more clearance.',
       '', 'You keep it when you die. Lost it? The Hiring Terminal will print a new one.'],
      item='keycard', deps=['hired'], subtitle='Clearance')
quest('desk', 4, 0, 'Your Desk',
      ['Your &eDesk Computer&r hands out tasks every Minecraft day, and nearly all of them send you out of the building: creatures to deal with in a named place, sites to survey, villages to visit. Paperwork is the one desk job.',
       '', 'Each task shows a risk grade, from &eROUTINE&r to &eEXECUTIVE RISK&r. Only routine tasks are ever timed. Tasks marked &e+PAY&r pay over the standard rate.',
       '', 'Finishing tasks earns points toward promotions. There are twelve levels, and your office moves one floor up each time.',
       '', 'From level 3 tasks pay &ecredits&r, which buy almost anything. Every task has its own pay, and it rises with your level.'],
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
      ['Turns items you don\'t need into goop, at a tenth of their value. Works from level 2. Hoppers can feed it.'],
      item='reclamation_unit', deps=['desk'], subtitle='Items into goop')
quest('synthesizer', 8, 1.5, 'Synthesizer',
      ['Turns goop (and power) into anything your company shop has unlocked, from level 7, for 15% less. Drop goop in or pipe it in to store as much as you like.'],
      item='synthesizer', deps=['reclamation'], subtitle='Goop into materials')
quest('scanner', 6, 3, 'Company Scanner',
      ['Everything from the base game is in the company shop. Items from elsewhere have to be scanned once before the shop sells them. &eScanning an item adds it to your company credit store&r: the scanner reads it and hands it straight back, and one scan files that exact item.',
       '', 'The &ePocket Scanner&r also scans creatures, for Field Scan tasks.'],
      item='company_scanner', deps=['desk'], subtitle='Unlock items for the shop')
quest('pocket', 8, 3, 'Pocket Computer',
      ['Your desk in your pocket: tasks, the shop and sample sales. Issued at level 3.'],
      item='pocket_computer', deps=['scanner'], subtitle='Shop anywhere')
quest('reassembler', 10, 3, 'Temporal Reassembler',
      ['A pocket teleporter, sold in the shop from level 3. Save up to eight locations, then travel to any of them for credits. The farther you go, the more it costs.',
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
      ['Issued at level 3: the same kit the guards wear, about as strong as iron. Riot Gear (diamond strength) is in the shop from level 4, Asset Protection (netherite strength) from level 7.',
       '', 'Tower guards wear these too, and upgrade as the people at their tower are promoted.'],
      item='security_chestplate', deps=['desk'], subtitle='Company armor')
quest('riot', 13.5, 0, 'Riot Gear',
      ['Diamond-strength company armor, in the shop from level 4.'],
      item='riot_chestplate', deps=['security'], subtitle='Level 4')
quest('asset', 15, 0, 'Asset Protection',
      ['Netherite-strength company armor, fire resistant, in the shop from level 7.'],
      item='asset_protection_chestplate', deps=['riot'], subtitle='Level 7')
quest('synergy_boots', 13.5, 1.5, 'Prototype Program',
      ['From level 6, Research & Development in the tower cafeteria runs five field tests. Each one earns a piece of the &eSynergy Suit&r: a frame that never breaks, is as strong as the best armor in the pack before you touch it, holds two modules and adds the protection of armor you infuse into it. A piece comes only from its own test.',
       '', 'Field test 1 (level 6): in four pieces of company armor, defeat 200 hostile creatures. Bring 8 Echo Shards and a Heart of the Sea. Talk to R&D to see everything the test takes.'],
      item='synergy_boots', deps=['security'], subtitle='Talk to R&D', shape='gear')
quest('synergy_leggings', 15, 1.5, 'Synergy Leggings',
      ['Field test 2 (level 7): defeat 3 Wardens while wearing the Synergy Boots, and bring 2 Dragon Heads. A teammate\'s kill nearby counts.'],
      item='synergy_leggings', deps=['synergy_boots'], subtitle='Test 2')
quest('synergy_helmet', 16.5, 1.5, 'Synergy Helmet',
      ['Field test 3 (level 8): defeat 3 Elder Guardians and 3 Withers in two Synergy pieces, and hand over a Nether Star.'],
      item='synergy_helmet', deps=['synergy_leggings'], subtitle='Test 3')
quest('synergy_chestplate', 18, 1.5, 'Synergy Chestplate',
      ['Field test 4 (level 10): defeat the Ender Dragon and the Elder Worm in three Synergy pieces, and bring 4 Elder Worm Teeth.'],
      item='synergy_chestplate', deps=['synergy_helmet'], subtitle='Test 4')
quest('flight', 19.5, 1.5, 'Executive Flight',
      ['Field test 5 (level 12): send the Founder home while wearing the full suit. The reward is a module that lets you fly. Flight draws 4 charge a minute, only while you\'re in the air.',
       '', 'Modules fit two to a piece: install them at the Armor Station, or use one while wearing the matching piece. R&D sells a spare of any module you\'ve earned once.'],
      item='module_executive_flight', deps=['synergy_chestplate'], subtitle='Test 5', xp=500, shape='hexagon')
quest('armor_station', 13.5, 2.5, 'Armor Station',
      ['R&D hands you an &eArmor Station&r with the boots (you can build more). It needs no power.',
       '', 'Slots for a Synergy piece, donor armor, a module and fuel. Fuel burns into the station\'s tank, and the tank charges the piece.'],
      item='armor_station', deps=['synergy_boots'], subtitle='Suit service')
quest('infusion', 15, 2.5, 'Infusion',
      ['Put a Synergy piece and any armor piece for the same slot in the Armor Station and press &eINFUSE&r (diamond strength at first; netherite after the helmet test, anything stronger after the chestplate test). The donor is used up and the Synergy piece takes on its armor and toughness, on top of the frame.',
       '', 'A new infusion replaces the old one, so two diamond chestplates still make a diamond-strength piece. Infuse netherite and you beat netherite.'],
      icon='synergy_chestplate', check=True, deps=['armor_station'], subtitle='Make it tough')
quest('suit_power', 16.5, 2.5, 'Suit Power',
      ['Modules run on charge: 1 a minute each, 4 a minute for flight while flying. Each piece holds 240.',
       '', 'Fuel, cheapest first: &eEnriched Goop&r (40 charge), goop (5), bio fuel (0.5), then credits (300 CR a charge, billed when a piece runs dry). Switch credit backup off at the station if you\'d rather the modules just stop. Armor protection never needs charge.'],
      item='enriched_goop', deps=['armor_station'], subtitle='Keep it charged')
quest('tooling', 12, 5, 'Tooling Program',
      ['From level 5, ask Dr. Pike in R&D about &eGoop-Forged tools&r. Each tool has its own test: creatures to defeat and things to hand over, including the netherite tool it is built from.',
       '', 'Passing a test gets you the tool and its &eForging Permit&r. The permit is the smithing template for that tool and comes back every time you forge. The shop sells each tool once its test is passed.'],
      icon='forging_permit_shovel', check=True, deps=['desk'], subtitle='Talk to R&D', shape='gear')
quest('tool_shovel', 13.5, 5, 'Goop-Forged Shovel',
      ['Test 1 (level 5): defeat 25 Sandbiters. Hand over a Netherite Shovel and 2 Blocks of Company Alloy.', '', 'Digs 3 x 3.'],
      item='goop_forged_shovel', deps=['tooling'], subtitle='Test 1')
quest('tool_axe', 15, 5, 'Goop-Forged Axe',
      ['Test 2 (level 6): defeat 8 Ravagers. Hand over a Netherite Axe and a Totem of Undying.', '', 'Brings the whole tree down.'],
      item='goop_forged_axe', deps=['tool_shovel'], subtitle='Test 2')
quest('tool_pickaxe', 16.5, 5, 'Goop-Forged Pickaxe',
      ['Test 3 (level 7): defeat 2 Veinworms. Hand over a Netherite Pickaxe and 8 Ancient Debris.', '', 'Mines 3 x 3.'],
      item='goop_forged_pickaxe', deps=['tool_axe'], subtitle='Test 3')
quest('tool_sword', 18, 5, 'Goop-Forged Sword',
      ['Test 4 (level 8): defeat a Warden and a Wither. Hand over a Netherite Sword and a Nether Star.', '', 'Dissolves armor.'],
      item='goop_forged_sword', deps=['tool_pickaxe'], subtitle='Test 4', xp=200)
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
quest('mother_goop', 21, 1.5, 'Mother Goop',
      ['Field test 6 (level 10): fill a bucket at the Mother Pool, at the Breach in the Home Office, and turn it into &eMother Goop&r. Bring Dr. Pike your Hostile Takeover and the Mother Goop: the blade gains 15 damage, once.'],
      item='mother_goop', deps=['flight'], subtitle='Test 6', xp=500, shape='hexagon')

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

# ---- Achievements chapter: one quest per mod advancement, read from the mod's own files so it can't drift.
import json

ACH_ID = '4D4D4D0000000002'
RES = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources')
ADV = os.path.join(RES, 'data', 'middlemanagement', 'advancement')
MOD_LANG = json.load(open(os.path.join(RES, 'assets', 'middlemanagement', 'lang', 'en_us.json')))
# Rewards: (items, xp levels). Useful at the stage you earn them, never credits, keycards or anything the shop gates.
G, E, P = 'company_goop', 'enriched_goop', 'cracked_ender_pearl'
ACH_REWARDS = {
    'root': ([(G, 4), ('minecraft:bread', 8)], 1),
    'hired': ([(G, 16), ('coffee', 4)], 3),
    'goopified': ([(G, 8)], 2),
    'sandbiter': ([('minecraft:golden_carrot', 8)], 2),
    'thumper': ([('partial_lifeblood_vial', 2)], 3),
    'prescience': ([('prescience_goop', 2)], 3),
    'overtime': ([('almond_water', 4), (P, 2)], 3),
    'overtime_exit': ([(P, 4), ('minecraft:golden_apple', 1)], 5),
    'speeder': ([(E, 8)], 3),
    'carrier': ([(E, 16)], 3),
    'ornithopter': ([(E, 16)], 3),
    'level_4': ([('minecraft:diamond', 3), (G, 32)], 5),
    'level_8': ([('minecraft:netherite_ingot', 1), (E, 16)], 10),
    'level_12': ([('minecraft:nether_star', 1), (E, 64)], 20),
    'synthesizer': ([(E, 8)], 5),
    'transit_pad': ([('goop_canister', 1), (G, 16)], 3),
    'company_alloy': ([(E, 8)], 5),
    'deflector_belt': ([(E, 4)], 3),
    'dosimeter': ([('minecraft:golden_apple', 2)], 5),
    'goop_forged': ([(E, 16)], 5),
    'energy_siphon': ([(E, 4)], 3),
    'severance_pulse': ([(E, 4)], 3),
    'synergy_suit': ([(E, 32)], 10),
    'elder_worm': ([('minecraft:totem_of_undying', 1), ('partial_lifeblood_vial', 4)], 15),
    'sandwalker': ([('minecraft:golden_apple', 1)], 3),
    'wormtooth_blade': ([('minecraft:diamond', 2)], 5),
    'home': ([(P, 4), ('minecraft:golden_apple', 2)], 10),
    'last_shareholder': ([('minecraft:netherite_ingot', 2), ('minecraft:totem_of_undying', 1)], 20),
    'brian': ([('minecraft:enchanted_golden_apple', 1), ('minecraft:nether_star', 1)], 30),
    'goop_portal': ([('minecraft:nether_star', 1)], 20),
}
SHAPES = {'task': '', 'goal': 'hexagon', 'challenge': 'gear'}


def text(c):
    if isinstance(c, dict):
        return MOD_LANG.get(c.get('translate', ''), c.get('translate', ''))
    return str(c)


ADVS = {}
for f in sorted(os.listdir(ADV)):
    d = json.load(open(os.path.join(ADV, f)))
    if 'display' in d:
        ADVS[f[:-5]] = d
missing = set(ADVS) ^ set(ACH_REWARDS)
assert not missing, 'advancements and rewards out of step: %s' % sorted(missing)

kids = {}
for k, d in ADVS.items():
    kids.setdefault((d.get('parent') or '').split('/')[-1].split(':')[-1], []).append(k)
ACH_QUESTS, ACH_IDS, row = [], {}, [0]


def place(k, depth):
    d = ADVS[k]
    disp = d['display']
    seed('achievement/' + k)
    qid = nid()
    ACH_IDS[k] = qid
    parent = (d.get('parent') or '').split(':')[-1]
    items, levels = ACH_REWARDS[k]
    q = {'id': qid, 'x': float(depth * 2), 'y': float(row[0] * 1.5),
         'dependencies': [ACH_IDS[parent]] if parent in ACH_IDS else [],
         'icon': {'id': disp['icon']['id']},
         'tasks': [{'id': nid(), 'type': 'advancement', 'advancement': 'middlemanagement:' + k, 'criterion': ''}],
         'rewards': [item_reward(i, n) for i, n in items] + [{'id': nid(), 'type': 'xp_levels', 'xp_levels': levels}]}
    shape = SHAPES.get(disp.get('frame', 'task'), '')
    if shape:
        q['shape'] = shape
    ACH_QUESTS.append(q)
    LANG['quest.%s.title' % qid] = text(disp['title'])
    LANG['quest.%s.quest_desc' % qid] = [text(disp['description']) + '.' if not text(disp['description']).endswith('.') else text(disp['description'])]
    first = True
    for c in sorted(kids.get(k, [])):
        if not first:
            row[0] += 1
        first = False
        place(c, depth + 1)


for r in sorted(kids['']):
    place(r, 0)
    row[0] += 1
assert len(ACH_QUESTS) == len(ADVS)

# Text goes inline (title/subtitle/description), like the pack's JJK chapters: no lang files or title lines to paste.
for q in QUESTS + ACH_QUESTS:
    for field, key in (('title', 'title'), ('subtitle', 'quest_subtitle'), ('description', 'quest_desc')):
        v = LANG.pop('quest.%s.%s' % (q['id'], key), None)
        if v is not None:
            q[field] = v
assert not LANG
chapter['title'] = 'Middle Management'
ach_chapter = dict(chapter, filename='middle_management_achievements', id=ACH_ID, order_index=1,
                   title='Middle Management: Achievements', icon={'id': 'middlemanagement:eotm_plaque'}, quests=ACH_QUESTS)

os.makedirs(os.path.join(OUT, 'chapters'), exist_ok=True)
for name, ch in (('middle_management', chapter), ('middle_management_achievements', ach_chapter)):
    with open(os.path.join(OUT, 'chapters', name + '.snbt'), 'w') as f:
        f.write(snbt(ch) + '\n')
print(len(QUESTS), '+', len(ACH_QUESTS), 'quests written to', os.path.normpath(OUT))
