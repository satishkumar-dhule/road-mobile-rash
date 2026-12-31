#!/usr/bin/env python3
"""Unified Anti-Slop, Quality, Performance & Security Harness for road-mobile-rash.

Stdlib Python 3 only (zero external pip dependencies). Designed to reinforce:
  - SLOP-* : Anti-AI-slop rules (stubs, empty catches, debug residue, silent waivers, clutter)
  - QUAL-* : Architecture, syntax, cross-references, asmdef DAG, IP/trademark scrub, LFS rules
  - PERF-* : Zero-GC hot paths, no runtime LINQ, mobile shader budgets, asset size budgets
  - SEC-*  : Secrets, TLS/cleartext, unsafe code/deserialization, workflow injection, supply chain

Legacy Kotlin/Android checks delegate directly to .github/scripts/check_repo_hygiene.py
so nothing is duplicated.
"""

from __future__ import annotations

import argparse
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
from collections import defaultdict
from dataclasses import asdict, dataclass
from pathlib import Path
from typing import Iterable

SCRIPT_DIR = Path(__file__).resolve().parent
DEFAULT_BASELINE_REL = ".github/harness-baseline.json"

RULES: dict[str, tuple[str, str]] = {
    # (default_severity, description)
    "SLOP-01": ("FAIL", "Unresolved stub/placeholder (NotImplementedException or untracked TODO/FIXME/HACK/XXX)"),
    "SLOP-02": ("FAIL", "Empty catch block swallowing exceptions without comment/handling"),
    "SLOP-03": ("WARN", "Debug/test residue logging (e.g. Debug.Log(\"test\"), Console.WriteLine)"),
    "SLOP-04": ("FAIL", "Blanket warning suppression or bare harness-allow waiver without reason"),
    "SLOP-05": ("FAIL", "Duplicate public top-level type in same C# namespace"),
    "SLOP-06": ("WARN", "Commented-out code block (>=5 consecutive code-like comment lines)"),
    "SLOP-07": ("WARN", "Oversized Unity C# script (>1000 lines); split responsibilities"),
    "QUAL-01": ("FAIL", "Invalid JSON/.asmdef or circular SignalTrap assembly dependency"),
    "QUAL-02": ("FAIL", "SignalTrap.Core references UnityEngine/UnityEditor or fails C# 9.0 build"),
    "QUAL-03": ("FAIL", "Unbalanced delimiters or #if/#endif directives in C# source"),
    "QUAL-04": ("FAIL", "Nullable reference-type annotation without #nullable enable (CS8632)"),
    "QUAL-05": ("FAIL", "Shader syntax error, mismatched uniform type, or unresolved PropertyToID"),
    "QUAL-06": ("FAIL", "Invalid UXML/USS, unsupported CSS order:, missing .hidden, or broken Q() binding"),
    "QUAL-07": ("FAIL", "Invalid enum member reference across C# scripts"),
    "QUAL-08": ("FAIL", "Legacy UnityEngine.Input used outside INPUT_SYSTEM_ENABLED #else fallback"),
    "QUAL-09": ("FAIL", "Trademarked vehicle/brand term found in catalogs or player strings"),
    "QUAL-10": ("FAIL", "GarageTurntableController branches on vehicle id instead of carKind"),
    "QUAL-11": ("FAIL", "Missing Git LFS tracking rules in unity/.gitattributes"),
    "QUAL-12": ("FAIL", "CatalogJsonImporter assigns unknown field on target ScriptableObject"),
    "QUAL-13": ("FAIL", "fmod_bank_manifest.json out of sync with audio_banks.json"),
    "QUAL-14": ("FAIL", "Legacy Android hygiene regression (check_repo_hygiene.py)"),
    "PERF-01": ("FAIL", "System.Linq imported in runtime Unity assembly"),
    "PERF-02": ("FAIL", "Hot-path allocation or expensive lookup inside Update/FixedUpdate/LateUpdate"),
    "PERF-03": ("WARN", "Mobile shader TBDR hazard (#pragma target 5.0, discard/clip, large loop)"),
    "PERF-04": ("WARN", "Oversized non-LFS binary asset (>500 KB warn / >2 MB fail)"),
    "PERF-05": ("FAIL", "Missing GC allocation soak assertion in PerformanceSoakPlayModeTests"),
    "SEC-01": ("FAIL", "Potential secret/credential leak or blocked keystore/env/license file"),
    "SEC-02": ("FAIL", "Insecure HTTP URL, cleartext flag, or TLS certificate validation bypass"),
    "SEC-03": ("FAIL", "Unsafe code, dangerous deserialization, exec, or WebView JS bridge risk"),
    "SEC-04": ("FAIL", "Sensitive data stored in PlayerPrefs or non-atomic SaveRepository"),
    "SEC-05": ("FAIL", "GitHub Actions hardening violation (permissions, timeout, script injection, curl|sh)"),
    "SEC-06": ("FAIL", "Unpinned/insecure dependency in unity/Packages/manifest.json"),
}

WAIVER_RE = re.compile(r"harness-allow\s*:\s*([A-Z]+-\d{2})(?:\s+(.*))?")

SKIP_DIRS = {".git", "Library", "Temp", "Logs", "Obj", "Build", "Builds", "node_modules", "__pycache__", ".gradle", "build"}

TEXT_EXTENSIONS = {
    ".cs", ".kt", ".kts", ".java", ".py", ".sh", ".shader", ".hlsl", ".cginc",
    ".uxml", ".uss", ".xml", ".json", ".asmdef", ".yml", ".yaml", ".properties",
    ".pro", ".txt", ".md", ".editorconfig", ".gitattributes", ".gitignore",
}

SECRET_REGEXES: list[tuple[str, re.Pattern[str]]] = [
    ("Private key block", re.compile(r"-----BEGIN (?:RSA |EC |DSA |OPENSSH |PGP )?PRIVATE KEY-----")),
    ("AWS access key ID", re.compile(r"\bAKIA[0-9A-Z]{16}\b")),
    ("GitHub token", re.compile(r"\bgh[pousr]_[A-Za-z0-9_]{36,}\b")),
    ("Google API key", re.compile(r"\bAIza[0-9A-Za-z_\-]{35}\b")),
    ("Slack token", re.compile(r"\bxox[baprs]-[0-9A-Za-z\-]{10,}\b")),
    (
        "Hardcoded credential literal",
        re.compile(
            r"""(?i)\b(api_?key|client_?secret|access_?token|auth_?token|private_?key|keystore_?pass(?:word)?|db_?password)\s*[:=]\s*["'](?!\s*["']|\$\{|your[_-]|example|placeholder|changeme|dummy|test|<)([^"'\s]{12,})["']"""
        ),
    ),
]

BLOCKED_BASENAME_PATTERNS = (
    "*.jks",
    "*.keystore",
    "*.p12",
    "*.pfx",
    "*.pem",
    "*.ulf",
    "keystore.properties",
    ".env",
    ".env.*",
    "google-services.json",
)

TRADEMARKS = [
    "CIVIC R", "M3 GT", "STINGRAY", "HELLCAT", "RAPTOR", "G-WAGON", "RX-7",
    "GT3", "PLAID", "HURACAN", "FERRARI", "LAMBORGHINI", "PORSCHE", "BMW",
    "MUSTANG", "TESLA", "MERCEDES", "CORVETTE", "BUGATTI", "MCLAREN",
    "DODGE", "CHEVY", "CAMARO", "SUPRA", "NISSAN", "GT-R", "AUDI",
]

