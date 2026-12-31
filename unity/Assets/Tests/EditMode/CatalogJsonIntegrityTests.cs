using System;
using System.Collections.Generic;
using System.Globalization;
using System.IO;
using System.Text;
using System.Text.RegularExpressions;
using NUnit.Framework;

namespace SignalTrap.Tests.EditMode
{
    [TestFixture]
    public sealed class CatalogJsonIntegrityTests
    {
        private static readonly string[] RequiredFiles =
        {
            "vehicles.json",
            "tracks.json",
            "biomes_hero.json",
            "operators.json",
            "monetization.json",
            "audio_banks.json"
        };

        private static readonly string[] BannedTrademarks =
        {
            "CIVIC",
            "M3",
            "STINGRAY",
            "HELLCAT",
            "RAPTOR",
            "G-WAGON",
            "RX-7",
            "GT3",
            "PLAID",
            "HURACAN",
            "APEX RASH",
            "ROAD SLAM"
        };

        private static readonly Regex RgbHexRegex = new Regex("^#[0-9A-Fa-f]{6}$", RegexOptions.Compiled);
        private static readonly Regex ArgbHexRegex = new Regex("^#[0-9A-Fa-f]{8}$", RegexOptions.Compiled);

        private string _dataDir;

        [OneTimeSetUp]
        public void LocateDataDirectory()
        {
            _dataDir = FindDataDirectory();
            Assert.IsNotNull(
                _dataDir,
                "Could not locate Assets/_Project/Data directory from TestDirectory or CurrentDirectory.");
        }

        private static string FindDataDirectory()
        {
            string[] roots =
            {
                TestContext.CurrentContext != null ? TestContext.CurrentContext.TestDirectory : null,
                Environment.CurrentDirectory
            };

            string[] relativeCandidates =
            {
                Path.Combine("Assets", "_Project", "Data"),
                Path.Combine("unity", "Assets", "_Project", "Data"),
                Path.Combine("_Project", "Data"),
                "Data"
            };

            for (int r = 0; r < roots.Length; r++)
            {
                if (string.IsNullOrEmpty(roots[r])) continue;
                DirectoryInfo dir = new DirectoryInfo(roots[r]);
                while (dir != null)
                {
                    for (int c = 0; c < relativeCandidates.Length; c++)
                    {
                        string candidate = Path.Combine(dir.FullName, relativeCandidates[c]);
                        if (Directory.Exists(candidate) && File.Exists(Path.Combine(candidate, "vehicles.json")))
                        {
                            return candidate;
                        }
                    }
                    dir = dir.Parent;
                }
            }

            return null;
        }

        private Dictionary<string, object> LoadObject(string fileName)
        {
            string path = Path.Combine(_dataDir, fileName);
            Assert.IsTrue(File.Exists(path), $"Missing catalog JSON file: {path}");
            string json = File.ReadAllText(path, Encoding.UTF8);
            object parsed = MiniJson.Parse(json);
            Assert.IsInstanceOf<Dictionary<string, object>>(parsed, $"{fileName} root must be a JSON object");
            return (Dictionary<string, object>)parsed;
        }

        private static List<object> GetArray(Dictionary<string, object> obj, string key)
        {
            Assert.IsTrue(obj.ContainsKey(key), $"Missing array property '{key}'");
            Assert.IsInstanceOf<List<object>>(obj[key], $"Property '{key}' must be an array");
            return (List<object>)obj[key];
        }

        private static Dictionary<string, object> AsObject(object value, string context)
        {
            Assert.IsInstanceOf<Dictionary<string, object>>(value, $"{context} must be an object");
            return (Dictionary<string, object>)value;
        }

        private static string GetString(Dictionary<string, object> obj, string key)
        {
            Assert.IsTrue(obj.ContainsKey(key), $"Missing string property '{key}'");
            Assert.IsInstanceOf<string>(obj[key], $"Property '{key}' must be a string");
            return (string)obj[key];
        }

        private static double GetNumber(Dictionary<string, object> obj, string key)
        {
            Assert.IsTrue(obj.ContainsKey(key), $"Missing numeric property '{key}'");
            Assert.IsInstanceOf<double>(obj[key], $"Property '{key}' must be a number");
            return (double)obj[key];
        }

