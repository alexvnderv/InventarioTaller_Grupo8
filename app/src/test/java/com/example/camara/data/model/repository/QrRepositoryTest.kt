package com.example.camara.data.model.repository

import com.example.camara.data.model.QrResult
import com.example.camara.producto
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class QrRepositoryTest : StringSpec({

    val repo = QrRepository()
    val productos = listOf(producto(id = 1, codigo = "F001"), producto(id = 2, codigo = "L002"))

    "processQrContent envuelve el contenido leído en un QrResult" {
        repo.processQrContent("F001") shouldBe QrResult("F001")
    }

    "buscarProducto encuentra el producto por su código" {
        repo.buscarProducto("L002", productos)?.id shouldBe 2
    }

    "buscarProducto ignora mayúsculas y espacios alrededor" {
        repo.buscarProducto("  f001 ", productos)?.id shouldBe 1
    }

    "buscarProducto devuelve null si el código no existe" {
        repo.buscarProducto("ZZZ", productos) shouldBe null
    }

    "buscarProducto devuelve null con lista vacía" {
        repo.buscarProducto("F001", emptyList()) shouldBe null
    }
})
