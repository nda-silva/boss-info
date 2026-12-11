#!/usr/bin/env python3
"""
Builds src/main/resources/com/bossinfo/bosses.json from the Old School RuneScape Wiki.

For every boss it reads:
  * the Infobox Monster of the boss page(s): combat stats, defences, elemental weakness, immunities...
  * the first paragraph and the location of the boss page
  * every {{Recommended equipment}} table of the strategy page (one per setup/style)
and resolves every recommended item to its item id through the item's Infobox Item.

Usage:
  python scripts/build_boss_data.py [--cache DIR]

--cache keeps the raw API answers on disk, so re-running only re-parses them.
Wiki content is licensed CC BY-NC-SA 3.0; see README.md.
"""

import argparse
import datetime
import hashlib
import html
import json
import os
import re
import sys
import time
import urllib.parse
import urllib.request

API = "https://oldschool.runescape.wiki/api.php"
USER_AGENT = "boss-info-runelite-plugin-data-builder/1.0"
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "com", "bossinfo",
                   "bosses.json")

# ---------------------------------------------------------------------------------------------------------------
# Boss table. The key is the RuneLite HiscoreSkill enum name; the plugin uses it for the icon and the hiscores.
#   page:       wiki page of the boss (description, location, infobox)
#   monsters:   wiki pages whose Infobox Monster gives the forms shown (default: page)
#   strategy:   wiki page with the {{Recommended equipment}} tables (default: page + "/Strategies"), None for none
#   include / exclude: regexes on the form label to keep / drop
#   kc:         extra RuneLite kill count keys (lowercase) besides the ones derived from the hiscore name
#   kc_extra:   extra kill counts shown under the main one, label -> keys
#   note:       shown instead of gear when the strategy page has none
# ---------------------------------------------------------------------------------------------------------------
GWD = "GOD_WARS"
WILDY = "WILDERNESS"
SLAYER = "SLAYER"
RAIDS = "RAIDS"
DT2 = "DESERT_TREASURE_II"
MINIGAME = "MINIGAMES"
SKILLING = "SKILLING"
OTHER = "OTHER"

QUEST_FORMS = r"^(quest|dragon slayer ii|asleep|defeated|destroyed|dead|dying|invulnerable|charging|core-ejected)$"

