using System;
using System.Collections.Generic;
using SignalTrap.Core;

namespace SignalTrap.Services
{
    /// <summary>
    /// Coordinates garage purchases, upgrades, cosmetic unlocks, real-money storefront
    /// fulfillment, and rewarded ad claims across <see cref="ProgressionStore"/>,
    /// <see cref="IBillingPort"/>, <see cref="IRewardedOfferPort"/>, and optional telemetry.
    /// </summary>
    public sealed class EconomyService
    {
        private readonly ProgressionStore _store;
        private readonly IBillingPort _billing;
        private readonly IRewardedOfferPort _ads;
        private readonly ITelemetryPort _telemetry;
        private readonly Dictionary<int, int> _vehicleUpgradeLevels = new Dictionary<int, int>();

        /// <summary>
        /// Creates a new <see cref="EconomyService"/> instance.
        /// </summary>
        /// <param name="store">Progression store managing player balances and entitlements.</param>
        /// <param name="billing">Storefront billing port for IAP fulfillment.</param>
        /// <param name="ads">Rewarded ad offer port.</param>
        /// <param name="telemetry">Optional analytics/crash telemetry port.</param>
        public EconomyService(
            ProgressionStore store,
            IBillingPort billing,
            IRewardedOfferPort ads,
            ITelemetryPort telemetry = null)
        {
            _store = store ?? throw new ArgumentNullException(nameof(store));
            _billing = billing ?? throw new ArgumentNullException(nameof(billing));
            _ads = ads ?? throw new ArgumentNullException(nameof(ads));
            _telemetry = telemetry;
        }

        /// <summary>
        /// Returns the cached session upgrade level for <paramref name="vehicleId"/>.
        /// </summary>
        /// <param name="vehicleId">Vehicle identifier.</param>
        /// <returns>Current tracked upgrade level, or <c>0</c> if none recorded.</returns>
        public int GetVehicleUpgradeLevel(int vehicleId)
        {
            return _vehicleUpgradeLevels.TryGetValue(vehicleId, out int level) ? level : 0;
        }

        /// <summary>
        /// Attempts to purchase a vehicle using soft currency (<see cref="PlayerSaveData.cash"/>).
        /// </summary>
        /// <param name="vehicle">Vehicle catalog definition to buy.</param>
        /// <returns><c>true</c> if the purchase succeeded and ownership was granted.</returns>
        public bool TryPurchaseVehicle(VehicleDefDto vehicle)
        {
            if (vehicle == null || vehicle.id < 0)
            {
                return false;
            }

            PlayerSaveData data = _store.Data;
            if (data.OwnsVehicle(vehicle.id))
            {
                return false;
            }

            int cost = Math.Max(0, vehicle.price);
            if (data.cash < cost)
            {
                return false;
            }

            data.cash -= cost;
            data.GrantVehicle(vehicle.id);
            _store.CommitChanges();

            SafeLogEvent("vehicle_purchased", new Dictionary<string, object>
            {
                { "vehicle_id", vehicle.id },
                { "price_cash", cost }
            });
            return true;
        }

        /// <summary>
        /// Attempts to upgrade an owned vehicle by one level using <see cref="ProgressionEconomy"/> costs.
        /// Upgrade levels are tracked in-memory without modifying the <see cref="PlayerSaveData"/> schema.
        /// </summary>
        /// <param name="vehicleId">Owned vehicle identifier.</param>
        /// <param name="currentLevel">Caller-reported current upgrade level.</param>
        /// <param name="newLevel">Resulting upgrade level (unchanged on failure).</param>
        /// <returns><c>true</c> if the upgrade succeeded; otherwise <c>false</c>.</returns>
        public bool TryUpgradeVehicle(int vehicleId, int currentLevel, out int newLevel)
        {
            int effectiveLevel = Math.Max(0, currentLevel);
            if (_vehicleUpgradeLevels.TryGetValue(vehicleId, out int trackedLevel) && trackedLevel > effectiveLevel)
            {
                effectiveLevel = trackedLevel;
            }

            newLevel = effectiveLevel;
            PlayerSaveData data = _store.Data;
            if (vehicleId < 0 || !data.OwnsVehicle(vehicleId) || effectiveLevel >= ProgressionEconomy.MaxUpgradeLevel)
            {
                return false;
            }

            int cost = ProgressionEconomy.GetUpgradeCost(effectiveLevel);
            if (cost <= 0 || data.cash < cost)
            {
                return false;
            }

            data.cash -= cost;
            newLevel = effectiveLevel + 1;
            _vehicleUpgradeLevels[vehicleId] = newLevel;
            _store.CommitChanges();

            SafeLogEvent("vehicle_upgraded", new Dictionary<string, object>
            {
                { "vehicle_id", vehicleId },
                { "new_level", newLevel },
                { "cost_cash", cost }
            });
            return true;
        }

