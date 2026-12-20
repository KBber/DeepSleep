import Foundation

protocol CheckoutStoring {
    func load() -> CheckoutSnapshot
    func save(_ snapshot: CheckoutSnapshot)
}

final class UserDefaultsCheckoutStore: CheckoutStoring {
    private let defaults: UserDefaults
    private let key = "deepsleep.checkout.demo.snapshot"

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
    }

    func load() -> CheckoutSnapshot {
        guard let data = defaults.data(forKey: key) else { return .empty }
        return (try? JSONDecoder().decode(CheckoutSnapshot.self, from: data)) ?? .empty
    }

    func save(_ snapshot: CheckoutSnapshot) {
        if let data = try? JSONEncoder().encode(snapshot) {
            defaults.set(data, forKey: key)
        }
    }
}

final class CheckoutController: ObservableObject {
    @Published private(set) var phase: CheckoutPhase = .catalog
    @Published private(set) var owned = false
    @Published private(set) var receipt: CheckoutReceipt?
    @Published private(set) var statusMessage: String?

    private let store: CheckoutStoring

    init(store: CheckoutStoring = UserDefaultsCheckoutStore()) {
        self.store = store
        restore()
    }

    func openSheet() {
        if owned {
            statusMessage = "Already unlocked on this device."
            phase = .catalog
            return
        }
        guard phase == .catalog || phase == .confirmed else { return }
        statusMessage = nil
        phase = .sheet
    }

    func dismissSheet() {
        if phase == .sheet {
            phase = .catalog
            statusMessage = nil
        }
    }

    func beginConfirm() {
        guard phase == .sheet, !owned else { return }
        phase = .confirming
        statusMessage = "Confirming demo payment…"
    }

    func completePurchase(paymentMethod: String = "Apple Pay (demo)") {
        guard phase == .confirming else { return }
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        let newReceipt = CheckoutReceipt(
            orderId: "DEMO-\(String(now, radix: 16).uppercased())",
            itemId: DemoCatalog.itemId,
            itemName: DemoCatalog.itemName,
            displayPrice: DemoCatalog.displayPrice,
            chargedAmount: DemoCatalog.chargedAmount,
            currency: DemoCatalog.currency,
            paymentMethod: paymentMethod,
            purchasedAtEpochMs: now,
            demoNotice: DemoCatalog.demoNotice
        )
        store.save(CheckoutSnapshot(owned: true, receipt: newReceipt))
        owned = true
        receipt = newReceipt
        phase = .confirmed
        statusMessage = "Demo payment confirmed. No charge was made."
    }

    func showReceipt() {
        guard receipt != nil else { return }
        phase = .receipt
        statusMessage = nil
    }

    func dismissReceipt() {
        if phase == .receipt || phase == .confirmed {
            phase = .catalog
            statusMessage = owned ? "Night Report Unlock is stored on this device." : nil
        }
    }

    func resetDemo() {
        store.save(.empty)
        owned = false
        receipt = nil
        phase = .catalog
        statusMessage = nil
    }

    private func restore() {
        let snapshot = store.load()
        owned = snapshot.owned && snapshot.receipt != nil
        receipt = snapshot.receipt
        phase = .catalog
        statusMessage = owned ? "Night Report Unlock is stored on this device." : nil
    }
}
