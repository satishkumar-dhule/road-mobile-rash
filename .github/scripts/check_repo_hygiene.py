#!/usr/bin/env python3
"""Static hygiene audit for Apex Rash (stdlib Python 3 only).

Checks XML well-formedness, resource reference integrity, drawable-nodpi
density safety, asset size budgets, orphan assets, forbidden brand/SDK
regressions, Kotlin delimiter balance, release config sanity, and stray
repository clutter.
"""

from __future__ import annotations

import argparse
import json
import os
import re
import sys
import xml.etree.ElementTree as ET
from dataclasses import asdict, dataclass, field
from pathlib import Path
from typing import Iterable

RASTER_EXTENSIONS = {".png", ".jpg", ".jpeg", ".webp"}
FONT_EXTENSIONS = {".ttf", ".otf", ".ttc", ".xml"}
RES_SIZE_WARN_BYTES = 4 * 1024 * 1024
RES_SIZE_FAIL_BYTES = 12 * 1024 * 1024

FORBIDDEN_PATTERNS = [
    "crownroll",
    "com.example",
    "MyApplication",
    "RoadRash",
    "SPETSNAZ",
    "IRON HOG",
    "ui.rash.gl",
    "RashLobbyStage3D",
    "coil.compose",
    "firebase-appcheck",
    "filament-android",
]

GUARD_TEXT_EXTENSIONS = {
    ".kt",
    ".kts",
    ".java",
    ".xml",
    ".pro",
    ".txt",
    ".json",
    ".properties",
}

STRAY_ROOT_PATHS = ["src", "public", "metadata.json", ".env.example"]
STRAY_FILE_PATTERNS = ("*.jks", "*.keystore", "*.p12", "keystore.properties")

REF_PATTERNS = {
    "r_drawable": re.compile(r"(?<![A-Za-z0-9_])R\.drawable\.([A-Za-z0-9_]+)"),
    "r_font": re.compile(r"(?<![A-Za-z0-9_])R\.font\.([A-Za-z0-9_]+)"),
    "xml_drawable": re.compile(r"@drawable/([A-Za-z0-9_]+)"),
    "xml_font": re.compile(r"@font/([A-Za-z0-9_]+)"),
}


@dataclass
class CheckResult:
    name: str
    status: str  # "PASS", "WARN", "FAIL"
    summary: str
    details: list[str] = field(default_factory=list)


def rel(path: Path, root: Path) -> str:
    try:
        return path.relative_to(root).as_posix()
    except ValueError:
        return path.as_posix()


def resource_stem(path: Path) -> str:
    name = path.name
    if name.endswith(".9.png"):
        return name[: -len(".9.png")]
    return path.stem


def format_bytes(size: int) -> str:
    if size >= 1024 * 1024:
        return f"{size / (1024 * 1024):.2f} MB"
    if size >= 1024:
        return f"{size / 1024:.1f} KB"
    return f"{size} B"


def iter_files(base: Path) -> Iterable[Path]:
    if not base.exists():
        return
    for dirpath, dirnames, filenames in os.walk(base):
        dirnames.sort()
        for fname in sorted(filenames):
            yield Path(dirpath) / fname


def check_xml_well_formed(root: Path) -> CheckResult:
    main_dir = root / "app" / "src" / "main"
    xml_files = [p for p in iter_files(main_dir) if p.suffix == ".xml"]
    errors: list[str] = []
    for path in xml_files:
        try:
            ET.parse(path)
        except ET.ParseError as exc:
            errors.append(f"{rel(path, root)}: {exc}")
    if errors:
        return CheckResult(
            name="XML Well-Formedness",
            status="FAIL",
            summary=f"{len(errors)} malformed XML file(s) out of {len(xml_files)}",
            details=errors,
        )
    return CheckResult(
        name="XML Well-Formedness",
        status="PASS",
        summary=f"All {len(xml_files)} XML files in app/src/main/ are well-formed",
    )