ALLOWLISTED_HTTP_HOSTS = (
    "localhost",
    "127.0.0.1",
    "0.0.0.0",
    "schemas.android.com",
    "www.w3.org",
    "ns.adobe.com",
    "json-schema.org",
    "example.com",
    "tempuri.org",
)

HOT_PATH_PATTERNS: list[tuple[str, re.Pattern[str]]] = [
    ("GetComponent*", re.compile(r"\bGetComponents?(?:InChildren|InParent)?\s*[<(]")),
    ("FindObjectOfType/Find*", re.compile(r"\b(?:FindObjectOfType|FindObjectsOfType|FindFirstObjectByType|FindObjectsByType|GameObject\.Find|FindWithTag|FindGameObjectsWithTag)\s*[<(]")),
    ("Camera.main", re.compile(r"\bCamera\.main\b")),
    ("SendMessage/BroadcastMessage", re.compile(r"\b(?:SendMessage|BroadcastMessage)\s*\(")),
    ("Instantiate/Destroy", re.compile(r"\b(?:Instantiate|Destroy|DestroyImmediate)\s*[<(]")),
    ("Heap collection allocation", re.compile(r"\bnew\s+(?:[A-Za-z0-9_]+\.)*(?:List|Dictionary|HashSet|Queue|Stack|StringBuilder)\s*<|\bnew\s+(?:[A-Za-z0-9_]+\.)*StringBuilder\s*\(")),
    ("string.Format", re.compile(r"\bstring\.Format\s*\(")),
    ("Regex runtime call", re.compile(r"\bRegex\.(?:Match|Matches|Replace|Split|IsMatch)\s*\(")),
]

CODE_COMMENT_RE = re.compile(
    r"^\s*//\s*(?:if\s*\(|else\b|for\s*\(|foreach\s*\(|while\s*\(|return\b|var\s+\w+\s*=|"
    r"(?:public|private|protected|internal)\s+[\w<>\[\]]+\s+\w+|"
    r"[A-Za-z_][A-Za-z0-9_.]*\s*\([^)]*\)\s*;\s*$|[\w.]+\s*=\s*[^;=]+;\s*$)"
)


@dataclass(frozen=True)
class Finding:
    rule: str
    severity: str  # "FAIL" or "WARN"
    file: str
    line: int
    message: str

    def fingerprint(self) -> str:
        return f"{self.rule}|{self.file}|{self.line}|{self.message}"


class HarnessContext:
    def __init__(
        self,
        root: Path,
        scope: str,
        file_filter: set[str] | None,
        with_dotnet: bool,
    ) -> None:
        self.root = root.resolve()
        self.scope = scope
        self.file_filter = file_filter
        self.with_dotnet = with_dotnet
        self.findings: list[Finding] = []
        self.waived_count = 0
        self._line_cache: dict[str, list[str]] = {}

    def rel(self, path: Path) -> str:
        try:
            return path.resolve().relative_to(self.root).as_posix()
        except ValueError:
            return path.as_posix()

    def in_filter(self, rel_path: str) -> bool:
        return self.file_filter is None or rel_path in self.file_filter

    def _get_lines(self, rel_path: str) -> list[str]:
        if rel_path not in self._line_cache:
            p = self.root / rel_path
            if p.is_file():
                try:
                    self._line_cache[rel_path] = p.read_text(encoding="utf-8", errors="ignore").splitlines()
                except OSError:
                    self._line_cache[rel_path] = []
            else:
                self._line_cache[rel_path] = []
        return self._line_cache[rel_path]

    def add(self, rule: str, file: str, line: int, message: str, severity: str | None = None) -> None:
        sev = severity or RULES[rule][0]
        # Check same-line or previous-line inline waiver (never allow waiving SEC-01 secrets).
        if rule != "SEC-01" and line > 0:
            lines = self._get_lines(file)
            for idx in (line - 1, line - 2):
                if 0 <= idx < len(lines):
                    m = WAIVER_RE.search(lines[idx])
                    if m and m.group(1) == rule:
                        reason = (m.group(2) or "").strip()
                        if reason:
                            self.waived_count += 1
                            return
        self.findings.append(Finding(rule=rule, severity=sev, file=file, line=line, message=message))


def iter_repo_files(root: Path, subdir: str | None = None) -> Iterable[Path]:
    base = root / subdir if subdir else root
    if not base.exists():
        return
    for dirpath, dirnames, filenames in os.walk(base):
        dirnames[:] = sorted(d for d in dirnames if d not in SKIP_DIRS)
        for fname in sorted(filenames):
            yield Path(dirpath) / fname


def strip_c_comments_and_strings(text: str, keep_strings: bool = False) -> str:
    """Strip // and /* */ comments (and optionally strings), preserving line numbers."""
    out: list[str] = []
    i = 0
    n = len(text)
    while i < n:
        c = text[i]
        nxt = text[i + 1] if i + 1 < n else ""
        if c == "/" and nxt == "/":
            i += 2
            while i < n and text[i] != "\n":
                i += 1
            continue
        if c == "/" and nxt == "*":
            i += 2
            while i + 1 < n and not (text[i] == "*" and text[i + 1] == "/"):
                if text[i] == "\n":
                    out.append("\n")
                i += 1
            i += 2
            continue
        if c == "@" and nxt == '"':
            if keep_strings:
                out.append('@"')
            i += 2
            while i < n:
                if text[i] == '"':
                    if i + 1 < n and text[i + 1] == '"':
                        if keep_strings:
                            out.append('""')
                        i += 2
                        continue
                    if keep_strings:
                        out.append('"')
                    i += 1
                    break
                if keep_strings:
                    out.append(text[i])
                elif text[i] == "\n":
                    out.append("\n")
                i += 1
            continue
        if c == '"' or c == "'":
            quote = c
            if keep_strings:
                out.append(c)
            i += 1
            while i < n:
                if text[i] == "\\" and i + 1 < n:
                    if keep_strings:
                        out.append(text[i : i + 2])
                    elif text[i + 1] == "\n":
                        out.append("\n")
                    i += 2
                    continue
                if text[i] == quote:
                    if keep_strings:
                        out.append(quote)
                    i += 1
                    break
                if keep_strings:
                    out.append(text[i])
                elif text[i] == "\n":
                    out.append("\n")
                i += 1
            continue
        out.append(c)
        i += 1
    return "".join(out)


def check_waivers(ctx: HarnessContext) -> None:
    for p in iter_repo_files(ctx.root):
        rpath = ctx.rel(p)
        if not ctx.in_filter(rpath) or p.suffix.lower() not in TEXT_EXTENSIONS:
            continue
        if rpath in {".github/scripts/verify_harness.py", ".github/scripts/test_verify_harness.py", "AGENTS.md"}:
            continue
        for lineno, line in enumerate(ctx._get_lines(rpath), 1):
            m = WAIVER_RE.search(line)
            if m:
                rule_id = m.group(1)
                reason = (m.group(2) or "").strip()
                if rule_id == "SEC-01":
                    ctx.add("SLOP-04", rpath, lineno, "SEC-01 secret checks cannot be waived inline")
                elif not reason or len(reason) < 6:
                    ctx.add("SLOP-04", rpath, lineno, f"Bare harness-allow waiver for {rule_id} missing justification")


