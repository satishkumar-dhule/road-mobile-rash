using UnityEngine;

namespace SignalTrap.Rendering
{
    public sealed class ExhaustVfxDriver : MonoBehaviour
    {
        // SignalTrap/ExhaustHeatHaze
        private static readonly int DistortionStrengthId = Shader.PropertyToID("_DistortionStrength");
        private static readonly int NitroIntensityId = Shader.PropertyToID("_NitroIntensity");

        [SerializeField] private Renderer[] exhaustRenderers;
        [SerializeField] private float maxDistortion = 0.08f;

        private MaterialPropertyBlock _mpb;

        public float CurrentDistortionStrength { get; private set; }
        public float CurrentNitroIntensity { get; private set; }

        private void Awake()
        {
            _mpb = new MaterialPropertyBlock();
            PushPropertyBlock();
        }

        public void SetTargetRenderers(Renderer[] renderers)
        {
            exhaustRenderers = renderers;
            PushPropertyBlock();
        }

        public void SetExhaustState(float distortionStrength, float nitroIntensity)
        {
            CurrentDistortionStrength = Mathf.Max(0f, distortionStrength);
            CurrentNitroIntensity = Mathf.Max(0f, nitroIntensity);
            PushPropertyBlock();
        }

        public void SetThrottleAndNitro(float throttle01, float nitro01)
        {
            float clampedThrottle = Mathf.Clamp01(throttle01);
            float clampedNitro = Mathf.Clamp01(nitro01);
            float distortion = maxDistortion * Mathf.Clamp01(0.25f * clampedThrottle + 0.75f * clampedNitro);
            SetExhaustState(distortion, clampedNitro);
        }

        private void PushPropertyBlock()
        {
            if (exhaustRenderers == null || exhaustRenderers.Length == 0)
            {
                return;
            }

            if (_mpb == null)
            {
                _mpb = new MaterialPropertyBlock();
            }

            _mpb.Clear();
            _mpb.SetFloat(DistortionStrengthId, CurrentDistortionStrength);
            _mpb.SetFloat(NitroIntensityId, CurrentNitroIntensity);

            for (int i = 0; i < exhaustRenderers.Length; i++)
            {
                Renderer r = exhaustRenderers[i];
                if (r != null)
                {
                    r.SetPropertyBlock(_mpb);
                }
            }
        }
    }
}