def collect_resources_and_refs(root: Path) -> tuple[set[str], set[str], set[str], set[str], list[str], list[str]]:
    res_dir = root / "app" / "src" / "main" / "res"
    drawable_names: set[str] = set()
    for subdir in ("drawable", "drawable-nodpi"):
        d = res_dir / subdir
        if d.is_dir():
            for p in d.iterdir():
                if p.is_file():
                    drawable_names.add(resource_stem(p))

    font_names: set[str] = set()
    font_dir = res_dir / "font"
    if font_dir.is_dir():
        for p in font_dir.iterdir():
            if p.is_file() and p.suffix.lower() in FONT_EXTENSIONS:
                font_names.add(resource_stem(p))

    used_drawables: set[str] = set()
    used_fonts: set[str] = set()
    missing_refs: list[str] = []
    seen_missing: set[tuple[str, str]] = set()

    main_dir = root / "app" / "src" / "main"
    code_files = [
        p for p in iter_files(main_dir) if p.suffix in {".kt", ".java", ".xml"}
    ]
    for path in code_files:
        try:
            text = path.read_text(encoding="utf-8", errors="ignore")
        except OSError:
            continue
        rpath = rel(path, root)
        for line_no, line in enumerate(text.splitlines(), start=1):
            for match in REF_PATTERNS["r_drawable"].finditer(line):
                prefix_start = max(0, match.start() - 8)
                if line[prefix_start : match.start()].endswith("android."):
                    continue
                name = match.group(1)
                used_drawables.add(name)
                if name not in drawable_names and (rpath, f"R.drawable.{name}") not in seen_missing:
                    seen_missing.add((rpath, f"R.drawable.{name}"))
                    missing_refs.append(f"{rpath}:{line_no}: unresolved R.drawable.{name}")
            for match in REF_PATTERNS["xml_drawable"].finditer(line):
                name = match.group(1)
                used_drawables.add(name)
                if name not in drawable_names and (rpath, f"@drawable/{name}") not in seen_missing:
                    seen_missing.add((rpath, f"@drawable/{name}"))
                    missing_refs.append(f"{rpath}:{line_no}: unresolved @drawable/{name}")
            for match in REF_PATTERNS["r_font"].finditer(line):
                prefix_start = max(0, match.start() - 8)
                if line[prefix_start : match.start()].endswith("android."):
                    continue
                name = match.group(1)
                used_fonts.add(name)
                if name not in font_names and (rpath, f"R.font.{name}") not in seen_missing:
                    seen_missing.add((rpath, f"R.font.{name}"))
                    missing_refs.append(f"{rpath}:{line_no}: unresolved R.font.{name}")
            for match in REF_PATTERNS["xml_font"].finditer(line):
                name = match.group(1)
                used_fonts.add(name)
                if name not in font_names and (rpath, f"@font/{name}") not in seen_missing:
                    seen_missing.add((rpath, f"@font/{name}"))
                    missing_refs.append(f"{rpath}:{line_no}: unresolved @font/{name}")

    nodpi_orphans: list[str] = []
    nodpi_dir = res_dir / "drawable-nodpi"
    if nodpi_dir.is_dir():
        for p in sorted(nodpi_dir.iterdir()):
            if not p.is_file():
                continue
            stem = resource_stem(p)
            if stem.startswith("ic_launcher"):
                continue
            if stem not in used_drawables:
                nodpi_orphans.append(rel(p, root))

    font_orphans: list[str] = []
    if font_dir.is_dir():
        for p in sorted(font_dir.iterdir()):
            if not p.is_file() or p.suffix.lower() not in FONT_EXTENSIONS:
                continue
            stem = resource_stem(p)
            if stem.startswith("ic_launcher"):
                continue
            if stem not in used_fonts:
                font_orphans.append(rel(p, root))

    return drawable_names, font_names, used_drawables, used_fonts, missing_refs, nodpi_orphans + font_orphans


def check_resource_refs(missing_refs: list[str], drawable_count: int, font_count: int) -> CheckResult:
    if missing_refs:
        return CheckResult(
            name="Resource Reference Integrity",
            status="FAIL",
            summary=f"{len(missing_refs)} unresolved resource reference(s)",
            details=missing_refs,
        )
    return CheckResult(
        name="Resource Reference Integrity",
        status="PASS",
        summary=f"All drawable/font refs resolve ({drawable_count} drawables, {font_count} fonts indexed)",
    )