def check_anti_slop(ctx: HarnessContext) -> None:
    todo_re = re.compile(r"\b(TODO|FIXME|HACK|XXX)\b(?!\s*\([A-Z][A-Z0-9_-]*\d+\))")
    not_impl_re = re.compile(r"\bthrow\s+new\s+NotImplementedException\b|\bTODO\s*\(\s*[\"']")
    empty_catch_re = re.compile(r"\bcatch\b(?:\s*\([^)]*\))?\s*\{\s*\}", re.S)
    debug_residue_re = re.compile(
        r"""(?:Debug\.Log|Console\.WriteLine|println|Log\.d)\s*\(\s*["'](?:test\d*|here|foo|bar|asdf|debug|temp|123|xxx)["']\s*[,)]""",
        re.IGNORECASE,
    )
    pragma_disable_re = re.compile(r"#pragma\s+warning\s+disable\b([^\n]*)")
    suppress_all_re = re.compile(r'@Suppress\s*\(\s*"ALL"\s*\)|//\s*nosec\s*$|#\s*noqa\s*$')

    targets: list[Path] = []
    if ctx.scope in ("all", "unity"):
        targets.extend(p for p in iter_repo_files(ctx.root, "unity/Assets/_Project/Scripts") if p.suffix == ".cs")
    if ctx.scope in ("all", "android"):
        targets.extend(p for p in iter_repo_files(ctx.root, "app/src/main") if p.suffix in (".kt", ".java"))

    for p in targets:
        rpath = ctx.rel(p)
        if not ctx.in_filter(rpath):
            continue
        raw = p.read_text(encoding="utf-8", errors="ignore")
        lines = raw.splitlines()
        cleaned_no_str = strip_c_comments_and_strings(raw, keep_strings=False)
        cleaned_with_str = strip_c_comments_and_strings(raw, keep_strings=True)

        # SLOP-01: NotImplementedException & untracked TODO/FIXME/HACK/XXX
        for m in not_impl_re.finditer(cleaned_no_str):
            ln = cleaned_no_str.count("\n", 0, m.start()) + 1
            ctx.add("SLOP-01", rpath, ln, "Placeholder stub (NotImplementedException / Kotlin TODO())")

        for lineno, line in enumerate(lines, 1):
            if "//" in line or "/*" in line or line.lstrip().startswith("*"):
                tm = todo_re.search(line)
                if tm:
                    ctx.add("SLOP-01", rpath, lineno, f"Untracked {tm.group(1)} comment (use {tm.group(1)}(TICKET-123) or resolve)")

        # SLOP-02: Empty catch blocks (comments inside catch count as explained; strip only whitespace, check raw braces)
        raw_no_strings = re.sub(r'"(?:\\.|[^"\\])*"', '""', raw)
        for m in empty_catch_re.finditer(raw_no_strings):
            ln = raw_no_strings.count("\n", 0, m.start()) + 1
            ctx.add("SLOP-02", rpath, ln, "Empty catch block silently swallows exception")

        # SLOP-03: Debug/test residue
        for m in debug_residue_re.finditer(cleaned_with_str):
            ln = cleaned_with_str.count("\n", 0, m.start()) + 1
            ctx.add("SLOP-03", rpath, ln, f"Debug/test logging residue: {m.group(0)[:60]}")

        # SLOP-04: Blanket warning suppression
        for lineno, line in enumerate(lines, 1):
            pm = pragma_disable_re.search(line)
            if pm:
                tail = pm.group(1).strip()
                if not tail or "//" not in line:
                    ctx.add("SLOP-04", rpath, lineno, "#pragma warning disable requires specific code and inline // reason")
            if suppress_all_re.search(line):
                ctx.add("SLOP-04", rpath, lineno, "Blanket suppression (@Suppress(\"ALL\"), bare nosec/noqa)")

        # SLOP-06: Consecutive commented-out code lines
        streak = 0
        streak_start = 0
        for lineno, line in enumerate(lines, 1):
            if CODE_COMMENT_RE.match(line):
                if streak == 0:
                    streak_start = lineno
                streak += 1
            else:
                if streak >= 5:
                    ctx.add("SLOP-06", rpath, streak_start, f"Commented-out code block ({streak} lines)")
                streak = 0
        if streak >= 5:
            ctx.add("SLOP-06", rpath, streak_start, f"Commented-out code block ({streak} lines)")

        # SLOP-07: Oversized Unity C# script
        if p.suffix == ".cs" and len(lines) > 1000:
            ctx.add("SLOP-07", rpath, 1, f"Script has {len(lines)} lines (>1000 line soft cap; consider splitting)")


