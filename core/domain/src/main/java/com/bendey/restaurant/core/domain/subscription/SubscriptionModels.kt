package com.bendey.restaurant.core.domain.subscription

/**
 * Monto de la SUSCRIPCIÓN en la moneda en que se cobra: soles, o dólares si la empresa le paga a un aliado de su
 * país. No es la moneda del negocio (Money.format): puede ser distinta.
 */
fun subscriptionMoney(amount: Double, currency: String): String =
    if (currency == "USD") "$ " + String.format(java.util.Locale.US, "%.2f", amount) else "S/ " + "%.2f".format(amount)

data class TenantSubscriptionView(
    val hasSubscription: Boolean = false,
    val planId: Int = 0,
    val planName: String = "",
    val billingCycle: String = "",
    val status: String = "",
    val tenantStatus: String = "",
    val daysUntilExpiry: Int = 0,
    val inGracePeriod: Boolean = false,
    val isOverdue: Boolean = false,
    val isSuspended: Boolean = false,
    val isBlocked: Boolean = false,
    val canSubmitPayment: Boolean = false,
    val pendingAmount: Double = 0.0,
    val reconnectionFee: Double = 0.0,
    val canOperate: Boolean = true,
    val nextBillingDate: String? = null,
    val supportMessage: String? = null,
    val hasPendingPaymentReview: Boolean = false,
    val provisionalHoursLeft: Int = 0,
)

data class BillingContext(
    val urgencyTier: String = "normal",
    val planAmount: Double = 0.0,
    val currentPaymentLabel: String = "",
    val currentPaymentTone: String = "success",
    val hasRealDebt: Boolean = false,
    /** El backend decide cuándo mostrar el aviso de vencimiento; la app solo obedece. */
    val showExpiryModal: Boolean = false,
    val expiryModalTitle: String = "",
    val expiryModalMessage: String = "",
)

data class PaymentMethodOption(
    val key: String,
    val label: String,
    val enabled: Boolean,
)

data class BankAccountOption(
    val bank: String,
    val accountNumber: String,
    val cci: String,
    val holder: String,
    val currency: String,
    val qrUrl: String = "",
)

data class PaymentConfig(
    val methods: List<PaymentMethodOption> = emptyList(),
    val bankAccounts: List<BankAccountOption> = emptyList(),
    val yapeQrUrl: String = "",
    val plinQrUrl: String = "",
    /** Nombre y numero del titular, escritos en el Panel Central. Admite *negritas* con asteriscos. */
    val yapeInfo: String = "",
    val plinInfo: String = "",
    /** Moneda en que se cobra la suscripción. */
    val currency: String = "PEN",
)

data class SupportContact(
    val whatsapp: String = "",
    val email: String = "",
    val phone: String = "",
)

data class StatusBanner(
    val variant: String = "success",
    val message: String = "",
)

data class DocumentUsage(
    val isUnlimited: Boolean = true,
    val planLimit: Int = 0,
    val planUsed: Int = 0,
    val totalAvailable: Int = 0,
    val totalConsumed: Int = 0,
    val usagePercent: Int = 0,
    val warningLevel: String = "none",
    val warningMessage: String? = null,
    val canEmit: Boolean = true,
)

/** Un periodo del estado de cuenta: lo que se debe o se pago, con su fecha. */
data class BillingInvoice(
    val id: Int,
    val amount: Double,
    val reconnectionFee: Double,
    val status: String,
    val dueDate: String,
    val periodStart: String,
    val periodEnd: String,
    val paidAt: String,
    val paymentId: Int?,
    val currency: String = "PEN",
)

data class SubscriptionPayment(
    val id: Int,
    val amount: Double,
    val paymentMethod: String,
    val status: String,
    val purpose: String,
    val newPlanName: String?,
    val reference: String?,
    val rejectReason: String?,
    val createdAt: String,
    val receiptUrl: String = "",
    val billingCycleId: Int? = null,
    val currency: String = "PEN",
)

data class SubscriptionTimelineEvent(
    val id: Int,
    val label: String,
    val reason: String?,
    val createdAt: String,
)

data class BillingHub(
    val subscription: TenantSubscriptionView = TenantSubscriptionView(),
    val billingContext: BillingContext = BillingContext(),
    val paymentConfig: PaymentConfig = PaymentConfig(),
    val support: SupportContact = SupportContact(),
    val statusBanner: StatusBanner = StatusBanner(),
    val documents: DocumentUsage? = null,
    val invoices: List<BillingInvoice> = emptyList(),
    val payments: List<SubscriptionPayment> = emptyList(),
    val events: List<SubscriptionTimelineEvent> = emptyList(),
)

data class AvailablePlan(
    val id: Int,
    val name: String,
    val description: String,
    val price: Double,
    val annualPrice: Double,
    val featured: Boolean,
    val currency: String = "PEN",
    val quotaMode: String = "",
) {
    /** «S/ 50/mes» en Perú; «$ 25.00/año + IVA» en un plan de Ecuador (en dólares, por la bolsa del año). */
    val priceLabel: String
        get() {
            val period = if (quotaMode == "bolsa") "/año" else "/mes"
            if (currency != "USD") return "S/ ${"%.0f".format(price)}$period"
            return "$ " + String.format(java.util.Locale.US, "%.2f", price) + period + " + IVA"
        }
}

data class SubscriptionActionResult(
    val success: Boolean,
    val message: String?,
    val hub: BillingHub?,
)

class SubmitPaymentInput(
    val billingCycleId: Int?,
    val amount: Double,
    val paymentMethod: String,
    val reference: String,
    val notes: String,
    val paymentDate: String?,
    val receiptBytes: ByteArray,
    val receiptMimeType: String,
    val receiptFileName: String,
)

class PlanChangeInput(
    val planId: Int,
    val amount: Double,
    val paymentMethod: String,
    val reference: String,
    val notes: String,
    val paymentDate: String?,
    val receiptBytes: ByteArray,
    val receiptMimeType: String,
    val receiptFileName: String,
)

/** Cotización de un cambio de plan: `direction` es "up" (paga ahora) o "down" (empieza el período siguiente). */
data class PlanChangeEstimate(
    val direction: String,
    val amount: Double,
    val daysRemaining: Int,
    val periodEnd: String,
    /** Plan en dólares: total con IVA en su moneda; [amount] es ese total en la moneda de cobro. */
    val quoteCurrency: String = "",
    val quoteAmount: Double = 0.0,
    /** Moneda de [amount]. */
    val currency: String = "PEN",
) {
    /** Lo que se paga, con su equivalente en la moneda del plan: «S/ 107.81 (USD 28.75 con IVA) por 12 días». */
    val payLabel: String
        get() = subscriptionMoney(amount, currency) +
            (if (quoteCurrency.isNotBlank() && quoteAmount > 0) {
                " ($quoteCurrency " + String.format(java.util.Locale.US, "%.2f", quoteAmount) + " con IVA)"
            } else {
                ""
            }) +
            (if (daysRemaining > 0 || quoteCurrency.isBlank()) " por $daysRemaining días" else "")

    val esBaja: Boolean get() = direction == "down"
}