def check_drawable_nodpi_safety(root: Path) -> CheckResult:
    drawable_dir = root / "app" / "src" / "main" / "res" / "drawable"
    offenders: list[str] = []
    if drawable_dir.is_dir():
        for p in sorted(drawable_dir.iterdir()):
            if p.is_file() and p.suffix.lower() in RASTER_EXTENSIONS:
                offenders.append(f"{rel(p, root)} (move to res/drawable-nodpi/)")
    if offenders:
        return CheckResult(
            name="drawable-nodpi Density Safety",
            status="FAIL",
            summary=f"{len(offenders)} raster asset(s) found inside res/drawable/",
            details=offenders,
        )
    return CheckResult(
        name="drawable-nodpi Density Safety",
        status="PASS",
        summary="No raster assets (.png/.jpg/.jpeg/.webp) found in res/drawable/",
    )


def check_asset_size_budget(root: Path) -> tuple[CheckResult, list[tuple[str, int]]]:
    res_dir = root / "app" / "src" / "main" / "res"
    files_with_size: list[tuple[str, int]] = []
    total = 0
    for p in iter_files(res_dir):
        try:
            size = p.stat().st_size
        except OSError:
            continue
        total += size
        files_with_size.append((rel(p, root), size))
    files_with_size.sort(key=lambda item: item[1], reverse=True)
    top8 = files_with_size[:8]

    if total > RES_SIZE_FAIL_BYTES:
        status = "FAIL"
        summary = f"res/ total {format_bytes(total)} exceeds 12 MB fail budget"
    elif total > RES_SIZE_WARN_BYTES:
        status = "WARN"
        summary = f"res/ total {format_bytes(total)} exceeds 4 MB warn budget (under 12 MB cap)"
    else:
        status = "PASS"
        summary = f"res/ total {format_bytes(total)} is within 4 MB budget"

    details = [f"{format_bytes(sz):>9}  {path}" for path, sz in top8]
    return CheckResult(name="Asset Size Budget", status=status, summary=summary, details=details), top8


def check_orphan_assets(orphans: list[str]) -> CheckResult:
    if orphans:
        return CheckResult(
            name="Orphan Asset Check",
            status="WARN",
            summary=f"{len(orphans)} unreferenced asset(s) in drawable-nodpi/ or font/",
            details=orphans,
        )
    return CheckResult(
        name="Orphan Asset Check",
        status="PASS",
        summary="Zero unreferenced assets in drawable-nodpi/ or font/",
    )


def check_forbidden_terms(root: Path) -> CheckResult:
    regex = re.compile(
        "|".join(f"(?:{re.escape(term)})" for term in FORBIDDEN_PATTERNS),
        re.IGNORECASE,
    )
    targets: list[Path] = []
    main_dir = root / "app" / "src" / "main"
    for p in iter_files(main_dir):
        if p.suffix.lower() in GUARD_TEXT_EXTENSIONS:
            targets.append(p)
    gradle_file = root / "app" / "build.gradle.kts"
    if gradle_file.is_file():
        targets.append(gradle_file)

    hits: list[str] = []
    for path in targets:
        try:
            text = path.read_text(encoding="utf-8", errors="ignore")
        except OSError:
            continue
        rpath = rel(path, root)
        for line_no, line in enumerate(text.splitlines(), start=1):
            match = regex.search(line)
            if match:
                hits.append(f"{rpath}:{line_no}: forbidden term '{match.group(0)}'")

    if hits:
        return CheckResult(
            name="Forbidden Brand/SDK Guard",
            status="FAIL",
            summary=f"{len(hits)} forbidden term match(es) detected",
            details=hits,
        )
    return CheckResult(
        name="Forbidden Brand/SDK Guard",
        status="PASS",
        summary=f"Zero forbidden terms across {len(targets)} scanned files",
    )


