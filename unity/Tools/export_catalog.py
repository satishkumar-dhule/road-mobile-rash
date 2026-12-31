#!/usr/bin/env python3
"""
Repeatable Unity catalog exporter for Apex Rash / Signal Trap.

Parses the Kotlin domain catalogs in:
  - app/src/main/java/com/satishkumardhule/apexrash/rash/RashModels.kt
  - app/src/main/java/com/satishkumardhule/apexrash/rash/RashCatalog.kt
  - app/src/main/java/com/satishkumardhule/apexrash/rash/RashWorldTracks.kt
  - app/src/main/java/com/satishkumardhule/apexrash/rash/RashMonetization.kt

Emits Unity JsonUtility-compatible (root wrapper object, no dynamic maps),
UTF-8, 100% trademark-scrubbed JSON files under unity/Assets/_Project/Data/:
  - vehicles.json
  - operators.json
  - tracks.json
  - biomes_hero.json
  - monetization.json
  - audio_banks.json

Usage:
  python3 unity/Tools/export_catalog.py
"""

from __future__ import annotations

import json
import re
import sys
from pathlib import Path
from typing import Any


REPO_ROOT = Path(__file__).resolve().parents[2]
KOTLIN_DIR = REPO_ROOT / "app/src/main/java/com/satishkumardhule/apexrash/rash"
OUT_DIR = REPO_ROOT / "unity/Assets/_Project/Data"

# Ordered longest-first / most-specific-first trademark scrubs.
# Maps real automotive trademarks and adjacent brand tells to bold fictional equivalents.
TRADEMARK_SCRUBS: list[tuple[re.Pattern[str], str]] = [
    (re.compile(r"\bSTUTTGART\s+GT3\b", re.IGNORECASE), "KRONEN RS3"),
    (re.compile(r"\bCIVIC\s+R\b", re.IGNORECASE), "KAZE RS"),
    (re.compile(r"\bM3\s+GT\b", re.IGNORECASE), "VALEN M-GT"),
    (re.compile(r"\bSTINGRAY\b", re.IGNORECASE), "VIPERLINE"),
    (re.compile(r"\bHELLCAT\b", re.IGNORECASE), "IRONFANG"),
    (re.compile(r"\bRAPTOR\b", re.IGNORECASE), "DUNEFANG"),
    (re.compile(r"\bG-WAGON\b", re.IGNORECASE), "KRONOS-G"),
    (re.compile(r"\bRX-7\b", re.IGNORECASE), "ROTARY-7"),
    (re.compile(r"\bGT3\b", re.IGNORECASE), "KRONEN RS3"),
    (re.compile(r"\bPLAID\b", re.IGNORECASE), "SURGE-X"),
    (re.compile(r"\bHURACAN\b", re.IGNORECASE), "TEMPESTA"),
    # Adjacent brand/engine tells inside scrubbed vehicles
    (re.compile(r"\bSTUTTGART\b", re.IGNORECASE), "KRONEN"),
    (re.compile(r"\bVTEC\b", re.IGNORECASE), "HI-CAM"),
]

# Remove motorcycle / melee remnants from car-first descriptions, subtitles, and perks.
CONTENT_SCRUBS: list[tuple[re.Pattern[str], str]] = [
    (re.compile(r"\bMELEE\s+DAMAGE\b", re.IGNORECASE), "RAM/IMPACT DAMAGE"),
    (re.compile(r"\bMELEE\b", re.IGNORECASE), "RAM/IMPACT"),
    (re.compile(r"\bMOTORCYCLES?\b", re.IGNORECASE), "CARS"),
    (re.compile(r"\bSUPERBIKES?\b", re.IGNORECASE), "SUPERCARS"),
    (re.compile(r"\bSPORTBIKES?\b", re.IGNORECASE), "SPORTS CARS"),
    (re.compile(r"\bSCOOTER\s+SWARM\b", re.IGNORECASE), "CITY TRAFFIC"),
    (re.compile(r"\bSCOOTER\s+PACK\b", re.IGNORECASE), "COMPACT RUSH"),
    (re.compile(r"\bSCOOTERS?\b", re.IGNORECASE), "COMMUTERS"),
    (re.compile(r"\bBIKERS?\b", re.IGNORECASE), "DRIVERS"),
    (re.compile(r"\bWHEELIES?\b", re.IGNORECASE), "LAUNCHES"),
    (re.compile(r"\bdaily\s+weapon\b", re.IGNORECASE), "daily driver"),
]

# Verification deny-list (must produce zero hits across all exported JSON files).
FORBIDDEN_TERMS: list[tuple[str, re.Pattern[str]]] = [
    ("CIVIC R", re.compile(r"\bCIVIC\s*R\b", re.IGNORECASE)),
    ("CIVIC", re.compile(r"\bCIVIC\b", re.IGNORECASE)),
    ("M3 GT", re.compile(r"\bM3\s*GT\b", re.IGNORECASE)),
    ("STINGRAY", re.compile(r"\bSTINGRAY\b", re.IGNORECASE)),
    ("HELLCAT", re.compile(r"\bHELLCAT\b", re.IGNORECASE)),
    ("RAPTOR", re.compile(r"\bRAPTOR\b", re.IGNORECASE)),
    ("G-WAGON", re.compile(r"\bG-?WAGON\b", re.IGNORECASE)),
    ("RX-7", re.compile(r"\bRX-?7\b", re.IGNORECASE)),
    ("GT3", re.compile(r"\bGT3\b", re.IGNORECASE)),
    ("PLAID", re.compile(r"\bPLAID\b", re.IGNORECASE)),
    ("HURACAN", re.compile(r"\bHURACAN\b", re.IGNORECASE)),
    ("STUTTGART", re.compile(r"\bSTUTTGART\b", re.IGNORECASE)),
    ("VTEC", re.compile(r"\bVTEC\b", re.IGNORECASE)),
    ("PORSCHE", re.compile(r"\bPORSCHE\b", re.IGNORECASE)),
    ("LAMBORGHINI", re.compile(r"\bLAMBORGHINI\b", re.IGNORECASE)),
    ("BMW", re.compile(r"\bBMW\b", re.IGNORECASE)),
    ("HONDA", re.compile(r"\bHONDA\b", re.IGNORECASE)),
    ("CORVETTE", re.compile(r"\bCORVETTE\b", re.IGNORECASE)),
    ("CHEVROLET", re.compile(r"\bCHEVROLET\b", re.IGNORECASE)),
    ("DODGE", re.compile(r"\bDODGE\b", re.IGNORECASE)),
    ("MERCEDES", re.compile(r"\bMERCEDES\b", re.IGNORECASE)),
    ("MAZDA", re.compile(r"\bMAZDA\b", re.IGNORECASE)),
    ("TESLA", re.compile(r"\bTESLA\b", re.IGNORECASE)),
    ("FORD", re.compile(r"\bFORD\b", re.IGNORECASE)),
    ("MELEE", re.compile(r"\bMELEE\b", re.IGNORECASE)),
    ("MOTORCYCLE", re.compile(r"\bMOTORCYCLE\b", re.IGNORECASE)),
    ("SPORTBIKE", re.compile(r"\bSPORTBIKE\b", re.IGNORECASE)),
    ("SCOOTER", re.compile(r"\bSCOOTERS?\b", re.IGNORECASE)),
]


def scrub_text(value: str) -> str:
    text = value
    for pattern, replacement in TRADEMARK_SCRUBS:
        text = pattern.sub(replacement, text)
    for pattern, replacement in CONTENT_SCRUBS:
        text = pattern.sub(replacement, text)
    return text


def slugify(value: str) -> str:
    slug = re.sub(r"[^a-z0-9]+", "_", value.lower()).strip("_")
    return slug


# ---------------------------------------------------------------------------
# Minimal Kotlin source lexer / structural parser helpers
# ---------------------------------------------------------------------------

def strip_kotlin_comments(src: str) -> str:
    """Strip // and /* */ comments while preserving string literals."""
    out: list[str] = []
    i = 0
    n = len(src)
    in_str = False
    while i < n:
        ch = src[i]
        if in_str:
            out.append(ch)
            if ch == "\\" and i + 1 < n:
                out.append(src[i + 1])
                i += 2
                continue
            if ch == '"':
                in_str = False
            i += 1
            continue
        if ch == '"':
            in_str = True
            out.append(ch)
            i += 1
            continue
        if ch == "/" and i + 1 < n and src[i + 1] == "/":
            while i < n and src[i] != "\n":
                i += 1
            continue
        if ch == "/" and i + 1 < n and src[i + 1] == "*":
            i += 2
            while i + 1 < n and not (src[i] == "*" and src[i + 1] == "/"):
                i += 1
            i += 2
            continue
        out.append(ch)
        i += 1
    return "".join(out)


def find_matching_delim(text: str, start: int, open_ch: str, close_ch: str) -> int:
    """Return index of matching close delimiter starting from index of open delimiter."""
    depth = 0
    i = start
    n = len(text)
    in_str = False
    while i < n:
        ch = text[i]
        if in_str:
            if ch == "\\" and i + 1 < n:
                i += 2
                continue
            if ch == '"':
                in_str = False
            i += 1
            continue
        if ch == '"':
            in_str = True
        elif ch == open_ch:
            depth += 1
        elif ch == close_ch:
            depth -= 1
            if depth == 0:
                return i
        i += 1
    raise ValueError(f"Unmatched {open_ch} at offset {start}")


