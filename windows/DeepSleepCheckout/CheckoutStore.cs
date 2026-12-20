using System.Text.Json;
using System.Text.Json.Serialization;

namespace DeepSleepCheckout;

public static class DemoCatalog
{
    public const string ItemId = "night-report-unlock-demo";
    public const string ItemName = "Night Report Unlock";
    public const string ItemSubtitle = "Demo item · stored only on this device";
    public const string ItemDescription =
        "Unlocks a local night-report demo badge. Existing sleep recordings and acoustic reports stay available either way.";
    public const string DisplayPrice = "$1.99";
    public const string ChargedAmount = "$0.00";
    public const string Currency = "USD";
    public const string MerchantName = "DeepSleep";
    public const string DemoNotice = "DEMO ONLY — no real charge. Nothing leaves this device.";
}

public sealed class CheckoutReceipt
{
    public string OrderId { get; set; } = "";
    public string ItemId { get; set; } = DemoCatalog.ItemId;
    public string ItemName { get; set; } = DemoCatalog.ItemName;
    public string DisplayPrice { get; set; } = DemoCatalog.DisplayPrice;
    public string ChargedAmount { get; set; } = DemoCatalog.ChargedAmount;
    public string Currency { get; set; } = DemoCatalog.Currency;
    public string PaymentMethod { get; set; } = "";
    public long PurchasedAtEpochMs { get; set; }
    public string DemoNotice { get; set; } = DemoCatalog.DemoNotice;
}

public sealed class CheckoutSnapshot
{
    public bool Owned { get; set; }
    public CheckoutReceipt? Receipt { get; set; }
}

public sealed class CheckoutStore
{
    private static readonly JsonSerializerOptions JsonOptions = new()
    {
        WriteIndented = true,
        DefaultIgnoreCondition = JsonIgnoreCondition.WhenWritingNull
    };

    private readonly string _path;

    public CheckoutStore(string? directory = null)
    {
        var root = directory ?? Path.Combine(
            Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
            "DeepSleepCheckout");
        Directory.CreateDirectory(root);
        _path = Path.Combine(root, "checkout-demo.json");
    }

    public CheckoutSnapshot Load()
    {
        if (!File.Exists(_path))
        {
            return new CheckoutSnapshot();
        }

        try
        {
            var json = File.ReadAllText(_path);
            return JsonSerializer.Deserialize<CheckoutSnapshot>(json, JsonOptions) ?? new CheckoutSnapshot();
        }
        catch
        {
            return new CheckoutSnapshot();
        }
    }

    public void Save(CheckoutSnapshot snapshot)
    {
        var json = JsonSerializer.Serialize(snapshot, JsonOptions);
        File.WriteAllText(_path, json);
    }

    public void Clear()
    {
        if (File.Exists(_path))
        {
            File.Delete(_path);
        }
    }
}