def scan_kotlin_delimiters(text: str) -> list[str]:
    """String- and comment-aware delimiter balance check for Kotlin source."""
    errors: list[str] = []
    n = len(text)
    i = 0
    line = 1
    col = 1

    # Mode stack holds dicts:
    # {"kind": "CODE" | "STRING" | "RAW_STRING"}
    # Brace/paren/bracket stack holds tuples:
    # (open_char, line, col, is_template_brace, return_mode)
    mode = "CODE"
    block_comment_depth = 0
    delim_stack: list[tuple[str, int, int, bool, str | None]] = []
    mode_stack: list[str] = []

    matching = {")": "(", "]": "[", "}": "{"}

    def advance(count: int = 1) -> None:
        nonlocal i, line, col
        for _ in range(count):
            if i < n:
                if text[i] == "\n":
                    line += 1
                    col = 1
                else:
                    col += 1
                i += 1

    while i < n:
        ch = text[i]
        nxt = text[i + 1] if i + 1 < n else ""

        if mode == "LINE_COMMENT":
            if ch == "\n":
                mode = mode_stack.pop() if mode_stack else "CODE"
            advance(1)
            continue

        if mode == "BLOCK_COMMENT":
            if ch == "/" and nxt == "*":
                block_comment_depth += 1
                advance(2)
            elif ch == "*" and nxt == "/":
                block_comment_depth -= 1
                advance(2)
                if block_comment_depth == 0:
                    mode = mode_stack.pop() if mode_stack else "CODE"
            else:
                advance(1)
            continue

        if mode == "CHAR":
            if ch == "\\":
                advance(2 if i + 1 < n else 1)
            elif ch == "'":
                advance(1)
                mode = mode_stack.pop() if mode_stack else "CODE"
            elif ch == "\n":
                errors.append(f"line {line}:{col}: unterminated char literal")
                advance(1)
                mode = mode_stack.pop() if mode_stack else "CODE"
            else:
                advance(1)
            continue

        if mode == "STRING":
            if ch == "\\":
                advance(2 if i + 1 < n else 1)
            elif ch == "$" and nxt == "{":
                delim_stack.append(("{", line, col, True, "STRING"))
                advance(2)
                mode = "CODE"
            elif ch == '"':
                advance(1)
                mode = mode_stack.pop() if mode_stack else "CODE"
            elif ch == "\n":
                errors.append(f"line {line}:{col}: unterminated string literal")
                advance(1)
                mode = mode_stack.pop() if mode_stack else "CODE"
            else:
                advance(1)
            continue

        if mode == "RAW_STRING":
            if ch == "$" and nxt == "{":
                delim_stack.append(("{", line, col, True, "RAW_STRING"))
                advance(2)
                mode = "CODE"
            elif ch == '"' and text[i : i + 3] == '"""':
                # In Kotlin, extra trailing quotes belong to the raw string content.
                j = i + 3
                while j < n and text[j] == '"':
                    j += 1
                advance(j - i)
                mode = mode_stack.pop() if mode_stack else "CODE"
            else:
                advance(1)
            continue

        # CODE mode
        if ch == "/" and nxt == "/":
            mode_stack.append(mode)
            mode = "LINE_COMMENT"
            advance(2)
            continue
        if ch == "/" and nxt == "*":
            mode_stack.append(mode)
            mode = "BLOCK_COMMENT"
            block_comment_depth = 1
            advance(2)
            continue
        if ch == '"' and text[i : i + 3] == '"""':
            mode_stack.append(mode)
            mode = "RAW_STRING"
            advance(3)
            continue
        if ch == '"':
            mode_stack.append(mode)
            mode = "STRING"
            advance(1)
            continue
        if ch == "'":
            mode_stack.append(mode)
            mode = "CHAR"
            advance(1)
            continue

        if ch in "([{":
            delim_stack.append((ch, line, col, False, None))
            advance(1)
            continue

        if ch in ")]}":
            expected = matching[ch]
            if not delim_stack:
                errors.append(f"line {line}:{col}: unexpected closing '{ch}'")
                advance(1)
                continue
            top_ch, top_line, top_col, is_tmpl, return_mode = delim_stack.pop()
            if top_ch != expected:
                errors.append(
                    f"line {line}:{col}: mismatched '{ch}' (expected closing for '{top_ch}' from line {top_line}:{top_col})"
                )
            elif is_tmpl and return_mode:
                advance(1)
                mode = return_mode
                continue
            advance(1)
            continue

        advance(1)

    if mode == "BLOCK_COMMENT":
        errors.append("EOF: unclosed block comment")
    elif mode == "STRING":
        errors.append("EOF: unclosed string literal")
    elif mode == "RAW_STRING":
        errors.append("EOF: unclosed raw triple-quoted string")
    elif mode == "CHAR":
        errors.append("EOF: unclosed char literal")

    for open_ch, open_line, open_col, is_tmpl, _ in delim_stack:
        kind = "${" if is_tmpl else open_ch
        errors.append(f"line {open_line}:{open_col}: unclosed '{kind}'")

    return errors


