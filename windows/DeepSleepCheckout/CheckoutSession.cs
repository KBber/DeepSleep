namespace DeepSleepCheckout;

public enum CheckoutPhase
{
    Catalog,
    Sheet,
    Confirming,
    Confirmed,
    Receipt
}

/// <summary>
/// WinUI-free checkout state machine so Windows scenarios can be rehearsed
/// without a Windows App SDK runtime.
/// </summary>
public sealed class CheckoutSession
{
    private readonly CheckoutStore _store;
    private readonly Func<DateTime> _utcNow;

    public CheckoutSession(CheckoutStore store, Func<DateTime>? utcNow = null)
    {
        _store = store;
        _utcNow = utcNow ?? (() => DateTime.UtcNow);
        Restore();
    }

    public CheckoutPhase Phase { get; private set; } = CheckoutPhase.Catalog;
    public bool Owned { get; private set; }
    public CheckoutReceipt? Receipt { get; private set; }
    public string? StatusMessage { get; private set; }
    public string? SheetError { get; private set; }

    public void OpenSheet()
    {
        if (Owned)
        {
            Phase = CheckoutPhase.Catalog;
            StatusMessage = "Already unlocked on this device.";
            return;
        }

        if (Phase is not CheckoutPhase.Catalog and not CheckoutPhase.Confirmed)
        {
            return;
        }

        Phase = CheckoutPhase.Sheet;
        StatusMessage = null;
        SheetError = null;
    }

    public void CancelSheet()
    {
        if (Phase == CheckoutPhase.Sheet)
        {
            Phase = CheckoutPhase.Catalog;
            StatusMessage = null;
            SheetError = null;
        }
    }

    public bool TryBeginConfirm(string? name, string? number, string? expiry, string? cvc)
    {
        if (Phase != CheckoutPhase.Sheet || Owned)
        {
            return false;
        }

        var error = DemoCardValidator.Validate(name, number, expiry, cvc, _utcNow());
        if (error is not null)
        {
            SheetError = error;
            return false;
        }

        SheetError = null;
        Phase = CheckoutPhase.Confirming;
        StatusMessage = "Confirming demo payment…";
        return true;
    }

    public void CompletePurchase()
    {
        if (Phase != CheckoutPhase.Confirming)
        {
            return;
        }

        var now = new DateTimeOffset(_utcNow()).ToUnixTimeMilliseconds();
        var receipt = new CheckoutReceipt
        {
            OrderId = $"DEMO-{now:X}",
            PaymentMethod = "Card sheet (demo)",
            PurchasedAtEpochMs = now
        };
        _store.Save(new CheckoutSnapshot { Owned = true, Receipt = receipt });
        Owned = true;
        Receipt = receipt;
        Phase = CheckoutPhase.Confirmed;
        StatusMessage = "Demo payment confirmed. No charge was made.";
    }

    public void ShowReceipt()
    {
        if (Receipt is null)
        {
            return;
        }

        Phase = CheckoutPhase.Receipt;
        StatusMessage = null;
    }

    public void DismissReceipt()
    {
        if (Phase is CheckoutPhase.Receipt or CheckoutPhase.Confirmed)
        {
            Phase = CheckoutPhase.Catalog;
            StatusMessage = Owned ? "Night Report Unlock is stored on this device." : null;
        }
    }

    public void Reset()
    {
        _store.Clear();
        Owned = false;
        Receipt = null;
        Phase = CheckoutPhase.Catalog;
        StatusMessage = null;
        SheetError = null;
    }

    private void Restore()
    {
        var snapshot = _store.Load();
        Owned = snapshot.Owned && snapshot.Receipt is not null;
        Receipt = snapshot.Receipt;
        Phase = CheckoutPhase.Catalog;
        StatusMessage = Owned ? "Night Report Unlock is stored on this device." : null;
    }
}
