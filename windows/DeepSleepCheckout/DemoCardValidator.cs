namespace DeepSleepCheckout;

/// <summary>
/// Offline demo card checks for the Windows sheet. No processor is contacted.
/// </summary>
public static class DemoCardValidator
{
    public static string? Validate(
        string? name,
        string? number,
        string? expiry,
        string? cvc,
        DateTime? utcNow = null)
    {
        if (string.IsNullOrWhiteSpace(name))
        {
            return "Enter the name on the card.";
        }

        var digits = DigitsOnly(number);
        if (digits.Length is < 13 or > 19 || !PassesLuhn(digits))
        {
            return "Enter a valid demo card number.";
        }

        if (!TryParseExpiry(expiry, out var month, out var year))
        {
            return "Enter expiry as MM/YY.";
        }

        var now = utcNow ?? DateTime.UtcNow;
        var expiryEnd = new DateTime(year, month, 1, 0, 0, 0, DateTimeKind.Utc).AddMonths(1);
        if (now >= expiryEnd)
        {
            return "This demo card is expired.";
        }

        var cvcDigits = DigitsOnly(cvc);
        if (cvcDigits.Length is < 3 or > 4 || cvcDigits != (cvc ?? string.Empty).Trim())
        {
            return "Enter a 3- or 4-digit CVC.";
        }

        return null;
    }

    public static string DigitsOnly(string? value)
    {
        if (string.IsNullOrEmpty(value))
        {
            return string.Empty;
        }

        return new string(value.Where(char.IsDigit).ToArray());
    }

    private static bool TryParseExpiry(string? expiry, out int month, out int year)
    {
        month = 0;
        year = 0;
        if (string.IsNullOrWhiteSpace(expiry))
        {
            return false;
        }

        var parts = expiry.Trim().Split('/', StringSplitOptions.TrimEntries | StringSplitOptions.RemoveEmptyEntries);
        if (parts.Length != 2)
        {
            return false;
        }

        if (!int.TryParse(parts[0], out month) || month is < 1 or > 12)
        {
            return false;
        }

        if (!int.TryParse(parts[1], out var rawYear))
        {
            return false;
        }

        year = rawYear < 100 ? 2000 + rawYear : rawYear;
        return year is >= 2000 and <= 2100;
    }

    private static bool PassesLuhn(string digits)
    {
        var sum = 0;
        var alternate = false;
        for (var i = digits.Length - 1; i >= 0; i--)
        {
            var n = digits[i] - '0';
            if (alternate)
            {
                n *= 2;
                if (n > 9)
                {
                    n -= 9;
                }
            }

            sum += n;
            alternate = !alternate;
        }

        return sum % 10 == 0;
    }
}