def check_kotlin_balance(root: Path) -> CheckResult:
    src_dir = root / "app" / "src"
    kt_files = [p for p in iter_files(src_dir) if p.suffix == ".kt"]
    errors: list[str] = []
    for path in kt_files:
        try:
            text = path.read_text(encoding="utf-8")
        except OSError as exc:
            errors.append(f"{rel(path, root)}: could not read ({exc})")
            continue
        file_errors = scan_kotlin_delimiters(text)
        for err in file_errors:
            errors.append(f"{rel(path, root)}: {err}")
    if errors:
        return CheckResult(
            name="Kotlin Delimiter Balance",
            status="FAIL",
            summary=f"{len(errors)} syntax/delimiter issue(s) across {len(kt_files)} Kotlin files",
            details=errors,
        )
    return CheckResult(
        name="Kotlin Delimiter Balance",
        status="PASS",
        summary=f"All {len(kt_files)} Kotlin files have balanced delimiters",
    )


def _has_backup_exclude(xml_path: Path, section_tag: str | None, target_path: str) -> bool:
    try:
        tree = ET.parse(xml_path)
    except (ET.ParseError, OSError):
        return False
    root = tree.getroot()
    containers = [root] if section_tag is None else root.findall(section_tag)
    for container in containers:
        for excl in container.findall("exclude"):
            if excl.attrib.get("domain") == "sharedpref" and excl.attrib.get("path") == target_path:
                return True
    return False


def check_release_config(root: Path) -> CheckResult:
    issues: list[str] = []
    gradle_path = root / "app" / "build.gradle.kts"
    if not gradle_path.is_file():
        issues.append("app/build.gradle.kts is missing")
    else:
        gradle_text = gradle_path.read_text(encoding="utf-8", errors="ignore")
        if not re.search(r"\bisMinifyEnabled\s*=\s*true\b", gradle_text):
            issues.append("app/build.gradle.kts: missing 'isMinifyEnabled = true'")
        if not re.search(r"\bisShrinkResources\s*=\s*true\b", gradle_text):
            issues.append("app/build.gradle.kts: missing 'isShrinkResources = true'")
        if not re.search(
            r'\bapplicationId\s*=\s*"com\.satishkumardhule\.apexrash"', gradle_text
        ):
            issues.append(
                'app/build.gradle.kts: missing applicationId = "com.satishkumardhule.apexrash"'
            )

    backup_rules = root / "app" / "src" / "main" / "res" / "xml" / "backup_rules.xml"
    if not backup_rules.is_file():
        issues.append("app/src/main/res/xml/backup_rules.xml is missing")
    elif not _has_backup_exclude(backup_rules, None, "apex_rash_v1.xml"):
        issues.append(
            "app/src/main/res/xml/backup_rules.xml: apex_rash_v1.xml not excluded"
        )

    extraction_rules = (
        root / "app" / "src" / "main" / "res" / "xml" / "data_extraction_rules.xml"
    )
    if not extraction_rules.is_file():
        issues.append("app/src/main/res/xml/data_extraction_rules.xml is missing")
    else:
        if not _has_backup_exclude(extraction_rules, "cloud-backup", "apex_rash_v1.xml"):
            issues.append(
                "app/src/main/res/xml/data_extraction_rules.xml: apex_rash_v1.xml not excluded in cloud-backup"
            )
        if not _has_backup_exclude(extraction_rules, "device-transfer", "apex_rash_v1.xml"):
            issues.append(
                "app/src/main/res/xml/data_extraction_rules.xml: apex_rash_v1.xml not excluded in device-transfer"
            )

    if issues:
        return CheckResult(
            name="Release Config Sanity",
            status="FAIL",
            summary=f"{len(issues)} release configuration issue(s)",
            details=issues,
        )
    return CheckResult(
        name="Release Config Sanity",
        status="PASS",
        summary="Minify, resource shrinking, applicationId, and backup exclusions verified",
    )