def check_unity_quality_and_perf(ctx: HarnessContext) -> None:
    unity_root = ctx.root / "unity"
    if not unity_root.is_dir():
        return

    # QUAL-11: Git LFS tracking rules
    gitattributes = unity_root / ".gitattributes"
    if ctx.in_filter("unity/.gitattributes"):
        if not gitattributes.is_file():
            ctx.add("QUAL-11", "unity/.gitattributes", 1, "Missing unity/.gitattributes for Git LFS binary rules")
        else:
            ga_text = gitattributes.read_text(encoding="utf-8", errors="ignore")
            for ext in (".fbx", ".png", ".tga", ".psd", ".wav", ".exr", ".bank"):
                if not re.search(rf"\*{re.escape(ext)}\b.*filter=lfs", ga_text, re.IGNORECASE):
                    ctx.add("QUAL-11", "unity/.gitattributes", 1, f"Missing Git LFS filter=lfs rule for *{ext}")

    # QUAL-01 & SEC-03 (asmdef): JSON validity + acyclic graph + allowUnsafeCode check
    asmdefs: dict[str, tuple[str, list[str]]] = {}
    for p in sorted(list(unity_root.rglob("*.json")) + list(unity_root.rglob("*.asmdef"))):
        rpath = ctx.rel(p)
        if any(part in SKIP_DIRS for part in p.parts):
            continue
        try:
            data = json.loads(p.read_text(encoding="utf-8"))
        except Exception as exc:
            if ctx.in_filter(rpath):
                ctx.add("QUAL-01", rpath, 1, f"Invalid JSON: {exc}")
            continue
        if p.suffix == ".asmdef":
            name = data.get("name", "")
            asmdefs[name] = (rpath, data.get("references", []))
            if data.get("allowUnsafeCode") is True and ctx.in_filter(rpath):
                ctx.add("SEC-03", rpath, 1, f"allowUnsafeCode is true in {name}")

    graph = {k: [r for r in v[1] if r in asmdefs] for k, v in asmdefs.items()}
    color: dict[str, int] = {}

    def dfs(node: str, stack: list[str]) -> None:
        color[node] = 1
        for nxt in graph.get(node, []):
            if color.get(nxt) == 1:
                cycle = " -> ".join(stack + [nxt])
                src_path = asmdefs[node][0]
                if ctx.in_filter(src_path):
                    ctx.add("QUAL-01", src_path, 1, f"Circular asmdef dependency: {cycle}")
            elif color.get(nxt, 0) == 0:
                dfs(nxt, stack + [nxt])
        color[node] = 2

    for node in sorted(graph):
        if color.get(node, 0) == 0:
            dfs(node, [node])

    # Collect & validate C# files
    cs_files = [p for p in iter_repo_files(ctx.root, "unity/Assets") if p.suffix == ".cs"]
    type_defs: dict[tuple[str, str], list[str]] = defaultdict(list)
    enum_members: dict[str, set[str]] = {}
    all_cs: dict[str, tuple[str, str, str]] = {}  # rpath -> (raw, cleaned_no_str, cleaned_with_str)

    for p in cs_files:
        rpath = ctx.rel(p)
        raw = p.read_text(encoding="utf-8", errors="ignore")
        cleaned_no_str = strip_c_comments_and_strings(raw, keep_strings=False)
        cleaned_with_str = strip_c_comments_and_strings(raw, keep_strings=True)
        all_cs[rpath] = (raw, cleaned_no_str, cleaned_with_str)

        if ctx.in_filter(rpath):
            # QUAL-03: Delimiter balance
            stack: list[tuple[str, int]] = []
            pairs = {")": "(", "]": "[", "}": "{"}
            line_no = 1
            for ch in cleaned_no_str:
                if ch == "\n":
                    line_no += 1
                elif ch in "([{":
                    stack.append((ch, line_no))
                elif ch in ")]}":
                    if not stack or stack[-1][0] != pairs[ch]:
                        ctx.add("QUAL-03", rpath, line_no, f"Unbalanced closing '{ch}'")
                        stack.clear()
                        break
                    stack.pop()
            if stack:
                ctx.add("QUAL-03", rpath, stack[-1][1], f"Unclosed '{stack[-1][0]}'")

            # QUAL-03: #if / #endif balance
            depth = 0
            for ln_no, line in enumerate(raw.splitlines(), 1):
                s = line.strip()
                if re.match(r"#if\b", s):
                    depth += 1
                elif re.match(r"#endif\b", s):
                    depth -= 1
                    if depth < 0:
                        ctx.add("QUAL-03", rpath, ln_no, "Extra #endif directive")
                        depth = 0
            if depth != 0:
                ctx.add("QUAL-03", rpath, len(raw.splitlines()), f"Unbalanced #if/#endif (delta={depth})")

            # QUAL-02: Core purity
            if "Scripts/Core/" in rpath and re.search(r"\busing\s+Unity(Engine|Editor)\b", cleaned_no_str):
                ctx.add("QUAL-02", rpath, 1, "SignalTrap.Core must not import UnityEngine/UnityEditor")

            # QUAL-04: #nullable enable CS8632 guard
            if "#nullable enable" not in raw:
                nm = re.search(
                    r"\b(string|object|Action|Func|IReadOnlyDictionary|Dictionary|List|GameObject|Transform|Material|Texture|BiomeDef|VehicleDef)\s*\?",
                    cleaned_no_str,
                )
                if nm:
                    ln = cleaned_no_str.count("\n", 0, nm.start()) + 1
                    ctx.add("QUAL-04", rpath, ln, f"Nullable ref type '{nm.group(0)}' without #nullable enable (CS8632)")

            # QUAL-08: Guarded UnityEngine.Input
            if "UnityEngine.Input." in cleaned_no_str or re.search(
                r"\bInput\.(?:GetKey|GetAxis|GetMouseButton|touches|touchCount)", cleaned_no_str
            ):
                if "INPUT_SYSTEM_ENABLED" not in raw:
                    ctx.add("QUAL-08", rpath, 1, "Legacy UnityEngine.Input must sit inside #else branch of INPUT_SYSTEM_ENABLED")

            # QUAL-10: GarageTurntableController must key strictly by carKind, never vehicle id
            if rpath.endswith("/GarageTurntableController.cs"):
                idm = re.search(r"\b(?:vehicleDef|def)\.id\b", cleaned_no_str)
                if idm:
                    ln = cleaned_no_str.count("\n", 0, idm.start()) + 1
                    ctx.add("QUAL-10", rpath, ln, "GarageTurntableController must key preview swaps by carKind, not id")

            # PERF-01: Zero System.Linq in runtime scripts
            if "/Scripts/" in rpath and "/Editor/" not in rpath and "/Tests/" not in rpath:
                lm = re.search(r"^\s*using\s+System\.Linq\s*;", cleaned_no_str, re.M)
                if lm:
                    ln = cleaned_no_str.count("\n", 0, lm.start()) + 1
                    ctx.add("PERF-01", rpath, ln, "using System.Linq is banned in Unity runtime assemblies")

            # PERF-02: Hot-path allocation / expensive calls in Update/FixedUpdate/LateUpdate
            if "/Scripts/" in rpath and "/Editor/" not in rpath:
                _check_hot_paths(ctx, rpath, cleaned_no_str)

        # Collect top-level types & enums for cross-file checks
        ns_m = re.search(r"^\s*namespace\s+([A-Za-z0-9_.]+)", cleaned_no_str, re.M)
        ns = ns_m.group(1) if ns_m else ""
        for m in re.finditer(
            r"^\s{0,4}public\s+(?:static\s+|sealed\s+|abstract\s+|readonly\s+|partial\s+)*(?:class|struct|enum|interface)\s+([A-Za-z_][A-Za-z0-9_]*)",
            cleaned_no_str,
            re.M,
        ):
            type_defs[(ns, m.group(1))].append(rpath)
        for m in re.finditer(r"public\s+enum\s+([A-Za-z_][A-Za-z0-9_]*)\s*\{([^}]*)\}", cleaned_no_str, re.S):
            members = set()
            for item in m.group(2).split(","):
                tok = item.strip().split("=")[0].strip()
                if tok and re.match(r"^[A-Za-z_][A-Za-z0-9_]*$", tok):
                    members.add(tok)
            enum_members[m.group(1)] = members

    # SLOP-05: Duplicate public types
    for (ns, tname), files in sorted(type_defs.items()):
        if len(files) > 1:
            for f in files:
                if ctx.in_filter(f):
                    ctx.add("SLOP-05", f, 1, f"Duplicate public type {ns}.{tname} also in {[x for x in files if x != f]}")

    # QUAL-07: Valid enum member references
    checked_enums = (
        "BiomeDownloadState", "BiomeDeliveryTier", "QualityTier", "CameraPreset",
        "SignalDirection", "PettyAiState", "MergeQuality", "RaceSessionState",
        "GameFlowState", "RashWeather", "RashDifficulty",
    )
    for rpath, (_, cleaned_no_str, _) in all_cs.items():
        if not ctx.in_filter(rpath):
            continue
        for ename in checked_enums:
            members = enum_members.get(ename)
            if not members:
                continue
            for m in re.finditer(rf"\b{ename}\.([A-Za-z_][A-Za-z0-9_]*)", cleaned_no_str):
                mem = m.group(1)
                if mem not in members:
                    ln = cleaned_no_str.count("\n", 0, m.start()) + 1
                    ctx.add("QUAL-07", rpath, ln, f"Invalid enum member {ename}.{mem} (valid: {sorted(members)})")

    # Shaders: QUAL-05 & PERF-03
    shader_props: set[str] = set()
    for p in iter_repo_files(ctx.root, "unity/Assets/_Project/Shaders"):
        if p.suffix != ".shader":
            continue
        rpath = ctx.rel(p)
        raw = p.read_text(encoding="utf-8", errors="ignore")
        cleaned = strip_c_comments_and_strings(raw, keep_strings=False)

        if ctx.in_filter(rpath):
            bal = 0
            for ch in cleaned:
                if ch == "{":
                    bal += 1
                elif ch == "}":
                    bal -= 1
                    if bal < 0:
                        ctx.add("QUAL-05", rpath, 1, "Extra '}' in shader")
                        bal = 0
                        break
            if bal != 0:
                ctx.add("QUAL-05", rpath, 1, f"Unbalanced shader braces (delta={bal})")

            # PERF-03: Mobile TBDR shader hazards
            if re.search(r"#pragma\s+target\s+5\.0", cleaned):
                ctx.add("PERF-03", rpath, 1, "Shader uses #pragma target 5.0 (unsupported/heavy on mobile TBDR)")
            if rpath.endswith(("RoadAsphaltWet.shader", "CarClearcoat.shader")) and re.search(r"\b(?:discard|clip\s*\()", cleaned):
                ctx.add("PERF-03", rpath, 1, "Opaque master shader uses discard/clip (disables early-Z on mobile TBDR)")
            for lm in re.finditer(r"for\s*\([^;]*;\s*\w+\s*<\s*(\d+)", cleaned):
                if int(lm.group(1)) > 16:
                    ln = cleaned.count("\n", 0, lm.start()) + 1
                    ctx.add("PERF-03", rpath, ln, f"Large shader loop bound ({lm.group(1)} iterations) risks mobile GPU stall")

        pm = re.search(r"Properties\s*\{(.*?)\n\s*\}", raw, re.S)
        if pm:
            for line in pm.group(1).splitlines():
                m = re.match(r"\s*(_[A-Za-z0-9_]+)\s*\(", line)
                if m:
                    shader_props.add(m.group(1))
        for m in re.finditer(r"\b(?:float4?|half4?|int|TEXTURE2D)\s*\(?\s*(_[A-Za-z0-9_]+)", raw):
            shader_props.add(m.group(1))

    builtins = {"_BaseColor", "_Color", "_MainTex", "_EmissionColor"}
    for rpath, (raw, cleaned_no_str, cleaned_with_str) in all_cs.items():
        if not ctx.in_filter(rpath):
            continue
        for m in re.finditer(r'Shader\.PropertyToID\("([^"]+)"\)', cleaned_with_str):
            prop = m.group(1)
            if prop not in builtins and prop not in shader_props:
                ln = cleaned_with_str.count("\n", 0, m.start()) + 1
                ctx.add("QUAL-05", rpath, ln, f"Shader property '{prop}' not declared in _Project/Shaders/*.shader")
        for bad in ("VelocityShear", "GlobalWindShear"):
            fm = re.search(rf"SetFloat\([^)]*{bad}", cleaned_no_str)
            if fm:
                ln = cleaned_no_str.count("\n", 0, fm.start()) + 1
                ctx.add("QUAL-05", rpath, ln, f"SetFloat used on vector shader uniform *{bad}* (use SetVector)")

    # UXML / USS / Controller binding integrity: QUAL-06
    uxml_ids: dict[str, set[str]] = {}
    for p in iter_repo_files(ctx.root, "unity/Assets/_Project/UI"):
        rpath = ctx.rel(p)
        if p.suffix == ".uxml":
            try:
                tree = ET.parse(p)
                uxml_ids[p.stem] = {e.attrib["name"] for e in tree.iter() if "name" in e.attrib}
            except ET.ParseError as exc:
                if ctx.in_filter(rpath):
                    ctx.add("QUAL-06", rpath, 1, f"Malformed UXML: {exc}")
        elif p.suffix == ".uss" and ctx.in_filter(rpath):
            txt = p.read_text(encoding="utf-8", errors="ignore")
            for ln, line in enumerate(txt.splitlines(), 1):
                if re.match(r"^\s*order\s*:", line):
                    ctx.add("QUAL-06", rpath, ln, "Unsupported CSS 'order:' in Unity USS (reorder in C#)")
            if p.stem in ("MainMenu", "RaceHud", "GarageShowroom") and ".hidden" not in txt:
                ctx.add("QUAL-06", rpath, 1, "Missing .hidden utility class in screen USS")
            stripped = strip_c_comments_and_strings(txt, keep_strings=False)
            if stripped.count("{") != stripped.count("}"):
                ctx.add("QUAL-06", rpath, 1, "Unbalanced braces in USS")

    for stem in ("MainMenu", "RaceHud", "DashCluster", "GarageShowroom"):
        ctrl_rel = f"unity/Assets/_Project/Scripts/UI/{stem}Controller.cs"
        if ctrl_rel in all_cs and stem in uxml_ids and ctx.in_filter(ctrl_rel):
            _, _, cleaned_with_str = all_cs[ctrl_rel]
            for m in re.finditer(r'\.Q(?:<[A-Za-z0-9_]+>)?\(\s*"([^"]+)"\s*\)', cleaned_with_str):
                qname = m.group(1)
                if qname not in uxml_ids[stem]:
                    ln = cleaned_with_str.count("\n", 0, m.start()) + 1
                    sev = "WARN" if (stem == "RaceHud" and qname == "btn-brake") else "FAIL"
                    ctx.add("QUAL-06", ctrl_rel, ln, f"UXML binding '{qname}' missing from {stem}.uxml", severity=sev)

    # QUAL-09: Trademark scrub
    tm_regex = re.compile("|".join(rf"\b{re.escape(t)}\b" for t in TRADEMARKS), re.IGNORECASE)
    for folder in ("unity/Assets/_Project/Data", "unity/FMODProject"):
        for p in iter_repo_files(ctx.root, folder):
            if p.suffix != ".json":
                continue
            rpath = ctx.rel(p)
            if not ctx.in_filter(rpath):
                continue
            for ln, line in enumerate(p.read_text(encoding="utf-8", errors="ignore").splitlines(), 1):
                m = tm_regex.search(line)
                if m:
                    ctx.add("QUAL-09", rpath, ln, f"Trademarked term '{m.group(0)}' found in catalog/manifest")

    # QUAL-12: CatalogJsonImporter field verification
    imp_rel = "unity/Assets/_Project/Scripts/Editor/CatalogJsonImporter.cs"
    if imp_rel in all_cs and ctx.in_filter(imp_rel):
        imp_txt = all_cs[imp_rel][1]
        class_fields: dict[str, set[str]] = {}
        for p in iter_repo_files(ctx.root, "unity/Assets/_Project/Scripts/Gameplay/DataDefs"):
            if p.suffix != ".cs":
                continue
            txt = strip_c_comments_and_strings(p.read_text(encoding="utf-8", errors="ignore"), keep_strings=False)
            for cm in re.finditer(
                r"public\s+(?:sealed\s+)?class\s+(\w+).*?\{(.*?)(?=\n    (?:\[|public\s+(?:sealed\s+)?class\s+)|\Z)",
                txt,
                re.S,
            ):
                class_fields[cm.group(1)] = set(re.findall(r"public\s+[\w<>\[\],.]+\s+(\w+)\s*[;=]", cm.group(2)))
        for mm in re.finditer(r"private static \w+ (Import\w+)\(.*?\n        \{(.*?)\n        \}", imp_txt, re.S):
            mname, body = mm.group(1), mm.group(2)
            tm = re.search(r"LoadOrCreateAsset<(\w+)>", body)
            if not tm:
                continue
            cname = tm.group(1)
            valid = class_fields.get(cname, set())
            for fm in re.finditer(r"\b(?:def|asset|catalog)\s*\.\s*(\w+)\s*=", body):
                field_name = fm.group(1)
                if valid and field_name not in valid:
                    ctx.add("QUAL-12", imp_rel, 1, f"{mname} assigns unknown field '{field_name}' on {cname}")

    # QUAL-13: FMOD bank manifest sync
    ab_path = unity_root / "Assets/_Project/Data/audio_banks.json"
    fm_path = unity_root / "FMODProject/fmod_bank_manifest.json"
    if ab_path.is_file() and fm_path.is_file() and (ctx.in_filter(ctx.rel(ab_path)) or ctx.in_filter(ctx.rel(fm_path))):
        ab = json.loads(ab_path.read_text(encoding="utf-8"))
        fm_txt = fm_path.read_text(encoding="utf-8")
        for bank in ab.get("masterBanks", []):
            if bank not in fm_txt:
                ctx.add("QUAL-13", ctx.rel(fm_path), 1, f"Master bank '{bank}' from audio_banks.json missing in manifest")

    # PERF-05: GC soak test existence
    soak_rel = "unity/Assets/Tests/PlayMode/PerformanceSoakPlayModeTests.cs"
    if soak_rel in all_cs and ctx.in_filter(soak_rel):
        if "GetAllocatedBytesForCurrentThread" not in all_cs[soak_rel][0]:
            ctx.add("PERF-05", soak_rel, 1, "PerformanceSoakPlayModeTests missing GC.GetAllocatedBytesForCurrentThread check")
    elif ctx.file_filter is None and (unity_root / "Assets/Tests").is_dir():
        ctx.add("PERF-05", soak_rel, 1, "Missing PerformanceSoakPlayModeTests.cs")

    # SEC-04: SaveRepository atomic write & PlayerPrefs check
    save_rel = "unity/Assets/_Project/Scripts/Services/SaveRepository.cs"
    if save_rel in all_cs and ctx.in_filter(save_rel):
        stxt = all_cs[save_rel][0]
        if ".tmp" not in stxt and "File.Replace" not in stxt and "File.Move" not in stxt:
            ctx.add("SEC-04", save_rel, 1, "SaveRepository should perform atomic temp-file write + replace/move")

    # SEC-06: Unity Packages/manifest.json supply chain check
    manifest_p = unity_root / "Packages/manifest.json"
    if manifest_p.is_file() and ctx.in_filter(ctx.rel(manifest_p)):
        mdata = json.loads(manifest_p.read_text(encoding="utf-8"))
        for pkg, ver in (mdata.get("dependencies") or {}).items():
            if not isinstance(ver, str):
                continue
            if ver.startswith(("http://", "git+http://")):
                ctx.add("SEC-06", ctx.rel(manifest_p), 1, f"Insecure HTTP dependency '{pkg}': '{ver}'")
            elif ver.startswith("https://") and not re.search(r"#[0-9a-f]{7,40}$", ver):
                ctx.add("SEC-06", ctx.rel(manifest_p), 1, f"Git URL dependency '{pkg}' must pin commit SHA")

    # Optional QUAL-02: Offline dotnet compile of SignalTrap.Core at C# 9.0
    if ctx.with_dotnet and shutil.which("dotnet"):
        _verify_core_dotnet_build(ctx)


