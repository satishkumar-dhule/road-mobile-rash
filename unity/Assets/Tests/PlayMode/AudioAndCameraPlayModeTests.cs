using System.Collections;
using System.Collections.Generic;
using NUnit.Framework;
using SignalTrap.Audio;
using SignalTrap.Core;
using SignalTrap.Rendering;
using UnityEngine;
using UnityEngine.TestTools;

namespace SignalTrap.Tests.PlayMode
{
    [TestFixture]
    public sealed class AudioAndCameraPlayModeTests
    {
        private static readonly int HdrIntensityId = Shader.PropertyToID("_HdrIntensity");
        private static readonly int PulseRateId = Shader.PropertyToID("_PulseRate");

        private readonly List<GameObject> _createdObjects = new List<GameObject>();
        private float _savedTimeScale;

        [SetUp]
        public void SetUp()
        {
            _savedTimeScale = Time.timeScale;
            Time.timeScale = 1f;
        }

        [TearDown]
        public void TearDown()
        {
            Time.timeScale = _savedTimeScale;
            for (int i = _createdObjects.Count - 1; i >= 0; i--)
            {
                if (_createdObjects[i] != null)
                {
                    Object.Destroy(_createdObjects[i]);
                }
            }
            _createdObjects.Clear();
        }

        private GameObject Track(GameObject go)
        {
            _createdObjects.Add(go);
            return go;
        }

        private void EnsureAudioListener()
        {
            if (Object.FindAnyObjectByType<AudioListener>() == null)
            {
                Track(new GameObject("TestAudioListener")).AddComponent<AudioListener>();
            }
        }

        [Test]
        public void NullSafety_AudioAndStrobeComponents_DoNotThrowWithoutOptionalDependencies()
        {
            var audioGo = Track(new GameObject("AudioNullSafetyTest"));
            var vehicleAudio = audioGo.AddComponent<FmodVehicleAudio>();
            var ambienceBridge = audioGo.AddComponent<FmodAmbienceBridge>();

            Assert.DoesNotThrow(() =>
            {
                vehicleAudio.SetFallback(null);
                vehicleAudio.ConfigureVehicle("V8_CROSSPLANE", isElectric: false);
                vehicleAudio.UpdateTelemetry(85f, 0.65f, 0.8f, 4, false, false, true, false);
                vehicleAudio.PlayBlinkerClick(true);
                vehicleAudio.PlayShiftBang();
                vehicleAudio.PlayTurboFlutter(0.75f);
                vehicleAudio.PlayImpact(0.5f, -0.4f);
                vehicleAudio.PlayChime(true);
                vehicleAudio.PlayChime(false);
                vehicleAudio.PlayCountdown(false);
                vehicleAudio.PlayCountdown(true);
                vehicleAudio.SetMuted(true);
                vehicleAudio.SetMuted(false);

                ambienceBridge.SetFallback(null);
                ambienceBridge.ConfigureBiome("mumbai_coastal_wet_night", RashWeather.Rain);
                ambienceBridge.UpdateEnvironment(92f, 0.85f, isCockpit: true, inTunnel: true);
                ambienceBridge.UpdatePoliceSiren(true, 35f, 2);
                ambienceBridge.TriggerPassBy(45f, 0.6f, isTruck: true);
            });

            var strobeGo = Track(new GameObject("StrobeNullSafetyTest"));
            var strobe = strobeGo.AddComponent<PoliceStrobeDriver>();
            Assert.DoesNotThrow(() =>
            {
                strobe.SetTargetRenderers(null);
                strobe.SetStrobeActive(true);
                strobe.SetCalmModeOverride(true);
                strobe.ClearCalmModeOverride();
                strobe.ApplyNow();
            });
        }

