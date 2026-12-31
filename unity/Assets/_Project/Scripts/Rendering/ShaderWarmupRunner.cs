using System;
using System.Collections;
using UnityEngine;
#if UNITY_6000_6_OR_NEWER
using Unity.Jobs;
using UnityEngine.Rendering;
#elif UNITY_6000_0_OR_NEWER
using Unity.Jobs;
using UnityEngine.Experimental.Rendering;
#endif

namespace SignalTrap.Rendering
{
    public sealed class ShaderWarmupRunner : MonoBehaviour
    {
#if UNITY_6000_0_OR_NEWER
        [SerializeField] private GraphicsStateCollection graphicsStateCollection;
        [SerializeField] private int statesPerFrame = 8;
#endif
        [SerializeField] private ShaderVariantCollection fallbackVariantCollection;
        [SerializeField] private bool warmupOnStart;

        private Coroutine _activeRoutine;

        public bool IsWarmed { get; private set; }
        public event Action<float> ProgressChanged;

        private void Start()
        {
            if (warmupOnStart && !IsWarmed)
            {
                BeginWarmup();
            }
        }

        private void OnDisable()
        {
            if (_activeRoutine != null)
            {
                StopCoroutine(_activeRoutine);
                _activeRoutine = null;
            }
        }

        public void BeginWarmup(Action onComplete = null)
        {
            if (IsWarmed)
            {
                ProgressChanged?.Invoke(1f);
                onComplete?.Invoke();
                return;
            }

            if (_activeRoutine != null)
            {
                StopCoroutine(_activeRoutine);
                _activeRoutine = null;
            }

            if (!isActiveAndEnabled)
            {
                RunImmediateFallback(onComplete);
                return;
            }

            _activeRoutine = StartCoroutine(WarmupCoroutine(onComplete));
        }

        private IEnumerator WarmupCoroutine(Action onComplete)
        {
#if UNITY_6000_0_OR_NEWER
            if (graphicsStateCollection != null && graphicsStateCollection.totalGraphicsStateCount > 0)
            {
                if (!graphicsStateCollection.isWarmedUp)
                {
                    int batch = Mathf.Max(1, statesPerFrame);
                    int total = graphicsStateCollection.totalGraphicsStateCount;

                    while (!graphicsStateCollection.isWarmedUp &&
                           graphicsStateCollection.completedWarmupCount < total)
                    {
                        int prevCompleted = graphicsStateCollection.completedWarmupCount;
                        JobHandle handle = graphicsStateCollection.WarmUpProgressively(batch);
                        while (!handle.IsCompleted)
                        {
                            yield return null;
                        }

                        handle.Complete();
                        int currentCompleted = graphicsStateCollection.completedWarmupCount;
                        float progress = Mathf.Clamp01((float)currentCompleted / total);
                        ProgressChanged?.Invoke(progress);

                        if (currentCompleted <= prevCompleted && !graphicsStateCollection.isWarmedUp)
                        {
                            break;
                        }

                        yield return null;
                    }
                }

                FinishWarmup(onComplete);
                yield break;
            }
#endif
            if (fallbackVariantCollection != null && !fallbackVariantCollection.isWarmedUp)
            {
                ProgressChanged?.Invoke(0.25f);
                yield return null;
                fallbackVariantCollection.WarmUp();
            }

            FinishWarmup(onComplete);
        }

        private void RunImmediateFallback(Action onComplete)
        {
#if UNITY_6000_0_OR_NEWER
            if (graphicsStateCollection != null &&
                graphicsStateCollection.totalGraphicsStateCount > 0 &&
                !graphicsStateCollection.isWarmedUp)
            {
                JobHandle handle = graphicsStateCollection.WarmUp();
                handle.Complete();
                FinishWarmup(onComplete);
                return;
            }
#endif
            if (fallbackVariantCollection != null && !fallbackVariantCollection.isWarmedUp)
            {
                fallbackVariantCollection.WarmUp();
            }

            FinishWarmup(onComplete);
        }

        private void FinishWarmup(Action onComplete)
        {
            _activeRoutine = null;
            IsWarmed = true;
            ProgressChanged?.Invoke(1f);
            onComplete?.Invoke();
        }
    }
}
