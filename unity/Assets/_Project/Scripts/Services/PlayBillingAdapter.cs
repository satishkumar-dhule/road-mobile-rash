using System;
using System.Collections.Generic;
using SignalTrap.Core;
using UnityEngine;
#if UNITY_IAP_ENABLED
using UnityEngine.Purchasing;
using UnityEngine.Purchasing.Extension;
#endif

namespace SignalTrap.Services
{
    /// <summary>
    /// Google Play Billing v7 / Unity IAP adapter implementing <see cref="IBillingPort"/>.
    /// Gated behind <c>UNITY_IAP_ENABLED</c>; cleanly delegates to
    /// <see cref="LocalStorefrontBillingPort"/> when the Unity IAP package is absent.
    /// </summary>
    public sealed class PlayBillingAdapter : IBillingPort
    {
        private readonly LocalStorefrontBillingPort _fallback = new LocalStorefrontBillingPort();
        private readonly HashSet<string> _nonConsumableIds = new HashSet<string>(StringComparer.Ordinal);
        private readonly Dictionary<string, StoreProductDto> _productsById = new Dictionary<string, StoreProductDto>(StringComparer.Ordinal);

#if UNITY_IAP_ENABLED
        private IStoreController _storeController;
        private IExtensionProvider _extensions;
        private Action<bool> _pendingReadyCallback;
        private Action<string[]> _pendingRestoreCallback;
        private StoreListenerBridge _listener;
#endif

        /// <summary>Gets whether the billing adapter has completed initialization.</summary>
        public bool IsInitialized { get; private set; }

        /// <summary>
        /// Initializes the billing catalog with the supplied storefront products.
        /// Invokes <paramref name="onReady"/> with <c>true</c> when purchasing is ready.
        /// </summary>
        /// <param name="products">Catalog products to register with the store.</param>
        /// <param name="onReady">Optional completion callback receiving initialization success.</param>
        public void Initialize(StoreProductDto[] products, Action<bool> onReady = null)
        {
            _productsById.Clear();
            if (products != null)
            {
                for (int i = 0; i < products.Length; i++)
                {
                    StoreProductDto dto = products[i];
                    if (dto == null || string.IsNullOrEmpty(dto.id)) continue;
                    _productsById[dto.id] = dto;
                }
            }

#if UNITY_IAP_ENABLED
            _pendingReadyCallback = onReady;
            try
            {
                StandardPurchasingModule module = StandardPurchasingModule.Instance();
                ConfigurationBuilder builder = ConfigurationBuilder.Instance(module);
                foreach (KeyValuePair<string, StoreProductDto> kvp in _productsById)
                {
                    StoreProductDto dto = kvp.Value;
                    string storeSku = GetStoreSku(dto);
                    ProductType productType = IsNonConsumable(dto)
                        ? ProductType.NonConsumable
                        : ProductType.Consumable;
                    builder.AddProduct(dto.id, productType, new IDs
                    {
                        { storeSku, GooglePlay.Name }
                    });
                }

                _listener = new StoreListenerBridge(this);
                UnityPurchasing.Initialize(_listener, builder);
            }
            catch (Exception ex)
            {
                Debug.LogError($"[PlayBillingAdapter] Unity IAP initialization threw: {ex.Message}");
                IsInitialized = false;
                Action<bool> cb = _pendingReadyCallback;
                _pendingReadyCallback = null;
                cb?.Invoke(false);
            }
#else
            IsInitialized = true;
            onReady?.Invoke(true);
#endif
        }

        /// <summary>
        /// Initiates a purchase for <paramref name="product"/> and returns a receipt describing the result.
        /// </summary>
        /// <param name="product">Store product definition to purchase.</param>
        /// <returns>A <see cref="PurchaseReceipt"/> indicating fulfillment status.</returns>
        public PurchaseReceipt Purchase(StoreProductDto product)
        {
            if (product == null || string.IsNullOrEmpty(product.id))
            {
                return new PurchaseReceipt(
                    success: false,
                    productId: string.Empty,
                    transactionId: string.Empty,
                    message: "INVALID PRODUCT");
            }

            if (!_productsById.ContainsKey(product.id))
            {
                _productsById[product.id] = product;
            }

#if UNITY_IAP_ENABLED
            if (!IsInitialized || _storeController == null)
            {
                return new PurchaseReceipt(
                    success: false,
                    productId: product.id,
                    transactionId: string.Empty,
                    message: "BILLING NOT READY");
            }

            Product storeProduct = _storeController.products.WithID(product.id);
            if (storeProduct == null || !storeProduct.availableToPurchase)
            {
                return new PurchaseReceipt(
                    success: false,
                    productId: product.id,
                    transactionId: string.Empty,
                    message: "PRODUCT UNAVAILABLE");
            }

            try
            {
                _storeController.InitiatePurchase(storeProduct);
                string txId = string.IsNullOrEmpty(storeProduct.transactionID)
                    ? $"PLAY-PENDING-{product.id}"
                    : storeProduct.transactionID;
                return new PurchaseReceipt(
                    success: true,
                    productId: product.id,
                    transactionId: txId,
                    message: $"{product.title} PURCHASE INITIATED");
            }
            catch (Exception ex)
            {
                Debug.LogError($"[PlayBillingAdapter] Purchase failed for '{product.id}': {ex.Message}");
                return new PurchaseReceipt(
                    success: false,
                    productId: product.id,
                    transactionId: string.Empty,
                    message: "PURCHASE FAILED");
            }
#else
            if (!IsInitialized)
            {
                IsInitialized = true;
            }

            PurchaseReceipt receipt = _fallback.Purchase(product);
            if (receipt.Success && IsNonConsumable(product))
            {
                _nonConsumableIds.Add(product.id);
            }
            return receipt;
#endif
        }

