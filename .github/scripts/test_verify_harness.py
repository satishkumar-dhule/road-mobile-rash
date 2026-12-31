#!/usr/bin/env python3
"""Unit tests for .github/scripts/verify_harness.py — proves every rule category catches real defects."""

from __future__ import annotations

import json
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import verify_harness as vh  # noqa: E402


def _write(root: Path, rel_path: str, content: str) -> Path:
    p = root / rel_path
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(content, encoding="utf-8")
    return p


class HarnessTests(unittest.TestCase):
    def _run(self, root: Path, scope: str = "all") -> list[vh.Finding]:
        ctx = vh.HarnessContext(root=root, scope=scope, file_filter=None, with_dotnet=False)
        vh.check_waivers(ctx)
        if scope in ("all", "unity", "android"):
            vh.check_anti_slop(ctx)
        if scope in ("all", "unity"):
            vh.check_unity_quality_and_perf(ctx)
        if scope in ("all", "security", "unity", "android"):
            vh.check_security(ctx)
        if scope in ("all", "workflows", "security"):
            vh.check_workflows(ctx)
        return ctx.findings

    def test_slop_rules_catch_stubs_empty_catch_and_debug_residue(self) -> None:
        with tempfile.TemporaryDirectory() as td:
            root = Path(td)
            _write(
                root,
                "unity/Assets/_Project/Scripts/Gameplay/Bad.cs",
                """
namespace SignalTrap.Gameplay {
    public class Bad {
        // TODO: finish later
        public void A() { throw new NotImplementedException(); }
        public void B() { try { A(); } catch (System.Exception) { } }
        public void C() { Debug.Log("test"); }
        #pragma warning disable
        // var x = 1;
        // var y = 2;
        // var z = 3;
        // var w = 4;
        // return x + y;
    }
}
""",
            )
            rules = {f.rule for f in self._run(root, "unity")}
            for expected in ("SLOP-01", "SLOP-02", "SLOP-03", "SLOP-04", "SLOP-06"):
                self.assertIn(expected, rules, f"Expected {expected} in {rules}")

    def test_slop_allows_tracked_todo_and_reasoned_waiver(self) -> None:
        with tempfile.TemporaryDirectory() as td:
            root = Path(td)
            _write(
                root,
                "unity/Assets/_Project/Scripts/Gameplay/Good.cs",
                """
namespace SignalTrap.Gameplay {
    public class Good {
        // TODO(EXT-01): plug real asset socket when FBX arrives
        public void A() {
            // harness-allow: SLOP-03 intentional diagnostic marker
            Debug.Log("test");
        }
    }
}
""",
            )
            findings = [f for f in self._run(root, "unity") if f.file.endswith("Good.cs")]
            self.assertEqual(findings, [], f"Unexpected findings: {findings}")

    def test_bare_waiver_and_sec01_waiver_rejected(self) -> None:
        with tempfile.TemporaryDirectory() as td:
            root = Path(td)
            _write(
                root,
                "unity/Assets/_Project/Scripts/Gameplay/Waiver.cs",
                """
// harness-allow: SLOP-03
// harness-allow: SEC-01 cannot waive secret
public class Waiver {}
""",
            )
            rules = [f for f in self._run(root, "unity") if f.rule == "SLOP-04"]
            self.assertGreaterEqual(len(rules), 2)

    def test_asmdef_cycle_and_unsafe_code_detected(self) -> None:
        with tempfile.TemporaryDirectory() as td:
            root = Path(td)
            _write(root, "unity/.gitattributes", "*.fbx filter=lfs\n*.png filter=lfs\n*.tga filter=lfs\n*.psd filter=lfs\n*.wav filter=lfs\n*.exr filter=lfs\n*.bank filter=lfs\n")
            _write(root, "unity/Assets/_Project/Scripts/A/A.asmdef", json.dumps({"name": "SignalTrap.A", "references": ["SignalTrap.B"], "allowUnsafeCode": True}))
            _write(root, "unity/Assets/_Project/Scripts/B/B.asmdef", json.dumps({"name": "SignalTrap.B", "references": ["SignalTrap.A"]}))
            rules = {f.rule for f in self._run(root, "unity")}
            self.assertIn("QUAL-01", rules)
            self.assertIn("SEC-03", rules)

    def test_core_purity_and_nullable_and_linq_detected(self) -> None:
        with tempfile.TemporaryDirectory() as td:
            root = Path(td)
            _write(
                root,
                "unity/Assets/_Project/Scripts/Core/BadCore.cs",
                """
using System.Linq;
using UnityEngine;
namespace SignalTrap.Core {
    public class BadCore {
        public string? Name { get; set; }
    }
}
""",
            )
            rules = {f.rule for f in self._run(root, "unity")}
            self.assertIn("QUAL-02", rules)
            self.assertIn("QUAL-04", rules)
            self.assertIn("PERF-01", rules)

    def test_hot_path_allocation_and_lookup_detected(self) -> None:
        with tempfile.TemporaryDirectory() as td:
            root = Path(td)
            _write(
                root,
                "unity/Assets/_Project/Scripts/Rendering/Hot.cs",
                """
using UnityEngine;
namespace SignalTrap.Rendering {
    public class Hot : MonoBehaviour {
        private void LateUpdate() {
            var cam = Camera.main;
            var list = new System.Collections.Generic.List<int>();
            var x = GetComponent<Transform>();
            var s = string.Format("{0}", cam != null ? x.name : list.Count.ToString());
        }
    }
}
""",
            )
            perf02 = [f for f in self._run(root, "unity") if f.rule == "PERF-02"]
            self.assertGreaterEqual(len(perf02), 4, f"Expected >=4 PERF-02 findings, got {perf02}")

    def test_shader_and_uxml_and_trademark_rules(self) -> None:
        with tempfile.TemporaryDirectory() as td:
            root = Path(td)
            _write(root, "unity/Assets/_Project/Shaders/RoadAsphaltWet.shader", "Shader \"X\" { SubShader { Pass { HLSLPROGRAM\n#pragma target 5.0\ndiscard;\nENDHLSL } } }")
            _write(root, "unity/Assets/_Project/Scripts/Rendering/BadShad.cs", "class BadShad { void F(){ var id = Shader.PropertyToID(\"_NoSuchProp\"); mat.SetFloat(\"_VelocityShear\", 1f); } }")
            _write(root, "unity/Assets/_Project/UI/RaceHud.uxml", '<ui:UXML xmlns:ui="UnityEngine.UIElements"><ui:Label name="ok"/></ui:UXML>')
            _write(root, "unity/Assets/_Project/UI/RaceHud.uss", ".x { order: 2; }")
            _write(root, "unity/Assets/_Project/Scripts/UI/RaceHudController.cs", 'class RaceHudController { void B(){ root.Q<Label>("missing"); } }')
            _write(root, "unity/Assets/_Project/Data/vehicles.json", '{"items": [{"name": "FERRARI"}]}')
            rules = {f.rule for f in self._run(root, "unity")}
            for expected in ("PERF-03", "QUAL-05", "QUAL-06", "QUAL-09"):
                self.assertIn(expected, rules, f"Expected {expected} in {rules}")

    def test_security_rules_catch_secret_http_unsafe_and_workflow_injection(self) -> None:
        with tempfile.TemporaryDirectory() as td:
            root = Path(td)
            fake_aws = "AKIA" + "IOSFODNN7EXAMPLE"
            _write(root, "app/src/main/Net.kt", f'val k = "{fake_aws}"\nval u = "http://evil.example.org/a"\nval b = "BinaryFormatter"')
            _write(root, "app/src/main/AndroidManifest.xml", '<manifest><application android:usesCleartextTraffic="true"/></manifest>')
            _write(root, "unity/Packages/manifest.json", json.dumps({"dependencies": {"com.evil.pkg": "git+http://evil.org/repo.git"}}))
            _write(root, "unity/Assets/_Project/Scripts/Services/BadSave.cs", 'class BadSave { void S(){ PlayerPrefs.SetString("auth_token", "x"); } }')
            _write(
                root,
                ".github/workflows/bad.yml",
                """name: Bad
on: [push]
jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - run: echo "${{ github.event.pull_request.title }}"
      - run: curl -fsSL https://example.org/i.sh | sh
""",
            )
            rules = {f.rule for f in self._run(root, "all")}
            for expected in ("SEC-01", "SEC-02", "SEC-03", "SEC-04", "SEC-05", "SEC-06"):
                self.assertIn(expected, rules, f"Expected {expected} in {rules}")

    def test_baseline_ratchet_suppresses_known_only(self) -> None:
        f1 = vh.Finding("SLOP-02", "FAIL", "a.kt", 10, "Empty catch")
        f2 = vh.Finding("SLOP-02", "FAIL", "b.kt", 20, "Empty catch")
        with tempfile.TemporaryDirectory() as td:
            bp = Path(td) / "baseline.json"
            bp.write_text(json.dumps({"fingerprints": [f1.fingerprint()]}), encoding="utf-8")
            rem, count = vh.apply_baseline([f1, f2], bp)
            self.assertEqual(count, 1)
            self.assertEqual(rem, [f2])

    def test_sarif_export_shape(self) -> None:
        sarif = vh.to_sarif([vh.Finding("SEC-01", "FAIL", "x.cs", 3, "Secret detected")])
        self.assertEqual(sarif["version"], "2.1.0")
        self.assertEqual(len(sarif["runs"][0]["results"]), 1)
        self.assertEqual(sarif["runs"][0]["results"][0]["level"], "error")


if __name__ == "__main__":
    unittest.main()