BOSSES = {
    "ABYSSAL_SIRE": dict(name="Abyssal Sire", category=SLAYER, page="Abyssal Sire"),
    "ALCHEMICAL_HYDRA": dict(name="Alchemical Hydra", category=SLAYER, page="Alchemical Hydra"),
    "AMOXLIATL": dict(name="Amoxliatl", category=OTHER, page="Amoxliatl"),
    "ARAXXOR": dict(name="Araxxor", category=SLAYER, page="Araxxor"),
    "ARTIO": dict(name="Artio", category=WILDY, page="Artio"),
    "BARROWS_CHESTS": dict(name="Barrows", category=MINIGAME, page="Barrows",
                           monsters=["Ahrim the Blighted", "Dharok the Wretched", "Guthan the Infested",
                                     "Karil the Tainted", "Torag the Corrupted", "Verac the Defiled"]),
    "BRUTUS": dict(name="Brutus", category=OTHER, page="Brutus"),
    # Since June 2025 Bryophyta and Obor only count a kill when their chest is opened with the key: "Your Bryophyta
    # chests opened count is: [number]." (OSRS Wiki, Chest (Bryophyta's lair)); Obor's chest is assumed to say the same.
    "BRYOPHYTA": dict(name="Bryophyta", category=OTHER, page="Bryophyta", strategy=None,
                      kc=["bryophyta chests opened"]),
    "CALLISTO": dict(name="Callisto", category=WILDY, page="Callisto"),
    "CALVARION": dict(name="Calvar'ion", category=WILDY, page="Calvar'ion",
                      location="Skeletal Tomb (level 21 Wilderness)"),
    "CERBERUS": dict(name="Cerberus", category=SLAYER, page="Cerberus"),
    "CHAMBERS_OF_XERIC": dict(name="Chambers of Xeric", category=RAIDS, page="Chambers of Xeric",
                              monsters=["Great Olm"], exclude=[r"challenge mode"]),
    "CHAMBERS_OF_XERIC_CHALLENGE_MODE": dict(name="Chambers of Xeric: Challenge Mode", category=RAIDS,
                                             page="Chambers of Xeric/Challenge Mode", monsters=["Great Olm"],
                                             include=[r"challenge mode"], strategy="Chambers of Xeric/Strategies",
                                             info="Chambers of Xeric"),
    "CHAOS_ELEMENTAL": dict(name="Chaos Elemental", category=WILDY, page="Chaos Elemental"),
    "CHAOS_FANATIC": dict(name="Chaos Fanatic", category=WILDY, page="Chaos Fanatic"),
    "COMMANDER_ZILYANA": dict(name="Commander Zilyana", category=GWD, page="Commander Zilyana"),
    "CORPOREAL_BEAST": dict(name="Corporeal Beast", category=OTHER, page="Corporeal Beast"),
    "CRAZY_ARCHAEOLOGIST": dict(name="Crazy Archaeologist", category=WILDY, page="Crazy archaeologist"),
    "DAGANNOTH_PRIME": dict(name="Dagannoth Prime", category=OTHER, page="Dagannoth Prime",
                            strategy="Dagannoth Kings/Strategies"),
    "DAGANNOTH_REX": dict(name="Dagannoth Rex", category=OTHER, page="Dagannoth Rex",
                          strategy="Dagannoth Kings/Strategies"),
    "DAGANNOTH_SUPREME": dict(name="Dagannoth Supreme", category=OTHER, page="Dagannoth Supreme",
                              strategy="Dagannoth Kings/Strategies"),
    "DERANGED_ARCHAEOLOGIST": dict(name="Deranged Archaeologist", category=OTHER, page="Deranged archaeologist"),
    "DOOM_OF_MOKHAIOTL": dict(name="Doom of Mokhaiotl", category=MINIGAME, page="Doom of Mokhaiotl",
                              exclude=[r"shielded", r"burrowed"],
                              location="Ruins of Mokhaiotl (beneath the Tlati Rainforest)"),
    "DUKE_SUCELLUS": dict(name="Duke Sucellus", category=DT2, page="Duke Sucellus",
                          kc_extra={"Awakened": ["duke sucellus (awakened)"]}),
    "GENERAL_GRAARDOR": dict(name="General Graardor", category=GWD, page="General Graardor"),
    "GIANT_MOLE": dict(name="Giant Mole", category=OTHER, page="Giant Mole"),
    "GROTESQUE_GUARDIANS": dict(name="Grotesque Guardians", category=SLAYER, page="Grotesque Guardians",
                                monsters=["Dusk", "Dawn"]),
    "HESPORI": dict(name="Hespori", category=SKILLING, page="Hespori", location="Farming Guild (west wing cave)"),
    "KALPHITE_QUEEN": dict(name="Kalphite Queen", category=OTHER, page="Kalphite Queen"),
    "KING_BLACK_DRAGON": dict(name="King Black Dragon", category=OTHER, page="King Black Dragon"),
    "KRAKEN": dict(name="Kraken", category=SLAYER, page="Kraken", exclude=[r"^whirlpool$"]),
    "KREEARRA": dict(name="Kree'arra", category=GWD, page="Kree'arra"),
    "KRIL_TSUTSAROTH": dict(name="K'ril Tsutsaroth", category=GWD, page="K'ril Tsutsaroth"),
    "LUNAR_CHESTS": dict(name="Moons of Peril", category=MINIGAME, page="Moons of Peril",
                         monsters=["Blood Moon", "Blue Moon", "Eclipse Moon"], kc=["lunar chest"]),
    "MAD_ANGEL": dict(name="Mad Angel", category=OTHER, page="Mad Angel"),
    "MAGGOT_KING": dict(name="Maggot King", category=OTHER, page="Maggot King"),
    "MIMIC": dict(name="The Mimic", category=MINIGAME, page="The Mimic", kc=["the mimic"],
                  location="Watson's house (upstairs)"),
    "NEX": dict(name="Nex", category=GWD, page="Nex", location="Ancient Prison (God Wars Dungeon)"),
    "NIGHTMARE": dict(name="The Nightmare", category=OTHER, page="The Nightmare", kc=["the nightmare"]),
    "PHOSANIS_NIGHTMARE": dict(name="Phosani's Nightmare", category=OTHER, page="Phosani's Nightmare"),
    "OBOR": dict(name="Obor", category=OTHER, page="Obor", strategy=None, kc=["obor chests opened"]),
    "PHANTOM_MUSPAH": dict(name="Phantom Muspah", category=OTHER, page="Phantom Muspah"),
    "SARACHNIS": dict(name="Sarachnis", category=OTHER, page="Sarachnis"),
    "SCORPIA": dict(name="Scorpia", category=WILDY, page="Scorpia"),
    "SCURRIUS": dict(name="Scurrius", category=OTHER, page="Scurrius"),
    "SHELLBANE_GRYPHON": dict(name="Shellbane Gryphon", category=OTHER, page="Shellbane gryphon",
                              location="Shellbane Gryphon Cave (the Great Conch)"),
    "SKOTIZO": dict(name="Skotizo", category=OTHER, page="Skotizo"),
    "SOL_HEREDIT": dict(name="Sol Heredit", category=MINIGAME, page="Sol Heredit"),
    "SPINDEL": dict(name="Spindel", category=WILDY, page="Spindel", location="Web Chasm (level 29 Wilderness)"),
    "TEMPOROSS": dict(name="Tempoross", category=SKILLING, page="Tempoross", monsters=[]),
    "THE_GAUNTLET": dict(name="The Gauntlet", category=MINIGAME, page="The Gauntlet",
                         monsters=["Crystalline Hunllef"], strategy=None,
                         note="You can't bring gear into the Gauntlet: armour and weapons are made inside."),
    "THE_CORRUPTED_GAUNTLET": dict(name="The Corrupted Gauntlet", category=MINIGAME, page="The Gauntlet",
                                   monsters=["Corrupted Hunllef"], strategy=None,
                                   note="You can't bring gear into the Gauntlet: armour and weapons are made inside."),
    "THE_HUEYCOATL": dict(name="The Hueycoatl", category=OTHER, page="The Hueycoatl"),
    "THE_LEVIATHAN": dict(name="The Leviathan", category=DT2, page="The Leviathan",
                          kc_extra={"Awakened": ["leviathan (awakened)", "the leviathan (awakened)"]}),
    "THE_ROYAL_TITANS": dict(name="The Royal Titans", category=OTHER, page="Royal Titans",
                             monsters=["Eldric the Ice King", "Branda the Fire Queen"], kc=["royal titan"]),
    "THE_WHISPERER": dict(name="The Whisperer", category=DT2, page="The Whisperer",
                          kc_extra={"Awakened": ["whisperer (awakened)", "the whisperer (awakened)"]}),
    "THEATRE_OF_BLOOD": dict(name="Theatre of Blood", category=RAIDS, page="Theatre of Blood",
                             monsters=["Verzik Vitur"], include=[r"^normal"],
                             kc_extra={"Entry mode": ["theatre of blood entry mode"]}),
    "THEATRE_OF_BLOOD_HARD_MODE": dict(name="Theatre of Blood: Hard Mode", category=RAIDS,
                                       page="Theatre of Blood/Hard Mode", monsters=["Verzik Vitur"],
                                       include=[r"^hard"], strategy="Theatre of Blood/Strategies",
                                       info="Theatre of Blood"),
    "THE_FRACTURED_ARCHIVE": dict(name="The Fractured Archive", category=RAIDS, page="The Fractured Archive",
                                  monsters=["Ocellus"]),
    "THERMONUCLEAR_SMOKE_DEVIL": dict(name="Thermonuclear Smoke Devil", category=SLAYER,
                                      page="Thermonuclear smoke devil"),
    "TOMBS_OF_AMASCUT": dict(name="Tombs of Amascut", category=RAIDS, page="Tombs of Amascut",
                             monsters=["Tumeken's Warden", "Elidinis' Warden"],
                             kc_extra={"Entry mode": ["tombs of amascut entry mode"]}),
    "TOMBS_OF_AMASCUT_EXPERT": dict(name="Tombs of Amascut: Expert Mode", category=RAIDS,
                                    page="Tombs of Amascut", monsters=["Tumeken's Warden", "Elidinis' Warden"],
                                    description="The Tombs of Amascut at raid level 300 or higher (expert mode), "
                                                "with more and harder invocations active.",
                                    strategy="Tombs of Amascut/Strategies"),
    "TZKAL_ZUK": dict(name="TzKal-Zuk", category=MINIGAME, page="TzKal-Zuk", strategy="Inferno/Strategies",
                      location="The Inferno (Mor Ul Rek)"),
    "TZTOK_JAD": dict(name="TzTok-Jad", category=MINIGAME, page="TzTok-Jad",
                      strategy="TzHaar Fight Cave/Strategies", location="TzHaar Fight Cave (Mor Ul Rek)"),
    "VARDORVIS": dict(name="Vardorvis", category=DT2, page="Vardorvis",
                      kc_extra={"Awakened": ["vardorvis (awakened)"]}),
    "VENENATIS": dict(name="Venenatis", category=WILDY, page="Venenatis"),
    "VETION": dict(name="Vet'ion", category=WILDY, page="Vet'ion"),
    "VORKATH": dict(name="Vorkath", category=OTHER, page="Vorkath"),
    "WINTERTODT": dict(name="Wintertodt", category=SKILLING, page="Wintertodt", monsters=[],
                       location="Prison of Wintertodt (northern Kourend)"),
    "YAMA": dict(name="Yama", category=OTHER, page="Yama"),
    "ZALCANO": dict(name="Zalcano", category=SKILLING, page="Zalcano"),
    "ZULRAH": dict(name="Zulrah", category=OTHER, page="Zulrah", location="Zul-Andra"),
}

# Names that don't fit a grid tile in two lines (the panel shows the full name in tooltips and details).
TILE_NAMES = {
    "CHAMBERS_OF_XERIC_CHALLENGE_MODE": "Chambers of Xeric (CM)",
    "THEATRE_OF_BLOOD_HARD_MODE": "Theatre of Blood (HM)",
    "TOMBS_OF_AMASCUT_EXPERT": "ToA: Expert Mode",
    "THE_CORRUPTED_GAUNTLET": "Corrupted Gauntlet",
}

# Abbreviations players search for; the panel matches them as prefixes of the search text.
ALIASES = {
    "AMOXLIATL": ["moxi"],
    "CHAMBERS_OF_XERIC": ["cox", "raids 1"],
    "CHAMBERS_OF_XERIC_CHALLENGE_MODE": ["cox cm", "cm", "raids 1"],
    "COMMANDER_ZILYANA": ["sara", "saradomin", "zily"],
    "CORPOREAL_BEAST": ["corp"],
    "DAGANNOTH_PRIME": ["dks", "dagannoth kings"],
    "DAGANNOTH_REX": ["dks", "dagannoth kings"],
    "DAGANNOTH_SUPREME": ["dks", "dagannoth kings"],
    "GENERAL_GRAARDOR": ["bandos"],
    "GROTESQUE_GUARDIANS": ["gg", "ggs"],
    "KALPHITE_QUEEN": ["kq"],
    "KING_BLACK_DRAGON": ["kbd"],
    "KREEARRA": ["arma", "armadyl"],
    "KRIL_TSUTSAROTH": ["zammy", "zamorak"],
    "LUNAR_CHESTS": ["moons", "perilous moons", "pmoons"],
    "PHOSANIS_NIGHTMARE": ["pnm"],
    "SOL_HEREDIT": ["colosseum", "fortis"],
    "THE_CORRUPTED_GAUNTLET": ["cg"],
    "THE_HUEYCOATL": ["huey"],
    "THE_LEVIATHAN": ["levi"],
    "THEATRE_OF_BLOOD": ["tob", "raids 2"],
    "THEATRE_OF_BLOOD_HARD_MODE": ["tob hm", "hmt", "raids 2"],
    "THERMONUCLEAR_SMOKE_DEVIL": ["thermy"],
    "TOMBS_OF_AMASCUT": ["toa", "raids 3"],
    "TOMBS_OF_AMASCUT_EXPERT": ["toa expert", "raids 3"],
    "TZKAL_ZUK": ["inferno"],
    "TZTOK_JAD": ["fight caves", "fc"],
    "WINTERTODT": ["wt", "todt"],
}

