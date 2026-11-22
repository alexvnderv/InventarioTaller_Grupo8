package com.example.camara.viewmodel

import android.app.Application
import com.example.camara.data.repository.MovimientoRepository
import com.example.camara.model.ResumenPeriodo
import com.example.camara.movimiento
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.floats.shouldBeExactly
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import java.util.Calendar

class IndicadoresViewModelTest : StringSpec({

    val dia = 24 * 60 * 60 * 1000L

    fun viewModel(): IndicadoresViewModel {
        val repo = mockk<MovimientoRepository>()
        every { repo.movimientos } returns flowOf(emptyList())
        return IndicadoresViewModel(mockk<Application>(relaxed = true), repo)
    }

    // Medianoche de hoy, calculada igual que el ViewModel
    fun inicioDeHoy(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    "movimientos expone el Flow del repositorio" {
        val flow = flowOf(listOf(movimiento()))
        val repo = mockk<MovimientoRepository>()
        every { repo.movimientos } returns flow
        IndicadoresViewModel(mockk<Application>(relaxed = true), repo).movimientos shouldBe flow
    }

    "el período inicial es '7 días' y onPeriodoChange lo cambia" {
        val vm = viewModel()
        vm.estado.value.periodo shouldBe "7 días"
        vm.onPeriodoChange("Hoy")
        vm.estado.value.periodo shouldBe "Hoy"
    }

    "los períodos disponibles son Hoy, 7 días, 30 días y Todo" {
        viewModel().periodos shouldBe listOf("Hoy", "7 días", "30 días", "Todo")
    }

    // ---------- filtrarPorPeriodo ----------

    "filtrarPorPeriodo 'Hoy' deja solo los movimientos desde medianoche" {
        val vm = viewModel()
        val deHoy = movimiento(id = 1, fecha = System.currentTimeMillis())
        val deAyer = movimiento(id = 2, fecha = inicioDeHoy() - 1)
        vm.filtrarPorPeriodo(listOf(deHoy, deAyer), "Hoy").map { it.id } shouldBe listOf(1L)
    }

    "filtrarPorPeriodo '7 días' deja los de la última semana" {
        val vm = viewModel()
        val ahora = System.currentTimeMillis()
        val dentro = movimiento(id = 1, fecha = ahora - 6 * dia)
        val fuera = movimiento(id = 2, fecha = ahora - 8 * dia)
        vm.filtrarPorPeriodo(listOf(dentro, fuera), "7 días").map { it.id } shouldBe listOf(1L)
    }

    "filtrarPorPeriodo '30 días' deja los del último mes" {
        val vm = viewModel()
        val ahora = System.currentTimeMillis()
        val dentro = movimiento(id = 1, fecha = ahora - 29 * dia)
        val fuera = movimiento(id = 2, fecha = ahora - 31 * dia)
        vm.filtrarPorPeriodo(listOf(dentro, fuera), "30 días").map { it.id } shouldBe listOf(1L)
    }

    "filtrarPorPeriodo 'Todo' (o un valor desconocido) no filtra nada" {
        val vm = viewModel()
        val lista = listOf(movimiento(id = 1, fecha = 0), movimiento(id = 2, fecha = System.currentTimeMillis()))
        vm.filtrarPorPeriodo(lista, "Todo").size shouldBe 2
        vm.filtrarPorPeriodo(lista, "cualquier cosa").size shouldBe 2
    }

    // ---------- resumen ----------

    "resumen suma por tipo y cuenta todos los movimientos" {
        val lista = listOf(
            movimiento(tipo = "Venta", cantidad = 3),
            movimiento(tipo = "Venta", cantidad = 2),
            movimiento(tipo = "Consumo en servicio", cantidad = 4),
            movimiento(tipo = "Ingreso", cantidad = 10),
            movimiento(tipo = "Ajuste", cantidad = 99)      // no suma en ningún total, pero sí cuenta
        )
        viewModel().resumen(lista) shouldBe ResumenPeriodo(
            unidadesVendidas = 5, unidadesConsumidas = 4, unidadesIngresadas = 10, cantidadMovimientos = 5
        )
    }

    "resumen de una lista vacía es todo cero" {
        viewModel().resumen(emptyList()) shouldBe ResumenPeriodo()
    }

    // ---------- productosConMasMovimiento ----------

    "productosConMasMovimiento agrupa por producto, suma y ordena de mayor a menor" {
        val lista = listOf(
            movimiento(productoId = 1, nombre = "Filtro", tipo = "Venta", cantidad = 2),
            movimiento(productoId = 2, nombre = "Aceite", tipo = "Consumo en servicio", cantidad = 5),
            movimiento(productoId = 1, nombre = "Filtro", tipo = "Consumo en servicio", cantidad = 1)
        )
        val ranking = viewModel().productosConMasMovimiento(lista)
        ranking.map { it.nombre } shouldBe listOf("Aceite", "Filtro")
        ranking.map { it.unidades } shouldBe listOf(5, 3)
    }

    "productosConMasMovimiento ignora ingresos y ajustes" {
        val lista = listOf(
            movimiento(productoId = 1, tipo = "Ingreso", cantidad = 50),
            movimiento(productoId = 2, tipo = "Ajuste", cantidad = 50)
        )
        viewModel().productosConMasMovimiento(lista) shouldBe emptyList()
    }

    "productosConMasMovimiento limita el ranking a 5 por defecto o a la cantidad pedida" {
        val lista = (1L..7L).map { movimiento(productoId = it, nombre = "P$it", tipo = "Venta", cantidad = it.toInt()) }
        val vm = viewModel()
        vm.productosConMasMovimiento(lista).size shouldBe 5
        vm.productosConMasMovimiento(lista).first().nombre shouldBe "P7"
        vm.productosConMasMovimiento(lista, cantidad = 2).size shouldBe 2
    }

    // ---------- proporcion ----------

    "proporcion devuelve 0 si el máximo es 0 (evita dividir por cero)" {
        viewModel().proporcion(5, 0) shouldBeExactly 0f
    }

    "proporcion devuelve la fracción entre 0 y 1" {
        viewModel().proporcion(5, 10) shouldBeExactly 0.5f
        viewModel().proporcion(10, 10) shouldBeExactly 1f
    }
})
