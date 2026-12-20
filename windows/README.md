# DeepSleep Checkout (Windows WinUI demo)

Native WinUI 3 desktop app that sells the same offline demo item as Android and iOS: **Night Report Unlock**.

- Windows uses a card sheet (name, number, expiry, CVC), not a wallet button.
- Fake confirmation and a receipt JSON file under `%LOCALAPPDATA%\DeepSleepCheckout`.
- No payment SDK, no analytics, no real charges.

Invalid card fields stay on the sheet with an error; nothing is charged.

Requires Windows with the .NET 8 SDK and Windows App SDK. Open `windows/DeepSleepCheckout/DeepSleepCheckout.csproj` in Visual Studio on Windows and run the unpackaged profile.

The WinUI-free checkout state machine can be rehearsed on any OS with the .NET 8 SDK:

```bash
dotnet run --project windows/DeepSleepCheckout.Logic/DeepSleepCheckout.Logic.csproj
```