def check_test_source_presence(root: Path) -> CheckResult:
    test_dir = root / "app" / "src" / "test" / "java" / "com" / "satishkumardhule" / "apexrash"
    if not test_dir.is_dir():
        return CheckResult(
            name="Unit Test Source Presence",
            status="FAIL",
            summary="Missing app/src/test/java/com/satishkumardhule/apexrash",
            details=[f"Expected: {rel(test_dir, root)}"],
        )
    kt_tests = [p for p in iter_files(test_dir) if p.suffix == ".kt"]
    if not kt_tests:
        return CheckResult(name="Unit Test Source Presence", status="FAIL", summary="No Kotlin unit tests found under app/src/test")
    return CheckResult(name="Unit Test Source Presence", status="PASS", summary=f"{len(kt_tests)} Kotlin unit test file(s) present")


def check_regional_skybox_hack(root: Path) -> CheckResult:
    """Reject index-based regional asset selection wherever it appears in app source."""
    main_dir = root / "app" / "src" / "main"
    source_files = [p for p in iter_files(main_dir) if p.suffix.lower() in {".kt", ".java"}]
    bad: list[str] = []
    forbidden = [
        # A track index must not select a sky resource directly.
        re.compile(
            r"(?:track\.index|selectedTrackIndex)\s*==\s*\d+"
            r".{0,180}?R\.drawable\.img_sky_",
            re.IGNORECASE | re.DOTALL,
        ),
        re.compile(
            r"(?:track\.index|selectedTrackIndex)\s*==\s*\d+"
            r".{0,180}?(?:allowIndianAssets\s*=\s*true|INDIA_ONLY)",
            re.IGNORECASE | re.DOTALL,
        ),
        # Catch when(index) mappings to sky assets, including whitespace/newlines.
        re.compile(
            r"when\s*\(\s*track\.index\s*\)\s*\{"
            r".{0,400}?R\.drawable\.img_sky_",
            re.IGNORECASE | re.DOTALL,
        ),
    ]
    for path in source_files:
        try:
            text = path.read_text(encoding="utf-8", errors="replace")
        except OSError as exc:
            bad.append(f"{rel(path, root)}: could not inspect source ({exc})")
            continue
        for pattern in forbidden:
            for match in pattern.finditer(text):
                line_no = text.count("\n", 0, match.start()) + 1
                bad.append(
                    f"{rel(path, root)}:{line_no}: track index must not special-case regional/sky assets"
                )
    if bad:
        return CheckResult(
            name="Regional Skybox Hack Guard",
            status="FAIL",
            summary=f"Found {len(bad)} hardcoded track-index regional asset special-case(s)",
            details=bad,
        )
    return CheckResult(
        name="Regional Skybox Hack Guard",
        status="PASS",
        summary=f"No track-index regional asset special-cases across {len(source_files)} app source files",
    )

def check_stray_clutter(root: Path) -> CheckResult:
    findings: list[str] = []
    for entry in STRAY_ROOT_PATHS:
        candidate = root / entry
        if candidate.exists():
            kind = "directory" if candidate.is_dir() else "file"
            findings.append(f"Stray root {kind}: {entry}")

    for dirpath, dirnames, filenames in os.walk(root):
        dirnames[:] = sorted(d for d in dirnames if d != ".git")
        for fname in sorted(filenames):
            p = Path(dirpath) / fname
            for pattern in STRAY_FILE_PATTERNS:
                if p.match(pattern):
                    findings.append(f"Forbidden secret/clutter file: {rel(p, root)}")
                    break

    if findings:
        return CheckResult(
            name="Stray Clutter Guard",
            status="FAIL",
            summary=f"{len(findings)} stray/sensitive path(s) found",
            details=findings,
        )
    return CheckResult(
        name="Stray Clutter Guard",
        status="PASS",
        summary="No stray web clutter or keystore files found",
    )


