using SignalTrap.Core;
using UnityEngine;

namespace SignalTrap.Rendering
{
    public sealed class MirrorRenderTargetController : MonoBehaviour
    {
        public const int MirrorWidth = 256;
        public const int MirrorHeight = 128;

        public Camera rearCamera;
        public Camera leftCamera;
        public Camera rightCamera;

        [SerializeField] private GraphicsTierManager tierManager;
        [SerializeField] private bool mirrorsActive = true;

        private RenderTexture _rearRT;
        private RenderTexture _leftRT;
        private RenderTexture _rightRT;
        private GraphicsTierManager _boundTierManager;
        private int _roundRobinIndex;

        public RenderTexture RearTexture => _rearRT;
        public RenderTexture LeftTexture => _leftRT;
        public RenderTexture RightTexture => _rightRT;
        public bool MirrorsActive => mirrorsActive;

        private void OnEnable()
        {
            GraphicsTierManager manager = tierManager != null ? tierManager : GraphicsTierManager.Instance;
            BindTierManager(manager);

            if (mirrorsActive)
            {
                EnsureRenderTargets();
                BindCameraTargets();
            }

            DisableAutoCameraRendering();
        }

        private void OnDisable()
        {
            UnbindTierManager();
            ReleaseAllRenderTargets();
        }

        private void OnDestroy()
        {
            UnbindTierManager();
            ReleaseAllRenderTargets();
        }

        private void LateUpdate()
        {
            if (!mirrorsActive)
            {
                return;
            }

            // Mobile TBDR budget: render at most 1 mirror camera per frame round-robin.
            for (int attempt = 0; attempt < 3; attempt++)
            {
                int slot = _roundRobinIndex;
                _roundRobinIndex = (_roundRobinIndex + 1) % 3;

                Camera cam = GetCameraForSlot(slot);
                RenderTexture rt = GetTextureForSlot(slot);
                if (cam == null || rt == null || !cam.gameObject.activeInHierarchy)
                {
                    continue;
                }

                cam.enabled = false;
                cam.allowMSAA = false;
                cam.targetTexture = rt;
                cam.Render();
                break;
            }
        }

        public void BindTierManager(GraphicsTierManager manager)
        {
            if (_boundTierManager == manager)
            {
                return;
            }

            UnbindTierManager();
            _boundTierManager = manager;
            if (_boundTierManager != null)
            {
                _boundTierManager.TierChanged += OnTierChanged;
                if (_boundTierManager.ActiveDef != null)
                {
                    SetMirrorsActive(_boundTierManager.ActiveDef.enableMirrors);
                }
            }
        }

        public void SetMirrorCameras(Camera rear, Camera left, Camera right)
        {
            DetachCameraTargets();
            rearCamera = rear;
            leftCamera = left;
            rightCamera = right;
            DisableAutoCameraRendering();

            if (mirrorsActive && isActiveAndEnabled)
            {
                EnsureRenderTargets();
                BindCameraTargets();
            }
        }

        public void SetMirrorsActive(bool active)
        {
            mirrorsActive = active;
            if (mirrorsActive && isActiveAndEnabled)
            {
                EnsureRenderTargets();
                BindCameraTargets();
                DisableAutoCameraRendering();
            }
            else
            {
                ReleaseAllRenderTargets();
            }
        }

        private void OnTierChanged(QualityTier tier)
        {
            if (_boundTierManager != null && _boundTierManager.ActiveDef != null)
            {
                SetMirrorsActive(_boundTierManager.ActiveDef.enableMirrors);
            }
        }

        private void UnbindTierManager()
        {
            if (_boundTierManager != null)
            {
                _boundTierManager.TierChanged -= OnTierChanged;
                _boundTierManager = null;
            }
        }

        private Camera GetCameraForSlot(int slot)
        {
            switch (slot)
            {
                case 0:
                    return rearCamera;
                case 1:
                    return leftCamera;
                default:
                    return rightCamera;
            }
        }

        private RenderTexture GetTextureForSlot(int slot)
        {
            switch (slot)
            {
                case 0:
                    return _rearRT;
                case 1:
                    return _leftRT;
                default:
                    return _rightRT;
            }
        }

        private void EnsureRenderTargets()
        {
            RenderTextureFormat format = SystemInfo.SupportsRenderTextureFormat(RenderTextureFormat.DefaultHDR)
                ? RenderTextureFormat.DefaultHDR
                : RenderTextureFormat.ARGB32;

            if (_rearRT == null)
            {
                _rearRT = CreateMirrorRT("SignalTrap_MirrorRear", format);
            }

            if (_leftRT == null)
            {
                _leftRT = CreateMirrorRT("SignalTrap_MirrorLeft", format);
            }

            if (_rightRT == null)
            {
                _rightRT = CreateMirrorRT("SignalTrap_MirrorRight", format);
            }
        }

        private static RenderTexture CreateMirrorRT(string rtName, RenderTextureFormat format)
        {
            RenderTexture rt = new RenderTexture(MirrorWidth, MirrorHeight, 16, format)
            {
                name = rtName,
                useMipMap = false,
                autoGenerateMips = false,
                filterMode = FilterMode.Bilinear,
                wrapMode = TextureWrapMode.Clamp,
                hideFlags = HideFlags.DontSave
            };
            rt.Create();
            return rt;
        }

        private void DisableAutoCameraRendering()
        {
            if (rearCamera != null)
            {
                rearCamera.enabled = false;
            }

            if (leftCamera != null)
            {
                leftCamera.enabled = false;
            }

            if (rightCamera != null)
            {
                rightCamera.enabled = false;
            }
        }

        private void BindCameraTargets()
        {
            if (rearCamera != null)
            {
                rearCamera.targetTexture = _rearRT;
            }

            if (leftCamera != null)
            {
                leftCamera.targetTexture = _leftRT;
            }

            if (rightCamera != null)
            {
                rightCamera.targetTexture = _rightRT;
            }
        }

        private void DetachCameraTargets()
        {
            if (rearCamera != null && rearCamera.targetTexture == _rearRT)
            {
                rearCamera.targetTexture = null;
            }

            if (leftCamera != null && leftCamera.targetTexture == _leftRT)
            {
                leftCamera.targetTexture = null;
            }

            if (rightCamera != null && rightCamera.targetTexture == _rightRT)
            {
                rightCamera.targetTexture = null;
            }
        }

        private void ReleaseAllRenderTargets()
        {
            DetachCameraTargets();
            ReleaseSingle(ref _rearRT);
            ReleaseSingle(ref _leftRT);
            ReleaseSingle(ref _rightRT);
        }

        private static void ReleaseSingle(ref RenderTexture rt)
        {
            if (rt == null)
            {
                return;
            }

            rt.Release();
            if (Application.isPlaying)
            {
                Destroy(rt);
            }
            else
            {
                DestroyImmediate(rt);
            }

            rt = null;
        }
    }
}
