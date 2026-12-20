using Microsoft.UI.Xaml;

namespace DeepSleepCheckout;

public sealed partial class MainWindow : Window
{
    private readonly CheckoutStore _store = new();
    private CheckoutSnapshot _snapshot;
    private bool _confirming;

    public MainWindow()
    {
        InitializeComponent();
        _snapshot = _store.Load();
        RenderCatalog();
    }

    private void RenderCatalog()
    {
        var owned = _snapshot.Owned && _snapshot.Receipt is not null;
        BuyButton.Visibility = owned ? Visibility.Collapsed : Visibility.Visible;
        ReceiptButton.Visibility = owned ? Visibility.Visible : Visibility.Collapsed;
        ResetButton.Visibility = owned ? Visibility.Visible : Visibility.Collapsed;
        StatusText.Text = owned
            ? "Night Report Unlock is stored on this device."
            : "Not unlocked yet · checkout never uses the network.";
        CatalogPane.Visibility = Visibility.Visible;
        SheetScrim.Visibility = Visibility.Collapsed;
        ConfirmingPane.Visibility = Visibility.Collapsed;
        ConfirmedPane.Visibility = Visibility.Collapsed;
        ReceiptPane.Visibility = Visibility.Collapsed;
    }

    private void BuyButton_Click(object sender, RoutedEventArgs e)
    {
        if (_snapshot.Owned)
        {
            return;
        }

        CatalogPane.Visibility = Visibility.Collapsed;
        SheetScrim.Visibility = Visibility.Visible;
    }

    private void CancelButton_Click(object sender, RoutedEventArgs e)
    {
        RenderCatalog();
    }

    private async void PayButton_Click(object sender, RoutedEventArgs e)
    {
        if (_confirming || _snapshot.Owned)
        {
            return;
        }

        _confirming = true;
        SheetScrim.Visibility = Visibility.Collapsed;
        ConfirmingPane.Visibility = Visibility.Visible;
        await Task.Delay(1200);

        var now = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds();
        var receipt = new CheckoutReceipt
        {
            OrderId = $"DEMO-{now:X}",
            PaymentMethod = "Card sheet (demo)",
            PurchasedAtEpochMs = now
        };
        _snapshot = new CheckoutSnapshot { Owned = true, Receipt = receipt };
        _store.Save(_snapshot);
        _confirming = false;

        ConfirmingPane.Visibility = Visibility.Collapsed;
        ConfirmedPane.Visibility = Visibility.Visible;
    }

    private void ReceiptButton_Click(object sender, RoutedEventArgs e)
    {
        if (_snapshot.Receipt is null)
        {
            return;
        }

        var receipt = _snapshot.Receipt;
        var when = DateTimeOffset.FromUnixTimeMilliseconds(receipt.PurchasedAtEpochMs).ToLocalTime();
        ReceiptBody.Text =
            $"Merchant: {DemoCatalog.MerchantName}\n" +
            $"Order: {receipt.OrderId}\n" +
            $"Item: {receipt.ItemName}\n" +
            $"SKU: {receipt.ItemId}\n" +
            $"Display price: {receipt.DisplayPrice}\n" +
            $"Charged: {receipt.ChargedAmount}\n" +
            $"Method: {receipt.PaymentMethod}\n" +
            $"When: {when:yyyy-MM-dd HH:mm:ss}\n" +
            $"Currency: {receipt.Currency}";

        ConfirmedPane.Visibility = Visibility.Collapsed;
        CatalogPane.Visibility = Visibility.Collapsed;
        ReceiptPane.Visibility = Visibility.Visible;
    }

    private void DoneButton_Click(object sender, RoutedEventArgs e)
    {
        RenderCatalog();
    }

    private void ResetButton_Click(object sender, RoutedEventArgs e)
    {
        _store.Clear();
        _snapshot = new CheckoutSnapshot();
        RenderCatalog();
    }
}