def split_top_level(text: str, sep: str = ",") -> list[str]:
    """Split on sep only at paren/brace/bracket depth 0 and outside strings."""
    parts: list[str] = []
    start = 0
    depth_p = depth_b = depth_k = 0
    in_str = False
    i = 0
    n = len(text)
    while i < n:
        ch = text[i]
        if in_str:
            if ch == "\\" and i + 1 < n:
                i += 2
                continue
            if ch == '"':
                in_str = False
            i += 1
            continue
        if ch == '"':
            in_str = True
        elif ch == "(":
            depth_p += 1
        elif ch == ")":
            depth_p -= 1
        elif ch == "{":
            depth_b += 1
        elif ch == "}":
            depth_b -= 1
        elif ch == "[":
            depth_k += 1
        elif ch == "]":
            depth_k -= 1
        elif ch == sep and depth_p == 0 and depth_b == 0 and depth_k == 0:
            part = text[start:i].strip()
            if part:
                parts.append(part)
            start = i + 1
        i += 1
    tail = text[start:].strip()
    if tail:
        parts.append(tail)
    return parts


def parse_call_args(arg_blob: str) -> tuple[list[str], dict[str, str]]:
    positional: list[str] = []
    named: dict[str, str] = {}
    for item in split_top_level(arg_blob):
        m = re.match(r"^([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.+)$", item, re.DOTALL)
        if m:
            named[m.group(1)] = m.group(2).strip()
        else:
            positional.append(item.strip())
    return positional, named


def extract_named_calls(text: str, func_name: str) -> list[str]:
    """Extract raw argument bodies for every top-level call matching func_name(...)."""
    results: list[str] = []
    pattern = re.compile(rf"\b{re.escape(func_name)}\s*\(")
    pos = 0
    while True:
        m = pattern.search(text, pos)
        if not m:
            break
        open_idx = m.end() - 1
        close_idx = find_matching_delim(text, open_idx, "(", ")")
        results.append(text[open_idx + 1 : close_idx])
        pos = close_idx + 1
    return results


def extract_list_body(src: str, declaration_regex: str) -> str:
    m = re.search(declaration_regex, src)
    if not m:
        raise ValueError(f"Could not locate list declaration: {declaration_regex}")
    open_idx = src.find("(", m.end() - 1)
    close_idx = find_matching_delim(src, open_idx, "(", ")")
    return src[open_idx + 1 : close_idx]


def unescape_kt_string(expr: str) -> str:
    expr = expr.strip()
    if not (expr.startswith('"') and expr.endswith('"')):
        raise ValueError(f"Expected Kotlin string literal, got: {expr}")
    inner = expr[1:-1]
    inner = inner.replace(r"\$", "$").replace(r"\"", '"').replace(r"\\", "\\")
    inner = inner.replace(r"\n", "\n").replace(r"\t", "\t")
    return inner


def parse_kt_int(expr: str) -> int:
    return int(expr.strip().replace("_", ""))


def parse_kt_float(expr: str) -> float:
    return round(float(expr.strip().rstrip("fF").replace("_", "")), 4)


def parse_kt_bool(expr: str) -> bool:
    v = expr.strip()
    if v == "true":
        return True
    if v == "false":
        return False
    raise ValueError(f"Expected boolean literal, got: {expr}")


def parse_kt_enum(expr: str) -> str:
    return expr.strip().split(".")[-1]


def parse_color_hex(expr: str, include_zero_alpha: bool = False) -> str:
    """Convert Color(0xAARRGGBB) or 0xAARRGGBB to Unity ColorUtility hex (#RRGGBB or #00000000)."""
    m = re.search(r"0x([0-9A-Fa-f]{6,8})", expr)
    if not m:
        raise ValueError(f"Expected hex color literal, got: {expr}")
    raw = m.group(1).upper()
    if len(raw) == 8:
        aa = raw[0:2]
        rgb = raw[2:8]
        if include_zero_alpha and aa == "00":
            return f"#{rgb}{aa}"
        return f"#{rgb}"
    return f"#{raw}"


def extract_string_collection(src: str, name: str) -> list[str]:
    m = re.search(rf"\bval\s+{re.escape(name)}\s*=\s*(?:setOf|listOf)\s*\(", src)
    if not m:
        raise ValueError(f"Could not locate collection {name}")
    open_idx = src.find("(", m.end() - 1)
    close_idx = find_matching_delim(src, open_idx, "(", ")")
    return [unescape_kt_string(s) for s in split_top_level(src[open_idx + 1 : close_idx])]


# ---------------------------------------------------------------------------
# Kotlin Model & Catalog Parsers
# ---------------------------------------------------------------------------

def parse_engine_configs(models_src: str) -> list[dict[str, Any]]:
    m = re.search(r"\benum\s+class\s+EngineConfig\b", models_src)
    if not m:
        raise ValueError("Could not find enum class EngineConfig in RashModels.kt")
    brace_start = models_src.find("{", m.end())
    brace_end = find_matching_delim(models_src, brace_start, "{", "}")
    body = models_src[brace_start + 1 : brace_end]
    entries: list[dict[str, Any]] = []
    for item in split_top_level(body):
        em = re.match(r"^([A-Z0-9_]+)\s*\((.*)\)$", item, re.DOTALL)
        if not em:
            continue
        code = em.group(1)
        pos, named = parse_call_args(em.group(2))
        entries.append({
            "name": code,
            "shortCode": unescape_kt_string(pos[0]),
            "compactCode": unescape_kt_string(pos[1]),
            "crankLabel": unescape_kt_string(pos[2]),
            "isTwoStroke": parse_kt_bool(named["isTwoStroke"]) if "isTwoStroke" in named else False,
            "isElectric": parse_kt_bool(named["isElectric"]) if "isElectric" in named else False,
            "isHuman": parse_kt_bool(named["isHuman"]) if "isHuman" in named else False,
        })
    return entries


def parse_track_rules(models_src: str) -> dict[str, set[str] | list[str]]:
    return {
        "LHT_COUNTRIES": set(extract_string_collection(models_src, "LHT_COUNTRIES")),
        "URBAN_KEYWORDS": extract_string_collection(models_src, "URBAN_KEYWORDS"),
        "DESERT_KEYWORDS": extract_string_collection(models_src, "DESERT_KEYWORDS"),
        "TROPICAL_KEYWORDS": extract_string_collection(models_src, "TROPICAL_KEYWORDS"),
        "TROPICAL_COUNTRIES": set(extract_string_collection(models_src, "TROPICAL_COUNTRIES")),
    }


def parse_vehicles(catalog_src: str) -> list[dict[str, Any]]:
    body = extract_list_body(catalog_src, r"\bval\s+bikes\s*:\s*List<RashBikeSpec>\s*=\s*listOf\s*\(")
    raw_specs = extract_named_calls(body, "RashBikeSpec")
    vehicles: list[dict[str, Any]] = []

    engine_fields = [
        "config", "displacementCc", "cylinders", "idleRpm",
        "redlineRpm", "isCvt", "exhaustTag", "powerBadge",
    ]

    for arg_blob in raw_specs:
        _, kv = parse_call_args(arg_blob)
        eng_blob = extract_named_calls(kv["engine"], "EngineSpec")[0]
        epos, ekv = parse_call_args(eng_blob)
        for idx, val in enumerate(epos):
            ekv.setdefault(engine_fields[idx], val)

        vid = parse_kt_int(kv["id"])
        name = scrub_text(unescape_kt_string(kv["name"]))
        subtitle = scrub_text(unescape_kt_string(kv["subtitle"]))
        exhaust_tag = scrub_text(unescape_kt_string(ekv["exhaustTag"])) if "exhaustTag" in ekv else "SLIP-ON"
        power_badge = scrub_text(unescape_kt_string(ekv["powerBadge"])) if "powerBadge" in ekv else ""

        vehicles.append({
            "id": vid,
            "name": name,
            "subtitle": subtitle,
            "price": parse_kt_int(kv["price"]),
            "primaryColorHex": parse_color_hex(kv["primaryColor"]),
            "accentColorHex": parse_color_hex(kv["accentColor"]),
            "baseTopSpeed": parse_kt_float(kv["baseTopSpeed"]),
            "baseAccel": parse_kt_float(kv["baseAccel"]),
            "baseHandling": parse_kt_float(kv["baseHandling"]),
            "baseArmor": parse_kt_int(kv["baseArmor"]),
            "baseNitro": parse_kt_float(kv["baseNitro"]),
            "vehicleClass": parse_kt_enum(kv.get("vehicleClass", "VehicleClass.SEDAN")),
            "carKind": parse_kt_enum(kv.get("carKind", "TrafficKind.SEDAN")),
            "massKg": parse_kt_float(kv.get("massKg", "1480f")),
            "widthScale": parse_kt_float(kv.get("widthScale", "1.0f")),
            "heightScale": parse_kt_float(kv.get("heightScale", "1.0f")),
            "maxLeanMult": parse_kt_float(kv.get("maxLeanMult", "1.0f")),
            "offRoadMult": parse_kt_float(kv.get("offRoadMult", "1.0f")),
            "jumpMult": parse_kt_float(kv.get("jumpMult", "1.0f")),
            "gravityMult": parse_kt_float(kv.get("gravityMult", "1.0f")),
            "ramPower": parse_kt_float(kv.get("ramPower", "1.0f")),
            "brakeMult": parse_kt_float(kv.get("brakeMult", "1.0f")),
            "baseGrip": parse_kt_float(kv.get("baseGrip", "1.0f")),
            "hasWing": parse_kt_bool(kv.get("hasWing", "false")),
            "isPoliceLivery": parse_kt_bool(kv.get("isPoliceLivery", "false")),
            "isTaxiLivery": parse_kt_bool(kv.get("isTaxiLivery", "false")),
            "engineConfig": parse_kt_enum(ekv.get("config", "EngineConfig.INLINE_4")),
            "displacementCc": parse_kt_int(ekv.get("displacementCc", "0")),
            "cylinders": parse_kt_int(ekv.get("cylinders", "4")),
            "idleRpm": parse_kt_int(ekv.get("idleRpm", "800")),
            "redlineRpm": parse_kt_int(ekv.get("redlineRpm", "7000")),
            "isCvt": parse_kt_bool(ekv.get("isCvt", "false")),
            "exhaustTag": exhaust_tag,
            "powerBadge": power_badge,
            "assetPrefabKey": f"veh_{vid:02d}_{slugify(name)}",
        })
    return vehicles


