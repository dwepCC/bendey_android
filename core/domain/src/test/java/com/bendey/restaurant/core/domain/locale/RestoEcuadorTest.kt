package com.bendey.restaurant.core.domain.locale

import com.bendey.restaurant.core.domain.contacts.ConsultaRucResult
import com.bendey.restaurant.core.domain.contacts.ContactDocType
import com.bendey.restaurant.core.domain.subscription.AvailablePlan
import com.bendey.restaurant.core.domain.subscription.PlanChangeEstimate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lo que le faltaba a Bendey Resto para Ecuador; en Perú todo sigue igual. */
class RestoEcuadorTest {
    private val ec = TenantLocale(country = "EC", currency = "USD", currencySymbol = "$", symbolSpacing = false)

    @After fun reset() = TenantLocaleHolder.reset()

    @Test fun topeDelRecargoPorPais() {
        assertEquals(13.0, TenantLocale.PE.serviceChargeMaxRate, 0.0)
        assertEquals(10.0, ec.serviceChargeMaxRate, 0.0) // servidor que todavía no lo manda
        assertEquals(8.0, ec.copy(countryServiceChargeMax = 8.0).serviceChargeMaxRate, 0.0)
    }

    @Test fun consultaDeDocumentos() {
        assertTrue(listOf("1", "6", "04", "05").all(ContactDocType::supportsConsulta))
        assertFalse(listOf("0", "4", "7", "06", "07", "08").any(ContactDocType::supportsConsulta))

        val rucPe = "20123456789"
        assertNull(ContactDocType.consultaError(ContactDocType.RUC, rucPe, rucPe))
        assertNull(ContactDocType.consultaError(ContactDocType.DNI, "12345678", rucPe))
        assertEquals("Ingresa un RUC de 11 dígitos", ContactDocType.consultaError(ContactDocType.RUC, "2012", rucPe))
        assertEquals("Ingresa un DNI de 8 dígitos", ContactDocType.consultaError(ContactDocType.DNI, "2012", rucPe))
        assertEquals("No se pudo obtener el RUC de la empresa", ContactDocType.consultaError(ContactDocType.DNI, "12345678", ""))

        val rucEc = "1790016919001"
        assertNull(ContactDocType.consultaError(ContactDocType.EC_RUC, rucEc, rucEc))
        assertNull(ContactDocType.consultaError(ContactDocType.EC_CEDULA, "1710034065", rucEc))
        assertNotNull(ContactDocType.consultaError(ContactDocType.EC_RUC, "1790016919002", rucEc))
        assertNotNull(ContactDocType.consultaError(ContactDocType.EC_CEDULA, "171003406", rucEc))
        assertNotNull(ContactDocType.consultaError(ContactDocType.EC_CEDULA, "1710034065", rucPe))
    }

    @Test fun avisoDeRucNoActivoSoloEnEcuador() {
        val suspendido = ConsultaRucResult(success = true, estado = "SUSPENDIDO")
        assertNull(suspendido.estadoWarning)
        TenantLocaleHolder.set(ec)
        assertTrue(suspendido.estadoWarning.orEmpty().contains("SUSPENDIDO"))
        assertNull(suspendido.copy(estado = "ACTIVO").estadoWarning)
        assertNull(suspendido.copy(estado = null).estadoWarning)
    }

    @Test fun precioDelPlanEnSuMoneda() {
        val plan = AvailablePlan(1, "Pro", "", 50.0, 500.0, false)
        assertEquals("S/ 50/mes", plan.priceLabel)
        assertEquals("$ 25.00/año + IVA", plan.copy(price = 25.0, currency = "USD", quotaMode = "bolsa").priceLabel)

        assertEquals("S/ " + "%.2f".format(20.0) + " por 12 días", PlanChangeEstimate("up", 20.0, 12, "").payLabel)
        // Quien le paga a un aliado de Ecuador paga directamente en dólares.
        assertEquals("$ 28.75 por 12 días", PlanChangeEstimate("up", 28.75, 12, "", currency = "USD").payLabel)
        assertEquals(
            "S/ " + "%.2f".format(107.81) + " (USD 28.75 con IVA)",
            PlanChangeEstimate("up", 107.81, 0, "", "USD", 28.75).payLabel,
        )
    }

    @Test fun seriesDelSri() {
        assertTrue(TenantLocale.PE.seriesDocs.isEmpty())
        val nc = SeriesDocOption("04", "Nota de crédito")
        assertEquals("NOTA_CREDITO" to "nota_credito", nc.docType to nc.category)
        assertFalse(SeriesDocOption.knows("08"))
    }
}