# Where "Path to here" leads: (name, [(x, y, plane), ...]), sent to a route plugin (several points: it picks the one
# reached first). Instanced fights and lairs behind keys, kill counts or levers are not on the routing map, so those
# lead to the last reachable spot: the entrance, lobby or door. Every point was checked reachable (2026-12) against
# Shortest Path's collision map and transports, which Reimagined World Map plans with too. The wiki's own map
# coordinates are not always game coordinates (KQ, Dagannoth Kings) and some are on the wrong floor (God Wars).
ROUTES = {
    "ABYSSAL_SIRE": ("Abyssal Nexus", [(3108, 4785, 0), (2968, 4785, 0), (2978, 4849, 0), (3103, 4849, 0)]),
    "ALCHEMICAL_HYDRA": ("Mount Karuulm (Karuulm Slayer Dungeon)", [(1311, 3806, 0)]),
    "AMOXLIATL": ("Ruins of Tapoyauik (Frost Nagua chamber lift)", [(1631, 9632, 0)]),
    "ARAXXOR": ("Morytania Spider Cave", [(3630, 9813, 0)]),
    "ARTIO": ("Hunter's End", [(3116, 3679, 0)]),
    "BARROWS_CHESTS": ("Barrows", [(3567, 3291, 0)]),
    "BRUTUS": ("Lumbridge cow field", [(3263, 3297, 0)]),
    "BRYOPHYTA": ("Bryophyta's gate (Varrock Sewers)", [(3174, 9898, 0)]),
    "CALLISTO": ("Callisto's Den", [(3290, 3848, 0)]),
    "CALVARION": ("Graveyard of Shadows (Skeletal Tomb)", [(3164, 3672, 0)]),
    "CERBERUS": ("Cerberus' Lair", [(1238, 1250, 0), (1366, 1250, 0), (1302, 1314, 0)]),
    "CHAMBERS_OF_XERIC": ("Chambers of Xeric (Mount Quidamortem)", [(1245, 3557, 0)]),
    "CHAMBERS_OF_XERIC_CHALLENGE_MODE": ("Chambers of Xeric (Mount Quidamortem)", [(1245, 3557, 0)]),
    "CHAOS_ELEMENTAL": ("West of the Rogues' Castle", [(3261, 3927, 0)]),
    "CHAOS_FANATIC": ("West of the Lava Maze", [(2979, 3846, 0)]),
    "COMMANDER_ZILYANA": ("God Wars Dungeon (Saradomin rope)", [(2912, 5300, 2)]),
    "CORPOREAL_BEAST": ("Corporeal Beast's Lair", [(2964, 4382, 2)]),
    "CRAZY_ARCHAEOLOGIST": ("Ruins (west)", [(2977, 3702, 0)]),
    "DAGANNOTH_PRIME": ("Waterbirth Island Dungeon entrance", [(2523, 3740, 0)]),
    "DAGANNOTH_REX": ("Waterbirth Island Dungeon entrance", [(2523, 3740, 0)]),
    "DAGANNOTH_SUPREME": ("Waterbirth Island Dungeon entrance", [(2523, 3740, 0)]),
    "DERANGED_ARCHAEOLOGIST": ("Fossil Island (Tar Swamp)", [(3681, 3742, 0)]),
    "DOOM_OF_MOKHAIOTL": ("Ruins of Mokhaiotl (waystone)", [(1311, 9497, 1)]),
    "DUKE_SUCELLUS": ("Ghorrock Prison entrance", [(2912, 10336, 0)]),
    "GENERAL_GRAARDOR": ("God Wars Dungeon (Bandos)", [(2862, 5354, 2)]),
    "GIANT_MOLE": ("Mole Hole (under Falador Park)", [(1759, 5189, 0)]),
    "GROTESQUE_GUARDIANS": ("Slayer Tower (top floor)", [(3428, 3537, 2)]),
    "HESPORI": ("Farming Guild (west wing)", [(1229, 3729, 0)]),
    "KALPHITE_QUEEN": ("Kalphite Lair (Queen's chamber)", [(3480, 9495, 0)]),
    "KING_BLACK_DRAGON": ("King Black Dragon Lair", [(2273, 4695, 0)]),
    "KRAKEN": ("Kraken Cove entrance", [(2278, 3610, 0)]),
    "KREEARRA": ("God Wars Dungeon (Armadyl)", [(2846, 5296, 2)]),
    "KRIL_TSUTSAROTH": ("God Wars Dungeon (Zamorak)", [(2925, 5333, 2)]),
    "LUNAR_CHESTS": ("Neypotzli entrance", [(1440, 9615, 1)]),
    "MAD_ANGEL": ("Ardeaglais", [(2536, 2209, 0)]),
    "MAGGOT_KING": ("Maggot King's lair entrance", [(2678, 7850, 0)]),
    # The strange casket is upstairs at 1646 3570 1 (OSRS Wiki, Strange casket); this is the top of the east stairs.
    # Shortest Path's tables have no stairs in this house, Reimagined World Map's passages do.
    "MIMIC": ("Watson's house (strange casket, upstairs)", [(1647, 3572, 1)]),
    "NEX": ("God Wars Dungeon (frozen door)", [(2886, 5280, 2)]),
    "NIGHTMARE": ("Sisterhood Sanctuary (under Slepe)", [(3808, 9700, 1)]),
    "PHOSANIS_NIGHTMARE": ("Sisterhood Sanctuary (under Slepe)", [(3808, 9700, 1)]),
    "OBOR": ("Obor's gate (Edgeville Dungeon)", [(3096, 9833, 0)]),
    "PHANTOM_MUSPAH": ("Ghorrock Dungeon", [(2909, 10317, 0)]),
    "SARACHNIS": ("Forthos Dungeon", [(1840, 9900, 0)]),
    "SCORPIA": ("Scorpion Pit cave", [(3233, 10341, 0)]),
    "SCURRIUS": ("Varrock Sewers (Scurrius' lair)", [(3281, 9867, 0)]),
    "SHELLBANE_GRYPHON": ("Shellbane Gryphon Cave (the Great Conch)", [(3175, 2477, 0)]),
    "SKOTIZO": ("Catacombs of Kourend (altar)", [(1664, 10049, 0)]),
    "SOL_HEREDIT": ("Fortis Colosseum entrance", [(1793, 3107, 0)]),
    "SPINDEL": ("Ruins (east): Web Chasm in the north-east corner", [(3165, 3734, 0)]),
    "TEMPOROSS": ("Ruins of Unkah dock (boat to Tempoross Cove)", [(3148, 2843, 0)]),
    "THE_GAUNTLET": ("The Gauntlet (Prifddinas)", [(3228, 6116, 0)]),
    "THE_CORRUPTED_GAUNTLET": ("The Gauntlet (Prifddinas)", [(3228, 6116, 0)]),
    "THE_HUEYCOATL": ("The Darkfrost", [(1509, 3289, 0)]),
    "THE_LEVIATHAN": ("The Scar (Leviathan's island)", [(2077, 6368, 0)]),
    "THE_ROYAL_TITANS": ("Asgarnian Ice Dungeon (Royal Titans)", [(2952, 9574, 0)]),
    "THE_WHISPERER": ("Lassar Undercity (Sunken Cathedral)", [(2656, 6369, 0)]),
    "THEATRE_OF_BLOOD": ("Theatre of Blood (Ver Sinhaza)", [(3664, 3219, 0)]),
    "THEATRE_OF_BLOOD_HARD_MODE": ("Theatre of Blood (Ver Sinhaza)", [(3664, 3219, 0)]),
    "THE_FRACTURED_ARCHIVE": ("The Fractured Archive", [(4127, 5561, 0)]),
    "THERMONUCLEAR_SMOKE_DEVIL": ("Smoke Devil Dungeon", [(2360, 9452, 0)]),
    "TOMBS_OF_AMASCUT": ("Tombs of Amascut lobby", [(3359, 9128, 0)]),
    "TOMBS_OF_AMASCUT_EXPERT": ("Tombs of Amascut lobby", [(3359, 9128, 0)]),
    "TZKAL_ZUK": ("The Inferno entrance (Mor Ul Rek)", [(2496, 5119, 0)]),
    "TZTOK_JAD": ("TzHaar Fight Cave entrance", [(2439, 5172, 0)]),
    "VARDORVIS": ("The Stranglewood (Ritual Site)", [(1128, 3417, 0)]),
    "VENENATIS": ("Silk Chasm", [(3319, 3798, 0)]),
    "VETION": ("Vet'ion's Rest", [(3219, 3788, 0)]),
    "VORKATH": ("Ungael (Vorkath's ice chunks)", [(2271, 4052, 0)]),
    "WINTERTODT": ("Wintertodt", [(1630, 3981, 0)]),
    "YAMA": ("Chasm of Fire (Voice of Yama)", [(1439, 10076, 0)]),
    "ZALCANO": ("Zalcano (beneath Prifddinas)", [(3033, 6068, 0)]),
    "ZULRAH": ("Zul-Andra", [(2196, 3056, 0)]),
}
# Bosses with nowhere to go. None today: the Mimic, once fought straight from a clue casket, is now fought by
# showing a mimic casket to the strange casket in Watson's house.
NO_ROUTE = set()