def parse_operators(catalog_src: str) -> list[dict[str, Any]]:
    body = extract_list_body(catalog_src, r"\bval\s+operators\s*:\s*List<RashOperatorSpec>\s*=\s*listOf\s*\(")
    raw_ops = extract_named_calls(body, "RashOperatorSpec")
    ops: list[dict[str, Any]] = []
    for arg_blob in raw_ops:
        _, kv = parse_call_args(arg_blob)
        ops.append({
            "id": parse_kt_int(kv["id"]),
            "callsign": scrub_text(unescape_kt_string(kv["callsign"])),
            "codename": scrub_text(unescape_kt_string(kv["codename"])),
            "perkSummary": scrub_text(unescape_kt_string(kv["perkSummary"])),
            "price": parse_kt_int(kv["price"]),
            "suitColorHex": parse_color_hex(kv["suitColor"]),
            "accentColorHex": parse_color_hex(kv["accentColor"]),
            "armorBonus": parse_kt_int(kv.get("armorBonus", "0")),
            "speedBonusMph": parse_kt_float(kv.get("speedBonusMph", "0f")),
            "evasionMult": parse_kt_float(kv.get("evasionMult", "1.0f")),
            "cashMult": parse_kt_float(kv.get("cashMult", "1.0f")),
            "impactMult": parse_kt_float(kv.get("meleeMult", "1.0f")),
        })
    return ops


def classify_hero_biome(track: dict[str, Any]) -> str:
    """Assign each of the 56 tracks to one of the 5 photoreal URP hero biomes."""
    name_up = track["name"].upper()
    weather = track["weather"]
    is_night = track["isNight"]
    wet = track["wetAsphalt"]
    ocean = track["hasOceanLeft"]
    is_urban = track["isUrban"]
    is_desert = track["isDesert"]

    if name_up == "MUMBAI SEA LINK":
        return "mumbai_coastal_wet_night"
    if name_up == "PACIFIC COAST 1":
        return "pacific_golden_hour"
    if name_up in ("LEH-MANALI PASS", "STELVIO PASS"):
        return "alpine_fog_pass"
    if name_up in ("REDLINE CANYON", "ROUTE 66 MOJAVE", "THAR DESERT RALLY"):
        return "desert_noon_heat"
    if name_up in ("NEO-MANHATTAN BY NIGHT", "TOKYO SHUTO EXPRESS", "MIAMI CAUSEWAY"):
        return "neon_downtown_viaduct"

    # Coastal/monsoon wet or dark storm circuits
    if wet and (ocean or track["country"] == "INDIA" or name_up in ("EVERGLADES ALLEY", "MILFORD SOUND RAIN", "GOLDEN GATE FOG", "GOA COASTAL DRIFT")):
        return "mumbai_coastal_wet_night"
    if is_night and (is_urban or "TOUGE" in name_up or "EXPRESS" in name_up or "RING" in name_up):
        return "neon_downtown_viaduct"
    if weather == "SNOW" or (weather == "RAIN" and not ocean and not is_urban):
        return "alpine_fog_pass"
    if is_desert or weather == "DUST":
        return "desert_noon_heat"
    if is_night and wet:
        return "mumbai_coastal_wet_night"
    return "pacific_golden_hour"


def enrich_track(raw: dict[str, Any], rules: dict[str, set[str] | list[str]]) -> dict[str, Any]:
    index = raw["index"]
    name = raw["name"]
    country = raw["country"]
    region_label = raw["regionLabel"]
    world_region = raw["worldRegion"]
    surface_label = raw["surfaceLabel"]
    weather = raw["weather"]

    lht_countries = rules["LHT_COUNTRIES"]
    urban_kw = rules["URBAN_KEYWORDS"]
    desert_kw = rules["DESERT_KEYWORDS"]
    tropical_kw = rules["TROPICAL_KEYWORDS"]
    tropical_countries = rules["TROPICAL_COUNTRIES"]

    is_lht = (country in lht_countries) or (country == "CHINA" and region_label == "HONG KONG")
    uses_mph = country in ("USA", "UK")
    uses_white_centerline = (
        world_region == "EUROPE"
        or country in ("AUSTRALIA", "NEW ZEALAND", "JAPAN", "S. KOREA")
        or region_label == "HONG KONG"
    )
    is_urban = (
        index == 0
        or index == 3
        or any(kw.lower() in name.lower() for kw in urban_kw)
    )
    is_desert = (
        weather == "DUST"
        or any(
            kw.lower() in surface_label.lower() or kw.lower() in name.lower()
            for kw in desert_kw
        )
    )
    is_tropical = (
        (not is_desert)
        and (not is_urban)
        and (weather != "SNOW")
        and (
            any(kw.lower() in name.lower() for kw in tropical_kw)
            or country in tropical_countries
        )
    )

    track = {
        "index": index,
        "name": scrub_text(name),
        "subtitle": scrub_text(raw["subtitle"]),
        "lengthMeters": raw["lengthMeters"],
        "rivalCount": raw["rivalCount"],
        "rewardFirst": raw["rewardFirst"],
        "trafficDensity": raw["trafficDensity"],
        "copAggressive": raw["copAggressive"],
        "accentHex": raw["accentHex"],
        "country": country,
        "regionLabel": region_label,
        "worldRegion": world_region,
        "surfaceLabel": scrub_text(surface_label),
        "mapX": raw["mapX"],
        "mapY": raw["mapY"],
        "roadRageLevel": raw["roadRageLevel"],
        "gripMult": raw["gripMult"],
        "dirtAmount": raw["dirtAmount"],
        "difficultyTier": raw["difficultyTier"],
        "isLeftHandTraffic": is_lht,
        "usesMph": uses_mph,
        "usesWhiteCenterline": uses_white_centerline,
        "isUrban": is_urban,
        "isDesert": is_desert,
        "isTropical": is_tropical,
        "weather": weather,
        "isNight": raw["isNight"],
        "wetAsphalt": raw["wetAsphalt"],
        "hasOceanLeft": raw["hasOceanLeft"],
    }
    track["heroBiomeId"] = classify_hero_biome(track)
    return track


