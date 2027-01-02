package com.bendey.restaurant.core.domain.cash

enum class CashMovementType(val apiValue: String, val label: String) {
    INCOME("income", "Ingreso"),
    EXPENSE("expense", "Gasto"),
    ;

    companion object {
        fun fromApi(value: String): CashMovementType =
            entries.firstOrNull { it.apiValue == value } ?: INCOME
    }
}

enum class CashSessionStatus(val apiValue: String) {
    OPEN("open"),
    CLOSED("closed"),
    ;

    companion object {
        fun fromApi(value: String): CashSessionStatus =
            entries.firstOrNull { it.apiValue == value } ?: OPEN
    }
}

data class CashSession(
    val id: Int,
    val branchId: Int,
    val branchName: String?,
    val openedByName: String?,
    val openingBalance: Double,
    val expectedBalance: Double,
    val totalIncome: Double,
    val totalExpense: Double,
    val status: CashSessionStatus,
    val openedAt: String?,
    val closedAt: String? = null,
    val closingBalance: Double? = null,
    val difference: Double? = null,
    val notes: String?,
    val arqueoJson: String? = null,
    /** false = cerrada SIN conteo (sin contado ni diferencia). null = el servidor no lo dijo. */
    val counted: Boolean? = null,
)

data class CashSessionBrief(
    val id: Int,
    val branchName: String?,
    val openedByName: String?,
    val openingBalance: Double,
    val closingBalance: Double?,
    val expectedBalance: Double,
    val status: CashSessionStatus,
    val openedAt: String?,
    val closedAt: String?,
    val difference: Double? = null,
    val counted: Boolean? = null,
)

data class CashReportRow(
    val date: String,
    val type: String,
    val docNumber: String,
    val reference: String,
    val amount: Double,
    val paymentMethod: String,
)

data class CashSessionReport(
    val session: CashSessionBrief,
    val incomeDetail: List<CashReportRow>,
    val expenseDetail: List<CashReportRow>,
    val cancelledSalesDetail: List<CashCancelledSaleRow> = emptyList(),
    /** Ventas anuladas de esta caja a las que todavia nadie les registro la devolucion. */
    val pendingRefunds: List<CashPendingRefundRow> = emptyList(),
    val salesByMethod: List<CashMethodTotal> = emptyList(),
    val nonCashSalesByMethod: List<CashMethodTotal> = emptyList(),
    /** Neto real por método no efectivo: ventas − compras − egresos. No solo cobros de venta. */
    val nonCashByMethod: List<CashMethodTotal> = emptyList(),
    /** Cada cobro, compra o gasto por Yape, Plin, tarjeta… `type` es «ingreso» o «egreso». */
    val nonCashMovements: List<CashReportRow> = emptyList(),
    /** Saldo de cada método no efectivo del cajero en la sesión. Vacío si el backend es anterior. */
    val methodBalances: List<CashMethodBalance> = emptyList(),
    val totalIncome: Double,
    val totalExpense: Double,
    val totalSales: Double,
    val finalBalance: Double,
    val totalNetSales: Double,
    val totalVoidedSales: Double,
    /** Efectivo anulado sin devolucion registrada: el faltante que aparecera al contar. */
    val totalPendingRefunds: Double = 0.0,
)

data class CashMovement(
    val id: Int,
    val type: CashMovementType,
    val category: String,
    val reference: String,
    val amount: Double,
    val notes: String?,
    val titular: String?,
    val createdAt: String?,
    /** Método con que se registró («cash» en la gaveta; «plin», «yape»… en otra cuenta). */
    val paymentMethod: String = "cash",
    /** true = va a la cuenta de su método (Yape, Plin…), no a la gaveta: no cambia el efectivo. */
    val otherMethod: Boolean = false,
    /** Anulado: sigue en la lista para que se vea, pero no es plata. */
    val cancelled: Boolean = false,
)

data class AddCashMovementInput(
    val type: CashMovementType,
    val category: String,
    val amount: Double,
    val reference: String = "",
    val notes: String = "",
    val paymentMethod: String = "cash",
    /** A nombre de quién es el ingreso/egreso manual. */
    val titular: String = "",
)

data class CashPaymentMethod(
    val id: Int,
    val name: String,
    val code: String,
    val destinationType: String,
    val bankAccountId: Int?,
    val active: Boolean,
)

data class CashBankAccount(
    val id: Int,
    val name: String,
    val bankName: String,
    val accountNumber: String,
    val currency: String,
    val balance: Double,
    val type: String,
    val paymentMethod: String,
    val active: Boolean,
)

data class CashBankMovement(
    val id: Int,
    val type: String,
    val amount: Double,
    val description: String,
    val reference: String,
    val date: String,
)

data class CashMethodTotal(val method: String, val total: Double)

/** Monto de un método no efectivo (Yape, Plin…) al abrir la caja o al confirmar el cierre. */
data class CashMethodBalanceInput(val method: String, val amount: Double)

/** Con cuánto se sugiere abrir un método: lo que el cajero cerró en su sesión anterior. */
data class CashSuggestedMethodBalance(val method: String, val name: String, val suggested: Double)

/**
 * Lo que hace falta para abrir caja: los otros métodos y con cuánto terminó la sesión anterior del cajero
 * (lo contado o, si no se contó, lo esperado). `lastClosing` es null en su primera sesión.
 */
