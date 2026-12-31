using System;

namespace SignalTrap.Core
{
    public interface IBillingPort
    {
        PurchaseReceipt Purchase(StoreProductDto product);
    }

    public interface IRewardedOfferPort
    {
        bool CanClaim(RewardedPlacement placement);
        bool GrantOffer(RewardedPlacement placement);
    }

    /// <summary>
    /// Local in-app fulfillment adapter preserving clean commercial boundaries
    /// without embedding network SDKs or external permissions.
    /// </summary>
    public sealed class LocalStorefrontBillingPort : IBillingPort
    {
        private int _seq = 1000;

        public PurchaseReceipt Purchase(StoreProductDto product)
        {
            if (product == null) throw new ArgumentNullException(nameof(product));
            _seq++;
            return new PurchaseReceipt(
                success: true,
                productId: product.id,
                transactionId: $"LOCAL-APEX-{_seq}",
                message: $"{product.title} ACTIVATED");
        }
    }

    public sealed class LocalRewardedOfferPort : IRewardedOfferPort
    {
        public bool CanClaim(RewardedPlacement placement) => true;

        public bool GrantOffer(RewardedPlacement placement) => true;
    }
}
