package com.example.camara.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import com.example.camara.data.repository.ProductoRepository
import com.example.camara.data.repository.ProveedorRepository
import com.example.camara.data.repository.SolicitudRepository
import com.example.camara.model.CorreoUiState
import com.example.camara.model.data.local.SolicitudEntity
import com.example.camara.producto
import com.example.camara.proveedor
import com.example.camara.solicitud
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldStartWith
import io.mockk.Runs
import io.mockk.every
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class ReposicionViewModelTest : StringSpec({

    val dispatcher = StandardTestDispatcher()
    beforeSpec { Dispatchers.setMain(dispatcher) }
    afterSpec {
        unmockkAll()
        Dispatchers.resetMain()
    }

    class Fx {
        val productos = mockk<ProductoRepository>()
        val proveedores = mockk<ProveedorRepository>()
        val solicitudes = mockk<SolicitudRepository>()

        init {
            every { solicitudes.solicitudes } returns flowOf(emptyList())
            coEvery { solicitudes.insertar(any()) } just Runs
            coEvery { solicitudes.actualizar(any()) } just Runs
        }

        fun vm() = ReposicionViewModel(mockk<Application>(relaxed = true), productos, proveedores, solicitudes)
    }

    // ---------- Cálculos puros ----------

    "solicitudes expone el Flow del repositorio" {
        val fx = Fx()
        val flow = flowOf(listOf(solicitud()))
        every { fx.solicitudes.solicitudes } returns flow
        fx.vm().solicitudes shouldBe flow
    }

    "bajoMinimo deja solo productos activos en o bajo su mínimo" {
        val lista = listOf(
            producto(id = 1, cantidad = 1, minima = 3),
            producto(id = 2, cantidad = 3, minima = 3),
            producto(id = 3, cantidad = 4, minima = 3),
            producto(id = 4, cantidad = 0, minima = 3, estado = "Inactivo")
        )
        Fx().vm().bajoMinimo(lista).map { it.id } shouldBe listOf(1L, 2L)
    }

    "cantidadSugerida es objetivo menos existencia y nunca negativa" {
        val vm = Fx().vm()
        vm.cantidadSugerida(producto(cantidad = 3, objetivo = 12)) shouldBe 9
        vm.cantidadSugerida(producto(cantidad = 15, objetivo = 12)) shouldBe 0
    }

    "agruparPorProveedor agrupa los productos bajo mínimo, incluidos los sin proveedor" {
        val lista = listOf(
            producto(id = 1, cantidad = 1, proveedorId = 1),
            producto(id = 2, cantidad = 1, proveedorId = 1),
            producto(id = 3, cantidad = 1, proveedorId = null),
            producto(id = 4, cantidad = 50, proveedorId = 2)     // sobre el mínimo: no entra
        )
        val grupos = Fx().vm().agruparPorProveedor(lista)
        grupos.keys shouldBe setOf(1L, null)
        grupos[1L]!!.size shouldBe 2
        grupos[null]!!.size shouldBe 1
    }

    "estadoSolicitud devuelve el estado de la solicitud más reciente del proveedor" {
        val lista = listOf(
            solicitud(id = 1, proveedorId = 1, estado = "Atendida"),
            solicitud(id = 3, proveedorId = 1, estado = "Enviada"),
            solicitud(id = 2, proveedorId = 2, estado = "Preparada")
        )
        val vm = Fx().vm()
        vm.estadoSolicitud(lista, 1) shouldBe "Enviada"
        vm.estadoSolicitud(lista, 2) shouldBe "Preparada"
        vm.estadoSolicitud(lista, 99) shouldBe "Pendiente"
    }

    // ---------- Ciclo de estados de la solicitud ----------

    "cambiarEstado sin solicitudes previas crea una en 'Preparada'" {
        runTest(dispatcher) {
            val fx = Fx()
            coEvery { fx.solicitudes.obtenerUltima(1) } returns null
            val nueva = slot<SolicitudEntity>()
            coEvery { fx.solicitudes.insertar(capture(nueva)) } just Runs

            fx.vm().cambiarEstado(1)
            advanceUntilIdle()

            nueva.captured.proveedorId shouldBe 1L
            nueva.captured.estado shouldBe "Preparada"
            coVerify(exactly = 0) { fx.solicitudes.actualizar(any()) }
        }
    }

    "cambiarEstado avanza la solicitud abierta: Pendiente, Preparada, Enviada, Atendida" {
        runTest(dispatcher) {
            val pasos = listOf("Pendiente" to "Preparada", "Preparada" to "Enviada", "Enviada" to "Atendida")
            for ((actual, siguiente) in pasos) {
                val fx = Fx()
                coEvery { fx.solicitudes.obtenerUltima(1) } returns solicitud(id = 4, estado = actual)
                val guardada = slot<SolicitudEntity>()
                coEvery { fx.solicitudes.actualizar(capture(guardada)) } just Runs

                fx.vm().cambiarEstado(1)
                advanceUntilIdle()

                guardada.captured.estado shouldBe siguiente
                guardada.captured.id shouldBe 4L
                coVerify(exactly = 0) { fx.solicitudes.insertar(any()) }
            }
        }
    }

    "cambiarEstado sobre una solicitud Atendida abre una nueva en 'Pendiente'" {
        runTest(dispatcher) {
            val fx = Fx()
            coEvery { fx.solicitudes.obtenerUltima(1) } returns solicitud(id = 4, estado = "Atendida")
            val nueva = slot<SolicitudEntity>()
            coEvery { fx.solicitudes.insertar(capture(nueva)) } just Runs

            fx.vm().cambiarEstado(1)
            advanceUntilIdle()

            nueva.captured.estado shouldBe "Pendiente"
            nueva.captured.id shouldBe 0L
            coVerify(exactly = 0) { fx.solicitudes.actualizar(any()) }
        }
    }

    "marcarPreparada crea la solicitud si no hay ninguna" {
        runTest(dispatcher) {
            val fx = Fx()
            coEvery { fx.solicitudes.obtenerUltima(0) } returns null
            val nueva = slot<SolicitudEntity>()
            coEvery { fx.solicitudes.insertar(capture(nueva)) } just Runs

            fx.vm().marcarPreparada()
            advanceUntilIdle()

            nueva.captured.estado shouldBe "Preparada"
        }
    }

    "marcarPreparada pasa una Pendiente a Preparada y abre nueva si la anterior estaba Atendida" {
        runTest(dispatcher) {
            val fx = Fx()
            coEvery { fx.solicitudes.obtenerUltima(0) } returns solicitud(id = 2, proveedorId = 0, estado = "Pendiente")
            fx.vm().marcarPreparada()
            advanceUntilIdle()
            coVerify(exactly = 1) { fx.solicitudes.actualizar(match { it.id == 2L && it.estado == "Preparada" }) }

            val fx2 = Fx()
            coEvery { fx2.solicitudes.obtenerUltima(0) } returns solicitud(id = 3, proveedorId = 0, estado = "Atendida")
            fx2.vm().marcarPreparada()
            advanceUntilIdle()
            coVerify(exactly = 1) { fx2.solicitudes.insertar(match { it.estado == "Preparada" }) }
        }
    }

    "marcarPreparada no retrocede una solicitud ya Preparada o Enviada" {
        runTest(dispatcher) {
            for (estado in listOf("Preparada", "Enviada")) {
                val fx = Fx()
                coEvery { fx.solicitudes.obtenerUltima(0) } returns solicitud(id = 2, proveedorId = 0, estado = estado)
                fx.vm().marcarPreparada()
                advanceUntilIdle()
                coVerify(exactly = 0) { fx.solicitudes.actualizar(any()) }
                coVerify(exactly = 0) { fx.solicitudes.insertar(any()) }
            }
        }
    }

    // ---------- Borrador del correo ----------

    "prepararCorreo arma destinatario, asunto y cuerpo con los productos a reponer" {
        runTest(dispatcher) {
            val fx = Fx()
            coEvery { fx.proveedores.obtenerPorId(1) } returns proveedor(id = 1, contacto = "Ana", correo = "ventas@andes.cl")
            coEvery { fx.productos.obtenerBajoMinimoPorProveedor(1) } returns listOf(
                producto(codigo = "F001", nombre = "Filtro de aceite", cantidad = 3, objetivo = 12, unidad = "Unidad"),
                producto(codigo = "L002", nombre = "Aceite 5W30", cantidad = 0, objetivo = 4, unidad = "Litro")
            )
            val vm = fx.vm()

            vm.prepararCorreo(1)
            advanceUntilIdle()

            with(vm.correo.value) {
                proveedorId shouldBe 1L
                destinatario shouldBe "ventas@andes.cl"
                asunto shouldBe "Solicitud de cotización - Taller Mecánico Puente Alto (ficticio)"
                cuerpo shouldStartWith "Estimado/a Ana:"
                cuerpo shouldContain "- Filtro de aceite (código F001): 9 Unidad"
                cuerpo shouldContain "- Aceite 5W30 (código L002): 4 Litro"
                cuerpo shouldContain "Taller Mecánico Puente Alto (ficticio)"
                error shouldBe null
            }
        }
    }

    "prepararCorreo saluda por el nombre del proveedor si no hay contacto" {
        runTest(dispatcher) {
            val fx = Fx()
            coEvery { fx.proveedores.obtenerPorId(1) } returns proveedor(id = 1, nombre = "Repuestos Andes", contacto = "  ")
            coEvery { fx.productos.obtenerBajoMinimoPorProveedor(1) } returns emptyList()
            val vm = fx.vm()

            vm.prepararCorreo(1)
            advanceUntilIdle()

            vm.correo.value.cuerpo shouldStartWith "Estimados Repuestos Andes:"
        }
    }

    "prepararCorreo con un proveedor inexistente no cambia el borrador" {
        runTest(dispatcher) {
            val fx = Fx()
            coEvery { fx.proveedores.obtenerPorId(99) } returns null
            val vm = fx.vm()

            vm.prepararCorreo(99)
            advanceUntilIdle()

            vm.correo.value shouldBe CorreoUiState()
            coVerify(exactly = 0) { fx.productos.obtenerBajoMinimoPorProveedor(any()) }
        }
    }

    "editar destinatario, asunto o cuerpo actualiza el borrador y limpia el error" {
        val vm = Fx().vm()
        vm.onErrorCorreo("falló")
        vm.correo.value.error shouldBe "falló"

        vm.onDestinatarioChange("a@b.cl"); vm.correo.value.error shouldBe null
        vm.onErrorCorreo("x"); vm.onAsuntoChange("Hola"); vm.correo.value.error shouldBe null
        vm.onErrorCorreo("x"); vm.onCuerpoChange("Texto"); vm.correo.value.error shouldBe null
        with(vm.correo.value) { destinatario shouldBe "a@b.cl"; asunto shouldBe "Hola"; cuerpo shouldBe "Texto" }
    }

    "validarCorreo detecta destinatario inválido, asunto vacío y mensaje vacío" {
        val vm = Fx().vm()
        vm.validarCorreo() shouldBe false
        vm.correo.value.error shouldBe "Destinatario inválido"

        vm.onDestinatarioChange("a@b.cl")
        vm.validarCorreo() shouldBe false
        vm.correo.value.error shouldBe "El asunto es obligatorio"

        vm.onAsuntoChange("Cotización")
        vm.validarCorreo() shouldBe false
        vm.correo.value.error shouldBe "El mensaje está vacío"

        vm.onCuerpoChange("Hola")
        vm.validarCorreo() shouldBe true
        vm.correo.value.error shouldBe null
    }

    // ---------- Intent del correo (clases de Android simuladas con MockK) ----------

    "crearIntentCorreo arma el mailto con destinatario, asunto y cuerpo codificados" {
        // Uri e Intent son de Android y no existen en un test JVM: se simulan.
        // Uri.encode se simula con una codificación visible para poder comprobar el resultado.
        mockkStatic(Uri::class)
        mockkConstructor(Intent::class)
        val mailto = slot<String>()
        every { Uri.encode(any()) } answers { "<" + firstArg<String>() + ">" }
        every { Uri.parse(capture(mailto)) } returns mockk(relaxed = true)
        every { anyConstructed<Intent>().putExtra(any<String>(), any<Array<String>>()) } returns mockk(relaxed = true)
        every { anyConstructed<Intent>().putExtra(any<String>(), any<String>()) } returns mockk(relaxed = true)

        val vm = Fx().vm()
        vm.onDestinatarioChange("a@b.cl"); vm.onAsuntoChange("Asunto"); vm.onCuerpoChange("Cuerpo")

        vm.crearIntentCorreo()

        mailto.captured shouldBe "mailto:<a@b.cl>?subject=<Asunto>&body=<Cuerpo>"
        verify(exactly = 1) { anyConstructed<Intent>().putExtra(Intent.EXTRA_SUBJECT, "Asunto") }
        verify(exactly = 1) { anyConstructed<Intent>().putExtra(Intent.EXTRA_TEXT, "Cuerpo") }
        verify(exactly = 1) { anyConstructed<Intent>().putExtra(Intent.EXTRA_EMAIL, arrayOf("a@b.cl")) }
    }
})