data class CashOpeningSuggestions(
    val methods: List<CashSuggestedMethodBalance> = emptyList(),
    val lastClosing: Double? = null,
)

/**
 * Saldo de un método no efectivo del cajero en una sesión: con cuánto abrió, entradas, salidas, esperado
 * y lo que confirmó al cerrar. Es un control por cajero; el saldo de la cuenta del negocio es otro.
 */
data class CashMethodBalance(
    val method: String,
    val name: String,
    val openingSuggested: Double,
    val openingBalance: Double,
    val inflows: Double,
    val outflows: Double,
    val expected: Double,
    /** null = no lo confirmó (no es lo mismo que 0). */
    val counted: Double?,
    val difference: Double?,
)

data class CashPendingRefundRow(
    val saleId: Int,
    val date: String,
    val docNumber: String,
    val amount: Double,
)

data class CashCancelledSaleRow(
    val date: String,
    val docNumber: String,
    val amount: Double,
    val paymentMethod: String,
    val reason: String,
)

data class CashMovementReportRow(
    val date: String,
    val type: String,
    val docNumber: String,
    val contactName: String,
    val userName: String,
    val branchName: String,
    val paymentMethod: String,
    val amount: Double,
    val movementId: Int,
    val cashSessionId: Int,
    val category: String?,
    val cashReference: String?,
    val notesDetail: String?,
    val cancelledAt: String? = null,
    val cancelReason: String? = null,
) {
    /** Un movimiento anulado se sigue viendo, pero su importe ya no cuenta para ningún saldo. */
    val estaAnulado: Boolean get() = !cancelledAt.isNullOrBlank()
}

data class CashMovementsReportSummary(
    val totalRows: Int = 0,
    val sumIncome: Double = 0.0,
    val sumExpense: Double = 0.0,
    val netMovement: Double = 0.0,
)

data class CashMovementsReportPage(
    val rows: List<CashMovementReportRow>,
    val total: Int,
    val summary: CashMovementsReportSummary,
)

data class CashMovementsReportQuery(
    val branchId: Int?,
    val userId: Int? = null,
    val dateFrom: String? = null,
    val dateTo: String? = null,
    val sessionId: Int? = null,
    val type: String? = null,
    val paymentMethod: String? = null,
    val page: Int = 1,
    val perPage: Int = 25,
)

/** Totales de un metodo electronico en el periodo: las dos patas y el neto que se muestra. */
data class BankMethodTotals(
    val method: String,
    val income: Double,
    val expense: Double,
    val net: Double,
    val incomeCount: Int,
    val expenseCount: Int,
)

/**
 * Resumen no efectivo del periodo, con sus EGRESOS.
 *
 * El panel electronico de la pantalla de movimientos solo listaba cobros y no mostraba ningun total,
 * mientras el de efectivo, justo arriba, muestra ingresos, egresos y neto. Un egreso pagado con Yape no
 * aparecia en ninguna parte de esa mitad.
 */
/** Un movimiento de una cuenta no efectiva, ya resuelto a metodo. */
data class BankMovementRow(
    val id: Int,
    val date: String,
    /** true = entro a la cuenta. Se guarda como booleano y no como el "credit"/"debit" del backend
     *  para que la pantalla no tenga que conocer ese vocabulario en cada lugar donde lo pinta. */
    val isIncome: Boolean,
    val amount: Double,
    val method: String,
    val accountName: String,
    val description: String,
    val reference: String,
    val userName: String,
)

data class BankMovementsSummary(
    val totalRows: Int = 0,
    val sumIncome: Double = 0.0,
    val sumExpense: Double = 0.0,
    val netMovement: Double = 0.0,
    val byMethod: List<BankMethodTotals> = emptyList(),
    val rows: List<BankMovementRow> = emptyList(),
)

data class CashPaymentDetailRow(
    val date: String,
    val saleNumber: String,
    val orderCode: String,
    val orderType: String,
    val userName: String?,
    val method: String,
    val amount: Double,
    val reference: String?,
)

data class CashPaymentsReport(
    val byMethod: List<CashMethodTotalWithCount>,
    val totalIncome: Double,
    val totalCount: Int,
    val detail: List<CashPaymentDetailRow>,
)

data class CashMethodTotalWithCount(
    val method: String,
    val total: Double,
    val count: Int,
)

data class CashSessionProductSold(
    val productId: Int?,
    val code: String,
    val description: String,
    val quantity: Double,
    val total: Double,
)

/**
 * Plato que salió de cocina dentro de un combo. SIN importe: ya está contado en la línea del combo.
 * Repartirlo entre los platos obligaría a inventar un criterio, y sumar las dos listas daría el doble
 * de lo vendido.
 */
data class CashSessionComboComponent(
    val productId: Int,
    val code: String,
    val description: String,
    val quantity: Double,
)

/**
 * El reporte de productos de una sesión: lo vendido y, aparte, los platos que salieron dentro de
 * combos. Van juntos para que nadie pida uno sin el otro — un combo listado sin sus platos es
 * exactamente el reporte incompleto que esto vino a arreglar.
 */
data class CashSessionProductsReport(
    val products: List<CashSessionProductSold> = emptyList(),
    val comboComponents: List<CashSessionComboComponent> = emptyList(),
)

data class CashFilterUser(
    val userId: Int,
    val name: String,
)
