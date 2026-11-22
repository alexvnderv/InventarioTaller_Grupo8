package com.example.camara.viewmodel

import android.app.Application
import com.example.camara.data.repository.MovimientoRepository
import com.example.camara.data.repository.ProductoRepository
import com.example.camara.model.MovimientoErrores
import com.example.camara.model.data.local.MovimientoEntity
import com.example.camara.model.data.local.ProductoEntity
import com.example.camara.movimiento
import com.example.camara.producto
import com.example.camara.utils.NotificacionHelper
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.longs.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.clearMocks
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.slot
import io.mockk.unmockkObject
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
class MovimientoViewModelTest : StringSpec({

    val dispatcher = StandardTestDispatcher()
    // NotificacionHelper es un "object" de Android: se reemplaza para que no intente mostrar nada
    beforeSpec {
        Dispatchers.setMain(dispatcher)
        mockkObject(NotificacionHelper)
    }
    afterSpec {
        unmockkObject(NotificacionHelper)
        Dispatchers.resetMain()
    }
    beforeTest {
        clearMocks(NotificacionHelper)   // borra las llamadas registradas por el test anterior
        every { NotificacionHelper.mostrarStockBajo(any(), any(), any(), any(), any()) } just Runs
    }

    class Fx(val app: Application = mockk(relaxed = true)) {
        val movimientos = mockk<MovimientoRepository>()
        val productos = mockk<ProductoRepository>()

        init {
            every { movimientos.movimientos } returns flowOf(emptyList())
            coEvery { movimientos.insertar(any()) } just Runs
            coEvery { productos.actualizar(any()) } just Runs
        }

        fun vm() = MovimientoViewModel(app, movimientos, productos)
    }

    // ---------- Estado del formulario ----------

    "movimientos expone el Flow del repositorio" {
        val fx = Fx()
        val flow = flowOf(listOf(movimiento()))
        every { fx.movimientos.movimientos } returns flow
        fx.vm().movimientos shouldBe flow
    }

    "iniciar prepara un formulario nuevo para el producto indicado" {
        val vm = Fx().vm()
        vm.onCantidadChange("5")
        vm.iniciar(12)
        vm.estado.value.productoId shouldBe 12L
        vm.estado.value.cantidad shouldBe ""
        vm.estado.value.tipo shouldBe "Ingreso"
    }

    "onTipoChange cambia el tipo y limpia los errores" {
        val vm = Fx().vm()
        vm.onTipoChange("Ajuste")
        vm.validarFormulario(10)      // genera errores (cantidad vacía y falta motivo)
        vm.onTipoChange("Venta")
        vm.estado.value.tipo shouldBe "Venta"
        vm.estado.value.errores shouldBe MovimientoErrores()
    }

    "onCantidad, onMotivo y onObservacion actualizan el estado" {
        val vm = Fx().vm()
        vm.onCantidadChange("3"); vm.onMotivoChange("conteo"); vm.onObservacionChange("nota")
        vm.estado.value.cantidad shouldBe "3"
        vm.estado.value.motivo shouldBe "conteo"
        vm.estado.value.observacion shouldBe "nota"
    }

    "los tipos de movimiento disponibles son 5" {
        Fx().vm().tipos shouldBe listOf("Ingreso", "Venta", "Consumo en servicio", "Ajuste", "Devolución")
    }

    "descripcionTipo explica cada tipo" {
        val vm = Fx().vm()
        vm.descripcionTipo("Ingreso") shouldBe "Suma a la existencia"
        vm.descripcionTipo("Ajuste") shouldBe "Deja la existencia en la cantidad contada"
        vm.descripcionTipo("Devolución") shouldBe "Devolución a proveedor: resta de la existencia"
        vm.descripcionTipo("Venta") shouldBe "Resta de la existencia"
    }

    "calcularResultante suma en ingreso, fija en ajuste y resta en el resto" {
        val vm = Fx().vm()
        vm.calcularResultante("Ingreso", 10, 5) shouldBe 15
        vm.calcularResultante("Ajuste", 10, 4) shouldBe 4
        vm.calcularResultante("Venta", 10, 3) shouldBe 7
        vm.calcularResultante("Consumo en servicio", 10, 3) shouldBe 7
        vm.calcularResultante("Devolución", 10, 3) shouldBe 7
    }

    // ---------- Validación ----------

    "validarFormulario exige un número en la cantidad" {
        val vm = Fx().vm()
        vm.validarFormulario(10) shouldBe false
        vm.estado.value.errores.cantidad shouldBe "Ingrese un número"
        vm.onCantidadChange("abc")
        vm.validarFormulario(10) shouldBe false
        vm.estado.value.errores.cantidad shouldBe "Ingrese un número"
    }

    "validarFormulario exige cantidad mayor a 0 salvo en los ajustes" {
        val vm = Fx().vm()
        vm.onCantidadChange("0")
        vm.validarFormulario(10) shouldBe false
        vm.estado.value.errores.cantidad shouldBe "Debe ser mayor a 0"
        vm.onCantidadChange("-3")
        vm.validarFormulario(10) shouldBe false
        vm.estado.value.errores.cantidad shouldBe "Debe ser mayor a 0"
    }

    "validarFormulario no permite vender más que el stock disponible" {
        val vm = Fx().vm()
        vm.onTipoChange("Venta"); vm.onCantidadChange("6")
        vm.validarFormulario(5) shouldBe false
        vm.estado.value.errores.cantidad shouldBe "No hay stock suficiente (disponible: 5)"
        vm.onCantidadChange("5")
        vm.validarFormulario(5) shouldBe true
    }

    "validarFormulario aplica la regla de stock también a consumo y devolución" {
        val vm = Fx().vm()
        vm.onTipoChange("Consumo en servicio"); vm.onCantidadChange("9")
        vm.validarFormulario(5) shouldBe false
        vm.onTipoChange("Devolución"); vm.onCantidadChange("9")
        vm.validarFormulario(5) shouldBe false
    }

    "un ingreso puede superar el stock actual" {
        val vm = Fx().vm()
        vm.onTipoChange("Ingreso"); vm.onCantidadChange("100")
        vm.validarFormulario(5) shouldBe true
    }

    "un ajuste no admite negativos y exige motivo, pero acepta 0" {
        val vm = Fx().vm()
        vm.onTipoChange("Ajuste"); vm.onCantidadChange("-1"); vm.onMotivoChange("conteo")
        vm.validarFormulario(5) shouldBe false
        vm.estado.value.errores.cantidad shouldBe "No puede ser negativa"

        vm.onCantidadChange("0"); vm.onMotivoChange("   ")
        vm.validarFormulario(5) shouldBe false
        vm.estado.value.errores.motivo shouldBe "Indique el motivo del ajuste"

        vm.onMotivoChange("conteo físico")
        vm.validarFormulario(5) shouldBe true
    }

    // ---------- Guardar ----------

    "guardar un ingreso registra el movimiento y suma al stock" {
        runTest(dispatcher) {
            val fx = Fx()
            val original = producto(id = 1, cantidad = 10, minima = 3).copy(fechaUltimaSalida = 777L)
            coEvery { fx.productos.obtenerPorId(1) } returns original
            val mov = slot<MovimientoEntity>()
            val prod = slot<ProductoEntity>()
            coEvery { fx.movimientos.insertar(capture(mov)) } just Runs
            coEvery { fx.productos.actualizar(capture(prod)) } just Runs
            val vm = fx.vm()
            vm.iniciar(1)
            vm.onTipoChange("Ingreso"); vm.onCantidadChange("5"); vm.onMotivoChange(" compra ")

            var listo = false
            vm.guardar("admin") { listo = true }
            advanceUntilIdle()

            mov.captured.productoId shouldBe 1L
            mov.captured.productoNombre shouldBe "Filtro de aceite"
            mov.captured.tipo shouldBe "Ingreso"
            mov.captured.cantidad shouldBe 5
            mov.captured.existenciaAnterior shouldBe 10
            mov.captured.existenciaResultante shouldBe 15
            mov.captured.usuario shouldBe "admin"
            mov.captured.motivo shouldBe "compra"
            prod.captured.cantidad shouldBe 15
            (prod.captured.fechaUltimoIngreso ?: 0L) shouldBeGreaterThan 0L
            prod.captured.fechaUltimaSalida shouldBe 777L        // un ingreso no toca la última salida
            vm.estado.value.isLoading shouldBe false
            listo shouldBe true
        }
    }

    "guardar una venta resta stock y actualiza la fecha de última salida" {
        runTest(dispatcher) {
            val fx = Fx()
            val original = producto(id = 1, cantidad = 10, minima = 3).copy(fechaUltimoIngreso = 555L)
            coEvery { fx.productos.obtenerPorId(1) } returns original
            val prod = slot<ProductoEntity>()
            coEvery { fx.productos.actualizar(capture(prod)) } just Runs
            val vm = fx.vm()
            vm.iniciar(1)
            vm.onTipoChange("Venta"); vm.onCantidadChange("3")

            vm.guardar("operador") { }
            advanceUntilIdle()

            prod.captured.cantidad shouldBe 7
            (prod.captured.fechaUltimaSalida ?: 0L) shouldBeGreaterThan 0L
            prod.captured.fechaUltimoIngreso shouldBe 555L
        }
    }

    "guardar un ajuste deja el stock en la cantidad contada sin tocar fechas" {
        runTest(dispatcher) {
            val fx = Fx()
            val original = producto(id = 1, cantidad = 10, minima = 3)
            coEvery { fx.productos.obtenerPorId(1) } returns original
            val prod = slot<ProductoEntity>()
            coEvery { fx.productos.actualizar(capture(prod)) } just Runs
            val vm = fx.vm()
            vm.iniciar(1)
            vm.onTipoChange("Ajuste"); vm.onCantidadChange("8"); vm.onMotivoChange("conteo")

            vm.guardar("admin") { }
            advanceUntilIdle()

            prod.captured.cantidad shouldBe 8
            prod.captured.fechaUltimoIngreso shouldBe null
            prod.captured.fechaUltimaSalida shouldBe null
        }
    }

    "guardar con un producto inexistente no registra nada" {
        runTest(dispatcher) {
            val fx = Fx()
            coEvery { fx.productos.obtenerPorId(9) } returns null
            val vm = fx.vm()
            vm.iniciar(9)
            vm.onCantidadChange("2")

            var listo = false
            vm.guardar("admin") { listo = true }
            advanceUntilIdle()

            coVerify(exactly = 0) { fx.movimientos.insertar(any()) }
            coVerify(exactly = 0) { fx.productos.actualizar(any()) }
            vm.estado.value.isLoading shouldBe false
            listo shouldBe false
        }
    }

    "guardar rechaza un movimiento que dejaría el stock negativo" {
        runTest(dispatcher) {
            val fx = Fx()
            coEvery { fx.productos.obtenerPorId(1) } returns producto(id = 1, cantidad = 10)
            val vm = fx.vm()
            vm.iniciar(1)
            vm.onTipoChange("Devolución"); vm.onCantidadChange("20")   // se salta validarFormulario

            var listo = false
            vm.guardar("admin") { listo = true }
            advanceUntilIdle()

            vm.estado.value.errores.cantidad shouldBe "No hay stock suficiente (disponible: 10)"
            vm.estado.value.isLoading shouldBe false
            coVerify(exactly = 0) { fx.movimientos.insertar(any()) }
            coVerify(exactly = 0) { fx.productos.actualizar(any()) }
            listo shouldBe false
        }
    }

    // ---------- Notificación de stock bajo ----------

    "guardar avisa por notificación cuando la venta deja el stock bajo el mínimo" {
        runTest(dispatcher) {
            val fx = Fx()
            coEvery { fx.productos.obtenerPorId(1) } returns producto(id = 1, cantidad = 4, minima = 3)
            val vm = fx.vm()
            vm.iniciar(1)
            vm.onTipoChange("Venta"); vm.onCantidadChange("2")

            vm.guardar("admin") { }
            advanceUntilIdle()

            verify(exactly = 1) {
                NotificacionHelper.mostrarStockBajo(fx.app, 1L, "Filtro de aceite", 2, 3)
            }
        }
    }

    "guardar no avisa si el stock sigue sobre el mínimo" {
        runTest(dispatcher) {
            val fx = Fx()
            coEvery { fx.productos.obtenerPorId(1) } returns producto(id = 1, cantidad = 10, minima = 3)
            val vm = fx.vm()
            vm.iniciar(1)
            vm.onTipoChange("Venta"); vm.onCantidadChange("2")

            vm.guardar("admin") { }
            advanceUntilIdle()

            verify(exactly = 0) { NotificacionHelper.mostrarStockBajo(any(), any(), any(), any(), any()) }
        }
    }

    "debeAvisarStockBajo solo avisa a productos activos" {
        Fx().vm().debeAvisarStockBajo(10, 1, 3, "Inactivo") shouldBe false
        Fx().vm().debeAvisarStockBajo(10, 1, 3, "Descontinuado") shouldBe false
    }

    "debeAvisarStockBajo avisa al cruzar el mínimo hacia abajo" {
        val vm = Fx().vm()
        vm.debeAvisarStockBajo(4, 3, 3, "Activo") shouldBe true     // justo en el mínimo
        vm.debeAvisarStockBajo(10, 2, 3, "Activo") shouldBe true
        vm.debeAvisarStockBajo(10, 4, 3, "Activo") shouldBe false   // sigue sobre el mínimo
    }

    "debeAvisarStockBajo no repite el aviso si ya estaba bajo el mínimo, salvo al agotarse" {
        val vm = Fx().vm()
        vm.debeAvisarStockBajo(2, 1, 3, "Activo") shouldBe false    // ya estaba bajo, sigue bajo
        vm.debeAvisarStockBajo(2, 0, 3, "Activo") shouldBe true     // se agotó
        vm.debeAvisarStockBajo(0, 0, 3, "Activo") shouldBe false    // ya estaba agotado
        vm.debeAvisarStockBajo(2, 9, 3, "Activo") shouldBe false    // el stock subió
    }

    "filtrarPorProducto deja solo los movimientos de ese producto" {
        val lista = listOf(movimiento(id = 1, productoId = 1), movimiento(id = 2, productoId = 2), movimiento(id = 3, productoId = 1))
        Fx().vm().filtrarPorProducto(lista, 1).map { it.id } shouldBe listOf(1L, 3L)
    }
})
