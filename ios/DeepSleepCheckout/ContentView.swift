import SwiftUI

struct ContentView: View {
    @StateObject private var checkout = CheckoutController()

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()

            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    Text("DeepSleep")
                        .font(.caption)
                        .foregroundStyle(Color(white: 0.55))
                    Text("Offline demo checkout")
                        .font(.title.bold())
                        .foregroundStyle(.white)
                    Text("Apple Pay look · no real charge · stored on this device")
                        .font(.footnote)
                        .foregroundStyle(Color(white: 0.55))

                    productCard
                }
                .padding(20)
            }

            if checkout.phase == .sheet {
                ApplePaySheet(
                    onCancel: checkout.dismissSheet,
                    onPay: startDemoPay
                )
            }

            if checkout.phase == .confirming {
                confirmingOverlay
            }

            if checkout.phase == .confirmed {
                confirmationOverlay
            }

            if checkout.phase == .receipt, let receipt = checkout.receipt {
                ReceiptView(receipt: receipt, onDone: checkout.dismissReceipt)
            }
        }
    }

    private var productCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text("DEMO ITEM")
                    .font(.caption.bold())
                    .padding(.horizontal, 8)
                    .padding(.vertical, 4)
                    .background(Color.yellow.opacity(0.18))
                    .foregroundStyle(.yellow)
                    .clipShape(RoundedRectangle(cornerRadius: 8))
                Text(DemoCatalog.itemId)
                    .font(.caption2)
                    .foregroundStyle(Color(white: 0.45))
            }

            Text(DemoCatalog.itemName)
                .font(.title2.bold())
                .foregroundStyle(.white)
            Text(DemoCatalog.itemSubtitle)
                .foregroundStyle(Color(white: 0.7))
            Text(DemoCatalog.itemDescription)
                .font(.footnote)
                .foregroundStyle(Color(white: 0.5))

            HStack {
                VStack(alignment: .leading) {
                    Text("Display price").font(.caption2).foregroundStyle(Color(white: 0.45))
                    Text(DemoCatalog.displayPrice).font(.title.bold()).foregroundStyle(.white)
                }
                Spacer()
                VStack(alignment: .trailing) {
                    Text("Charged").font(.caption2).foregroundStyle(Color(white: 0.45))
                    Text(DemoCatalog.chargedAmount).font(.title3.bold()).foregroundStyle(.green)
                }
            }

            Text(DemoCatalog.demoNotice)
                .font(.footnote)
                .foregroundStyle(.yellow)

            if let status = checkout.statusMessage {
                Text(status)
                    .font(.footnote)
                    .foregroundStyle(.mint)
            }

            if checkout.owned {
                Text("Unlocked on this device")
                    .foregroundStyle(.green)
                Button("View demo receipt", action: checkout.showReceipt)
                    .buttonStyle(DarkCapsuleButtonStyle())
                Button("Reset demo", action: checkout.resetDemo)
                    .font(.footnote)
                    .foregroundStyle(Color(white: 0.5))
            } else {
                Button(action: checkout.openSheet) {
                    HStack {
                        Image(systemName: "apple.logo")
                        Text("Pay")
                            .fontWeight(.semibold)
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 14)
                    .background(Color.white)
                    .foregroundStyle(.black)
                    .clipShape(RoundedRectangle(cornerRadius: 12))
                }
                Text("Apple Pay style button is a visual demo only. PassKit is not used.")
                    .font(.caption2)
                    .foregroundStyle(Color(white: 0.45))
            }
        }
        .padding(18)
        .background(Color(red: 0.04, green: 0.05, blue: 0.09))
        .overlay(
            RoundedRectangle(cornerRadius: 18)
                .stroke(Color(red: 0.12, green: 0.16, blue: 0.24), lineWidth: 1)
        )
        .clipShape(RoundedRectangle(cornerRadius: 18))
    }

    private var confirmingOverlay: some View {
        ZStack {
            Color.black.opacity(0.92).ignoresSafeArea()
            VStack(spacing: 14) {
                ProgressView()
                    .tint(.white)
                Text("Confirming demo payment…")
                    .foregroundStyle(.white)
                Text("Nothing is sent off this device")
                    .font(.footnote)
                    .foregroundStyle(Color(white: 0.5))
            }
        }
    }

    private var confirmationOverlay: some View {
        ZStack {
            Color.black.ignoresSafeArea()
            VStack(spacing: 14) {
                Image(systemName: "checkmark.circle.fill")
                    .font(.system(size: 64))
                    .foregroundStyle(.green)
                Text("Payment successful")
                    .font(.title.bold())
                    .foregroundStyle(.white)
                Text("Demo confirmation · charged \(DemoCatalog.chargedAmount)")
                    .foregroundStyle(.green)
                Text("Night Report Unlock is now stored on this device.")
                    .font(.footnote)
                    .foregroundStyle(Color(white: 0.65))
                    .multilineTextAlignment(.center)
                Button("View receipt", action: checkout.showReceipt)
                    .buttonStyle(DarkCapsuleButtonStyle())
                    .padding(.horizontal, 28)
                Button("Done", action: checkout.dismissReceipt)
                    .foregroundStyle(Color(white: 0.6))
            }
            .padding(28)
        }
    }

    private func startDemoPay() {
        checkout.beginConfirm()
        DispatchQueue.main.asyncAfter(deadline: .now() + 1.2) {
            checkout.completePurchase()
        }
    }
}