        /// <summary>
        /// Restores previously purchased non-consumable entitlements and passes their product IDs
        /// to <paramref name="onRestored"/>.
        /// </summary>
        /// <param name="onRestored">Callback receiving restored product IDs (never null).</param>
        public void RestorePurchases(Action<string[]> onRestored)
        {
#if UNITY_IAP_ENABLED
            if (!IsInitialized || _storeController == null || _extensions == null)
            {
                onRestored?.Invoke(Array.Empty<string>());
                return;
            }

            _pendingRestoreCallback = onRestored;
#if UNITY_ANDROID
            IGooglePlayStoreExtensions googleExt = _extensions.GetExtension<IGooglePlayStoreExtensions>();
            if (googleExt != null)
            {
                googleExt.RestoreTransactions(HandleRestoreComplete);
                return;
            }
#elif UNITY_IOS
            IAppleExtensions appleExt = _extensions.GetExtension<IAppleExtensions>();
            if (appleExt != null)
            {
                appleExt.RestoreTransactions(HandleRestoreComplete);
                return;
            }
#endif
            HandleRestoreComplete(true, string.Empty);
#else
            onRestored?.Invoke(CopyNonConsumableIds());
#endif
        }

        private static bool IsNonConsumable(StoreProductDto product)
        {
            return product.isOneTime || product.grantsVip || product.grantsRoadPassVip;
        }

        private string[] CopyNonConsumableIds()
        {
            if (_nonConsumableIds.Count == 0)
            {
                return Array.Empty<string>();
            }

            var result = new string[_nonConsumableIds.Count];
            _nonConsumableIds.CopyTo(result);
            return result;
        }

#if UNITY_IAP_ENABLED
        private static string GetStoreSku(StoreProductDto product)
        {
            return string.IsNullOrEmpty(product.skuId) ? product.id : product.skuId;
        }

        private void HandleRestoreComplete(bool success, string error)
        {
            if (!success && !string.IsNullOrEmpty(error))
            {
                Debug.LogWarning($"[PlayBillingAdapter] Restore transactions reported failure: {error}");
            }

            if (_storeController != null && _storeController.products != null)
            {
                Product[] all = _storeController.products.all;
                for (int i = 0; i < all.Length; i++)
                {
                    Product p = all[i];
                    if (p != null && p.hasReceipt && p.definition.type == ProductType.NonConsumable)
                    {
                        _nonConsumableIds.Add(p.definition.id);
                    }
                }
            }

            Action<string[]> cb = _pendingRestoreCallback;
            _pendingRestoreCallback = null;
            cb?.Invoke(success ? CopyNonConsumableIds() : Array.Empty<string>());
        }

        private void OnStoreInitialized(IStoreController controller, IExtensionProvider extensions)
        {
            _storeController = controller;
            _extensions = extensions;
            IsInitialized = true;

            Action<bool> cb = _pendingReadyCallback;
            _pendingReadyCallback = null;
            cb?.Invoke(true);
        }

        private void OnStoreInitializeFailed(InitializationFailureReason error, string message)
        {
            Debug.LogWarning($"[PlayBillingAdapter] Unity IAP init failed ({error}): {message}");
            IsInitialized = false;

            Action<bool> cb = _pendingReadyCallback;
            _pendingReadyCallback = null;
            cb?.Invoke(false);
        }

        private PurchaseProcessingResult OnProcessPurchase(PurchaseEventArgs args)
        {
            string productId = args?.purchasedProduct?.definition?.id;
            if (!string.IsNullOrEmpty(productId)
                && args.purchasedProduct.definition.type == ProductType.NonConsumable)
            {
                _nonConsumableIds.Add(productId);
            }
            return PurchaseProcessingResult.Complete;
        }

        private void OnStorePurchaseFailed(Product product, PurchaseFailureDescription description)
        {
            string id = product != null && product.definition != null ? product.definition.id : "unknown";
            string reason = description != null ? description.message : "unknown";
            Debug.LogWarning($"[PlayBillingAdapter] Purchase failed for '{id}': {reason}");
        }

        private sealed class StoreListenerBridge : IDetailedStoreListener
        {
            private readonly PlayBillingAdapter _owner;

            public StoreListenerBridge(PlayBillingAdapter owner)
            {
                _owner = owner;
            }

            public void OnInitialized(IStoreController controller, IExtensionProvider extensions)
            {
                _owner.OnStoreInitialized(controller, extensions);
            }

            public void OnInitializeFailed(InitializationFailureReason error)
            {
                _owner.OnStoreInitializeFailed(error, string.Empty);
            }

            public void OnInitializeFailed(InitializationFailureReason error, string message)
            {
                _owner.OnStoreInitializeFailed(error, message ?? string.Empty);
            }

            public PurchaseProcessingResult ProcessPurchase(PurchaseEventArgs purchaseEvent)
            {
                return _owner.OnProcessPurchase(purchaseEvent);
            }

            public void OnPurchaseFailed(Product product, PurchaseFailureReason failureReason)
            {
                Debug.LogWarning($"[PlayBillingAdapter] Purchase failed: {failureReason}");
            }

            public void OnPurchaseFailed(Product product, PurchaseFailureDescription failureDescription)
            {
                _owner.OnStorePurchaseFailed(product, failureDescription);
            }
        }
#endif
    }
}
