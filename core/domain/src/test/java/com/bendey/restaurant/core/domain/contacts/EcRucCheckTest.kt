package com.bendey.restaurant.core.domain.contacts

import com.bendey.restaurant.core.domain.billing.fiscalSendError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class EcRucCheckTest {
    @Test
    fun `avisa una vez y deja guardar el mismo RUC`() {
        val confirm = EcRucConfirm()
        val form = ContactFormInput(docType = ContactDocType.EC_RUC, docNumber = "1234567890001")
        assertNotNull(confirm.warningFor(form))
        assertNull(confirm.warningFor(form))
        assertNotNull(confirm.warningFor(form.copy(docNumber = "1234567891001")))
    }

    @Test
    fun `no avisa con RUC valido, de sociedad ni de Peru`() {
        assertNull(ecRucWarning(ContactDocType.EC_RUC, "1710034065001"))
        assertNull(ecRucWarning(ContactDocType.EC_RUC, "1790016919001"))
        assertNull(ecRucWarning(ContactDocType.RUC, "1234567890001"))
    }

    @Test
    fun `motivo del envio fallido sin direcciones internas`() {
        assertNull(fiscalSendError("AUTORIZADO", "x"))
        assertNull(fiscalSendError(null, ""))
        assertEquals("sin serie", fiscalSendError("", "sin serie"))
        assertEquals(false, fiscalSendError(null, "dial tcp 10.0.0.1:80")!!.contains("10.0.0.1"))
    }
}