def _check_hot_paths(ctx: HarnessContext, rpath: str, cleaned: str) -> None:
    """Inspect Update/FixedUpdate/LateUpdate bodies via brace matching."""
    method_re = re.compile(r"\b(?:private|public|protected|internal)?\s*void\s+(Update|FixedUpdate|LateUpdate)\s*\(\s*\)\s*\{")
    n = len(cleaned)
    for m in method_re.finditer(cleaned):
        method_name = m.group(1)
        brace_start = m.end() - 1
        depth = 0
        i = brace_start
        while i < n:
            if cleaned[i] == "{":
                depth += 1
            elif cleaned[i] == "}":
                depth -= 1
                if depth == 0:
                    break
            i += 1
        body = cleaned[brace_start : i + 1]
        base_line = cleaned.count("\n", 0, brace_start) + 1
        for label, pat in HOT_PATH_PATTERNS:
            for hm in pat.finditer(body):
                ln = base_line + body.count("\n", 0, hm.start())
                ctx.add("PERF-02", rpath, ln, f"{method_name}() contains {label}: '{hm.group(0)}'")


def _verify_core_dotnet_build(ctx: HarnessContext) -> None:
    core_dir = ctx.root / "unity/Assets/_Project/Scripts/Core"
    if not core_dir.is_dir():
        return
    tfm = "net8.0"
    ver_proc = subprocess.run(["dotnet", "--version"], capture_output=True, text=True, timeout=15)
    if ver_proc.returncode == 0:
        major = ver_proc.stdout.strip().split(".", 1)[0]
        if major.isdigit() and int(major) >= 8:
            tfm = f"net{major}.0"
    with tempfile.TemporaryDirectory(prefix="st_core_") as tmp:
        csproj = Path(tmp) / "CoreCheck.csproj"
        csproj.write_text(
            f"""<Project Sdk="Microsoft.NET.Sdk">
  <PropertyGroup>
    <OutputType>Library</OutputType>
    <TargetFramework>{tfm}</TargetFramework>
    <Nullable>disable</Nullable>
    <ImplicitUsings>disable</ImplicitUsings>
    <EnableDefaultCompileItems>false</EnableDefaultCompileItems>
    <LangVersion>9.0</LangVersion>
    <TreatWarningsAsErrors>true</TreatWarningsAsErrors>
  </PropertyGroup>
  <ItemGroup>
    <Compile Include="{core_dir}/*.cs" />
  </ItemGroup>
</Project>
""",
            encoding="utf-8",
        )
        proc = subprocess.run(
            ["dotnet", "build", str(csproj), "--source", tmp, "-v", "quiet", "--nologo"],
            capture_output=True,
            text=True,
            timeout=120,
        )
        if proc.returncode != 0:
            msg = (proc.stdout + "\n" + proc.stderr).strip().splitlines()
            summary = msg[-1] if msg else "dotnet build failed"
            ctx.add("QUAL-02", "unity/Assets/_Project/Scripts/Core", 1, f"Core C# 9.0 build failed: {summary[:160]}")