# What to carry, shown as the boss's "Bring" list: (name, wiki page of the item whose icon is shown, what it is for,
# at most 60 characters). Items needed to get in (keys, tools, things handed over) and items the fight calls for
# (antipoison against a boss that poisons, an axe for Bryophyta's growthlings); not gear, food or potions everyone
# brings. From each boss's OSRS Wiki page and strategy guide (2026-12). Route plugins plan some ways in without
# knowing they are locked (Reimagined World Map goes through the brass key shed), so an item needed on one way only
# is listed with that way named.
_GWD_ROPE = ("Rope", "Rope", "Gets you into the dungeon the first time")
_GWD_BOOTS = ("Climbing boots", "Climbing boots", "Needed each trip unless you teleport to Trollheim")
_EDGEVILLE_LEVER_WEB = ("Knife or slash weapon", "Knife", "Cuts the web, if the route takes the Edgeville lever")
_BRASS_KEY = ("Brass key", "Brass key", "If the route takes the locked shed west of the Cooks' Guild")
_WATERBIRTH = [
    ("Pet rock", "Pet rock", "Stands in for a partner on the door buttons"),
    ("Rune thrownaxe", "Rune thrownaxe", "Its special opens the doors when you have no partner"),
    ("Antidote++", "Antidote++(4)", "Spinolyps around the kings poison you"),
]
_VERZIK = [("Poisoned weapon", "Dragon dagger(p++)", "Kills the Athanatos at Verzik; a serpentine helm works too")]
BRING = {
    "ALCHEMICAL_HYDRA": [
        ("Boots of stone", "Boots of stone", "Or granite boots; the heat hurts unless Elite Kebos diary"),
        ("Antidote++", "Antidote++(4)", "The Hydra poisons you; cooked moonlight antelope also cures"),
    ],
    "ARAXXOR": [("Anti-venom", "Anti-venom(4)", "His attacks and acid pools envenom you")],
    "BARROWS_CHESTS": [("Spade", "Spade", "Dig on each mound to enter the brothers' crypts")],
    "BRYOPHYTA": [
        ("Mossy key", "Mossy key", "Opens the gate the first time, and her chest after each kill"),
        ("Axe", "Bronze axe", "Only an axe or secateurs kills her growthlings"),
        ("Antipoison", "Antipoison(4)", "She poisons on members' worlds"),
        _BRASS_KEY,
        ("Knife or slash weapon", "Knife", "Cuts the sewer web, if the route takes the Varrock manhole"),
    ],
    "CERBERUS": [("Dusty key", "Dusty key", "For the Taverley Dungeon gate; the 70 Agility pipe skips it")],
    "CHAOS_ELEMENTAL": [_EDGEVILLE_LEVER_WEB],
    "COMMANDER_ZILYANA": [
        ("Ropes", "Rope", "Three the first time: one for the dungeon, two for her side"),
        _GWD_BOOTS,
    ],
    "DAGANNOTH_PRIME": _WATERBIRTH,
    "DAGANNOTH_REX": _WATERBIRTH,
    "DAGANNOTH_SUPREME": _WATERBIRTH,
    "DERANGED_ARCHAEOLOGIST": [
        ("Axe", "Bronze axe", "Chops the swamp vine on the way to him"),
        ("Rake", "Rake", "Clears small vines, if the route crosses the whole swamp"),
    ],
    "DOOM_OF_MOKHAIOTL": [("Anti-venom", "Anti-venom(4)", "The Doom envenoms you")],
    "GENERAL_GRAARDOR": [
        ("Hammer", "Hammer", "Bangs open the big door; any warhammer works too"),
        _GWD_ROPE,
        _GWD_BOOTS,
    ],
    "GIANT_MOLE": [
        ("Spade", "Spade", "Dig a mole hill in Falador Park to get in"),
        ("Light source", "Bullseye lantern", "The dark tunnels hurt you without one"),
    ],
    "GROTESQUE_GUARDIANS": [
        ("Brittle key", "Brittle key", "Unlocks the gate to the roof the first time"),
        ("Rock hammer", "Rock hammer", "Finishes them off; a granite hammer works too"),
    ],
    "HESPORI": [
        ("Hespori seed", "Hespori seed", "Plant it with a seed dibber; it grows for 22 to 32 hours"),
        ("Spade", "Spade", "Digging up the grown plant wakes Hespori"),
        ("Antipoison", "Antipoison(4)", "Hespori poisons you"),
    ],
    "KALPHITE_QUEEN": [
        ("Ropes", "Rope", "Two to get down to her; they stay with the Hard Desert diary"),
        ("Antipoison", "Antipoison(4)", "Her guardians and soldiers on the way poison you"),
    ],
    "KING_BLACK_DRAGON": [
        ("Anti-dragon shield", "Anti-dragon shield", "Or an antifire potion, against his dragonfire"),
        ("Antipoison", "Antipoison(4)", "His poison breath poisons you"),
    ],
    "KREEARRA": [
        ("Crossbow", "Bronze crossbow", "Any crossbow, to grapple across to Armadyl's side"),
        ("Mith grapple", "Mith grapple", "Fired from the crossbow; needs 70 Ranged"),
        _GWD_ROPE,
        _GWD_BOOTS,
    ],
    "KRIL_TSUTSAROTH": [
        ("Antidote++", "Antidote++(4)", "His melee poisons you, even through Protect from Melee"),
        _GWD_ROPE,
        _GWD_BOOTS,
    ],
    "MAGGOT_KING": [("Antipoison", "Antipoison(4)", "Its green spit poisons you")],
    "MIMIC": [("Mimic casket", "Mimic", "Show it to the strange casket upstairs in Watson's house")],
    "NEX": [
        ("Frozen key", "Frozen key (The Frozen Door)", "Opens the frozen door the first time; then it stays open"),
        ("Antipoison", "Antipoison(4)", "Her smoke phase poisons you"),
        _GWD_ROPE,
        _GWD_BOOTS,
    ],
    "OBOR": [
        ("Giant key", "Giant key", "Opens the gate the first time, and his chest after each kill"),
        _BRASS_KEY,
    ],
    "SARACHNIS": [("Knife or slash weapon", "Knife", "Cuts the webs blocking her tomb")],
    "SCORPIA": [
        ("Antidote++", "Antidote++(4)", "Scorpia and her offspring poison you"),
        _EDGEVILLE_LEVER_WEB,
    ],
    "SHELLBANE_GRYPHON": [("Tortugan shield", "Tortugan shield", "Its melee hits hard without one, even through prayer")],
    "SKOTIZO": [("Dark totem", "Dark totem", "Used on the altar to get in; one per attempt")],
    "THE_FRACTURED_ARCHIVE": [("Lit sapphire lantern", "Sapphire lantern", "Lures a light creature to take you into the chasm")],
    "THE_WHISPERER": [("Blackstone fragment", "Blackstone fragment", "Starts the fight and takes you into the Shadow Realm")],
    "THEATRE_OF_BLOOD": _VERZIK,
    "THEATRE_OF_BLOOD_HARD_MODE": _VERZIK,
    "THERMONUCLEAR_SMOKE_DEVIL": [("Facemask", "Facemask", "Or a gas mask or slayer helmet; the smoke hurts without")],
    "TZKAL_ZUK": [("Fire cape", "Fire cape", "Given to TzHaar-Ket-Keh to enter, the first time only")],
    "VORKATH": [
        ("Antifire potion", "Antifire potion(4)", "Against his dragonfire, with a shield or Protect from Magic"),
        ("Anti-venom", "Anti-venom(4)", "His venom dragonfire envenoms you"),
    ],
    "YAMA": [("Sanfew serum", "Sanfew serum(4)", "Cures his poison, which starts at 20, and restores prayer")],
    "ZALCANO": [("Pickaxe", "Rune pickaxe", "Mines her once her armour is down, and the tephra")],
    "ZULRAH": [("Anti-venom", "Anti-venom(4)", "His attacks envenom you; a serpentine helm works too")],
}
# Bosses whose Bring card has no items but more to say than "nothing special": the activity hands out its tools.
BRING_NOTES = {
    "CHAMBERS_OF_XERIC": "The raid supplies its tools and potions",
    "CHAMBERS_OF_XERIC_CHALLENGE_MODE": "The raid supplies its tools and potions",
    "DUKE_SUCELLUS": "The asylum supplies the poison ingredients and a pickaxe",
    "LUNAR_CHESTS": "Neypotzli supplies food, potions and tools",
    "TEMPOROSS": "Crates at the cove supply a rope, bucket, hammer and harpoon",
    "THE_GAUNTLET": "Nothing: you enter with no items and make your gear inside",
    "THE_CORRUPTED_GAUNTLET": "Nothing: you enter with no items and make your gear inside",
    "TOMBS_OF_AMASCUT": "The raid hands out its supplies, and a bronze pickaxe",
    "TOMBS_OF_AMASCUT_EXPERT": "The raid hands out its supplies, and a bronze pickaxe",
    "WINTERTODT": "The crates there supply the axe, knife, hammer and tinderbox",
}