        private static void AssertValidHexColorsRecursive(object node, bool allowEightDigitArgb, string path)
        {
            if (node is Dictionary<string, object> dict)
            {
                foreach (KeyValuePair<string, object> kv in dict)
                {
                    string childPath = path + "." + kv.Key;
                    if (kv.Key.EndsWith("Hex", StringComparison.OrdinalIgnoreCase))
                    {
                        Assert.IsInstanceOf<string>(kv.Value, $"{childPath} must be a hex string");
                        string value = (string)kv.Value;
                        bool valid = RgbHexRegex.IsMatch(value)
                            || (allowEightDigitArgb && ArgbHexRegex.IsMatch(value));
                        Assert.IsTrue(valid, $"Invalid hex color '{value}' at {childPath}");
                    }
                    else
                    {
                        AssertValidHexColorsRecursive(kv.Value, allowEightDigitArgb, childPath);
                    }
                }
            }
            else if (node is List<object> list)
            {
                for (int i = 0; i < list.Count; i++)
                {
                    AssertValidHexColorsRecursive(list[i], allowEightDigitArgb, $"{path}[{i}]");
                }
            }
        }

        [Test]
        public void AllSixCatalogFiles_ExistParseAndContainZeroBannedTrademarks()
        {
            for (int i = 0; i < RequiredFiles.Length; i++)
            {
                string fileName = RequiredFiles[i];
                string fullPath = Path.Combine(_dataDir, fileName);
                Assert.IsTrue(File.Exists(fullPath), $"Missing {fileName} in {_dataDir}");

                string raw = File.ReadAllText(fullPath, Encoding.UTF8);
                Assert.IsNotNull(MiniJson.Parse(raw), $"{fileName} failed JSON parse");

                for (int b = 0; b < BannedTrademarks.Length; b++)
                {
                    string banned = BannedTrademarks[b];
                    bool found = raw.IndexOf(banned, StringComparison.OrdinalIgnoreCase) >= 0;
                    Assert.IsFalse(found, $"Found banned trademark string '{banned}' in {fileName}");
                }
            }
        }

        [Test]
        public void VehiclesCatalog_Has18UniqueValidVehiclesAndHexColors()
        {
            Dictionary<string, object> root = LoadObject("vehicles.json");
            List<object> items = GetArray(root, "items");
            Assert.AreEqual(18, items.Count);

            HashSet<int> ids = new HashSet<int>();
            for (int i = 0; i < items.Count; i++)
            {
                Dictionary<string, object> v = AsObject(items[i], $"vehicles[{i}]");
                int id = (int)GetNumber(v, "id");
                Assert.IsTrue(ids.Add(id), $"Duplicate vehicle id: {id}");
                Assert.IsNotEmpty(GetString(v, "name"));
                Assert.IsNotEmpty(GetString(v, "subtitle"));
                Assert.IsNotEmpty(GetString(v, "vehicleClass"));
                Assert.IsNotEmpty(GetString(v, "engineConfig"));
                Assert.Greater(GetNumber(v, "baseTopSpeed"), 0.0);
                Assert.Greater(GetNumber(v, "massKg"), 0.0);
                Assert.Greater(GetNumber(v, "redlineRpm"), GetNumber(v, "idleRpm"));
                AssertValidHexColorsRecursive(v, allowEightDigitArgb: false, $"vehicles[{i}]");
            }
        }

        [Test]
        public void BiomesCatalog_Has5ValidBiomesWithRgbHexColors()
        {
            Dictionary<string, object> root = LoadObject("biomes_hero.json");
            List<object> items = GetArray(root, "items");
            Assert.AreEqual(5, items.Count);

            HashSet<string> ids = new HashSet<string>(StringComparer.Ordinal);
            for (int i = 0; i < items.Count; i++)
            {
                Dictionary<string, object> b = AsObject(items[i], $"biomes[{i}]");
                string id = GetString(b, "id");
                Assert.IsNotEmpty(id);
                Assert.IsTrue(ids.Add(id), $"Duplicate biome id: {id}");
                Assert.IsNotEmpty(GetString(b, "displayName"));
                AssertValidHexColorsRecursive(b, allowEightDigitArgb: false, $"biomes[{i}]");
            }
        }

