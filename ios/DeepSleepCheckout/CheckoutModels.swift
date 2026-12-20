import Foundation

enum DemoCatalog {
    static let itemId = "night-report-unlock-demo"
    static let itemName = "Night Report Unlock"
    static let itemSubtitle = "Demo item · stored only on this device"
    static let itemDescription = "Unlocks a local night-report demo badge. Existing sleep recordings and acoustic reports stay available either way."
    static let displayPrice = "$1.99"
    static let chargedAmount = "$0.00"
    static let currency = "USD"
    static let merchantName = "DeepSleep"
    static let demoNotice = "DEMO ONLY — no real charge. Nothing leaves this device."
}

enum CheckoutPhase: String, Codable {
    case catalog
    case sheet
    case confirming
    case confirmed
    case receipt
}

struct CheckoutReceipt: Codable, Equatable {
    var orderId: String
    var itemId: String
    var itemName: String
    var displayPrice: String
    var chargedAmount: String
    var currency: String
    var paymentMethod: String
    var purchasedAtEpochMs: Int64
    var demoNotice: String
}

struct CheckoutSnapshot: Codable, Equatable {
    var owned: Bool
    var receipt: CheckoutReceipt?

    static let empty = CheckoutSnapshot(owned: false, receipt: nil)
}