def parse_tracks(
    catalog_src: str,
    world_src: str,
    rules: dict[str, set[str] | list[str]],
) -> list[dict[str, Any]]:
    tracks: list[dict[str, Any]] = []

    # 1. Core 6 tracks in RashCatalog.kt
    core_body = extract_list_body(catalog_src, r"\bval\s+tracks\s*:\s*List<RashTrack>\s*=\s*listOf\s*\(")
    for arg_blob in extract_named_calls(core_body, "RashTrack"):
        _, kv = parse_call_args(arg_blob)
        biome_blob = extract_named_calls(kv["biome"], "RashBiome")[0]
        _, bkv = parse_call_args(biome_blob)

        index = parse_kt_int(kv["index"])
        country = unescape_kt_string(kv.get("country", '"USA"'))
        world_region = (
            unescape_kt_string(kv["worldRegion"])
            if "worldRegion" in kv
            else ("INDIA" if country == "INDIA" else "USA")
        )
        difficulty_tier = (
            parse_kt_int(kv["difficultyTier"])
            if "difficultyTier" in kv
            else max(1, min(5, index // 2 + 1))
        )

        raw = {
            "index": index,
            "name": unescape_kt_string(kv["name"]),
            "subtitle": unescape_kt_string(kv["subtitle"]),
            "lengthMeters": parse_kt_float(kv["lengthMeters"]),
            "rivalCount": parse_kt_int(kv["rivalCount"]),
            "rewardFirst": parse_kt_int(kv["rewardFirst"]),
            "trafficDensity": parse_kt_float(kv["trafficDensity"]),
            "copAggressive": parse_kt_float(kv["copAggressive"]),
            "accentHex": parse_color_hex(kv["accent"]),
            "country": country,
            "regionLabel": unescape_kt_string(kv.get("regionLabel", '""')),
            "worldRegion": world_region,
            "surfaceLabel": unescape_kt_string(kv.get("surfaceLabel", '"ASPHALT"')),
            "mapX": parse_kt_float(kv.get("mapX", "0.25f")),
            "mapY": parse_kt_float(kv.get("mapY", "0.36f")),
            "roadRageLevel": parse_kt_float(kv.get("roadRageLevel", "0.65f")),
            "gripMult": parse_kt_float(kv.get("gripMult", "1.0f")),
            "dirtAmount": parse_kt_float(kv.get("dirtAmount", "0.0f")),
            "difficultyTier": difficulty_tier,
            "weather": parse_kt_enum(bkv.get("weather", "RashWeather.CLEAR")),
            "isNight": parse_kt_bool(bkv.get("isNight", "false")),
            "wetAsphalt": parse_kt_bool(bkv.get("wetAsphalt", "false")),
            "hasOceanLeft": parse_kt_bool(bkv.get("hasOceanLeft", "false")),
        }
        tracks.append(enrich_track(raw, rules))

    # 2. Parse Seed data class field order dynamically from RashWorldTracks.kt
    seed_cls = re.search(r"private\s+data\s+class\s+Seed\s*\(", world_src)
    if not seed_cls:
        raise ValueError("Could not find private data class Seed in RashWorldTracks.kt")
    sc_open = world_src.find("(", seed_cls.end() - 1)
    sc_close = find_matching_delim(world_src, sc_open, "(", ")")
    seed_fields: list[str] = []
    for fdef in split_top_level(world_src[sc_open + 1 : sc_close]):
        fm = re.search(r"\bval\s+([A-Za-z_][A-Za-z0-9_]*)\s*:", fdef)
        if fm:
            seed_fields.append(fm.group(1))

    seeds_body = extract_list_body(world_src, r"private\s+val\s+seeds\s*:\s*List<Seed>\s*=\s*listOf\s*\(")
    for offset, arg_blob in enumerate(extract_named_calls(seeds_body, "Seed")):
        pos, named = parse_call_args(arg_blob)
        skv = dict(named)
        for idx, val in enumerate(pos):
            skv.setdefault(seed_fields[idx], val)

        surface = unescape_kt_string(skv["surfaceLabel"])
        diff = parse_kt_int(skv["diff"])
        t1 = scrub_text(unescape_kt_string(skv["t1"]))
        t2 = scrub_text(unescape_kt_string(skv["t2"]))

        raw = {
            "index": 6 + offset,
            "name": unescape_kt_string(skv["name"]),
            "subtitle": f"{surface} • Tier {diff} • {t1} & {t2}",
            "lengthMeters": parse_kt_float(skv["lenM"]),
            "rivalCount": 7,
            "rewardFirst": parse_kt_int(skv["prize"]),
            "trafficDensity": parse_kt_float(skv["traffic"]),
            "copAggressive": parse_kt_float(skv["cops"]),
            "accentHex": parse_color_hex(skv["accentHex"]),
            "country": unescape_kt_string(skv["country"]),
            "regionLabel": unescape_kt_string(skv["regionLabel"]),
            "worldRegion": unescape_kt_string(skv["worldRegion"]),
            "surfaceLabel": surface,
            "mapX": parse_kt_float(skv["mapX"]),
            "mapY": parse_kt_float(skv["mapY"]),
            "roadRageLevel": parse_kt_float(skv["rage"]),
            "gripMult": parse_kt_float(skv["grip"]),
            "dirtAmount": parse_kt_float(skv["dirt"]),
            "difficultyTier": diff,
            "weather": parse_kt_enum(skv["weather"]),
            "isNight": parse_kt_bool(skv["isNight"]),
            "wetAsphalt": parse_kt_bool(skv["wet"]),
            "hasOceanLeft": parse_kt_bool(skv["oceanLeft"]),
        }
        tracks.append(enrich_track(raw, rules))

    tracks.sort(key=lambda t: t["index"])
    return tracks


def build_hero_biomes() -> list[dict[str, Any]]:
    """5 photoreal HDR hero biomes mapped cleanly to Addressables & Play Asset Delivery modes."""
    return [
        {
            "id": "mumbai_coastal_wet_night",
            "displayName": "Mumbai Coastal Wet Night",
            "description": "Monsoon-soaked cable-stayed sea link at night with sodium-amber deck reflections, sea spray mist, and heavy wet asphalt puddles.",
            "weatherType": "RAIN",
            "skyTopHex": "#070F1E",
            "skyMidHex": "#142640",
            "skyHorizonHex": "#66402B",
            "sunColorHex": "#FFBA73",
            "fogColorHex": "#1F2D3D",
            "roadBaseHex": "#14181F",
            "stripeColorHex": "#FFFFFF",
            "sunElevationDeg": 4.5,
            "sunAzimuthDeg": 248.0,
            "sunIntensity": 0.45,
            "ambientIntensity": 0.65,
            "reflectionIntensity": 1.35,
            "fogDensity": 0.0042,
            "wetness": 0.94,
            "puddleStrength": 0.88,
            "lampColorHex": "#FFB347",
            "exposureBias": 0.35,
            "isNight": True,
            "isLeftHandTraffic": True,
            "addressableGroup": "biome_mumbai_coastal_wet_night",
            "padDeliveryMode": "install-time",
        },
        {
            "id": "pacific_golden_hour",
            "displayName": "Pacific Golden Hour",
            "description": "Sun-drenched coastal cliff highway with warm low-angle rim light, Atlantic/Pacific haze, crisp tarmac grip, and long sweeping shadows.",
            "weatherType": "CLEAR",
            "skyTopHex": "#103766",
            "skyMidHex": "#3177A8",
            "skyHorizonHex": "#F2A56B",
            "sunColorHex": "#FFE0A3",
            "fogColorHex": "#8FA6B8",
            "roadBaseHex": "#1D222A",
            "stripeColorHex": "#FFD166",
            "sunElevationDeg": 14.0,
            "sunAzimuthDeg": 262.0,
            "sunIntensity": 2.45,
            "ambientIntensity": 1.05,
            "reflectionIntensity": 1.0,
            "fogDensity": 0.0014,
            "wetness": 0.08,
            "puddleStrength": 0.0,
            "lampColorHex": "#FFD8A8",
            "exposureBias": -0.15,
            "isNight": False,
            "isLeftHandTraffic": False,
            "addressableGroup": "biome_pacific_golden_hour",
            "padDeliveryMode": "install-time",
        },
        {
            "id": "alpine_fog_pass",
            "displayName": "Alpine Fog Pass",
            "description": "High-altitude switchback mountain corridor wrapped in cool blue-grey cloud banks, damp rock shoulders, black ice sheen, and drifting snow.",
            "weatherType": "SNOW",
            "skyTopHex": "#0F223A",
            "skyMidHex": "#2C5278",
            "skyHorizonHex": "#B3CFE0",
            "sunColorHex": "#EBF7FF",
            "fogColorHex": "#7A95A8",
            "roadBaseHex": "#242A32",
            "stripeColorHex": "#F5F7FA",
            "sunElevationDeg": 26.5,
            "sunAzimuthDeg": 135.0,
            "sunIntensity": 1.65,
            "ambientIntensity": 1.18,
            "reflectionIntensity": 1.05,
            "fogDensity": 0.0056,
            "wetness": 0.48,
            "puddleStrength": 0.25,
            "lampColorHex": "#BCE6FF",
            "exposureBias": 0.1,
            "isNight": False,
            "isLeftHandTraffic": False,
            "addressableGroup": "biome_alpine_fog_pass",
            "padDeliveryMode": "fast-follow",
        },
        {
            "id": "desert_noon_heat",
            "displayName": "Desert Noon Heat",
            "description": "Scorching red-rock canyon & arid mesa corridor under blinding zenith light, ochre dust haze, cracked asphalt, and mirage horizon shimmer.",
            "weatherType": "DUST",
            "skyTopHex": "#2A4773",
            "skyMidHex": "#B07A4F",
            "skyHorizonHex": "#FFC273",
            "sunColorHex": "#FFF0C2",
            "fogColorHex": "#B88456",
            "roadBaseHex": "#2E2623",
            "stripeColorHex": "#FFC44D",
            "sunElevationDeg": 58.0,
            "sunAzimuthDeg": 188.0,
            "sunIntensity": 3.1,
            "ambientIntensity": 1.25,
            "reflectionIntensity": 0.85,
            "fogDensity": 0.0029,
            "wetness": 0.0,
            "puddleStrength": 0.0,
            "lampColorHex": "#FFD280",
            "exposureBias": -0.35,
            "isNight": False,
            "isLeftHandTraffic": False,
            "addressableGroup": "biome_desert_noon_heat",
            "padDeliveryMode": "fast-follow",
        },
        {
            "id": "neon_downtown_viaduct",
            "displayName": "Neon Downtown Viaduct",
            "description": "Elevated midnight metropolitan expressway cutting past glass towers, magenta/cyan signage bounce, damp sheen, and pursuit strobes.",
            "weatherType": "CLEAR",
            "skyTopHex": "#060916",
            "skyMidHex": "#141D3B",
            "skyHorizonHex": "#4B265C",
            "sunColorHex": "#FF5E8E",
            "fogColorHex": "#241B40",
            "roadBaseHex": "#181C24",
            "stripeColorHex": "#5CF2E0",
            "sunElevationDeg": 2.0,
            "sunAzimuthDeg": 305.0,
            "sunIntensity": 0.35,
            "ambientIntensity": 0.58,
            "reflectionIntensity": 1.45,
            "fogDensity": 0.0031,
            "wetness": 0.72,
            "puddleStrength": 0.62,
            "lampColorHex": "#32E6C5",
            "exposureBias": 0.45,
            "isNight": True,
            "isLeftHandTraffic": False,
            "addressableGroup": "biome_neon_downtown_viaduct",
            "padDeliveryMode": "on-demand",
        },
    ]


# ---------------------------------------------------------------------------
# Monetization Parser
# ---------------------------------------------------------------------------

INR_PPP_PRICING: dict[str, dict[str, Any]] = {
    "starter_ace": {
        "priceInrPpp": 49,
        "inrMicroTierNote": "Google Play India PPP micro-tier ~₹49 (~80% regional adjustment vs $2.99 USD for high Day-1 starter conversion via UPI).",
    },
    "road_pass_elite": {
        "priceInrPpp": 99,
        "inrMicroTierNote": "Google Play India PPP micro-tier ~₹99 (sub-₹100 psychological ceiling for 20-tier seasonal Road Pass).",
    },
    "vip_pro": {
        "priceInrPpp": 199,
        "inrMicroTierNote": "Google Play India PPP micro-tier ~₹199 (all-access VIP club tuned for Indian Tier-1/Tier-2 recurring spend).",
    },
    "tokens_handful": {
        "priceInrPpp": 29,
        "inrMicroTierNote": "Google Play India PPP micro-tier ~₹29 (UPI impulse revive/paint pack vs $1.99 USD).",
    },
    "tokens_stash": {
        "priceInrPpp": 99,
        "inrMicroTierNote": "Google Play India PPP micro-tier ~₹99 (mid-tier pack matching +25% bonus crowns value anchor).",
    },
    "tokens_vault": {
        "priceInrPpp": 399,
        "inrMicroTierNote": "Google Play India PPP micro-tier ~₹399 (flagship value vault vs $14.99 USD).",
    },
}


def parse_when_triples(block_src: str) -> tuple[dict[int, tuple[str, int, str]], tuple[str, str]]:
    """Parse Kotlin `when (t) { 3 -> Triple(Kind, amt, id) ... else -> Triple(Kind, expr, "") }`."""
    overrides: dict[int, tuple[str, int, str]] = {}
    else_expr = ("CASH", "0")
    for line in block_src.splitlines():
        line = line.strip()
        m_num = re.match(r"^(\d+)\s*->\s*Triple\(([^)]+)\)", line)
        if m_num:
            tier = int(m_num.group(1))
            parts = split_top_level(m_num.group(2))
            overrides[tier] = (
                parse_kt_enum(parts[0]),
                parse_kt_int(parts[1]),
                unescape_kt_string(parts[2]),
            )
            continue
        m_else = re.match(r"^else\s*->\s*Triple\(([^)]+)\)", line)
        if m_else:
            parts = split_top_level(m_else.group(1))
            else_expr = (parse_kt_enum(parts[0]), parts[1].strip())
    return overrides, else_expr


def eval_linear_tier_expr(expr: str, tier: int) -> int:
    # Matches Kotlin expressions like "450 + t * 110" or "900 + t * 220"
    m = re.match(r"^(\d+)\s*\+\s*t\s*\*\s*(\d+)$", expr.strip())
    if m:
        return int(m.group(1)) + tier * int(m.group(2))
    raise ValueError(f"Unsupported linear tier expression: {expr}")


def parse_monetization(mon_src: str) -> dict[str, Any]:
    # Constants
    season_title = scrub_text(unescape_kt_string(
        re.search(r'const\s+val\s+SEASON_TITLE\s*=\s*("[^"]+")', mon_src).group(1)
    ))
    repair_tokens = parse_kt_int(
        re.search(r"const\s+val\s+REPAIR_CONTINUE_TOKENS\s*=\s*(\d+)", mon_src).group(1)
    )
    max_stars_expr = re.search(r"const\s+val\s+TOTAL_TRACKS_MAX_STARS\s*=\s*([^\n]+)", mon_src).group(1).strip()
    m_mul = re.match(r"^(\d+)\s*\*\s*(\d+)$", max_stars_expr)
    total_max_stars = int(m_mul.group(1)) * int(m_mul.group(2)) if m_mul else parse_kt_int(max_stars_expr)

    # PaintFinishType lookup
    finish_map: dict[str, dict[str, Any]] = {}
    pf_m = re.search(r"\benum\s+class\s+PaintFinishType\b", mon_src)
    pf_open = mon_src.find("{", pf_m.end())
    pf_close = find_matching_delim(mon_src, pf_open, "{", "}")
    for entry in split_top_level(mon_src[pf_open + 1 : pf_close]):
        em = re.match(r"^([A-Z0-9_]+)\s*\((.*)\)$", entry, re.DOTALL)
        if not em:
            continue
        pos, _ = parse_call_args(em.group(2))
        finish_map[em.group(1)] = {
            "label": unescape_kt_string(pos[0]),
            "metallicBoost": parse_kt_float(pos[1]),
            "sheenBoost": parse_kt_float(pos[2]),
        }

    # Paints
    paints_body = extract_list_body(mon_src, r"\bval\s+paints\s*:\s*List<VehiclePaintSpec>\s*=\s*listOf\s*\(")
    paints: list[dict[str, Any]] = []
    for blob in extract_named_calls(paints_body, "VehiclePaintSpec"):
        _, kv = parse_call_args(blob)
        ftype = parse_kt_enum(kv["finishType"])
        finfo = finish_map[ftype]
        paints.append({
            "id": unescape_kt_string(kv["id"]),
            "name": scrub_text(unescape_kt_string(kv["name"])),
            "colorHex": parse_color_hex(kv["colorLong"]),
            "finishType": ftype,
            "finishLabel": finfo["label"],
            "metallicBoost": finfo["metallicBoost"],
            "sheenBoost": finfo["sheenBoost"],
            "priceCash": parse_kt_int(kv.get("priceCash", "0")),
            "priceTokens": parse_kt_int(kv.get("priceTokens", "0")),
            "unlockPassTier": parse_kt_int(kv.get("unlockPassTier", "0")),
            "isVipExclusive": parse_kt_bool(kv.get("isVipExclusive", "false")),
            "subtitle": scrub_text(unescape_kt_string(kv.get("subtitle", '""'))),
        })

    # Underglows
    ug_fields = ["id", "name", "colorLong", "intensity", "priceCash", "priceTokens", "isVipExclusive"]
    ug_body = extract_list_body(mon_src, r"\bval\s+underglows\s*:\s*List<UnderglowSpec>\s*=\s*listOf\s*\(")
    underglows: list[dict[str, Any]] = []
    for blob in extract_named_calls(ug_body, "UnderglowSpec"):
        pos, kv = parse_call_args(blob)
        for idx, val in enumerate(pos):
            kv.setdefault(ug_fields[idx], val)
        underglows.append({
            "id": unescape_kt_string(kv["id"]),
            "name": scrub_text(unescape_kt_string(kv["name"])),
            "colorHex": parse_color_hex(kv["colorLong"], include_zero_alpha=True),
            "intensity": parse_kt_float(kv["intensity"]),
            "priceCash": parse_kt_int(kv.get("priceCash", "0")),
            "priceTokens": parse_kt_int(kv.get("priceTokens", "0")),
            "isVipExclusive": parse_kt_bool(kv.get("isVipExclusive", "false")),
        })

    # Nitro Flames
    nf_fields = ["id", "name", "coreColorLong", "outerColorLong", "priceCash", "priceTokens"]
    nf_body = extract_list_body(mon_src, r"\bval\s+nitroFlames\s*:\s*List<NitroFlameSpec>\s*=\s*listOf\s*\(")
    nitro_flames: list[dict[str, Any]] = []
    for blob in extract_named_calls(nf_body, "NitroFlameSpec"):
        pos, kv = parse_call_args(blob)
        for idx, val in enumerate(pos):
            kv.setdefault(nf_fields[idx], val)
        nitro_flames.append({
            "id": unescape_kt_string(kv["id"]),
            "name": scrub_text(unescape_kt_string(kv["name"])),
            "coreColorHex": parse_color_hex(kv["coreColorLong"]),
            "outerColorHex": parse_color_hex(kv["outerColorLong"]),
            "priceCash": parse_kt_int(kv.get("priceCash", "0")),
            "priceTokens": parse_kt_int(kv.get("priceTokens", "0")),
        })

    # Leagues
    lg_m = re.search(r"\benum\s+class\s+RankedLeague\b", mon_src)
    lg_open = mon_src.find("{", lg_m.end())
    lg_close = find_matching_delim(mon_src, lg_open, "{", "}")
    leagues: list[dict[str, Any]] = []
    for entry in split_top_level(mon_src[lg_open + 1 : lg_close]):
        em = re.match(r"^([A-Z0-9_]+)\s*\((.*)\)$", entry, re.DOTALL)
        if not em:
            continue
        pos, _ = parse_call_args(em.group(2))
        leagues.append({
            "id": em.group(1),
            "title": scrub_text(unescape_kt_string(pos[0])),
            "minRating": parse_kt_int(pos[1]),
            "accentHex": parse_color_hex(pos[2]),
            "weeklyTokenBonus": parse_kt_int(pos[3]),
        })

    # Contracts
    ct_m = re.search(r"\benum\s+class\s+ContractKind\b", mon_src)
    ct_open = mon_src.find("{", ct_m.end())
    ct_close = find_matching_delim(mon_src, ct_open, "{", "}")
    contracts: list[dict[str, Any]] = []
    for entry in split_top_level(mon_src[ct_open + 1 : ct_close]):
        em = re.match(r"^([A-Z0-9_]+)\s*\((.*)\)$", entry, re.DOTALL)
        if not em:
            continue
        _, kv = parse_call_args(em.group(2))
        contracts.append({
            "id": em.group(1),
            "title": scrub_text(unescape_kt_string(kv["title"])),
            "description": scrub_text(unescape_kt_string(kv["description"])),
            "target": parse_kt_int(kv["target"]),
            "rewardCash": parse_kt_int(kv["rewardCash"]),
            "rewardTokens": parse_kt_int(kv["rewardTokens"]),
            "rewardPassXp": parse_kt_int(kv["rewardPassXp"]),
        })

    # Road Pass Tiers (parsed from freeTriple & vipTriple when-blocks in RashMonetization.kt)
    free_m = re.search(r"val\s+freeTriple\s*=\s*when\s*\(\s*t\s*\)\s*\{", mon_src)
    free_end = find_matching_delim(mon_src, free_m.end() - 1, "{", "}")
    free_ov, free_else = parse_when_triples(mon_src[free_m.end() : free_end])

    vip_m = re.search(r"val\s+vipTriple\s*=\s*when\s*\(\s*t\s*\)\s*\{", mon_src)
    vip_end = find_matching_delim(mon_src, vip_m.end() - 1, "{", "}")
    vip_ov, vip_else = parse_when_triples(mon_src[vip_m.end() : vip_end])

    xp_step_m = re.search(r"val\s+xpReq\s*=\s*t\s*\*\s*(\d+)", mon_src)
    xp_step = int(xp_step_m.group(1)) if xp_step_m else 140
    tier_range_m = re.search(r"for\s*\(\s*t\s+in\s+(\d+)\.\.(\d+)\s*\)", mon_src)
    t_start, t_end = (int(tier_range_m.group(1)), int(tier_range_m.group(2))) if tier_range_m else (1, 20)

    def format_free_label(kind: str, amt: int, item_id: str) -> str:
        if kind == "CASH":
            return f"${amt}"
        if kind == "TOKENS":
            return f"{amt} CROWNS"
        if kind == "PAINT":
            return "OBSIDIAN PAINT" if item_id == "obsidian" else item_id.upper()
        if kind == "UNDERGLOW":
            return "CYAN UNDERGLOW" if item_id == "cyan_pulse" else item_id.upper()
        return "SOLAR FLAME"

    def format_vip_label(kind: str, amt: int, item_id: str) -> str:
        if kind == "CASH":
            return f"${amt}"
        if kind == "TOKENS":
            return f"{amt} CROWNS"
        if kind == "PAINT":
            return "APEX VIP CARBON" if item_id == "apex_bloodline" else "VIPER EMERALD"
        if kind == "UNDERGLOW":
            return "CROWN GOLD GLOW" if item_id == "royal_gold" else "AMBER GLOW"
        return "CHAMPION FLARE" if item_id == "gold_afterburner" else "PLASMA VIOLET"

    road_pass_tiers: list[dict[str, Any]] = []
    for t in range(t_start, t_end + 1):
        fk, fa, fi = free_ov[t] if t in free_ov else (free_else[0], eval_linear_tier_expr(free_else[1], t), "")
        vk, va, vi = vip_ov[t] if t in vip_ov else (vip_else[0], eval_linear_tier_expr(vip_else[1], t), "")
        road_pass_tiers.append({
            "tier": t,
            "xpRequired": t * xp_step,
            "freeKind": fk,
            "freeAmount": fa,
            "freeItemId": fi,
            "freeLabel": format_free_label(fk, fa, fi),
            "vipKind": vk,
            "vipAmount": va,
            "vipItemId": vi,
            "vipLabel": format_vip_label(vk, va, vi),
        })

    # Daily Calendar
    dc_fields = ["dayIndex", "label", "rewardCash", "rewardTokens", "rewardPassXp", "highlight"]
    dc_body = extract_list_body(mon_src, r"\bval\s+dailyCalendar\s*:\s*List<DailyCalendarReward>\s*=\s*listOf\s*\(")
    daily_calendar: list[dict[str, Any]] = []
    for blob in extract_named_calls(dc_body, "DailyCalendarReward"):
        pos, kv = parse_call_args(blob)
        for idx, val in enumerate(pos):
            kv.setdefault(dc_fields[idx], val)
        daily_calendar.append({
            "dayIndex": parse_kt_int(kv["dayIndex"]),
            "label": scrub_text(unescape_kt_string(kv["label"])),
            "rewardCash": parse_kt_int(kv["rewardCash"]),
            "rewardTokens": parse_kt_int(kv["rewardTokens"]),
            "rewardPassXp": parse_kt_int(kv["rewardPassXp"]),
            "highlight": parse_kt_bool(kv.get("highlight", "false")),
        })

    # Store Products
    sp_body = extract_list_body(mon_src, r"\bval\s+storeProducts\s*:\s*List<StoreProduct>\s*=\s*listOf\s*\(")
    store_products: list[dict[str, Any]] = []
    for blob in extract_named_calls(sp_body, "StoreProduct"):
        _, kv = parse_call_args(blob)
        pid = unescape_kt_string(kv["id"])
        price_display = unescape_kt_string(kv["priceDisplay"])
        price_usd = float(price_display.replace("$", "").strip())
        ppp = INR_PPP_PRICING.get(pid, {
            "priceInrPpp": max(19, int(round(price_usd * 25 / 10) * 10 - 1)),
            "inrMicroTierNote": "Regional INR PPP pricing tier note (verify in Google Play Console before launch).",
        })
        bonus_paint = kv.get("bonusPaintId", "null")
        bonus_ug = kv.get("bonusUnderglowId", "null")
        store_products.append({
            "id": pid,
            "skuId": unescape_kt_string(kv["skuId"]),
            "kind": parse_kt_enum(kv["kind"]),
            "title": scrub_text(unescape_kt_string(kv["title"])),
            "badge": scrub_text(unescape_kt_string(kv["badge"])),
            "priceDisplay": price_display,
            "priceUsd": round(price_usd, 2),
            "priceInrPpp": ppp["priceInrPpp"],
            "inrMicroTierNote": ppp["inrMicroTierNote"],
            "description": scrub_text(unescape_kt_string(kv["description"])),
            "tokensGrant": parse_kt_int(kv.get("tokensGrant", "0")),
            "cashGrant": parse_kt_int(kv.get("cashGrant", "0")),
            "grantsVip": parse_kt_bool(kv.get("grantsVip", "false")),
            "grantsRoadPassVip": parse_kt_bool(kv.get("grantsRoadPassVip", "false")),
            "bonusPaintId": "" if bonus_paint == "null" else unescape_kt_string(bonus_paint),
            "bonusUnderglowId": "" if bonus_ug == "null" else unescape_kt_string(bonus_ug),
            "isOneTime": parse_kt_bool(kv.get("isOneTime", "false")),
            "isBestValue": parse_kt_bool(kv.get("isBestValue", "false")),
        })

    return {
        "seasonTitle": season_title,
        "repairContinueTokens": repair_tokens,
        "totalTracksMaxStars": total_max_stars,
        "paints": paints,
        "underglows": underglows,
        "nitroFlames": nitro_flames,
        "leagues": leagues,
        "contracts": contracts,
        "roadPassTiers": road_pass_tiers,
        "dailyCalendar": daily_calendar,
        "storeProducts": store_products,
    }


# ---------------------------------------------------------------------------
# FMOD Audio Bank Mapping Generator
# ---------------------------------------------------------------------------

def build_audio_banks(
    engine_configs: list[dict[str, Any]],
    vehicles: list[dict[str, Any]],
) -> dict[str, Any]:
    used_configs = {v["engineConfig"] for v in vehicles}

    engine_event_overrides: dict[str, tuple[str, str, str, list[str]]] = {
        "SINGLE_CVT": ("event:/Vehicles/Engines/SingleCvt", "event:/Vehicles/Exhaust/CvtDrone", "event:/Vehicles/Nitro/BoostBurst", ["rpm", "load", "in_tunnel"]),
        "SINGLE_4S": ("event:/Vehicles/Engines/Single4S", "event:/Vehicles/Exhaust/ShiftPop", "event:/Vehicles/Nitro/BoostBurst", ["rpm", "load", "gear", "in_tunnel"]),
        "PARALLEL_TWIN_270": ("event:/Vehicles/Engines/ParallelTwin270", "event:/Vehicles/Exhaust/ShiftPop", "event:/Vehicles/Nitro/BoostBurst", ["rpm", "load", "gear", "in_tunnel"]),
        "PARALLEL_TWIN_360": ("event:/Vehicles/Engines/ParallelTwin360", "event:/Vehicles/Exhaust/ShiftPop", "event:/Vehicles/Nitro/BoostBurst", ["rpm", "load", "gear", "in_tunnel"]),
        "TWO_STROKE_TWIN": ("event:/Vehicles/Engines/TwoStrokeTwin", "event:/Vehicles/Exhaust/ShiftCrisp", "event:/Vehicles/Nitro/BoostBurst", ["rpm", "load", "gear", "in_tunnel"]),
        "INLINE_3": ("event:/Vehicles/Engines/Inline3Triple", "event:/Vehicles/Exhaust/ShiftPop", "event:/Vehicles/Nitro/BoostBurst", ["rpm", "load", "gear", "in_tunnel"]),
        "V_TWIN_45": ("event:/Vehicles/Engines/VTwin45", "event:/Vehicles/Exhaust/ShiftBark", "event:/Vehicles/Nitro/BoostBurst", ["rpm", "load", "gear", "in_tunnel"]),
        "FLAT_6": ("event:/Vehicles/Engines/Flat6Track", "event:/Vehicles/Exhaust/ShiftCrack", "event:/Vehicles/Nitro/BoostBurst", ["rpm", "load", "gear", "wet_load", "in_tunnel"]),
        "V4_CROSSPLANE": ("event:/Vehicles/Engines/V4Crossplane", "event:/Vehicles/Exhaust/ShiftCrack", "event:/Vehicles/Nitro/BoostBurst", ["rpm", "load", "gear", "in_tunnel"]),
        "INLINE_4": ("event:/Vehicles/Engines/Inline4Turbo", "event:/Vehicles/Exhaust/TurboBlowoff", "event:/Vehicles/Nitro/BoostBurst", ["rpm", "load", "gear", "turbo_boost", "wet_load", "in_tunnel"]),
        "V6_TWIN_TURBO": ("event:/Vehicles/Engines/V6TwinTurbo", "event:/Vehicles/Exhaust/TurboBlowoff", "event:/Vehicles/Nitro/BoostBurst", ["rpm", "load", "gear", "turbo_boost", "wet_load", "in_tunnel"]),
        "V8_CROSSPLANE": ("event:/Vehicles/Engines/V8Crossplane", "event:/Vehicles/Exhaust/V8Backfire", "event:/Vehicles/Nitro/BoostHeavy", ["rpm", "load", "gear", "supercharger_whine", "wet_load", "in_tunnel"]),
        "V10_NA": ("event:/Vehicles/Engines/V10NaturallyAspirated", "event:/Vehicles/Exhaust/ExoticShiftPop", "event:/Vehicles/Nitro/BoostExotic", ["rpm", "load", "gear", "wet_load", "in_tunnel"]),
        "V12_EXOTIC": ("event:/Vehicles/Engines/V12Exotic", "event:/Vehicles/Exhaust/ExoticShiftPop", "event:/Vehicles/Nitro/BoostExotic", ["rpm", "load", "gear", "wet_load", "in_tunnel"]),
        "PEDAL_DRIVE": ("event:/Vehicles/Drivetrain/MechanicalChain", "event:/Vehicles/Drivetrain/DerailleurClick", "event:/Vehicles/Nitro/OverdrivePulse", ["cadence", "speed", "in_tunnel"]),
        "ELECTRIC_HUB": ("event:/Vehicles/Electric/HubWhine", "event:/Vehicles/Electric/RegenHum", "event:/Vehicles/Electric/OverboostPulse", ["rpm", "load", "speed", "in_tunnel"]),
        "ELECTRIC_DUAL": ("event:/Vehicles/Electric/TriMotorDualEV", "event:/Vehicles/Electric/TorqueVectorWhine", "event:/Vehicles/Electric/OverboostPulse", ["rpm", "load", "speed", "wet_load", "in_tunnel"]),
        "DIESEL_V8": ("event:/Vehicles/Engines/DieselV8Turbo", "event:/Vehicles/Exhaust/DieselSpool", "event:/Vehicles/Nitro/BoostHeavy", ["rpm", "load", "gear", "turbo_boost", "in_tunnel"]),
        "DIESEL_RIG": ("event:/Vehicles/Engines/DieselRig15L", "event:/Vehicles/SignalTrap/AirBrakeRelease", "event:/Vehicles/Nitro/BoostHeavy", ["rpm", "load", "gear", "turbo_boost", "air_pressure", "in_tunnel"]),
    }

    vehicle_banks: list[dict[str, Any]] = []
    for cfg in engine_configs:
        name = cfg["name"]
        evt, shift_evt, nitro_evt, params = engine_event_overrides[name]
        vehicle_banks.append({
            "engineConfig": name,
            "fmodBank": "Vehicles",
            "eventPath": evt,
            "shiftEventPath": shift_evt,
            "nitroEventPath": nitro_evt,
            "isElectric": cfg["isElectric"],
            "isTwoStroke": cfg["isTwoStroke"],
            "isHuman": cfg["isHuman"],
            "usedByPlayableVehicle": name in used_configs,
            "parameters": params,
        })

    environments = [
        {
            "biomeId": "mumbai_coastal_wet_night",
            "fmodBank": "Environment",
            "ambienceEventPath": "event:/Environment/Biomes/MumbaiCoastalWetNight",
            "weatherEventPath": "event:/Environment/Weather/MonsoonRainHeavy",
            "surfaceTireEventPath": "event:/Environment/Surface/WetTireSpray",
            "reverbSnapshotPath": "snapshot:/Environment/CoastalOpenNight",
        },
        {
            "biomeId": "pacific_golden_hour",
            "fmodBank": "Environment",
            "ambienceEventPath": "event:/Environment/Biomes/PacificGoldenHour",
            "weatherEventPath": "event:/Environment/Weather/CoastalWindLight",
            "surfaceTireEventPath": "event:/Environment/Surface/DryAsphaltRoll",
            "reverbSnapshotPath": "snapshot:/Environment/OpenHighway",
        },
        {
            "biomeId": "alpine_fog_pass",
            "fmodBank": "Environment",
            "ambienceEventPath": "event:/Environment/Biomes/AlpineFogPass",
            "weatherEventPath": "event:/Environment/Weather/HighAltitudeWindSnow",
            "surfaceTireEventPath": "event:/Environment/Surface/GravelIceCrunch",
            "reverbSnapshotPath": "snapshot:/Environment/MountainValleyEcho",
        },
        {
            "biomeId": "desert_noon_heat",
            "fmodBank": "Environment",
            "ambienceEventPath": "event:/Environment/Biomes/DesertNoonHeat",
            "weatherEventPath": "event:/Environment/Weather/AridDustGust",
            "surfaceTireEventPath": "event:/Environment/Surface/SandDirtScrape",
            "reverbSnapshotPath": "snapshot:/Environment/CanyonSlapEcho",
        },
        {
            "biomeId": "neon_downtown_viaduct",
            "fmodBank": "Environment",
            "ambienceEventPath": "event:/Environment/Biomes/NeonDowntownViaduct",
            "weatherEventPath": "event:/Environment/Weather/CityHumNight",
            "surfaceTireEventPath": "event:/Environment/Surface/WetViaductHiss",
            "reverbSnapshotPath": "snapshot:/Environment/UrbanCanyon",
        },
    ]

    signal_trap = [
        {
            "key": "turn_signal_tick",
            "fmodBank": "Vehicles",
            "eventPath": "event:/Vehicles/SignalTrap/TurnSignalTick",
            "notes": "Crisp cockpit relay tick-tock loop modulated by active left/right blinker.",
        },
        {
            "key": "bait_success",
            "fmodBank": "UI",
            "eventPath": "event:/UI/SignalTrap/BaitSuccess",
            "notes": "Layered chime + bass punch when a petty blocker bites the blinker trap.",
        },
        {
            "key": "horn_blast",
            "fmodBank": "Vehicles",
            "eventPath": "event:/Vehicles/SignalTrap/HornBlast",
            "notes": "Regional horn profile (single-tone highway vs dual-tone city vs air horn on trucks).",
        },
        {
            "key": "air_brake",
            "fmodBank": "Vehicles",
            "eventPath": "event:/Vehicles/SignalTrap/AirBrakeRelease",
            "notes": "Pneumatic PSSHH release for heavy trucks, buses, and TITAN-18 rigs.",
        },
        {
            "key": "wet_spray",
            "fmodBank": "Environment",
            "eventPath": "event:/Environment/Surface/WetTireSpray",
            "notes": "Continuous puddle rooster-tail hiss scaled by vehicle speed & puddleStrength.",
        },
        {
            "key": "tunnel_reverb",
            "fmodBank": "Environment",
            "eventPath": "snapshot:/Environment/TunnelReverb",
            "notes": "FMOD snapshot raising exhaust slap-back, band-limited resonance, and wet reflections inside tunnels.",
        },
        {
            "key": "clean_merge",
            "fmodBank": "UI",
            "eventPath": "event:/UI/SignalTrap/CleanMerge",
            "notes": "Subtle rising synth confirm when completing a signaled lane merge cleanly.",
        },
        {
            "key": "exit_ramp_lock",
            "fmodBank": "UI",
            "eventPath": "event:/UI/SignalTrap/ExitRampLock",
            "notes": "GPS target chime as the destination exit ramp enters commit range.",
        },
        {
            "key": "collision_ram",
            "fmodBank": "Vehicles",
            "eventPath": "event:/Vehicles/Impact/SideRamHeavy",
            "notes": "Velocity- and massKg-scaled crunch impact for rival/interceptor takedowns.",
        },
        {
            "key": "guardrail_scrape",
            "fmodBank": "Vehicles",
            "eventPath": "event:/Vehicles/Impact/GuardrailScrapeLoop",
            "notes": "Metallic spark scrape loop while dragging barriers or concrete dividers.",
        },
    ]

    pursuit = [
        {"key": "siren_approaching", "fmodBank": "Pursuit", "eventPath": "event:/Pursuit/SirenApproaching"},
        {"key": "interceptor_loop", "fmodBank": "Pursuit", "eventPath": "event:/Pursuit/InterceptorLoop"},
        {"key": "dispatch_chatter", "fmodBank": "Pursuit", "eventPath": "event:/Pursuit/DispatchChatter"},
        {"key": "heat_escalate", "fmodBank": "Pursuit", "eventPath": "event:/Pursuit/HeatEscalate"},
        {"key": "busted_sting", "fmodBank": "Pursuit", "eventPath": "event:/Pursuit/BustedSting"},
        {"key": "evaded_sting", "fmodBank": "Pursuit", "eventPath": "event:/Pursuit/EvadedSting"},
        {"key": "spike_strip_warning", "fmodBank": "Pursuit", "eventPath": "event:/Pursuit/SpikeStripWarning"},
        {"key": "chopper_rotor", "fmodBank": "Pursuit", "eventPath": "event:/Pursuit/ChopperRotorLoop"},
    ]

    ui = [
        {"key": "button_click", "fmodBank": "UI", "eventPath": "event:/UI/ButtonClick"},
        {"key": "button_back", "fmodBank": "UI", "eventPath": "event:/UI/ButtonBack"},
        {"key": "garage_select", "fmodBank": "UI", "eventPath": "event:/UI/GarageSelect"},
        {"key": "purchase_success", "fmodBank": "UI", "eventPath": "event:/UI/PurchaseSuccess"},
        {"key": "upgrade_install", "fmodBank": "UI", "eventPath": "event:/UI/UpgradeInstall"},
        {"key": "countdown_beep", "fmodBank": "UI", "eventPath": "event:/UI/RaceCountdownBeep"},
        {"key": "race_go", "fmodBank": "UI", "eventPath": "event:/UI/RaceGo"},
        {"key": "finish_podium", "fmodBank": "UI", "eventPath": "event:/UI/FinishPodium"},
        {"key": "finish_fail", "fmodBank": "UI", "eventPath": "event:/UI/FinishFail"},
        {"key": "reward_claim", "fmodBank": "UI", "eventPath": "event:/UI/RewardClaim"},
    ]

    return {
        "masterBanks": ["Master", "Master.strings", "Vehicles", "Environment", "Pursuit", "UI"],
        "vehicles": vehicle_banks,
        "environments": environments,
        "signalTrap": signal_trap,
        "pursuit": pursuit,
        "ui": ui,
    }


# ---------------------------------------------------------------------------
# Writer & Automated Verification
# ---------------------------------------------------------------------------

def write_json(path: Path, payload: dict[str, Any]) -> None:
    path.write_text(json.dumps(payload, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def verify_exports(out_dir: Path) -> None:
    expected_files = [
        "vehicles.json",
        "operators.json",
        "tracks.json",
        "biomes_hero.json",
        "monetization.json",
        "audio_banks.json",
    ]
    leaks: list[str] = []

    loaded: dict[str, Any] = {}
    for fname in expected_files:
        fpath = out_dir / fname
        if not fpath.exists():
            raise AssertionError(f"Missing output file: {fpath}")
        raw = fpath.read_text(encoding="utf-8")
        data = json.loads(raw)
        if not isinstance(data, dict):
            raise AssertionError(f"{fname} root must be a JSON object for Unity JsonUtility")
        loaded[fname] = data

        for label, rx in FORBIDDEN_TERMS:
            match = rx.search(raw)
            if match:
                leaks.append(f"{fname}: forbidden term '{label}' matched '{match.group(0)}'")

    if leaks:
        raise AssertionError("Trademark/content leaks detected:\n  " + "\n  ".join(leaks))

    veh_count = len(loaded["vehicles.json"]["items"])
    op_count = len(loaded["operators.json"]["items"])
    trk_count = len(loaded["tracks.json"]["items"])
    biome_count = len(loaded["biomes_hero.json"]["items"])
    rp_count = len(loaded["monetization.json"]["roadPassTiers"])
    eng_count = len(loaded["audio_banks.json"]["vehicles"])
    st_keys = {e["key"] for e in loaded["audio_banks.json"]["signalTrap"]}

    assert veh_count == 18, f"Expected 18 vehicles, got {veh_count}"
    assert trk_count == 56, f"Expected 56 tracks, got {trk_count}"
    assert op_count == 5, f"Expected 5 operators, got {op_count}"
    assert biome_count == 5, f"Expected 5 hero biomes, got {biome_count}"
    assert rp_count == 20, f"Expected 20 roadPassTiers, got {rp_count}"
    assert eng_count == 19, f"Expected 19 engine configs in audio_banks.json, got {eng_count}"

    required_st = {"turn_signal_tick", "bait_success", "horn_blast", "air_brake", "wet_spray", "tunnel_reverb"}
    missing_st = required_st - st_keys
    assert not missing_st, f"Missing required Signal Trap audio keys: {missing_st}"

    # Verify track indices are contiguous 0..55
    indices = [t["index"] for t in loaded["tracks.json"]["items"]]
    assert indices == list(range(56)), f"Track indices not contiguous 0..55: {indices[:10]}...{indices[-5:]}"

    # Verify every track maps to a valid hero biome ID
    valid_biomes = {b["id"] for b in loaded["biomes_hero.json"]["items"]}
    for t in loaded["tracks.json"]["items"]:
        assert t["heroBiomeId"] in valid_biomes, f"Track {t['name']} has invalid heroBiomeId {t['heroBiomeId']}"

    # Verify every vehicle engineConfig maps to audio_banks.json
    audio_engines = {e["engineConfig"] for e in loaded["audio_banks.json"]["vehicles"]}
    for v in loaded["vehicles.json"]["items"]:
        assert v["engineConfig"] in audio_engines, f"Vehicle {v['name']} unmapped engineConfig {v['engineConfig']}"

    # Print summary
    biome_dist: dict[str, int] = {}
    for t in loaded["tracks.json"]["items"]:
        biome_dist[t["heroBiomeId"]] = biome_dist.get(t["heroBiomeId"], 0) + 1

    print(f"OK: Exported & verified {len(expected_files)} JSON files in {out_dir}")
    print(f"  vehicles.json     : {veh_count} vehicles")
    print(f"  operators.json    : {op_count} operators")
    print(f"  tracks.json       : {trk_count} tracks (indices 0..55)")
    print(f"  biomes_hero.json  : {biome_count} hero biomes")
    print(f"  monetization.json : {len(loaded['monetization.json']['paints'])} paints, "
          f"{len(loaded['monetization.json']['underglows'])} underglows, "
          f"{len(loaded['monetization.json']['nitroFlames'])} flames, "
          f"{len(loaded['monetization.json']['leagues'])} leagues, "
          f"{len(loaded['monetization.json']['contracts'])} contracts, "
          f"{rp_count} pass tiers, "
          f"{len(loaded['monetization.json']['dailyCalendar'])} daily rewards, "
          f"{len(loaded['monetization.json']['storeProducts'])} store products")
    print(f"  audio_banks.json  : {eng_count} engine configs, {len(loaded['audio_banks.json']['signalTrap'])} Signal Trap keys")
    print(f"  heroBiome split   : {biome_dist}")
    print("  trademark check   : 0 leaks")


def main() -> int:
    models_src = strip_kotlin_comments((KOTLIN_DIR / "RashModels.kt").read_text(encoding="utf-8"))
    catalog_src = strip_kotlin_comments((KOTLIN_DIR / "RashCatalog.kt").read_text(encoding="utf-8"))
    world_src = strip_kotlin_comments((KOTLIN_DIR / "RashWorldTracks.kt").read_text(encoding="utf-8"))
    mon_src = strip_kotlin_comments((KOTLIN_DIR / "RashMonetization.kt").read_text(encoding="utf-8"))

    rules = parse_track_rules(models_src)
    engine_configs = parse_engine_configs(models_src)
    vehicles = parse_vehicles(catalog_src)
    operators = parse_operators(catalog_src)
    tracks = parse_tracks(catalog_src, world_src, rules)
    hero_biomes = build_hero_biomes()
    monetization = parse_monetization(mon_src)
    audio_banks = build_audio_banks(engine_configs, vehicles)

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    write_json(OUT_DIR / "vehicles.json", {"items": vehicles})
    write_json(OUT_DIR / "operators.json", {"items": operators})
    write_json(OUT_DIR / "tracks.json", {"items": tracks})
    write_json(OUT_DIR / "biomes_hero.json", {"items": hero_biomes})
    write_json(OUT_DIR / "monetization.json", monetization)
    write_json(OUT_DIR / "audio_banks.json", audio_banks)

    verify_exports(OUT_DIR)
    return 0


if __name__ == "__main__":
    sys.exit(main())
