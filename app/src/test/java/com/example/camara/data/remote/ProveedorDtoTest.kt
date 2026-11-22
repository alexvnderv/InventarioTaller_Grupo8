package com.example.camara.data.remote

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class ProveedorDtoTest : StringSpec({

    "aEntidad copia los campos y recorta espacios" {
        val e = ProveedorDto(
            codigo = " P1 ", nombre = " Andes ", contacto = " Ana ", correo = " a@b.cl ",
            telefono = " 123 ", categorias = " Frenos ", activo = false, observaciones = " ok "
        ).aEntidad()

        e.codigo shouldBe "P1"
        e.nombre shouldBe "Andes"
        e.contacto shouldBe "Ana"
        e.correo shouldBe "a@b.cl"
        e.telefono shouldBe "123"
        e.categorias shouldBe "Frenos"
        e.activo shouldBe false
        e.observaciones shouldBe "ok"
    }

    "aEntidad convierte los campos nulos en texto vacío" {
        val e = ProveedorDto(codigo = "P1", nombre = "Andes", correo = "a@b.cl").aEntidad()

        e.contacto shouldBe ""
        e.telefono shouldBe ""
        e.categorias shouldBe ""
        e.observaciones shouldBe ""
        e.activo shouldBe true
    }

    "aEntidad usa id 0 por defecto y conserva el id local si se entrega" {
        val dto = ProveedorDto(codigo = "P1", nombre = "Andes", correo = "a@b.cl")
        dto.aEntidad().id shouldBe 0L
        dto.aEntidad(idLocal = 15).id shouldBe 15L
    }
})