# Generic wiki pages (sets, groups of items) -> an item to show the icon of.
ITEM_ALIASES = {
    "Ava's device": "Ava's accumulator",
    "Blowpipe": "Toxic blowpipe",
    "Crystal armour": "Crystal body",
    "Dragonhide body": "Black d'hide body",
    "Dragonhide chaps": "Black d'hide chaps",
    "Eclipse moon armour": "Eclipse moon chestplate",
    "God blessing": "Holy blessing",
    "God book": "Holy book",
    "Void Knight equipment": "Void knight top",
}

SLOT_ALIASES = {"torso": "body", "gloves": "hands", "boots": "feet"}
SLOTS = ["head", "cape", "neck", "ammo", "weapon", "body", "shield", "legs", "hands", "feet", "ring", "special", "2h"]


# ---------------------------------------------------------------------------------------------------------------
# Wiki access
# ---------------------------------------------------------------------------------------------------------------
class Wiki:
    def __init__(self, cache):
        self.cache = cache
        if cache:
            os.makedirs(cache, exist_ok=True)

    def _get(self, params):
        url = API + "?" + urllib.parse.urlencode(params)
        key = hashlib.sha1(url.encode("utf-8")).hexdigest()
        path = os.path.join(self.cache, key + ".json") if self.cache else None
        if path and os.path.exists(path):
            with open(path, encoding="utf-8") as f:
                return json.load(f)
        for attempt in range(4):
            try:
                req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
                with urllib.request.urlopen(req, timeout=60) as resp:
                    data = json.load(resp)
                break
            except Exception as ex:  # network hiccup: back off and retry
                if attempt == 3:
                    raise
                print("  retrying after error:", ex, file=sys.stderr)
                time.sleep(5 * (attempt + 1))
        if path:
            with open(path, "w", encoding="utf-8") as f:
                json.dump(data, f)
        time.sleep(1)  # be gentle with the wiki
        return data

    def pages(self, titles):
        """{requested title: (resolved title, fragment, wikitext or None)}, following redirects."""
        out = {}
        titles = sorted(set(titles))
        for i in range(0, len(titles), 50):
            batch = titles[i:i + 50]
            data = self._get({"action": "query", "prop": "revisions", "rvprop": "content", "rvslots": "main",
                              "titles": "|".join(batch), "format": "json", "formatversion": "2",
                              "redirects": "1"})
            q = data.get("query", {})
            norm = {n["from"]: n["to"] for n in q.get("normalized", [])}
            redirects = {r["from"]: (r["to"], r.get("tofragment")) for r in q.get("redirects", [])}
            pages = {p["title"]: p for p in q.get("pages", [])}
            for t in batch:
                resolved = norm.get(t, t)
                fragment = None
                if resolved in redirects:
                    resolved, fragment = redirects[resolved]
                page = pages.get(resolved)
                text = None
                if page and "revisions" in page:
                    text = page["revisions"][0]["slots"]["main"]["content"]
                out[t] = (resolved, fragment, text)
        return out


# ---------------------------------------------------------------------------------------------------------------
# Wikitext helpers
# ---------------------------------------------------------------------------------------------------------------
def find_templates(text, name):
    """Every {{name ...}} in text (nested ones included), as the raw inner text without the braces."""
    found = []
    pattern = re.compile(r"\{\{\s*" + re.escape(name) + r"\s*(?=[|}\n])", re.I)
    for m in pattern.finditer(text):
        depth = 0
        i = m.start()
        while i < len(text):
            if text.startswith("{{", i):
                depth += 1
                i += 2
            elif text.startswith("}}", i):
                depth -= 1
                i += 2
                if depth == 0:
                    found.append((m.start(), text[m.start() + 2:i - 2]))
                    break
            else:
                i += 1
    return found


def split_params(inner):
    """Split template inner text on top-level pipes. Returns (positional list, named dict, ordered pairs)."""
    parts, depth_t, depth_l, buf = [], 0, 0, []
    i = 0
    while i < len(inner):
        two = inner[i:i + 2]
        if two == "{{":
            depth_t += 1
            buf.append(two)
            i += 2
            continue
        if two == "}}":
            depth_t -= 1
            buf.append(two)
            i += 2
            continue
        if two == "[[":
            depth_l += 1
            buf.append(two)
            i += 2
            continue
        if two == "]]":
            depth_l -= 1
            buf.append(two)
            i += 2
            continue
        c = inner[i]
        if c == "|" and depth_t == 0 and depth_l == 0:
            parts.append("".join(buf))
            buf = []
        else:
            buf.append(c)
        i += 1
    parts.append("".join(buf))
    positional, named, pairs = [], {}, []
    for p in parts[1:]:  # parts[0] is the template name
        if "=" in p and re.match(r"^\s*[^=\[\]{}]+?\s*=", p):
            k, v = p.split("=", 1)
            k, v = k.strip(), v.strip()
            named[k] = v
            pairs.append((k, v))
        else:
            positional.append(p.strip())
    return positional, named, pairs


