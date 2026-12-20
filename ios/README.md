# DeepSleep Checkout (iOS demo)

Native SwiftUI companion that sells the same offline demo item as the Android app: **Night Report Unlock**.

- Apple Pay **look** only. This target does not link PassKit, StoreKit, or any payment SDK.
- Fake confirmation and a receipt stored in `UserDefaults` on the device.
- No network calls, no analytics, no real charges.

Open `DeepSleepCheckout.xcodeproj` on a Mac with Xcode and run the `DeepSleepCheckout` scheme on an iPhone simulator.
