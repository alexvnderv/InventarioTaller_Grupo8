package com.example.camara.model

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.util.Calendar

class FormatoTest : StringSpec({

    "formatearFecha con null devuelve 'Sin registro'" {
        formatearFecha(null) shouldBe "Sin registro"
    }

    "formatearFecha da formato dd/MM/yyyy HH:mm" {
        // Se arma la fecha con Calendar (zona local) para que el test no dependa de la zona horaria
        val cal = Calendar.getInstance().apply { clear(); set(2026, Calendar.MARCH, 5, 14, 7) }
        formatearFecha(cal.timeInMillis) shouldBe "05/03/2026 14:07"
    }
})