def remove_templates(text, names):
    for name in names:
        for _, inner in sorted(find_templates(text, name), key=lambda t: -t[0]):
            text = text.replace("{{" + inner + "}}", "")
    return text


def clean(text):
    """Wikitext -> plain text."""
    if text is None:
        return ""
    text = re.sub(r"<ref[^>]*/>", "", text)
    text = re.sub(r"<ref[^>]*>.*?</ref>", "", text, flags=re.S)
    text = re.sub(r"<!--.*?-->", "", text, flags=re.S)
    # line breaks separate values, as in max hits: "27<br/>29 (phase 4)"
    text = re.sub(r"\s*,?\s*<br\s*/?>\s*", ", ", text)
    text = re.sub(r"<[^>]+>", "", text)
    text = re.sub(r"\[\[(?:File|Image):[^\]]*\]\]", "", text)
    # templates we can render as text
    text = re.sub(r"\{\{SCP\|([^|}]+)\|([^|}]+)[^}]*\}\}", r"\2 \1", text)
    text = re.sub(r"\{\{(?:plink|plinkp|plinkt|Plink|SCP)\|([^|}]+)[^}]*\}\}", r"\1", text)
    text = re.sub(r"\{\{(?:Colour|Color|colour|color)\|[^|}]*\|([^}]*)\}\}", r"\1", text)
    text = re.sub(r"\{\{(?:respell|IPAc-en)[^}]*\}\}", "", text)
    # drop every other template
    prev = None
    while prev != text:
        prev = text
        text = re.sub(r"\{\{[^{}]*\}\}", "", text)
    text = re.sub(r"\[\[(?:[^|\]]*\|)?([^\]]*)\]\]", r"\1", text)
    text = re.sub(r"\[https?://[^ \]]+ ([^\]]*)\]", r"\1", text)
    text = text.replace("'''", "").replace("''", "")
    text = html.unescape(text).replace(" ", " ")
    text = re.sub(r"\(\s*(?:pronounced)?[\s,;]*\)", "", text)
    text = re.sub(r"\s+", " ", text)
    text = re.sub(r"\s+([,.;:])", r"\1", text)
    return text.strip(" ,")


def to_int(value):
    if value is None:
        return None
    m = re.search(r"-?\d[\d,]*", clean(value))
    if not m:
        return None
    try:
        return int(m.group(0).replace(",", ""))
    except ValueError:
        return None


# ---------------------------------------------------------------------------------------------------------------
# Boss page parsing
# ---------------------------------------------------------------------------------------------------------------
def multi_infobox_labels(text):
    """Map from the start offset of each item of a {{Multi Infobox}} to its text label."""
    labels = []
    for start, inner in find_templates(text, "Multi Infobox"):
        _, _, pairs = split_params(inner)
        texts = {k[4:]: clean(v) for k, v in pairs if re.match(r"text\d+$", k)}
        for k, v in pairs:
            m = re.match(r"item(\d+)$", k)
            if m:
                pos = text.find(v, start)
                labels.append((pos, pos + len(v), texts.get(m.group(1), "")))
    return labels


def infobox_forms(text, monster_name):
    """Every (label, params) form of every Infobox Monster in a page."""
    multi = multi_infobox_labels(text)
    boxes = []
    for start, inner in find_templates(text, "Infobox Monster"):
        _, named, _ = split_params(inner)
        label = ""
        for a, b, lbl in multi:
            if a <= start < b:
                label = lbl
        boxes.append((label, named))

    forms = []
    for multi_label, named in boxes:
        versions = sorted({int(m.group(1)) for k in named for m in [re.match(r"version(\d+)$", k)] if m})
        if not versions:
            versions = [None]
        defver = to_int(named.get("defver"))
        for v in versions:
            def get(field, v=v, named=named):
                if v is not None and (field + str(v)) in named:
                    return named[field + str(v)]
                return named.get(field)

            vlabel = clean(named.get("version%d" % v)) if v is not None else ""
            forms.append(dict(multi=multi_label, version=vlabel, default=(v == defver), get=get,
                              monster=clean(named.get("name")) or monster_name))
    return forms


def form_data(get):
    hp = to_int(get("hitpoints"))
    combat = to_int(get("combat"))
    if hp is None and combat is None:
        return None

    defence = {}
    for key, field in (("stab", "dstab"), ("slash", "dslash"), ("crush", "dcrush"), ("magic", "dmagic"),
                       ("light", "dlight"), ("standard", "dstandard"), ("heavy", "dheavy")):
        defence[key] = to_int(get(field))
    if defence["light"] is None and to_int(get("drange")) is not None:
        ranged = to_int(get("drange"))
        defence["light"] = defence["standard"] = defence["heavy"] = ranged

    immunities = []

    def resisted(*fields):
        for f in fields:
            raw = clean(get(f)).lower()
            if raw.startswith("yes") or raw.startswith("immune") or raw == "100":
                return True
        return False

    if resisted("poisonresistance", "immunepoison"):
        immunities.append("Poison")
    if resisted("venomresistance", "immunevenom"):
        immunities.append("Venom")
    if resisted("immunecannon"):
        immunities.append("Cannon")
    if resisted("immunethrall"):
        immunities.append("Thralls")
    if resisted("freezeresistance"):
        immunities.append("Freeze")
    if resisted("immuneburn", "burnresistance"):
        immunities.append("Burn")

    weakness = clean(get("elementalweaknesstype"))
    if weakness.lower() in ("", "none", "n/a"):
        weakness = None

    attributes = clean(get("attributes"))
    return dict(
        combat=combat,
        hitpoints=hp,
        maxHit=clean(get("max hit")) or None,
        attackStyles=clean(get("attack style")) or None,
        attackSpeed=to_int(get("attack speed")),
        aggressive=clean(get("aggressive")) or None,
        size=to_int(get("size")),
        attributes=", ".join(a.strip().capitalize() for a in attributes.split(",") if a.strip()) or None,
        slayerLevel=to_int(get("slaylvl")),
        slayerCategories=clean(get("cat")) or None,
        stats=dict(attack=to_int(get("att")), strength=to_int(get("str")), defence=to_int(get("def")),
                   magic=to_int(get("mage")), ranged=to_int(get("range"))),
        defence=defence,
        elementalWeakness=weakness,
        elementalWeaknessPercent=to_int(get("elementalweaknesspercent")) if weakness else None,
        immunities=immunities,
    )


def keep_form(label, cfg):
    if any(re.search(p, label, re.I) for p in cfg.get("exclude", [])):
        return False
    inc = cfg.get("include")
    if inc and not any(re.search(p, label, re.I) for p in inc):
        return False
    return True