        [Test]
        public void TracksCatalog_Has56ValidTracksReferencingKnownBiomes()
        {
            Dictionary<string, object> biomesRoot = LoadObject("biomes_hero.json");
            List<object> biomeItems = GetArray(biomesRoot, "items");
            HashSet<string> validBiomes = new HashSet<string>(StringComparer.Ordinal);
            for (int i = 0; i < biomeItems.Count; i++)
            {
                validBiomes.Add(GetString(AsObject(biomeItems[i], $"biomes[{i}]"), "id"));
            }

            Dictionary<string, object> tracksRoot = LoadObject("tracks.json");
            List<object> items = GetArray(tracksRoot, "items");
            Assert.AreEqual(56, items.Count);

            HashSet<int> indices = new HashSet<int>();
            for (int i = 0; i < items.Count; i++)
            {
                Dictionary<string, object> t = AsObject(items[i], $"tracks[{i}]");
                int idx = (int)GetNumber(t, "index");
                Assert.IsTrue(indices.Add(idx), $"Duplicate track index: {idx}");
                Assert.IsNotEmpty(GetString(t, "name"));
                Assert.Greater(GetNumber(t, "lengthMeters"), 0.0);
                Assert.IsTrue(validBiomes.Contains(GetString(t, "heroBiomeId")), $"Track {idx} references unknown biome");
                AssertValidHexColorsRecursive(t, allowEightDigitArgb: false, $"tracks[{i}]");
            }
        }

        [Test]
        public void OperatorsCatalog_Has5UniqueValidOperatorsWithRgbHexColors()
        {
            Dictionary<string, object> root = LoadObject("operators.json");
            List<object> items = GetArray(root, "items");
            Assert.AreEqual(5, items.Count);

            HashSet<int> ids = new HashSet<int>();
            for (int i = 0; i < items.Count; i++)
            {
                Dictionary<string, object> op = AsObject(items[i], $"operators[{i}]");
                int id = (int)GetNumber(op, "id");
                Assert.IsTrue(ids.Add(id), $"Duplicate operator id: {id}");
                Assert.IsNotEmpty(GetString(op, "callsign"));
                Assert.IsNotEmpty(GetString(op, "codename"));
                AssertValidHexColorsRecursive(op, allowEightDigitArgb: false, $"operators[{i}]");
            }
        }

        [Test]
        public void MonetizationAndAudioCatalogs_HaveExpectedCountsAndValidHexColors()
        {
            Dictionary<string, object> monetization = LoadObject("monetization.json");
            Assert.Greater(GetArray(monetization, "paints").Count, 0);
            Assert.Greater(GetArray(monetization, "underglows").Count, 0);
            Assert.Greater(GetArray(monetization, "nitroFlames").Count, 0);
            Assert.AreEqual(5, GetArray(monetization, "leagues").Count);
            Assert.AreEqual(6, GetArray(monetization, "contracts").Count);
            Assert.AreEqual(20, GetArray(monetization, "roadPassTiers").Count);
            Assert.AreEqual(7, GetArray(monetization, "dailyCalendar").Count);
            Assert.Greater(GetArray(monetization, "storeProducts").Count, 0);
            AssertValidHexColorsRecursive(monetization, allowEightDigitArgb: true, "monetization");

            Dictionary<string, object> audio = LoadObject("audio_banks.json");
            Assert.AreEqual(6, GetArray(audio, "masterBanks").Count);
            Assert.AreEqual(19, GetArray(audio, "vehicles").Count);
            Assert.AreEqual(5, GetArray(audio, "environments").Count);
            Assert.Greater(GetArray(audio, "signalTrap").Count, 0);
            Assert.Greater(GetArray(audio, "pursuit").Count, 0);
            Assert.Greater(GetArray(audio, "ui").Count, 0);
        }

        /// <summary>
        /// Minimal dependency-free RFC 8259 JSON parser for EditMode tests
        /// (works identically in Unity Test Runner and dotnet test without System.Text.Json or Newtonsoft).
        /// </summary>
        private sealed class MiniJson
        {
            private readonly string _src;
            private int _pos;

            private MiniJson(string src)
            {
                _src = src ?? throw new ArgumentNullException(nameof(src));
            }

            public static object Parse(string json)
            {
                MiniJson parser = new MiniJson(json);
                object result = parser.ParseValue();
                parser.SkipWhitespace();
                if (parser._pos != parser._src.Length)
                {
                    throw new FormatException($"Unexpected trailing character '{parser._src[parser._pos]}' at index {parser._pos}");
                }
                return result;
            }

            private object ParseValue()
            {
                SkipWhitespace();
                if (_pos >= _src.Length) throw new FormatException("Unexpected end of JSON input");

                char ch = _src[_pos];
                switch (ch)
                {
                    case '{': return ParseObject();
                    case '[': return ParseArray();
                    case '"': return ParseString();
                    case 't': return ParseLiteral("true", true);
                    case 'f': return ParseLiteral("false", false);
                    case 'n': return ParseLiteral("null", null);
                    default:
                        if (ch == '-' || (ch >= '0' && ch <= '9'))
                        {
                            return ParseNumber();
                        }
                        throw new FormatException($"Unexpected token '{ch}' at index {_pos}");
                }
            }

