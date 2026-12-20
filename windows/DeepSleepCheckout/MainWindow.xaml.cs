using Microsoft.UI.Xaml;

namespace DeepSleepCheckout;

public sealed partial class MainWindow : Window
{
    private readonly CheckoutSession _session = new(new CheckoutStore());

    public MainWindow()
    {
        InitializeComponent();
        Render();
    }

    private void Render()
    {
        var owned = _session.Owned && _session.Receipt is not null;
        BuyButton.Visibility = owned ? Visibility.Collapsed : Visibility.Visible;
        ReceiptButton.Visibility = owned ? Visibility.Visible : Visibility.Collapsed;
        ResetButton.Visibility = owned ? Visibility.Visible : Visibility.Collapsed;
        StatusText.Text = _session.StatusMessage ??
            (owned
                ? "Night Report Unlock is stored on this device."
                : "Not unlocked yet · checkout never uses the network.");

        CatalogPane.Visibility = _session.Phase == CheckoutPhase.Catalog ? Visibility.Visible : Visibility.Collapsed;
        SheetScrim.Visibility = _session.Phase == CheckoutPhase.Sheet ? Visibility.Visible : Visibility.Collapsed;
        ConfirmingPane.Visibility = _session.Phase == CheckoutPhase.Confirming ? Visibility.Visible : Visibility.Collapsed;
        ConfirmedPane.Visibility = _session.Phase == CheckoutPhase.Confirmed ? Visibility.Visible : Visibility.Collapsed;
        ReceiptPane.Visibility = _session.Phase == CheckoutPhase.Receipt ? Visibility.Visible : Visibility.Collapsed;
        CardErrorText.Text = _session.SheetError ?? string.Empty;
        CardErrorText.Visibility = string.IsNullOrEmpty(_session.SheetError) ? Visibility.Collapsed : Visibility.Visible;
    }

    private void BuyButton_Click(object sender, RoutedEventArgs e)
    {
        _session.OpenSheet();
        Render();
    }

    private void CancelButton_Click(object sender, RoutedEventArgs e)
    {
        _session.CancelSheet();
        Render();
    }

    private async void PayButton_Click(object sender, RoutedEventArgs e)
    {
        if (!_session.TryBeginConfirm(NameBox.Text, NumberBox.Text, ExpiryBox.Text, CvcBox.Text))
        {
            Render();
            return;
        }

        Render();
        await Task.Delay(1200);
        _session.CompletePurchase();
        Render();
    }

    private void ReceiptButton_Click(object sender, RoutedEventArgs e)
    {
        _session.ShowReceipt();
        if (_session.Receipt is null)
        {
            Render();
            return;
        }

        var receipt = _session.Receipt;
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
        Render();
    }

    private void DoneButton_Click(object sender, RoutedEventArgs e)
    {
        _session.DismissReceipt();
        Render();
    }

    private void ResetButton_Click(object sender, RoutedEventArgs e)
    {
        _session.Reset();
        Render();
    }
}
