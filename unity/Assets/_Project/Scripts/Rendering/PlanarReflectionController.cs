using SignalTrap.Core;
using UnityEngine;

namespace SignalTrap.Rendering
{
    public sealed class PlanarReflectionController : MonoBehaviour
    {
        private static readonly int PlanarReflectionTexId = Shader.PropertyToID("_PlanarReflectionTex");
        private static readonly int PlanarReflectionEnabledId = Shader.PropertyToID("_PlanarReflEnabled");

        private const int MinTextureSize = 64;
        private const int MaxTextureSize = 2048;

        [SerializeField] private Camera targetCamera;
        [SerializeField] private Camera reflectionCamera;
        [SerializeField] private GraphicsTierManager tierManager;
        [SerializeField] private float planeHeight;
        [SerializeField] private float clipPlaneOffset = 0.07f;
        [SerializeField] private LayerMask reflectionLayerMask = ~0;
        [SerializeField] private bool renderInLateUpdate = true;
        [SerializeField] private bool autoCreateReflectionCamera = true;

        private RenderTexture _reflectionRT;
        private bool _ownsReflectionCamera;
        private bool _isEnabled;
        private bool _isRendering;
        private float _currentScale = 0.25f;
        private GraphicsTierManager _boundTierManager;

        public RenderTexture ReflectionTexture => _reflectionRT;
        public bool IsReflectionEnabled => _isEnabled;
        public float ReflectionScale => _currentScale;

        private void OnEnable()
        {
            if (targetCamera == null)
            {
                targetCamera = Camera.main;
            }
            GraphicsTierManager manager = tierManager != null ? tierManager : GraphicsTierManager.Instance;
            BindTierManager(manager);
            PublishDisabledStateIfNeeded();
        }

        private void OnDisable()
        {
            UnbindTierManager();
            ReleaseResources();
            Shader.SetGlobalFloat(PlanarReflectionEnabledId, 0f);
            Shader.SetGlobalTexture(PlanarReflectionTexId, Texture2D.blackTexture);
        }

        private void OnDestroy()
        {
            UnbindTierManager();
            ReleaseResources();
            DestroyOwnedReflectionCamera();
        }

        private void LateUpdate()
        {
            if (!renderInLateUpdate || !_isEnabled)
            {
                return;
            }

            Camera source = targetCamera;
            if (source == null || !source.enabled || !source.gameObject.activeInHierarchy)
            {
                return;
            }

            RenderReflection(source);
        }

        public void SetTargetCamera(Camera cam)
        {
            targetCamera = cam;
        }

        public void BindTierManager(GraphicsTierManager manager)
        {
            if (_boundTierManager == manager)
            {
                if (_boundTierManager != null && _boundTierManager.ActiveDef != null)
                {
                    ApplyTierSettings(_boundTierManager.ActiveDef);
                }

                return;
            }

            UnbindTierManager();
            _boundTierManager = manager;
            if (_boundTierManager != null)
            {
                _boundTierManager.TierChanged += OnTierChanged;
                if (_boundTierManager.ActiveDef != null)
                {
                    ApplyTierSettings(_boundTierManager.ActiveDef);
                }
            }
        }

        public void ApplyTierSettings(QualityTierDef def)
        {
            if (def == null)
            {
                return;
            }

            _currentScale = Mathf.Clamp01(def.reflectionScale);
            _isEnabled = def.enablePlanarReflection && _currentScale > 0.01f;

            if (!_isEnabled)
            {
                ReleaseResources();
                Shader.SetGlobalFloat(PlanarReflectionEnabledId, 0f);
                Shader.SetGlobalTexture(PlanarReflectionTexId, Texture2D.blackTexture);
                return;
            }

            Shader.SetGlobalFloat(PlanarReflectionEnabledId, 1f);
        }

        public void RenderReflection(Camera sourceCam)
        {
            if (!_isEnabled || _isRendering || sourceCam == null)
            {
                return;
            }

            int width = Mathf.Clamp(Mathf.RoundToInt(sourceCam.pixelWidth * _currentScale), MinTextureSize, MaxTextureSize);
            int height = Mathf.Clamp(Mathf.RoundToInt(sourceCam.pixelHeight * _currentScale), MinTextureSize, MaxTextureSize);
            EnsureRenderTexture(width, height);
            if (_reflectionRT == null)
            {
                return;
            }

            Camera reflCam = EnsureReflectionCamera(sourceCam);
            if (reflCam == null)
            {
                return;
            }

            _isRendering = true;
            bool previousInvertCulling = GL.invertCulling;
            try
            {
                SyncCameraProperties(sourceCam, reflCam);

                Vector4 reflectionPlane = new Vector4(0f, 1f, 0f, -planeHeight);
                Matrix4x4 reflectionMatrix = CalculateReflectionMatrix(reflectionPlane);

                Vector3 srcPos = sourceCam.transform.position;
                Vector3 reflPos = reflectionMatrix.MultiplyPoint(srcPos);
                Vector3 reflForward = reflectionMatrix.MultiplyVector(sourceCam.transform.forward);
                Vector3 reflUp = reflectionMatrix.MultiplyVector(sourceCam.transform.up);

                reflCam.transform.SetPositionAndRotation(reflPos, Quaternion.LookRotation(reflForward, reflUp));
                reflCam.worldToCameraMatrix = sourceCam.worldToCameraMatrix * reflectionMatrix;

                Vector3 planePos = new Vector3(0f, planeHeight, 0f);
                Vector4 clipPlane = CameraSpacePlane(reflCam, planePos, Vector3.up, 1.0f, clipPlaneOffset);
                reflCam.projectionMatrix = sourceCam.CalculateObliqueMatrix(clipPlane);

                reflCam.cullingMask = reflectionLayerMask.value;
                reflCam.targetTexture = _reflectionRT;

                GL.invertCulling = true;
                reflCam.Render();

                Shader.SetGlobalTexture(PlanarReflectionTexId, _reflectionRT);
                Shader.SetGlobalFloat(PlanarReflectionEnabledId, 1f);
            }
            finally
            {
                GL.invertCulling = previousInvertCulling;
                _isRendering = false;
            }
        }