def render_markdown(
    results: list[CheckResult],
    top8: list[tuple[str, int]],
    strict: bool,
    overall_exit: int,
) -> str:
    icon = {"PASS": "✅ PASS", "WARN": "⚠️ WARN", "FAIL": "❌ FAIL"}
    lines: list[str] = [
        "## Repo Hygiene Audit",
        "",
        f"**Overall:** {'PASS' if overall_exit == 0 else 'FAIL'}"
        + (" (`--strict` enabled)" if strict else ""),
        "",
        "| Check | Status | Summary |",
        "| :--- | :--- | :--- |",
    ]
    for r in results:
        lines.append(f"| {r.name} | {icon[r.status]} | {r.summary} |")

    if top8:
        lines.extend(
            [
                "",
                "### Top 8 Largest Files in `app/src/main/res/`",
                "",
                "| Rank | File | Size |",
                "| :---: | :--- | ---: |",
            ]
        )
        for idx, (path, size) in enumerate(top8, start=1):
            lines.append(f"| {idx} | `{path}` | {format_bytes(size)} |")

    actionable = [r for r in results if r.status in {"WARN", "FAIL"} and r.details and r.name != "Asset Size Budget"]
    if actionable:
        lines.extend(["", "### Details", ""])
        for r in actionable:
            lines.append(f"**{r.name} ({r.status}):**")
            lines.append("")
            for d in r.details[:50]:
                lines.append(f"- `{d}`")
            if len(r.details) > 50:
                lines.append(f"- ... and {len(r.details) - 50} more")
            lines.append("")

    lines.append("")
    return "\n".join(lines)


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Run Apex Rash static repository hygiene audit.")
    parser.add_argument("--root", default=".", help="Repository root directory (default: .)")
    parser.add_argument("--summary", help="Append Markdown report to this file (e.g. $GITHUB_STEP_SUMMARY)")
    parser.add_argument("--json", dest="json_path", help="Write JSON report to this path")
    parser.add_argument("--strict", action="store_true", help="Treat WARN checks as non-zero exit")
    args = parser.parse_args(argv)

    root = Path(args.root).resolve()
    if not root.is_dir():
        print(f"ERROR: Root directory does not exist: {root}", file=sys.stderr)
        return 1

    drawable_names, font_names, _, _, missing_refs, orphans = collect_resources_and_refs(root)
    size_result, top8 = check_asset_size_budget(root)

    results = [
        check_xml_well_formed(root),
        check_resource_refs(missing_refs, len(drawable_names), len(font_names)),
        check_drawable_nodpi_safety(root),
        size_result,
        check_orphan_assets(orphans),
        check_forbidden_terms(root),
        check_kotlin_balance(root),
        check_release_config(root),
        check_test_source_presence(root),
        check_regional_skybox_hack(root),
        check_stray_clutter(root),
    ]

    fail_count = sum(1 for r in results if r.status == "FAIL")
    warn_count = sum(1 for r in results if r.status == "WARN")
    exit_code = 1 if (fail_count > 0 or (args.strict and warn_count > 0)) else 0

    print(f"Apex Rash Static Hygiene Audit (root: {root})")
    print("-" * 72)
    for r in results:
        print(f"[{r.status:4s}] {r.name}: {r.summary}")
        if r.status in {"WARN", "FAIL"} and r.details and r.name != "Asset Size Budget":
            for d in r.details[:20]:
                print(f"       - {d}")
            if len(r.details) > 20:
                print(f"       - ... and {len(r.details) - 20} more")
    if top8:
        print("-" * 72)
        print("Top 8 largest files in app/src/main/res/:")
        for idx, (path, size) in enumerate(top8, start=1):
            print(f"  {idx}. {format_bytes(size):>9}  {path}")
    print("-" * 72)
    print(
        f"Summary: {len(results) - fail_count - warn_count} pass, "
        f"{warn_count} warn, {fail_count} fail -> exit {exit_code}"
    )

    if args.summary:
        summary_path = Path(args.summary)
        summary_path.parent.mkdir(parents=True, exist_ok=True)
        md = render_markdown(results, top8, args.strict, exit_code)
        with summary_path.open("a", encoding="utf-8") as fh:
            fh.write(md)

    if args.json_path:
        json_out = Path(args.json_path)
        json_out.parent.mkdir(parents=True, exist_ok=True)
        payload = {
            "root": str(root),
            "strict": args.strict,
            "exit_code": exit_code,
            "counts": {
                "pass": len(results) - fail_count - warn_count,
                "warn": warn_count,
                "fail": fail_count,
            },
            "checks": [asdict(r) for r in results],
            "top_largest_res_files": [{"path": p, "bytes": s} for p, s in top8],
        }
        json_out.write_text(json.dumps(payload, indent=2) + "\n", encoding="utf-8")

    return exit_code


if __name__ == "__main__":
    raise SystemExit(main())