def check_security(ctx: HarnessContext) -> None:
    import fnmatch

    insecure_http_re = re.compile(r"http://([A-Za-z0-9._\-]+)")
    tls_bypass_re = re.compile(
        r"ServerCertificateValidationCallback\s*[\+\-]?=\s*[^;\n]*(?:=>\s*true|return\s+true)|"
        r"TrustAllCert|HostnameVerifier\s*\{[^}]*return\s+true",
        re.S,
    )
    unsafe_exec_re = re.compile(
        r"\b(?:BinaryFormatter|Process\.Start|Runtime\.getRuntime\(\)\.exec|addJavascriptInterface|"
        r"setJavaScriptEnabled\s*\(\s*true\s*\)|eval\s*\(|Assembly\.Load(?:From|File)?\s*\()"
    )
    playerprefs_secret_re = re.compile(
        r"""PlayerPrefs\.SetString\s*\(\s*["'][^"']*(?:password|secret|token|apikey|api_key|receipt|private)[^"']*["']""",
        re.IGNORECASE,
    )

    for p in iter_repo_files(ctx.root):
        rpath = ctx.rel(p)
        if not ctx.in_filter(rpath):
            continue
        base = p.name

        # Blocked sensitive filenames (ignore gitignored debug.keystore at root)
        if rpath != "debug.keystore" and any(fnmatch.fnmatch(base, pat) for pat in BLOCKED_BASENAME_PATTERNS):
            ctx.add("SEC-01", rpath, 1, f"Blocked sensitive file committed/present: {base}")
            continue

        # PERF-04: Large non-LFS binary guard
        if p.suffix.lower() not in TEXT_EXTENSIONS:
            try:
                sz = p.stat().st_size
            except OSError:
                continue
            if sz > 2 * 1024 * 1024:
                ctx.add("PERF-04", rpath, 1, f"Binary file is {sz / (1024*1024):.2f} MB (>2 MB limit)", severity="FAIL")
            elif sz > 500 * 1024 and not rpath.startswith("gradle/wrapper/"):
                ctx.add("PERF-04", rpath, 1, f"Binary file is {sz / 1024:.0f} KB (>500 KB advisory)")
            continue

        if rpath in {".github/scripts/verify_harness.py", ".github/scripts/test_verify_harness.py"}:
            continue

        raw = p.read_text(encoding="utf-8", errors="ignore")

        # SEC-01: Secrets (always scan raw text, including markdown/config)
        for label, pat in SECRET_REGEXES:
            for m in pat.finditer(raw):
                ln = raw.count("\n", 0, m.start()) + 1
                ctx.add("SEC-01", rpath, ln, f"{label} detected (redacted)")

        # Skip code-only checks for docs/markdown
        if p.suffix.lower() in (".md", ".txt", ".gitattributes", ".gitignore", ".editorconfig"):
            continue

        is_test = "/Tests/" in rpath or "/test/" in rpath or "/androidTest/" in rpath

        # SEC-02: Insecure HTTP / TLS bypass
        if p.suffix.lower() in (".cs", ".kt", ".java", ".xml", ".json", ".kts"):
            for m in insecure_http_re.finditer(raw):
                host = m.group(1).lower()
                if host not in ALLOWLISTED_HTTP_HOSTS and not rpath.startswith(".github/"):
                    ln = raw.count("\n", 0, m.start()) + 1
                    ctx.add("SEC-02", rpath, ln, f"Plain http:// URL to '{host}' (use https://)")
            tm = tls_bypass_re.search(raw)
            if tm:
                ln = raw.count("\n", 0, tm.start()) + 1
                ctx.add("SEC-02", rpath, ln, "TLS certificate/hostname verification bypass detected")
            if p.name == "AndroidManifest.xml" and 'usesCleartextTraffic="true"' in raw:
                ctx.add("SEC-02", rpath, 1, "AndroidManifest.xml enables usesCleartextTraffic=\"true\"")

        # SEC-03 & SEC-04: Code-only checks
        if p.suffix.lower() in (".cs", ".kt", ".java") and not is_test:
            cleaned = strip_c_comments_and_strings(raw, keep_strings=True)
            for m in unsafe_exec_re.finditer(cleaned):
                ln = cleaned.count("\n", 0, m.start()) + 1
                ctx.add("SEC-03", rpath, ln, f"Dangerous API call: {m.group(0)}")
            for m in playerprefs_secret_re.finditer(cleaned):
                ln = cleaned.count("\n", 0, m.start()) + 1
                ctx.add("SEC-04", rpath, ln, "Sensitive value stored in unencrypted PlayerPrefs")

    # QUAL-09 (Android strings.xml)
    if ctx.scope in ("all", "android"):
        strings_xml = ctx.root / "app/src/main/res/values/strings.xml"
        if strings_xml.is_file() and ctx.in_filter(ctx.rel(strings_xml)):
            tm_regex = re.compile("|".join(rf"\b{re.escape(t)}\b" for t in TRADEMARKS), re.IGNORECASE)
            for ln, line in enumerate(strings_xml.read_text(encoding="utf-8", errors="ignore").splitlines(), 1):
                m = tm_regex.search(line)
                if m:
                    ctx.add("QUAL-09", ctx.rel(strings_xml), ln, f"Trademarked term '{m.group(0)}' in strings.xml")


