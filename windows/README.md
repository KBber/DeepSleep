# DeepSleep Checkout (Windows WinUI demo)

Native WinUI 3 desktop app that sells the same offline demo item as Android and iOS: **Night Report Unlock**.

- Windows uses a card sheet (name, number, expiry, CVC), not a wallet button.
- Fake confirmation and a receipt JSON file under `%LOCALAPPDATA%\DeepSleepCheckout`.
- No payment SDK, no analytics, no real charges.

Requires Windows with the .NET 8 SDK and Windows App SDK. This Linux agent cannot compile WinUI; open `windows/DeepSleepCheckout/DeepSleepCheckout.csproj` in Visual Studio on Windows and run the unpackaged profile.
