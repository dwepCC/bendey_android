package com.bendey.restaurant.feature.subscription

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bendey.restaurant.core.domain.model.AppResult
import com.bendey.restaurant.core.domain.locale.TenantLocaleHolder
import com.bendey.restaurant.core.domain.subscription.AvailablePlan
import com.bendey.restaurant.core.domain.subscription.BillingHub
import com.bendey.restaurant.core.domain.subscription.BillingInvoice
import com.bendey.restaurant.core.domain.subscription.PlanChangeEstimate
import com.bendey.restaurant.core.domain.subscription.PlanChangeInput
import com.bendey.restaurant.core.domain.subscription.SubmitPaymentInput
import com.bendey.restaurant.core.domain.subscription.SubscriptionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ReceiptDraft(
    val bytes: ByteArray,
    val mimeType: String,
    val fileName: String,
)

data class PaymentFormState(
    /** A que periodo se aplica el pago. Sin esto el comprobante nace huerfano y NO se puede aprobar. */
    val cicloId: Int? = null,
    val amount: String = "",
    val paymentMethod: String = if (TenantLocaleHolder.current.isPeru) "yape" else "transfer",
    val reference: String = "",
    val notes: String = "",
    val receipt: ReceiptDraft? = null,
)

data class SubscriptionUiState(
    val loading: Boolean = false,
    val hub: BillingHub? = null,
    val plans: List<AvailablePlan> = emptyList(),
    val plansLoading: Boolean = false,
    val error: String? = null,
    val snackMessage: String? = null,
    val paymentDialogOpen: Boolean = false,
    val planChangeDialogOpen: Boolean = false,
    val planChangeTarget: AvailablePlan? = null,
    /** Lo que cuesta el cambio elegido; null mientras se calcula. */
    val planChangeEstimate: PlanChangeEstimate? = null,
    val paymentForm: PaymentFormState = PaymentFormState(),
    val submitting: Boolean = false,
    val renovando: Boolean = false,
    val confirmarRenovacion: Boolean = false,
)