struct ApplePaySheet: View {
    let onCancel: () -> Void
    let onPay: () -> Void

    var body: some View {
        ZStack(alignment: .bottom) {
            Color.black.opacity(0.55)
                .ignoresSafeArea()
                .onTapGesture(perform: onCancel)

            VStack(alignment: .leading, spacing: 14) {
                Capsule()
                    .fill(Color(white: 0.25))
                    .frame(width: 42, height: 4)
                    .frame(maxWidth: .infinity)

                HStack {
                    Image(systemName: "apple.logo")
                    Text("Pay")
                        .font(.title2.weight(.semibold))
                    Spacer()
                    Text("DEMO")
                        .font(.caption.bold())
                        .foregroundStyle(.yellow)
                }
                .foregroundStyle(.white)

                Text("PAY \(DemoCatalog.merchantName.uppercased())")
                    .font(.caption)
                    .foregroundStyle(Color(white: 0.55))
                Text(DemoCatalog.displayPrice)
                    .font(.largeTitle.bold())
                    .foregroundStyle(.white)
                Text(DemoCatalog.itemName)
                    .foregroundStyle(Color(white: 0.7))

                VStack(alignment: .leading, spacing: 4) {
                    Text("Card")
                        .font(.caption2)
                        .foregroundStyle(Color(white: 0.45))
                    Text("Visa  ····  4242")
                        .foregroundStyle(.white)
                    Text("Demo card · not a real Apple Pay wallet")
                        .font(.caption)
                        .foregroundStyle(Color(white: 0.45))
                }
                .padding(12)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(Color(white: 0.08))
                .clipShape(RoundedRectangle(cornerRadius: 12))

                Text("Confirm with Side Button — simulated. No Face ID, no network, no charge.")
                    .font(.caption)
                    .foregroundStyle(Color(white: 0.5))

                Button(action: onPay) {
                    HStack {
                        Image(systemName: "apple.logo")
                        Text("Pay")
                            .fontWeight(.semibold)
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 14)
                    .background(Color.white)
                    .foregroundStyle(.black)
                    .clipShape(RoundedRectangle(cornerRadius: 12))
                }

                Button("Cancel", action: onCancel)
                    .frame(maxWidth: .infinity)
                    .foregroundStyle(Color(white: 0.65))
            }
            .padding(20)
            .background(Color(red: 0.07, green: 0.07, blue: 0.08))
            .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
            .padding(.horizontal, 8)
            .padding(.bottom, 8)
        }
    }
}

struct ReceiptView: View {
    let receipt: CheckoutReceipt
    let onDone: () -> Void

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    Text("Demo receipt")
                        .font(.title.bold())
                        .foregroundStyle(.white)
                    Text("Stored only on this device")
                        .font(.footnote)
                        .foregroundStyle(Color(white: 0.5))

                    VStack(spacing: 10) {
                        row("Merchant", DemoCatalog.merchantName)
                        row("Order", receipt.orderId)
                        row("Item", receipt.itemName)
                        row("SKU", receipt.itemId)
                        row("Display price", receipt.displayPrice)
                        row("Charged", receipt.chargedAmount)
                        row("Method", receipt.paymentMethod)
                        row("When", formatted(receipt.purchasedAtEpochMs))
                        row("Currency", receipt.currency)
                    }
                    .padding(16)
                    .background(Color(red: 0.04, green: 0.05, blue: 0.09))
                    .clipShape(RoundedRectangle(cornerRadius: 16))

                    Text(receipt.demoNotice)
                        .font(.footnote)
                        .foregroundStyle(.yellow)

                    Button("Done", action: onDone)
                        .buttonStyle(DarkCapsuleButtonStyle())
                }
                .padding(20)
            }
        }
    }

    private func row(_ label: String, _ value: String) -> some View {
        HStack {
            Text(label).foregroundStyle(Color(white: 0.45))
            Spacer()
            Text(value).foregroundStyle(.white).fontWeight(.medium)
        }
        .font(.subheadline)
    }

    private func formatted(_ epochMs: Int64) -> String {
        let date = Date(timeIntervalSince1970: TimeInterval(epochMs) / 1000)
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyy-MM-dd HH:mm:ss"
        return formatter.string(from: date)
    }
}

struct DarkCapsuleButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .frame(maxWidth: .infinity)
            .padding(.vertical, 12)
            .background(Color.indigo.opacity(configuration.isPressed ? 0.28 : 0.18))
            .foregroundStyle(Color(red: 0.55, green: 0.58, blue: 1.0))
            .clipShape(RoundedRectangle(cornerRadius: 14))
    }
}