def check_workflows(ctx: HarnessContext) -> None:
    wf_dir = ctx.root / ".github/workflows"
    if not wf_dir.is_dir():
        return
    curl_pipe_re = re.compile(r"\b(?:curl|wget)\b[^|\n]*\|\s*(?:sudo\s+)?(?:ba)?sh\b")
    expr_inject_re = re.compile(r"\$\{\{\s*github\.event\.(?:issue|pull_request|comment|head_commit)\.")

    for p in sorted(list(wf_dir.glob("*.yml")) + list(wf_dir.glob("*.yaml"))):
        rpath = ctx.rel(p)
        if not ctx.in_filter(rpath):
            continue
        txt = p.read_text(encoding="utf-8", errors="ignore")
        lines = txt.splitlines()

        if not re.search(r"^permissions\s*:", txt, re.M):
            ctx.add("SEC-05", rpath, 1, "Workflow missing top-level least-privilege 'permissions:' block")

        # Every job under jobs: should define timeout-minutes
        in_jobs = False
        cur_job: str | None = None
        cur_job_line = 0
        job_has_timeout = False

        def flush_job() -> None:
            if cur_job and not job_has_timeout:
                ctx.add("SEC-05", rpath, cur_job_line, f"Job '{cur_job}' missing timeout-minutes")

        for ln, line in enumerate(lines, 1):
            if re.match(r"^jobs\s*:", line):
                in_jobs = True
                continue
            if in_jobs and re.match(r"^[A-Za-z]", line):
                flush_job()
                in_jobs = False
                cur_job = None
                continue
            if in_jobs:
                jm = re.match(r"^  ([A-Za-z0-9_-]+)\s*:\s*$", line)
                if jm:
                    flush_job()
                    cur_job = jm.group(1)
                    cur_job_line = ln
                    job_has_timeout = False
                elif cur_job and re.match(r"^    timeout-minutes\s*:", line):
                    job_has_timeout = True

            # Check curl | sh
            if curl_pipe_re.search(line):
                ctx.add("SEC-05", rpath, ln, "Piping curl/wget directly into shell is disallowed")

        flush_job()

        # Check direct ${{ github.event.* }} interpolation inside run: blocks (must pass via env:)
        in_run_block = False
        run_indent = 0
        for ln, line in enumerate(lines, 1):
            stripped = line.lstrip()
            indent = len(line) - len(stripped)
            if in_run_block:
                if stripped and indent <= run_indent:
                    in_run_block = False
                else:
                    if expr_inject_re.search(line):
                        ctx.add("SEC-05", rpath, ln, "Untrusted github.event expression interpolated inside run:; bind via env:")
                    continue
            rm = re.match(r"^(\s*)run\s*:\s*(.*)$", line)
            if rm:
                tail = rm.group(2).strip()
                if tail in ("|", "|-", "|+", ">", ">-"):
                    in_run_block = True
                    run_indent = len(rm.group(1))
                elif expr_inject_re.search(tail):
                    ctx.add("SEC-05", rpath, ln, "Untrusted github.event expression interpolated inside run:; bind via env:")


def check_legacy_android(ctx: HarnessContext) -> None:
    hygiene = ctx.root / ".github/scripts/check_repo_hygiene.py"
    if not hygiene.is_file():
        return
    proc = subprocess.run(
        [sys.executable, str(hygiene), "--root", str(ctx.root)],
        capture_output=True,
        text=True,
        timeout=60,
    )
    if proc.returncode != 0:
        detail = next((l.strip() for l in proc.stdout.splitlines() if "[FAIL]" in l), "check_repo_hygiene.py failed")
        ctx.add("QUAL-14", ".github/scripts/check_repo_hygiene.py", 1, detail)