        /// <summary>
        /// Attempts to purchase a paint finish cosmetic.
        /// </summary>
        /// <param name="paint">Paint catalog definition to buy.</param>
        /// <returns><c>true</c> if ownership was granted.</returns>
        public bool TryPurchasePaint(PaintDefDto paint)
        {
            if (paint == null || string.IsNullOrEmpty(paint.id))
            {
                return false;
            }

            PlayerSaveData data = _store.Data;
            if (data.OwnsPaint(paint.id) || (paint.isVipExclusive && !data.vipActive))
            {
                return false;
            }

            if (!TrySpendCurrency(data, paint.priceCash, paint.priceTokens))
            {
                return false;
            }

            data.GrantPaint(paint.id);
            _store.CommitChanges();

            SafeLogEvent("paint_purchased", new Dictionary<string, object>
            {
                { "paint_id", paint.id },
                { "price_cash", Math.Max(0, paint.priceCash) },
                { "price_tokens", Math.Max(0, paint.priceTokens) }
            });
            return true;
        }

        /// <summary>
        /// Attempts to purchase an underglow cosmetic.
        /// </summary>
        /// <param name="underglow">Underglow catalog definition to buy.</param>
        /// <returns><c>true</c> if ownership was granted.</returns>
        public bool TryPurchaseUnderglow(UnderglowDefDto underglow)
        {
            if (underglow == null || string.IsNullOrEmpty(underglow.id))
            {
                return false;
            }

            PlayerSaveData data = _store.Data;
            if (data.OwnsUnderglow(underglow.id) || (underglow.isVipExclusive && !data.vipActive))
            {
                return false;
            }

            if (!TrySpendCurrency(data, underglow.priceCash, underglow.priceTokens))
            {
                return false;
            }

            data.GrantUnderglow(underglow.id);
            _store.CommitChanges();

            SafeLogEvent("underglow_purchased", new Dictionary<string, object>
            {
                { "underglow_id", underglow.id },
                { "price_cash", Math.Max(0, underglow.priceCash) },
                { "price_tokens", Math.Max(0, underglow.priceTokens) }
            });
            return true;
        }

        /// <summary>
        /// Attempts to purchase a nitro flame cosmetic.
        /// </summary>
        /// <param name="flame">Nitro flame catalog definition to buy.</param>
        /// <returns><c>true</c> if ownership was granted.</returns>
        public bool TryPurchaseFlame(NitroFlameDefDto flame)
        {
            if (flame == null || string.IsNullOrEmpty(flame.id))
            {
                return false;
            }

            PlayerSaveData data = _store.Data;
            if (data.OwnsFlame(flame.id))
            {
                return false;
            }

            if (!TrySpendCurrency(data, flame.priceCash, flame.priceTokens))
            {
                return false;
            }

            data.GrantFlame(flame.id);
            _store.CommitChanges();

            SafeLogEvent("flame_purchased", new Dictionary<string, object>
            {
                { "flame_id", flame.id },
                { "price_cash", Math.Max(0, flame.priceCash) },
                { "price_tokens", Math.Max(0, flame.priceTokens) }
            });
            return true;
        }

