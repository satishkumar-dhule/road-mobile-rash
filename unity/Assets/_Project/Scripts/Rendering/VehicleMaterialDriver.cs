using UnityEngine;

namespace SignalTrap.Rendering
{
    public sealed class VehicleMaterialDriver : MonoBehaviour
    {
        // SignalTrap/CarClearcoat
        private static readonly int BaseColorId = Shader.PropertyToID("_BaseColor");
        private static readonly int MetallicId = Shader.PropertyToID("_Metallic");
        private static readonly int SmoothnessId = Shader.PropertyToID("_Smoothness");
        private static readonly int ClearcoatStrengthId = Shader.PropertyToID("_ClearcoatStrength");
        private static readonly int ClearcoatSmoothnessId = Shader.PropertyToID("_ClearcoatSmoothness");
        private static readonly int FlakeStrengthId = Shader.PropertyToID("_FlakeStrength");
        private static readonly int GrimeAmountId = Shader.PropertyToID("_GrimeAmount");
        private static readonly int DamageAmountId = Shader.PropertyToID("_DamageAmount");
        private static readonly int BrakeIntensityId = Shader.PropertyToID("_BrakeIntensity");
        private static readonly int DrlIntensityId = Shader.PropertyToID("_DrlIntensity");
        private static readonly int BlinkerLeftIntensityId = Shader.PropertyToID("_BlinkerLeftIntensity");
        private static readonly int BlinkerRightIntensityId = Shader.PropertyToID("_BlinkerRightIntensity");
        private static readonly int UnderglowIntensityId = Shader.PropertyToID("_UnderglowIntensity");

        [SerializeField] private Renderer[] targetRenderers;
        [SerializeField] private bool autoCollectRenderers = true;
        [SerializeField] private Color baseColor = Color.white;
        [SerializeField, Range(0f, 1f)] private float metallic = 0.65f;
        [SerializeField, Range(0f, 1f)] private float smoothness = 0.78f;
        [SerializeField, Range(0f, 1f)] private float clearcoatStrength = 0.85f;
        [SerializeField, Range(0f, 1f)] private float clearcoatSmoothness = 0.92f;
        [SerializeField, Range(0f, 1f)] private float flakeStrength = 0.35f;

        private MaterialPropertyBlock _mpb;
        private float _grimeAmount;
        private float _damageAmount;
        private float _brakeIntensity;
        private float _drlIntensity;
        private float _blinkerLeftIntensity;
        private float _blinkerRightIntensity;
        private float _underglowIntensity;

        private void Awake()
        {
            _mpb = new MaterialPropertyBlock();
            if (autoCollectRenderers && (targetRenderers == null || targetRenderers.Length == 0))
            {
                targetRenderers = GetComponentsInChildren<Renderer>(true);
            }

            PushPropertyBlock();
        }

        public void SetTargetRenderers(Renderer[] renderers)
        {
            targetRenderers = renderers;
            PushPropertyBlock();
        }

        public void SetClearcoatStrength(float strength)
        {
            clearcoatStrength = Mathf.Clamp01(strength);
            PushPropertyBlock();
        }

        public void ApplyPaint(
            Color color,
            float metallicValue,
            float smoothnessValue,
            float flakeStrengthValue,
            float clearcoatSmoothnessValue)
        {
            baseColor = color;
            metallic = Mathf.Clamp01(metallicValue);
            smoothness = Mathf.Clamp01(smoothnessValue);
            flakeStrength = Mathf.Clamp01(flakeStrengthValue);
            clearcoatSmoothness = Mathf.Clamp01(clearcoatSmoothnessValue);
            PushPropertyBlock();
        }

        public void UpdateDynamicState(
            float brakeHeat,
            float drl,
            float blinkLeft,
            float blinkRight,
            float underglow,
            float grime,
            float damage)
        {
            _brakeIntensity = Mathf.Max(0f, brakeHeat);
            _drlIntensity = Mathf.Max(0f, drl);
            _blinkerLeftIntensity = Mathf.Max(0f, blinkLeft);
            _blinkerRightIntensity = Mathf.Max(0f, blinkRight);
            _underglowIntensity = Mathf.Max(0f, underglow);
            _grimeAmount = Mathf.Clamp01(grime);
            _damageAmount = Mathf.Clamp01(damage);
            PushPropertyBlock();
        }

        private void PushPropertyBlock()
        {
            if (targetRenderers == null || targetRenderers.Length == 0)
            {
                return;
            }

            if (_mpb == null)
            {
                _mpb = new MaterialPropertyBlock();
            }

            _mpb.Clear();
            _mpb.SetColor(BaseColorId, baseColor);
            _mpb.SetFloat(MetallicId, metallic);
            _mpb.SetFloat(SmoothnessId, smoothness);
            _mpb.SetFloat(ClearcoatStrengthId, clearcoatStrength);
            _mpb.SetFloat(ClearcoatSmoothnessId, clearcoatSmoothness);
            _mpb.SetFloat(FlakeStrengthId, flakeStrength);
            _mpb.SetFloat(GrimeAmountId, _grimeAmount);
            _mpb.SetFloat(DamageAmountId, _damageAmount);
            _mpb.SetFloat(BrakeIntensityId, _brakeIntensity);
            _mpb.SetFloat(DrlIntensityId, _drlIntensity);
            _mpb.SetFloat(BlinkerLeftIntensityId, _blinkerLeftIntensity);
            _mpb.SetFloat(BlinkerRightIntensityId, _blinkerRightIntensity);
            _mpb.SetFloat(UnderglowIntensityId, _underglowIntensity);

            for (int i = 0; i < targetRenderers.Length; i++)
            {
                Renderer r = targetRenderers[i];
                if (r != null)
                {
                    r.SetPropertyBlock(_mpb);
                }
            }
        }
    }
}