        [UnityTest]
        public IEnumerator InteriorExteriorFilterAndTunnelReverb_StepAcrossFramesWithoutExceptions()
        {
            EnsureAudioListener();

            var go = Track(new GameObject("VehicleAudioStackTest"));
            var fallback = go.AddComponent<ProceduralFallbackAudio>();
            var vehicleAudio = go.AddComponent<FmodVehicleAudio>();
            var ambience = go.AddComponent<FmodAmbienceBridge>();

            vehicleAudio.SetFallback(fallback);
            ambience.SetFallback(fallback);
            vehicleAudio.ConfigureVehicle("INLINE_4", isElectric: false);
            ambience.ConfigureBiome("alpine_fog_pass", RashWeather.Rain);

            var lowPass = go.GetComponent<AudioLowPassFilter>();
            var reverb = go.GetComponent<AudioReverbFilter>();
            Assert.IsNotNull(lowPass);
            Assert.IsNotNull(reverb);

            // Interior / Cockpit + Tunnel ON for 45 frames
            for (int i = 0; i < 45; i++)
            {
                vehicleAudio.UpdateTelemetry(112f, 0.78f, 0.85f, 5, false, true, isCockpitOrDashcam: true, inTunnel: true);
                ambience.UpdateEnvironment(112f, 0.75f, isCockpit: true, inTunnel: true);
                ambience.UpdatePoliceSiren(true, 42f, 2);

                if (i == 10) vehicleAudio.PlayBlinkerClick(true);
                if (i == 20) vehicleAudio.PlayBlinkerClick(false);
                if (i == 25) vehicleAudio.PlayShiftBang();
                if (i == 30) vehicleAudio.PlayTurboFlutter(0.9f);
                if (i == 35) ambience.TriggerPassBy(64f, -0.7f, isTruck: true);
                yield return null;
            }

            Assert.Less(lowPass.cutoffFrequency, 3500f, "Cockpit/Dashcam mode should engage low-pass cabin filter.");
            Assert.Greater(reverb.room, -3000f, "Tunnel state should raise reverb room mix.");
            Assert.IsTrue(ambience.LastIsCockpit);
            Assert.IsTrue(ambience.LastInTunnel);
            Assert.AreEqual(112f, ambience.LastSpeedMph, 1e-3f);

            // Switch back to Exterior + Open Highway for 45 frames
            for (int i = 0; i < 45; i++)
            {
                vehicleAudio.UpdateTelemetry(124f, 0.82f, 0.65f, 6, false, false, isCockpitOrDashcam: false, inTunnel: false);
                ambience.UpdateEnvironment(124f, 0.10f, isCockpit: false, inTunnel: false);
                ambience.UpdatePoliceSiren(false, 200f, 0);
                yield return null;
            }

            Assert.Greater(lowPass.cutoffFrequency, 15000f, "Exterior camera should open low-pass filter back up.");
            Assert.Less(reverb.room, -7000f, "Leaving tunnel should attenuate tunnel reverb.");
            Assert.IsFalse(ambience.LastIsCockpit);
            Assert.IsFalse(ambience.LastInTunnel);

            // Electric config mute & unmute checks
            vehicleAudio.ConfigureVehicle("ELECTRIC_DUAL", isElectric: true);
            Assert.IsTrue(vehicleAudio.IsElectric);
            vehicleAudio.SetMuted(true);
            Assert.IsTrue(vehicleAudio.IsMuted);
            Assert.IsTrue(fallback.Muted);
            vehicleAudio.PlayShiftBang();
            vehicleAudio.PlayTurboFlutter(1f);
            yield return null;
        }

        [UnityTest]
        public IEnumerator PoliceStrobeDriver_CalmModeSuppressionAndLifecycleCleanup_Verified()
        {
            var tierGo = Track(new GameObject("GraphicsTierManagerTest"));
            var tierManager = tierGo.AddComponent<GraphicsTierManager>();

            var strobeGo = Track(new GameObject("PoliceStrobeTest"));
            var cubeMesh = strobeGo.AddComponent<MeshRenderer>();
            var strobe = strobeGo.AddComponent<PoliceStrobeDriver>();

            strobe.BindTierManager(tierManager);
            strobe.SetTargetRenderers(new Renderer[] { cubeMesh });
            strobe.SetPulseParams(hdrIntensity: 4.5f, pulseRate: 7.5f, phaseOffsetValue: 0.25f, idleFloorValue: 0.08f);
            strobe.SetStrobeActive(true);

            yield return null;

            var mpb = new MaterialPropertyBlock();

            // Normal mode: pulsing active
            tierManager.SetCalmMode(false);
            yield return null;
            cubeMesh.GetPropertyBlock(mpb);
            Assert.IsFalse(strobe.IsCalmModeEffective);
            Assert.Greater(mpb.GetFloat(PulseRateId), 1.0f, "Normal mode must pulse police strobe.");
            Assert.AreEqual(4.5f, mpb.GetFloat(HdrIntensityId), 1e-3f);

            // Calm mode via GraphicsTierManager: pulse suppressed to 0, intensity clamped
            tierManager.SetCalmMode(true);
            yield return null;
            cubeMesh.GetPropertyBlock(mpb);
            Assert.IsTrue(strobe.IsCalmModeEffective);
            Assert.AreEqual(0f, mpb.GetFloat(PulseRateId), 1e-4f, "Calm Mode must suppress strobe flicker rate to 0.");
            Assert.LessOrEqual(mpb.GetFloat(HdrIntensityId), 0.70f, "Calm Mode must clamp strobe HDR intensity.");

            // Override off -> active again, then override on -> suppressed
            strobe.SetCalmModeOverride(false);
            yield return null;
            cubeMesh.GetPropertyBlock(mpb);
            Assert.IsFalse(strobe.IsCalmModeEffective);
            Assert.AreEqual(7.5f, mpb.GetFloat(PulseRateId), 1e-3f);

            strobe.ClearCalmModeOverride();
            yield return null;
            Assert.IsTrue(strobe.IsCalmModeEffective);

            // Lifecycle cleanup check
            Object.Destroy(strobeGo);
            Object.Destroy(tierGo);
            yield return null;

            Assert.IsNull(GraphicsTierManager.Instance);
        }
    }
}