        /// <summary>
        /// Purchases a store product through <see cref="IBillingPort"/> and grants all entitlements on success.
        /// </summary>
        /// <param name="product">Storefront product definition.</param>
        /// <returns>The resulting <see cref="PurchaseReceipt"/>.</returns>
        public PurchaseReceipt PurchaseStoreProduct(StoreProductDto product)
        {
            if (product == null || string.IsNullOrEmpty(product.id))
            {
                return new PurchaseReceipt(false, string.Empty, string.Empty, "INVALID PRODUCT");
            }

            PurchaseReceipt receipt = _billing.Purchase(product);
            if (!receipt.Success)
            {
                SafeLogEvent("store_purchase_failed", new Dictionary<string, object>
                {
                    { "product_id", product.id },
                    { "sku_id", product.skuId ?? string.Empty },
                    { "message", receipt.Message }
                });
                return receipt;
            }

            PlayerSaveData data = _store.Data;
            data.tokens += Math.Max(0, product.tokensGrant);
            data.cash += Math.Max(0, product.cashGrant);
            if (product.grantsVip)
            {
                data.vipActive = true;
            }
            if (product.grantsRoadPassVip)
            {
                data.roadPassVipActive = true;
            }
            if (!string.IsNullOrEmpty(product.bonusPaintId))
            {
                data.GrantPaint(product.bonusPaintId);
            }
            if (!string.IsNullOrEmpty(product.bonusUnderglowId))
            {
                data.GrantUnderglow(product.bonusUnderglowId);
            }

            _store.CommitChanges();

            SafeLogEvent("store_purchase", new Dictionary<string, object>
            {
                { "product_id", product.id },
                { "sku_id", product.skuId ?? string.Empty },
                { "transaction_id", receipt.TransactionId },
                { "tokens_grant", Math.Max(0, product.tokensGrant) },
                { "cash_grant", Math.Max(0, product.cashGrant) }
            });
            return receipt;
        }

        /// <summary>
        /// Attempts to claim a rewarded placement bonus via <see cref="IRewardedOfferPort"/>.
        /// </summary>
        /// <param name="placement">Rewarded placement identifier.</param>
        /// <param name="cashBonus">Cash granted on claim (default 250).</param>
        /// <param name="tokenBonus">Tokens granted on claim (default 2).</param>
        /// <returns><c>true</c> if the reward was claimed and persisted.</returns>
        public bool TryClaimRewarded(RewardedPlacement placement, int cashBonus = 250, int tokenBonus = 2)
        {
            if (!_ads.CanClaim(placement) || !_ads.GrantOffer(placement))
            {
                return false;
            }

            int safeCash = Math.Max(0, cashBonus);
            int safeTokens = Math.Max(0, tokenBonus);
            PlayerSaveData data = _store.Data;
            data.cash += safeCash;
            data.tokens += safeTokens;
            _store.CommitChanges();

            SafeLogEvent("rewarded_claimed", new Dictionary<string, object>
            {
                { "placement", placement.ToString() },
                { "cash_bonus", safeCash },
                { "token_bonus", safeTokens }
            });
            return true;
        }

        private static bool TrySpendCurrency(PlayerSaveData data, int rawCashCost, int rawTokenCost)
        {
            int cashCost = Math.Max(0, rawCashCost);
            int tokenCost = Math.Max(0, rawTokenCost);
            if (data.cash < cashCost || data.tokens < tokenCost)
            {
                return false;
            }

            data.cash -= cashCost;
            data.tokens -= tokenCost;
            return true;
        }

        private void SafeLogEvent(string eventName, IReadOnlyDictionary<string, object> parameters)
        {
            if (_telemetry == null)
            {
                return;
            }

            try
            {
                _telemetry.LogEvent(eventName, parameters);
            }
            catch (Exception ex)
            {
                try
                {
                    _telemetry.RecordNonFatal(ex, $"EconomyService.{eventName}");
                }
                catch
                {
                    // Telemetry errors must never break economy state mutations.
                }
            }
        }
    }
}
