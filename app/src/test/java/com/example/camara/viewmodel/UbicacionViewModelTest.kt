package com.example.camara.viewmodel

import android.app.Application
import com.example.camara.data.repository.UbicacionRepository
import com.example.camara.model.data.local.UbicacionEntity
import com.example.camara.model.UbicacionErrores
import com.example.camara.ubicacion
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.longs.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class UbicacionViewModelTest : StringSpec({

    // viewModelScope usa Dispatchers.Main, que no existe en un test JVM: lo reemplazamos
    val dispatcher = StandardTestDispatcher()
    beforeSpec { Dispatchers.setMain(dispatcher) }
    afterSpec { Dispatchers.resetMain() }

    fun repo(): UbicacionRepository = mockk<UbicacionRepository>().also {
        every { it.ubicaciones } returns flowOf(emptyList())
        coEvery { it.insertar(any()) } just Runs
        coEvery { it.actualizar(any()) } just Runs
        coEvery { it.eliminar(any()) } just Runs
    }

    fun viewModel(r: UbicacionRepository = repo()) =
        UbicacionViewModel(mockk<Application>(relaxed = true), r)

    "ubicaciones expone el Flow del repositorio" {
        val flow = flowOf(listOf(ubicacion()))
        val r = mockk<UbicacionRepository>()
        every { r.ubicaciones } returns flow
        viewModel(r).ubicaciones shouldBe flow
    }

    "los callbacks onXChange actualizan cada campo" {
        val vm = viewModel()
        vm.onCodigoChange("A-1")
        vm.onZonaChange("Bodega B")
        vm.onEstanteChange("4")
        vm.onRepisaChange("2")
        vm.onPosicionChange("derecha")
        vm.onDescripcionChange("Cerca de la puerta")
        vm.onEstadoChange("Ocupada")
        with(vm.estado.value) {
            codigo shouldBe "A-1"
            zona shouldBe "Bodega B"
            estante shouldBe "4"
            repisa shouldBe "2"
            posicion shouldBe "derecha"
            descripcion shouldBe "Cerca de la puerta"
            estado shouldBe "Ocupada"
        }
    }

    "validarFormulario con todo vacío falla y marca los 4 campos obligatorios" {
        val vm = viewModel()
        vm.validarFormulario() shouldBe false
        vm.estado.value.errores shouldBe UbicacionErrores(
            codigo = "Campo obligatorio", zona = "Campo obligatorio",
            estante = "Campo obligatorio", repisa = "Campo obligatorio"
        )
    }

    "validarFormulario trata los espacios en blanco como vacío" {
        val vm = viewModel()
        vm.onCodigoChange("   ")
        vm.validarFormulario() shouldBe false
        vm.estado.value.errores.codigo shouldBe "Campo obligatorio"
    }

    "validarFormulario con los datos completos es válido y sin errores" {
        val vm = viewModel()
        vm.onCodigoChange("A-1"); vm.onZonaChange("Z"); vm.onEstanteChange("1"); vm.onRepisaChange("1")
        vm.validarFormulario() shouldBe true
        vm.estado.value.errores shouldBe UbicacionErrores()
    }

    "escribir en un campo borra solo el error de ese campo" {
        val vm = viewModel()
        vm.validarFormulario()
        vm.onZonaChange("Bodega")
        vm.estado.value.errores.zona shouldBe null
        vm.estado.value.errores.codigo shouldBe "Campo obligatorio"
    }

    "cargar copia los datos de la ubicación al formulario" {
        val vm = viewModel()
        vm.cargar(ubicacion(id = 7, posicion = "centro"))
        with(vm.estado.value) {
            id shouldBe 7
            codigo shouldBe "A-2-3"
            zona shouldBe "Bodega A"
            posicion shouldBe "centro"
        }
    }

    "nuevo deja el formulario limpio" {
        val vm = viewModel()
        vm.cargar(ubicacion(id = 7))
        vm.nuevo()
        vm.estado.value.id shouldBe 0
        vm.estado.value.codigo shouldBe ""
    }

    "guardar una ubicación nueva (id 0) inserta con los datos recortados" {
        runTest(dispatcher) {
            val r = repo()
            val guardada = slot<UbicacionEntity>()
            coEvery { r.insertar(capture(guardada)) } just Runs
            val vm = viewModel(r)
            vm.onCodigoChange("  A-1 "); vm.onZonaChange(" Z "); vm.onEstanteChange("1 "); vm.onRepisaChange(" 2")

            var listo = false
            vm.guardar { listo = true }
            advanceUntilIdle()

            guardada.captured.codigo shouldBe "A-1"
            guardada.captured.zona shouldBe "Z"
            guardada.captured.fechaActualizacion shouldBeGreaterThan 0L
            coVerify(exactly = 0) { r.actualizar(any()) }
            listo shouldBe true
        }
    }

    "guardar una ubicación existente (id distinto de 0) actualiza" {
        runTest(dispatcher) {
            val r = repo()
            val vm = viewModel(r)
            vm.cargar(ubicacion(id = 5))

            var listo = false
            vm.guardar { listo = true }
            advanceUntilIdle()

            coVerify(exactly = 1) { r.actualizar(match { it.id == 5L }) }
            coVerify(exactly = 0) { r.insertar(any()) }
            listo shouldBe true
        }
    }

    "eliminar delega en el repositorio" {
        runTest(dispatcher) {
            val r = repo()
            val u = ubicacion()
            viewModel(r).eliminar(u)
            advanceUntilIdle()
            coVerify(exactly = 1) { r.eliminar(u) }
        }
    }

    "texto devuelve 'Sin ubicación' si es null" {
        viewModel().texto(null) shouldBe "Sin ubicación"
    }

    "texto arma la descripción con y sin posición" {
        val vm = viewModel()
        vm.texto(ubicacion(posicion = "izquierda")) shouldBe "Bodega A, estante 2, repisa 3, posición izquierda"
        vm.texto(ubicacion(posicion = "")) shouldBe "Bodega A, estante 2, repisa 3"
    }

    "buscar encuentra por id y devuelve null si no existe o el id es null" {
        val vm = viewModel()
        val lista = listOf(ubicacion(id = 1), ubicacion(id = 2))
        vm.buscar(lista, 2)?.id shouldBe 2
        vm.buscar(lista, 9) shouldBe null
        vm.buscar(lista, null) shouldBe null
    }

    "los estados de ubicación disponibles son los 4 esperados" {
        viewModel().estadosUbicacion shouldBe
            listOf("Disponible", "Ocupada", "En reorganización", "Fuera de uso")
    }
})