def get_changed_files(root: Path, staged: bool) -> set[str]:
    cmd = ["git", "diff", "--name-only", "--diff-filter=ACMR"]
    if staged:
        cmd.append("--cached")
    else:
        cmd.append("HEAD")
    try:
        out = subprocess.check_output(cmd, cwd=root, text=True, stderr=subprocess.DEVNULL)
    except (subprocess.CalledProcessError, FileNotFoundError):
        return set()
    return {line.strip().replace("\\", "/") for line in out.splitlines() if line.strip()}


def apply_baseline(findings: list[Finding], baseline_path: Path | None) -> tuple[list[Finding], int]:
    if not baseline_path or not baseline_path.is_file():
        return findings, 0
    try:
        data = json.loads(baseline_path.read_text(encoding="utf-8"))
        known = set(data.get("fingerprints", []))
    except (OSError, ValueError):
        return findings, 0
    remaining: list[Finding] = []
    suppressed = 0
    for f in findings:
        if f.fingerprint() in known:
            suppressed += 1
        else:
            remaining.append(f)
    return remaining, suppressed


def to_sarif(findings: list[Finding]) -> dict:
    return {
        "$schema": "https://json-schema.org/draft/2020-12/schema",
        "version": "2.1.0",
        "runs": [
            {
                "tool": {
                    "driver": {
                        "name": "road-mobile-rash-harness",
                        "rules": [
                            {"id": rid, "shortDescription": {"text": desc}}
                            for rid, (_, desc) in sorted(RULES.items())
                        ],
                    }
                },
                "results": [
                    {
                        "ruleId": f.rule,
                        "level": "error" if f.severity == "FAIL" else "warning",
                        "message": {"text": f.message},
                        "locations": [
                            {
                                "physicalLocation": {
                                    "artifactLocation": {"uri": f.file},
                                    "region": {"startLine": max(1, f.line)},
                                }
                            }
                        ],
                    }
                    for f in findings
                ],
            }
        ],
    }


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Unified anti-slop, quality, perf & security harness.")
    parser.add_argument("--root", default=".", help="Repository root (default: .)")
    parser.add_argument("--scope", choices=("all", "unity", "android", "security", "workflows"), default="all")
    parser.add_argument("--changed-only", action="store_true", help="Scan only files modified vs HEAD")
    parser.add_argument("--staged", action="store_true", help="Scan only git staged files (for pre-commit)")
    parser.add_argument("--strict", action="store_true", help="Fail on WARN findings as well as FAIL")
    parser.add_argument("--with-dotnet", action="store_true", help="Also compile SignalTrap.Core via dotnet C# 9.0")
    parser.add_argument("--baseline", default=DEFAULT_BASELINE_REL, help="Optional baseline JSON ratchet path")
    parser.add_argument("--no-baseline", action="store_true", help="Ignore baseline file")
    parser.add_argument("--write-baseline", metavar="PATH", help="Write current findings as baseline JSON")
    parser.add_argument("--json", dest="json_path", help="Write JSON report")
    parser.add_argument("--sarif", dest="sarif_path", help="Write SARIF 2.1.0 report")
    parser.add_argument("--summary", help="Append Markdown summary (e.g. $GITHUB_STEP_SUMMARY)")
    parser.add_argument("--list-rules", action="store_true", help="Print all harness rules and exit")
    args = parser.parse_args(argv)

    if args.list_rules:
        for rid, (sev, desc) in sorted(RULES.items()):
            print(f"{rid:8s} [{sev}] {desc}")
        return 0

    root = Path(args.root).resolve()
    file_filter: set[str] | None = None
    if args.staged or args.changed_only:
        file_filter = get_changed_files(root, staged=args.staged)
        if not file_filter:
            print("Harness: no matching files to scan -> PASS")
            return 0

    ctx = HarnessContext(root=root, scope=args.scope, file_filter=file_filter, with_dotnet=args.with_dotnet)

    check_waivers(ctx)
    if args.scope in ("all", "unity", "android"):
        check_anti_slop(ctx)
    if args.scope in ("all", "unity"):
        check_unity_quality_and_perf(ctx)
    if args.scope in ("all", "security", "unity", "android"):
        check_security(ctx)
    if args.scope in ("all", "workflows", "security"):
        check_workflows(ctx)
    if args.scope in ("all", "android") and file_filter is None:
        check_legacy_android(ctx)

    findings = sorted(ctx.findings, key=lambda f: (0 if f.severity == "FAIL" else 1, f.rule, f.file, f.line))

    if args.write_baseline:
        bp = Path(args.write_baseline)
        bp.parent.mkdir(parents=True, exist_ok=True)
        bp.write_text(
            json.dumps(
                {
                    "version": 1,
                    "note": "Ratcheted pre-existing findings. Never add new failures here without review.",
                    "fingerprints": sorted({f.fingerprint() for f in findings}),
                },
                indent=2,
            )
            + "\n",
            encoding="utf-8",
        )
        print(f"Wrote {len(findings)} baseline fingerprint(s) to {bp}")
        return 0

    baseline_path = None if args.no_baseline else (root / args.baseline)
    findings, baselined = apply_baseline(findings, baseline_path)

    fail_count = sum(1 for f in findings if f.severity == "FAIL")
    warn_count = sum(1 for f in findings if f.severity == "WARN")
    exit_code = 1 if (fail_count > 0 or (args.strict and warn_count > 0)) else 0

    print(f"Repository Harness ({args.scope}) — {root}")
    print("-" * 76)
    for f in findings:
        print(f"[{f.severity}] {f.rule} {f.file}:{f.line} — {f.message}")
    if not findings:
        print("[PASS] All checks clean.")
    print("-" * 76)
    print(
        f"Summary: {fail_count} fail, {warn_count} warn, "
        f"{ctx.waived_count} waived, {baselined} baselined -> exit {exit_code}"
    )

    if args.json_path:
        jp = Path(args.json_path)
        jp.parent.mkdir(parents=True, exist_ok=True)
        jp.write_text(
            json.dumps(
                {
                    "scope": args.scope,
                    "strict": args.strict,
                    "exit_code": exit_code,
                    "counts": {
                        "fail": fail_count,
                        "warn": warn_count,
                        "waived": ctx.waived_count,
                        "baselined": baselined,
                    },
                    "findings": [asdict(f) for f in findings],
                },
                indent=2,
            )
            + "\n",
            encoding="utf-8",
        )

    if args.sarif_path:
        sp = Path(args.sarif_path)
        sp.parent.mkdir(parents=True, exist_ok=True)
        sp.write_text(json.dumps(to_sarif(findings), indent=2) + "\n", encoding="utf-8")

    if args.summary:
        md = [
            f"## Harness Report (`{args.scope}`)",
            "",
            f"- **Result:** {'PASS' if exit_code == 0 else 'FAIL'}"
            + (" (`--strict`)" if args.strict else ""),
            f"- **Fail:** {fail_count} | **Warn:** {warn_count} | **Waived:** {ctx.waived_count} | **Baselined:** {baselined}",
            "",
        ]
        if findings:
            md += ["| Sev | Rule | Location | Message |", "| :--- | :--- | :--- | :--- |"]
            for f in findings[:100]:
                safe_msg = f.message.replace("|", "\\|")
                md.append(f"| {f.severity} | `{f.rule}` | `{f.file}:{f.line}` | {safe_msg} |")
            md.append("")
        Path(args.summary).parent.mkdir(parents=True, exist_ok=True)
        with Path(args.summary).open("a", encoding="utf-8") as fh:
            fh.write("\n".join(md) + "\n")

    return exit_code


if __name__ == "__main__":
    raise SystemExit(main())
