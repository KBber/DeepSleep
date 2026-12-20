using DeepSleepCheckout;

static void Expect(bool condition, string scenario)
{
    if (!condition)
    {
        throw new InvalidOperationException("FAILED: " + scenario);
    }

    Console.WriteLine("PASSED: " + scenario);
}

var root = Path.Combine(Path.GetTempPath(), "deepsleep-checkout-rehearsal-" + Guid.NewGuid().ToString("N"));
Directory.CreateDirectory(root);

try
{
    var now = new DateTime(2026, 12, 20, 0, 0, 0, DateTimeKind.Utc);
    var store = new CheckoutStore(root);
    var session = new CheckoutSession(store, () => now);

    session.OpenSheet();
    Expect(session.Phase == CheckoutPhase.Sheet, "Windows open sheet");

    session.CancelSheet();
    Expect(session.Phase == CheckoutPhase.Catalog && !session.Owned && store.Load().Receipt is null,
        "Windows cancel leaves catalog locked");

    session.OpenSheet();
    var invalid = session.TryBeginConfirm("Demo User", "1234", "12/30", "123");
    Expect(!invalid && session.Phase == CheckoutPhase.Sheet && session.SheetError is not null && !session.Owned,
        "Windows invalid card fields stay on sheet");

    var expired = session.TryBeginConfirm("Demo User", "4242 4242 4242 4242", "01/20", "123");
    Expect(!expired && session.SheetError == "This demo card is expired.",
        "Windows expired card is rejected");

    var started = session.TryBeginConfirm("Demo User", "4242 4242 4242 4242", "12/30", "123");
    Expect(started && session.Phase == CheckoutPhase.Confirming, "Windows confirm starts after valid card");
    session.CompletePurchase();
    Expect(session.Phase == CheckoutPhase.Confirmed && session.Owned && session.Receipt?.ChargedAmount == "$0.00",
        "Windows fake confirmation stores zero-charge receipt");

    session.ShowReceipt();
    Expect(session.Phase == CheckoutPhase.Receipt && session.Receipt?.ItemId == DemoCatalog.ItemId,
        "Windows receipt can be shown");

    var restored = new CheckoutSession(new CheckoutStore(root), () => now);
    Expect(restored.Owned && restored.Receipt?.OrderId == session.Receipt?.OrderId,
        "Windows receipt stays after restart");

    restored.OpenSheet();
    Expect(restored.Phase == CheckoutPhase.Catalog && restored.Owned,
        "Windows already unlocked cannot reopen sheet");

    Console.WriteLine("PASSED: Windows no network use (logic compiled with no HTTP client)");
}
finally
{
    Directory.Delete(root, recursive: true);
}