def build_forms(cfg, monster_pages):
    """Forms shown in the plugin, labelled so they are unique."""
    out = []
    monsters = cfg.get("monsters", [cfg["page"]])
    for mpage in monsters:
        resolved, _, text = monster_pages[mpage]
        if not text:
            print("  ! no page for monster", mpage, file=sys.stderr)
            continue
        raw = infobox_forms(text, resolved)
        candidates = []
        for f in raw:
            if re.match(QUEST_FORMS, f["version"], re.I) or re.match(QUEST_FORMS, f["multi"], re.I):
                continue
            data = form_data(f["get"])
            if data is None:
                continue
            full = " ".join(x for x in (f["multi"], f["version"]) if x)
            if not keep_form(full or f["monster"], cfg):
                continue
            candidates.append((f, data))
        multis = {f["multi"] for f, _ in candidates}
        versions_by_multi = {}
        for f, _ in candidates:
            versions_by_multi.setdefault(f["multi"], []).append(f["version"])
        for f, data in candidates:
            parts = []
            if len(monsters) > 1 or "monsters" in cfg:
                parts.append(f["monster"])
            sub = []
            if len(multis) > 1 and f["multi"]:
                sub.append(f["multi"])
            if len(versions_by_multi[f["multi"]]) > 1 and f["version"]:
                sub.append(f["version"])
            if parts:
                # the infobox name often repeats the version already: "Great Olm (Left claw)"
                sub = [x for x in sub if x.lower() not in parts[0].lower()]
            if parts and sub:
                label = parts[0] + " (" + ", ".join(sub) + ")"
            elif parts:
                label = parts[0]
            elif sub:
                label = ", ".join(sub)
            else:
                label = f["monster"]
            data = dict(name=label, **data)
            out.append((f["default"], data))
    # default version first, keep wiki order otherwise
    out.sort(key=lambda t: 0 if t[0] else 1)
    seen, forms = set(), []
    for _, d in out:
        if d["name"] in seen:
            continue
        seen.add(d["name"])
        forms.append(d)
    return forms[:10]


def intro(text):
    """First paragraph of the article, as plain text, trimmed to a few sentences."""
    # the intro is the first prose line that bolds the subject near its start ("The '''Abyssal Sire''' is...")
    para = None
    for line in text.split("\n"):
        line = line.strip()
        if not line or line[0] in "*#:;|!{=[<" or "'''" not in line or line.index("'''") > 40:
            continue
        bold = re.search(r"'''(.*?)'''", line)
        if not bold or bold.group(1).strip().endswith(":") or re.match(r"(?i)\s*(note|warning)", bold.group(1)):
            continue
        para = clean(line)
        if len(para) >= 40:
            break
        para = None
    if not para:
        return None
    sentences = re.split(r"(?<=[.!?])\s+", para)
    out = ""
    for s in sentences:
        if len(out) + len(s) > 420 and out:
            break
        out = (out + " " + s).strip()
    return out or None


def location(text):
    for _, inner in find_templates(text, "LocLine"):
        _, named, _ = split_params(inner)
        loc = clean(named.get("location"))
        if loc:
            return loc
    for box in ("Infobox Activity", "Infobox Raid", "Infobox NPC", "Infobox Minigame", "Infobox Location"):
        for _, inner in find_templates(text, box):
            _, named, _ = split_params(inner)
            loc = clean(named.get("location"))
            if loc:
                return loc
    return None


def release(text):
    for box in ("Infobox Monster", "Infobox Activity", "Infobox Raid", "Infobox Minigame", "Infobox NPC"):
        for _, inner in find_templates(text, box):
            _, named, _ = split_params(inner)
            r = clean(named.get("release"))
            if r:
                return r
    return None


def members(text):
    for box in ("Infobox Monster", "Infobox Activity", "Infobox Raid", "Infobox Minigame", "Infobox NPC"):
        for _, inner in find_templates(text, box):
            _, named, _ = split_params(inner)
            m = clean(named.get("members")).lower()
            if m.startswith("yes"):
                return True
            if m.startswith("no"):
                return False
    return True


# ---------------------------------------------------------------------------------------------------------------
# Strategy page parsing
# ---------------------------------------------------------------------------------------------------------------
LINK_TEMPLATES = ("plink", "plinkp", "plinkt")


def parse_cell(value):
    """A gear cell -> [(page, display, pic, combo)] with combo=True when joined to the previous one by '+'."""
    value = remove_templates(value, ["efn", "Efn", "GEP", "NoCoins", "coins", "Coins", "SCP"])
    value = re.sub(r"<ref[^>]*/>", "", value)
    value = re.sub(r"<ref[^>]*>.*?</ref>", "", value, flags=re.S)
    value = re.sub(r"<br\s*/?>", " ", value)
    value = re.sub(r"\{\{nowrap\|", "{{nowrap|", value)
    # unwrap {{nowrap|...}}
    for _, inner in sorted(find_templates(value, "nowrap"), key=lambda t: -t[0]):
        pos, _, _ = split_params(inner)
        value = value.replace("{{" + inner + "}}", "|".join(pos))

    tokens = []
    pattern = re.compile(r"\{\{\s*(?:plink|plinkp|plinkt|Plink|Plinkp)\s*\|[^{}]*\}\}|\[\[(?!File:|Image:)[^\]]+\]\]",
                         re.I)
    last = 0
    for m in pattern.finditer(value):
        between = value[last:m.start()]
        last = m.end()
        raw = m.group(0)
        if raw.startswith("{{"):
            pos, named, _ = split_params(raw[2:-2])
            if not pos:
                continue
            page = pos[0]
            display = named.get("txt") or page
            pic = named.get("pic")
        else:
            inner = raw[2:-2]
            page, _, display = inner.partition("|")
            display = display or page
            pic = None
        page = page.strip()
        if not page or page.startswith("#") or page.lower().startswith(("category:", "file:")):
            continue
        combo = bool(tokens) and "+" in between
        tokens.append(dict(page=page, display=clean(display), pic=pic.strip() if pic else None, combo=combo))
    return tokens


def heading_before(text, pos):
    heads = list(re.finditer(r"^(=+)\s*(.*?)\s*\1\s*$", text[:pos], re.M))
    return clean(heads[-1].group(2)) if heads else ""


GENERIC_HEADINGS = {"equipment", "inventory", "notes", "recommended equipment", "gear", "setup", "setups",
                    "strategy", "strategies", "gear setups", "equipment setups"}


def parse_setups(text):
    setups = []
    for start, inner in find_templates(text, "Recommended equipment"):
        _, named, pairs = split_params(inner)
        style = clean(named.get("style")) or heading_before(text, start) or "Setup"
        slots = {}
        for k, v in pairs:
            m = re.match(r"([a-z0-9]+?)(\d*)$", k.strip().lower())
            if not m:
                continue
            slot = SLOT_ALIASES.get(m.group(1), m.group(1))
            if slot not in SLOTS:
                continue
            cell = parse_cell(v)
            if cell:
                slots.setdefault(slot, []).append(cell)
        if slots:
            setups.append(dict(style=style, heading=heading_before(text, start), slots=slots))
    # make names unique
    counts = {}
    for s in setups:
        counts[s["style"]] = counts.get(s["style"], 0) + 1
    seen = {}
    for s in setups:
        name = s["style"]
        if counts[name] > 1:
            h = s["heading"]
            if h and h.lower() not in GENERIC_HEADINGS and h.lower() != name.lower() \
                    and h.lower() not in name.lower():
                name = "%s (%s)" % (name, h)
            seen[name] = seen.get(name, 0) + 1
            if seen[name] > 1:
                name = "%s #%d" % (name, seen[name])
        s["name"] = name
    return setups


# ---------------------------------------------------------------------------------------------------------------
# Items
# ---------------------------------------------------------------------------------------------------------------
def icon_page(opt):
    page = opt["pic"] or opt["page"]
    return ITEM_ALIASES.get(page, page)


def item_id(text, fragment):
    """Item id from an item page's Infobox Item, preferring the version named by fragment."""
    boxes = find_templates(text, "Infobox Item")
    if not boxes:
        return None
    _, named, _ = split_params(boxes[0][1])
    versions = {k[7:]: clean(v) for k, v in named.items() if re.match(r"version\d+$", k)}
    order = []
    if fragment:
        frag = fragment.replace("_", " ").strip().lower()
        order += [n for n, label in versions.items() if label.lower() == frag]
    defver = named.get("defver")
    if defver:
        order.append(defver.strip())
    order += sorted(versions, key=lambda n: int(n))
    order.append("")
    for n in order:
        raw = named.get("id" + n)
        if raw:
            m = re.search(r"\d+", raw)
            if m:
                return int(m.group(0))
    return None