        private void OnTierChanged(QualityTier tier)
        {
            if (_boundTierManager != null && _boundTierManager.ActiveDef != null)
            {
                ApplyTierSettings(_boundTierManager.ActiveDef);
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

        private void PublishDisabledStateIfNeeded()
        {
            if (!_isEnabled)
            {
                Shader.SetGlobalFloat(PlanarReflectionEnabledId, 0f);
                Shader.SetGlobalTexture(PlanarReflectionTexId, Texture2D.blackTexture);
            }
        }

        private void EnsureRenderTexture(int width, int height)
        {
            if (_reflectionRT != null && _reflectionRT.width == width && _reflectionRT.height == height)
            {
                return;
            }

            ReleaseResources();

            RenderTextureFormat format = SystemInfo.SupportsRenderTextureFormat(RenderTextureFormat.DefaultHDR)
                ? RenderTextureFormat.DefaultHDR
                : RenderTextureFormat.ARGB32;

            _reflectionRT = new RenderTexture(width, height, 16, format)
            {
                name = "SignalTrap_PlanarReflection",
                useMipMap = false,
                autoGenerateMips = false,
                filterMode = FilterMode.Bilinear,
                wrapMode = TextureWrapMode.Clamp,
                hideFlags = HideFlags.DontSave
            };
            _reflectionRT.Create();
        }

        private Camera EnsureReflectionCamera(Camera sourceCam)
        {
            if (reflectionCamera == null)
            {
                if (!autoCreateReflectionCamera)
                {
                    return null;
                }

                GameObject go = new GameObject("SignalTrap_PlanarReflectionCam")
                {
                    hideFlags = HideFlags.HideAndDontSave
                };
                go.transform.SetParent(transform, false);
                reflectionCamera = go.AddComponent<Camera>();
                _ownsReflectionCamera = true;
            }

            reflectionCamera.enabled = false;
            reflectionCamera.allowMSAA = false;
            reflectionCamera.useOcclusionCulling = false;
            reflectionCamera.depth = sourceCam.depth - 1f;
            return reflectionCamera;
        }

        private static void SyncCameraProperties(Camera src, Camera dst)
        {
            dst.clearFlags = src.clearFlags;
            dst.backgroundColor = src.backgroundColor;
            dst.farClipPlane = src.farClipPlane;
            dst.nearClipPlane = src.nearClipPlane;
            dst.orthographic = src.orthographic;
            dst.orthographicSize = src.orthographicSize;
            dst.fieldOfView = src.fieldOfView;
            dst.aspect = src.aspect;
            dst.allowHDR = src.allowHDR;
        }

        private void ReleaseResources()
        {
            if (reflectionCamera != null && reflectionCamera.targetTexture == _reflectionRT)
            {
                reflectionCamera.targetTexture = null;
            }

            if (_reflectionRT != null)
            {
                _reflectionRT.Release();
                if (Application.isPlaying)
                {
                    Destroy(_reflectionRT);
                }
                else
                {
                    DestroyImmediate(_reflectionRT);
                }

                _reflectionRT = null;
            }
        }

        private void DestroyOwnedReflectionCamera()
        {
            if (_ownsReflectionCamera && reflectionCamera != null)
            {
                if (Application.isPlaying)
                {
                    Destroy(reflectionCamera.gameObject);
                }
                else
                {
                    DestroyImmediate(reflectionCamera.gameObject);
                }

                reflectionCamera = null;
                _ownsReflectionCamera = false;
            }
        }

        private static Vector4 CameraSpacePlane(Camera cam, Vector3 pos, Vector3 normal, float sideSign, float offset)
        {
            Vector3 offsetPos = pos + normal * offset;
            Matrix4x4 m = cam.worldToCameraMatrix;
            Vector3 cPos = m.MultiplyPoint(offsetPos);
            Vector3 cNormal = m.MultiplyVector(normal).normalized * sideSign;
            return new Vector4(cNormal.x, cNormal.y, cNormal.z, -Vector3.Dot(cPos, cNormal));
        }

        private static Matrix4x4 CalculateReflectionMatrix(Vector4 plane)
        {
            Matrix4x4 m = Matrix4x4.identity;

            m.m00 = 1f - 2f * plane.x * plane.x;
            m.m01 = -2f * plane.x * plane.y;
            m.m02 = -2f * plane.x * plane.z;
            m.m03 = -2f * plane.w * plane.x;

            m.m10 = -2f * plane.y * plane.x;
            m.m11 = 1f - 2f * plane.y * plane.y;
            m.m12 = -2f * plane.y * plane.z;
            m.m13 = -2f * plane.w * plane.y;

            m.m20 = -2f * plane.z * plane.x;
            m.m21 = -2f * plane.z * plane.y;
            m.m22 = 1f - 2f * plane.z * plane.z;
            m.m23 = -2f * plane.w * plane.z;

            m.m30 = 0f;
            m.m31 = 0f;
            m.m32 = 0f;
            m.m33 = 1f;

            return m;
        }
    }
}