@HiltViewModel
class SubscriptionViewModel @Inject constructor(
    private val repository: SubscriptionRepository,
) : ViewModel() {

    /** Para resolver el QR: vive en el panel central, no en el backend del tenant. */
    val assetsBaseUrl: String?
        get() = repository.assetsBaseUrl()

    private val _uiState = MutableStateFlow(SubscriptionUiState())
    val uiState: StateFlow<SubscriptionUiState> = _uiState.asStateFlow()

    init {
        refresh()
        loadPlans()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            when (val result = repository.getHub()) {
                is AppResult.Success -> _uiState.update { it.copy(loading = false, hub = result.data) }
                is AppResult.Error -> _uiState.update { it.copy(loading = false, error = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    private fun loadPlans() {
        viewModelScope.launch {
            _uiState.update { it.copy(plansLoading = true) }
            when (val result = repository.getPlans()) {
                is AppResult.Success -> _uiState.update { it.copy(plansLoading = false, plans = result.data) }
                is AppResult.Error -> _uiState.update { it.copy(plansLoading = false, error = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    /**
     * Abre el pago con el periodo mas urgente ya elegido.
     *
     * ANTES EL PAGO SALIA SIN PERIODO: se enviaba `billing_cycle_id` vacio siempre, el backend lo
     * guardaba sin obligacion que cerrar y al revisarlo el Panel Central lo rechazaba —"el pago no
     * tiene periodo asignado"—. Es decir: todo comprobante enviado desde el celular era inaprobable.
     */
    fun openPaymentDialog() {
        val hub = _uiState.value.hub
        // La lista viene del mas nuevo al mas antiguo, y el backend exige pagar primero el mas antiguo.
        val pendiente = hub?.invoices?.lastOrNull { it.status == "pending" || it.status == "overdue" }
        val monto = pendiente?.let { totalDelPeriodo(it, hub) }
            ?: hub?.subscription?.pendingAmount
            ?: hub?.billingContext?.planAmount
            ?: 0.0
        _uiState.update {
            it.copy(
                paymentDialogOpen = true,
                paymentForm = PaymentFormState(
                    cicloId = pendiente?.id,
                    amount = if (monto > 0) formatAmount(monto) else "",
                ).conMetodoDe(hub),
            )
        }
    }

    /** Al cambiar de periodo se recalcula el monto: cada uno debe lo suyo. */
    fun elegirPeriodo(id: Int) {
        val hub = _uiState.value.hub
        val inv = hub?.invoices?.firstOrNull { it.id == id }
        updatePaymentForm {
            it.copy(
                cicloId = id,
                amount = if (inv != null && hub != null) formatAmount(totalDelPeriodo(inv, hub)) else it.amount,
            )
        }
    }

    fun dismissPaymentDialog() {
        _uiState.update { it.copy(paymentDialogOpen = false, paymentForm = PaymentFormState()) }
    }

    fun openPlanChangeDialog(plan: AvailablePlan) {
        _uiState.update {
            it.copy(
                planChangeDialogOpen = true,
                planChangeTarget = plan,
                planChangeEstimate = null,
                paymentForm = PaymentFormState().conMetodoDe(it.hub),
            )
        }
        // El monto lo calcula el sistema: la diferencia por los días que quedan, o nada si baja.
        viewModelScope.launch {
            when (val r = repository.planChangeEstimate(plan.id)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(planChangeEstimate = r.data, paymentForm = it.paymentForm.copy(amount = formatAmount(r.data.amount)))
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(planChangeDialogOpen = false, planChangeTarget = null, snackMessage = r.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun dismissPlanChangeDialog() {
        _uiState.update { it.copy(planChangeDialogOpen = false, planChangeTarget = null, planChangeEstimate = null, paymentForm = PaymentFormState()) }
    }

    fun updatePaymentForm(transform: (PaymentFormState) -> PaymentFormState) {
        _uiState.update { it.copy(paymentForm = transform(it.paymentForm)) }
    }

    fun pickReceipt(bytes: ByteArray, mimeType: String, fileName: String) {
        updatePaymentForm { it.copy(receipt = ReceiptDraft(bytes, mimeType, fileName)) }
    }

    fun consumeSnackMessage() {
        _uiState.update { it.copy(snackMessage = null) }
    }

    fun submitPayment() {
        val form = _uiState.value.paymentForm
        val receipt = form.receipt ?: run {
            _uiState.update { it.copy(error = "Adjunta el comprobante de pago") }
            return
        }
        val amount = form.amount.replace(',', '.').trim().toDoubleOrNull()
        if (amount == null || amount <= 0) {
            _uiState.update { it.copy(error = "Ingresa un monto válido") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(submitting = true, error = null) }
            val result = repository.submitPayment(
                SubmitPaymentInput(
                    billingCycleId = form.cicloId,
                    amount = amount,
                    paymentMethod = form.paymentMethod,
                    reference = form.reference,
                    notes = form.notes,
                    paymentDate = null,
                    receiptBytes = receipt.bytes,
                    receiptMimeType = receipt.mimeType,
                    receiptFileName = receipt.fileName,
                ),
            )
            when (result) {
                is AppResult.Success -> _uiState.update {
                    it.copy(
                        submitting = false,
                        paymentDialogOpen = false,
                        paymentForm = PaymentFormState(),
                        hub = result.data.hub ?: it.hub,
                        snackMessage = result.data.message ?: "Pago enviado; pendiente de validación",
                    )
                }
                is AppResult.Error -> _uiState.update { it.copy(submitting = false, error = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    /**
     * Contrata el proximo periodo y deja el pago listo para reportarse.
     *
     * Renovar y pagar son dos cosas distintas: esto crea la obligacion, y el modal que se abre
     * despues presenta el comprobante contra ella.
     */
    fun pedirConfirmacionDeRenovacion() {
        _uiState.update { it.copy(confirmarRenovacion = true) }
    }

    fun cancelarRenovacion() {
        _uiState.update { it.copy(confirmarRenovacion = false) }
    }

    fun renovar() {
        if (_uiState.value.renovando) return
        _uiState.update { it.copy(confirmarRenovacion = false) }
        viewModelScope.launch {
            _uiState.update { it.copy(renovando = true, error = null) }
            when (val result = repository.renovar(null)) {
                is AppResult.Success -> {
                    // Sin hub en la respuesta (el caso del 409) hay que releerlo AQUI, y esperarlo:
                    // el periodo nuevo tiene que estar en la lista antes de abrir el pago, o el
                    // cliente veria el formulario sin el periodo que acaba de contratar.
                    val hub = result.data.hub
                        ?: (repository.getHub() as? AppResult.Success)?.data
                    _uiState.update {
                        it.copy(
                            renovando = false,
                            hub = hub ?: it.hub,
                            snackMessage = result.data.message,
                        )
                    }
                    openPaymentDialog()
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(renovando = false, error = result.message, snackMessage = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun submitPlanChange() {
        val plan = _uiState.value.planChangeTarget ?: return
        if (_uiState.value.planChangeEstimate?.esBaja == true) {
            programarBaja(plan)
            return
        }
        val form = _uiState.value.paymentForm
        val receipt = form.receipt ?: run {
            _uiState.update { it.copy(error = "Adjunta el comprobante de pago") }
            return
        }
        val amount = form.amount.replace(',', '.').trim().toDoubleOrNull()
        if (amount == null || amount <= 0) {
            _uiState.update { it.copy(error = "Ingresa un monto válido") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(submitting = true, error = null) }
            val result = repository.requestPlanChange(
                PlanChangeInput(
                    planId = plan.id,
                    amount = amount,
                    paymentMethod = form.paymentMethod,
                    reference = form.reference,
                    notes = form.notes,
                    paymentDate = null,
                    receiptBytes = receipt.bytes,
                    receiptMimeType = receipt.mimeType,
                    receiptFileName = receipt.fileName,
                ),
            )
            when (result) {
                is AppResult.Success -> _uiState.update {
                    it.copy(
                        submitting = false,
                        planChangeDialogOpen = false,
                        planChangeTarget = null,
                        paymentForm = PaymentFormState(),
                        hub = result.data.hub ?: it.hub,
                        snackMessage = result.data.message ?: "Solicitud de cambio de plan enviada",
                    )
                }
                is AppResult.Error -> _uiState.update { it.copy(submitting = false, error = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    /** Bajar de plan: sin pago; el plan nuevo empieza con el período siguiente. */
    private fun programarBaja(plan: AvailablePlan) {
        viewModelScope.launch {
            _uiState.update { it.copy(submitting = true, error = null) }
            when (val result = repository.scheduleDowngrade(plan.id)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(
                        submitting = false,
                        planChangeDialogOpen = false,
                        planChangeTarget = null,
                        planChangeEstimate = null,
                        hub = result.data.hub ?: it.hub,
                        snackMessage = result.data.message ?: "Cambio de plan programado",
                    )
                }
                is AppResult.Error -> _uiState.update { it.copy(submitting = false, error = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }
}

/**
 * Lo que cuesta pagar ese periodo hoy. Volver tras dejar de pagar no tiene cargo de reconexion: se paga
 * solo el mes, igual que calcula el backend.
 */
@Suppress("UNUSED_PARAMETER")
private fun totalDelPeriodo(inv: BillingInvoice, hub: BillingHub): Double = inv.amount

/** Si el método propuesto no está entre los que se aceptan (p. ej. solo PayPal), propone el primero que sí. */
private fun PaymentFormState.conMetodoDe(hub: BillingHub?): PaymentFormState {
    val activos = hub?.paymentConfig?.methods.orEmpty().filter { it.enabled }
    return if (activos.isEmpty() || activos.any { it.key == paymentMethod }) this else copy(paymentMethod = activos.first().key)
}

private fun formatAmount(value: Double): String = if (value == value.toLong().toDouble()) {
    value.toLong().toString()
} else {
    "%.2f".format(value)
}