            private Dictionary<string, object> ParseObject()
            {
                Dictionary<string, object> dict = new Dictionary<string, object>(StringComparer.Ordinal);
                _pos++; // '{'
                SkipWhitespace();
                if (Peek('}'))
                {
                    _pos++;
                    return dict;
                }

                while (true)
                {
                    SkipWhitespace();
                    if (!Peek('"')) throw new FormatException($"Expected string key at index {_pos}");
                    string key = ParseString();
                    SkipWhitespace();
                    Expect(':');
                    object val = ParseValue();
                    dict[key] = val;
                    SkipWhitespace();
                    if (Peek(','))
                    {
                        _pos++;
                        continue;
                    }
                    Expect('}');
                    return dict;
                }
            }

            private List<object> ParseArray()
            {
                List<object> list = new List<object>();
                _pos++; // '['
                SkipWhitespace();
                if (Peek(']'))
                {
                    _pos++;
                    return list;
                }

                while (true)
                {
                    list.Add(ParseValue());
                    SkipWhitespace();
                    if (Peek(','))
                    {
                        _pos++;
                        continue;
                    }
                    Expect(']');
                    return list;
                }
            }

            private string ParseString()
            {
                Expect('"');
                StringBuilder sb = new StringBuilder();
                while (_pos < _src.Length)
                {
                    char c = _src[_pos++];
                    if (c == '"') return sb.ToString();
                    if (c != '\\')
                    {
                        sb.Append(c);
                        continue;
                    }

                    if (_pos >= _src.Length) throw new FormatException("Unterminated escape sequence");
                    char esc = _src[_pos++];
                    switch (esc)
                    {
                        case '"': sb.Append('"'); break;
                        case '\\': sb.Append('\\'); break;
                        case '/': sb.Append('/'); break;
                        case 'b': sb.Append('\b'); break;
                        case 'f': sb.Append('\f'); break;
                        case 'n': sb.Append('\n'); break;
                        case 'r': sb.Append('\r'); break;
                        case 't': sb.Append('\t'); break;
                        case 'u':
                            if (_pos + 4 > _src.Length) throw new FormatException("Invalid unicode escape");
                            string hex = _src.Substring(_pos, 4);
                            _pos += 4;
                            sb.Append((char)int.Parse(hex, NumberStyles.HexNumber, CultureInfo.InvariantCulture));
                            break;
                        default:
                            throw new FormatException($"Invalid escape character '\\{esc}' at index {_pos - 1}");
                    }
                }
                throw new FormatException("Unterminated JSON string");
            }

            private double ParseNumber()
            {
                int start = _pos;
                if (Peek('-')) _pos++;
                while (_pos < _src.Length && char.IsDigit(_src[_pos])) _pos++;
                if (Peek('.'))
                {
                    _pos++;
                    while (_pos < _src.Length && char.IsDigit(_src[_pos])) _pos++;
                }
                if (Peek('e') || Peek('E'))
                {
                    _pos++;
                    if (Peek('+') || Peek('-')) _pos++;
                    while (_pos < _src.Length && char.IsDigit(_src[_pos])) _pos++;
                }

                string token = _src.Substring(start, _pos - start);
                return double.Parse(token, NumberStyles.Float, CultureInfo.InvariantCulture);
            }

            private object ParseLiteral(string literal, object value)
            {
                if (_pos + literal.Length > _src.Length
                    || string.Compare(_src, _pos, literal, 0, literal.Length, StringComparison.Ordinal) != 0)
                {
                    throw new FormatException($"Expected '{literal}' at index {_pos}");
                }
                _pos += literal.Length;
                return value;
            }

            private void SkipWhitespace()
            {
                while (_pos < _src.Length)
                {
                    char c = _src[_pos];
                    if (c == ' ' || c == '\t' || c == '\r' || c == '\n')
                    {
                        _pos++;
                    }
                    else
                    {
                        break;
                    }
                }
            }

            private bool Peek(char expected) => _pos < _src.Length && _src[_pos] == expected;

            private void Expect(char expected)
            {
                if (_pos >= _src.Length || _src[_pos] != expected)
                {
                    throw new FormatException($"Expected '{expected}' at index {_pos}");
                }
                _pos++;
            }
        }
    }
}