def route(key):
    """The boss's ROUTES entry as {name, points}, or None for NO_ROUTE bosses."""
    if key in NO_ROUTE:
        return None
    if key not in ROUTES:
        raise SystemExit("%s has no ROUTES entry (add one, or put it in NO_ROUTE)" % key)
    name, points = ROUTES[key]
    for p in points:
        if len(p) != 3 or not (1000 <= p[0] < 4500 and 1000 <= p[1] < 13000 and 0 <= p[2] <= 3):
            raise SystemExit("%s: %r is not a game tile" % (key, p))
    return dict(name=name, points=[list(p) for p in points])


def short_note(text):
    """Notes are read at a glance: at most 60 characters, no full stop."""
    return bool(text) and len(text) <= 60 and not text.endswith(".")


def check_bring():
    """BRING entries must be complete; a boss has items or a note, not both."""
    for key, items in BRING.items():
        if not items:
            raise SystemExit("%s: empty BRING list (leave the boss out, or give it a BRING_NOTES line)" % key)
        if key in BRING_NOTES:
            raise SystemExit("%s: in both BRING and BRING_NOTES" % key)
        for entry in items:
            name, icon, note = entry
            if not name or not icon or not short_note(note):
                raise SystemExit("%s: BRING entry %r needs a name, an icon page and a note of at most 60 "
                                 "characters without a full stop" % (key, entry))
    for key, note in BRING_NOTES.items():
        if not short_note(note):
            raise SystemExit("%s: BRING_NOTES line %r: at most 60 characters, without a full stop" % (key, note))


def bring(key, ids):
    """The boss's BRING entries as [{name, item, note}], item being the icon's item id."""
    return [dict(name=name, item=ids[icon], note=note) for name, icon, note in BRING.get(key, [])]


def main():
    ap = argparse.ArgumentParser()
    unknown = (set(ROUTES) | NO_ROUTE | set(BRING) | set(BRING_NOTES)) - set(BOSSES)
    if unknown:
        raise SystemExit("ROUTES, NO_ROUTE, BRING or BRING_NOTES name unknown bosses: %s"
                         % ", ".join(sorted(unknown)))
    check_bring()
    ap.add_argument("--cache", help="directory to cache wiki API answers in")
    ap.add_argument("--out", default=OUT)
    args = ap.parse_args()
    sys.stdout.reconfigure(encoding="utf-8")
    wiki = Wiki(args.cache)

    titles = set()
    for cfg in BOSSES.values():
        titles.add(cfg["page"])
        if cfg.get("info"):
            titles.add(cfg["info"])
        titles.update(cfg.get("monsters", []))
        strategy = cfg.get("strategy", cfg["page"] + "/Strategies")
        if strategy:
            titles.add(strategy)
    print("Fetching %d boss pages..." % len(titles))
    pages = wiki.pages(titles)

    bosses = []
    item_pages = set()
    for key, cfg in BOSSES.items():
        resolved, _, text = pages[cfg["page"]]
        if not text:
            print("! %s: no wiki page %r" % (key, cfg["page"]), file=sys.stderr)
            text = ""
        forms = build_forms(cfg, pages)
        strategy = cfg.get("strategy", cfg["page"] + "/Strategies")
        setups = []
        strategy_title = None
        if strategy:
            s_resolved, _, s_text = pages[strategy]
            if s_text:
                setups = parse_setups(s_text)
                strategy_title = s_resolved
            else:
                print("! %s: no strategy page %r" % (key, strategy), file=sys.stderr)
        for s in setups:
            for rows in s["slots"].values():
                for row in rows:
                    for opt in row:
                        item_pages.add(icon_page(opt))
        bosses.append(dict(key=key, cfg=cfg, page=resolved, text=text, forms=forms, setups=setups,
                           strategy=strategy_title))

    print("Resolving %d item pages..." % len(item_pages))
    items = wiki.pages(item_pages)
    ids = {}
    missing = set()
    for page in item_pages:
        resolved, fragment, text = items[page]
        if "#" in page:
            fragment = fragment or page.split("#", 1)[1]
        iid = item_id(text, fragment) if text else None
        if iid is None and "#" in page:
            r2, f2, t2 = wiki.pages([page.split("#", 1)[0]])[page.split("#", 1)[0]]
            iid = item_id(t2, page.split("#", 1)[1]) if t2 else None
        if iid is None:
            missing.add(page)
        ids[page] = iid

    bring_pages = {icon for items in BRING.values() for _, icon, _ in items}
    print("Resolving %d Bring icons..." % len(bring_pages))
    bring_items = wiki.pages(bring_pages)
    bring_ids = {}
    for page in bring_pages:
        resolved, fragment, text = bring_items[page]
        iid = item_id(text, fragment) if text else None
        if iid is None:
            raise SystemExit("BRING icon page %r has no item id on the wiki" % page)
        bring_ids[page] = iid

    out_bosses = []
    item_ids = {}
    for b in bosses:
        cfg = b["cfg"]
        setups = []
        for s in b["setups"]:
            slots = {}
            for slot in SLOTS:
                rows = s["slots"].get(slot)
                if not rows:
                    continue
                out_rows = []
                for row in rows:
                    text = ""
                    for i, opt in enumerate(row):
                        name = opt["page"].split("#", 1)[0] if opt["display"] == opt["page"] else opt["display"]
                        name = name.strip()
                        if i:
                            text += " + " if opt["combo"] else " / "
                        text += name
                        iid = ids.get(icon_page(opt))
                        if iid is not None:
                            prev = item_ids.get(name)
                            if prev is None:
                                item_ids[name] = iid
                    out_rows.append(text)
                slots[slot] = out_rows
            setups.append(dict(name=s["name"], slots=slots))
        info_text = pages[cfg["info"]][2] if cfg.get("info") else None

        def pick(fn, text=b["text"], fallback=info_text):
            value = fn(text) if text else None
            if value is None and fallback:
                value = fn(fallback)
            return value

        entry = dict(
            id=b["key"],
            name=cfg["name"],
            shortName=TILE_NAMES.get(b["key"]),
            aliases=ALIASES.get(b["key"], []),
            category=cfg["category"],
            wiki=b["page"],
            strategyPage=b["strategy"],
            members=members(info_text or b["text"]) if (info_text or b["text"]) else True,
            release=release(b["text"]) if b["text"] else None,
            location=cfg.get("location") or pick(location),
            route=route(b["key"]),
            bring=bring(b["key"], bring_ids),
            bringNote=BRING_NOTES.get(b["key"]),
            description=cfg.get("description") or pick(intro),
            note=cfg.get("note"),
            kcKeys=cfg.get("kc", []),
            kcExtra=cfg.get("kc_extra", {}),
            forms=b["forms"],
            setups=setups,
        )
        out_bosses.append({k: v for k, v in entry.items() if v not in (None, [], {})})

    result = dict(
        generated=datetime.date.today().isoformat(),
        source="Old School RuneScape Wiki (https://oldschool.runescape.wiki), CC BY-NC-SA 3.0",
        bosses=out_bosses,
        items=dict(sorted(item_ids.items())),
    )
    os.makedirs(os.path.dirname(os.path.abspath(args.out)), exist_ok=True)
    with open(args.out, "w", encoding="utf-8", newline="\n") as f:
        json.dump(result, f, ensure_ascii=False, indent=1)
        f.write("\n")

    print("Wrote %s: %d bosses, %d setups, %d items (%d item pages without an id)" % (
        args.out, len(out_bosses), sum(len(b.get("setups", [])) for b in out_bosses), len(item_ids), len(missing)))
    if missing:
        print("Item pages without an id:", ", ".join(sorted(missing)))


if __name__ == "__main__":
    main()
