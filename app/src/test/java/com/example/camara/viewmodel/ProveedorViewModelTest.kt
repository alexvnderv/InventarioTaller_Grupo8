package com.example.camara.viewmodel

import android.app.Application
import com.example.camara.data.repository.ProveedorRepository
import com.example.camara.data.repository.ResultadoSincronizacion
import com.example.camara.model.ProveedorErrores
import com.example.camara.model.data.local.ProveedorEntity
import com.example.camara.proveedor
import io.kotest.core.spec.style.StringSpec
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class ProveedorViewModelTest : StringSpec({

    val dispatcher = StandardTestDispatcher()
    beforeSpec { Dispatchers.setMain(dispatcher) }
    afterSpec { Dispatchers.resetMain() }

    fun repo(): ProveedorRepository = mockk<ProveedorRepository>().also {
        every { it.proveedores } returns flowOf(emptyList())
        coEvery { it.insertar(any()) } just Runs
        coEvery { it.actualizar(any()) } just Runs
        coEvery { it.eliminar(any()) } just Runs
    }

    fun viewModel(r: ProveedorRepository = repo()) =
        ProveedorViewModel(mockk<Application>(relaxed = true), r)

    // ---------- Formulario ----------

    "proveedores expone el Flow del repositorio" {
        val flow = flowOf(listOf(proveedor()))
        val r = mockk<ProveedorRepository>()
        every { r.proveedores } returns flow
        viewModel(r).proveedores shouldBe flow
    }

    "los callbacks onXChange actualizan cada campo" {
        val vm = viewModel()
        vm.onCodigoChange("P9"); vm.onNombreChange("Norte"); vm.onContactoChange("Luis")
        vm.onCorreoChange("l@n.cl"); vm.onTelefonoChange("123"); vm.onCategoriasChange("Frenos")
        vm.onActivoChange(false); vm.onObservacionesChange("nota")
        with(vm.estado.value) {
            codigo shouldBe "P9"; nombre shouldBe "Norte"; contacto shouldBe "Luis"
            correo shouldBe "l@n.cl"; telefono shouldBe "123"; categorias shouldBe "Frenos"
            activo shouldBe false; observaciones shouldBe "nota"
        }
    }

    "validarFormulario con todo vacío marca código, nombre y correo" {
        val vm = viewModel()
        vm.validarFormulario() shouldBe false
        vm.estado.value.errores shouldBe ProveedorErrores(
            codigo = "Campo obligatorio", nombre = "Campo obligatorio", correo = "Correo inválido"
        )
    }

    "validarFormulario rechaza un correo sin @" {
        val vm = viewModel()
        vm.onCodigoChange("P1"); vm.onNombreChange("Andes"); vm.onCorreoChange("sin-arroba")
        vm.validarFormulario() shouldBe false
        vm.estado.value.errores.correo shouldBe "Correo inválido"
        vm.estado.value.errores.codigo shouldBe null
    }

    "validarFormulario con datos correctos es válido" {
        val vm = viewModel()
        vm.onCodigoChange("P1"); vm.onNombreChange("Andes"); vm.onCorreoChange("a@b.cl")
        vm.validarFormulario() shouldBe true
        vm.estado.value.errores shouldBe ProveedorErrores()
    }

    "escribir en un campo borra su error" {
        val vm = viewModel()
        vm.validarFormulario()
        vm.onCodigoChange("P1"); vm.onNombreChange("A"); vm.onCorreoChange("a@b")
        vm.estado.value.errores shouldBe ProveedorErrores()
    }

    "cargar copia el proveedor al formulario y nuevo lo limpia" {
        val vm = viewModel()
        vm.cargar(proveedor(id = 4, codigo = "P4", nombre = "Sur"))
        vm.estado.value.id shouldBe 4
        vm.estado.value.nombre shouldBe "Sur"
        vm.nuevo()
        vm.estado.value.id shouldBe 0
        vm.estado.value.nombre shouldBe ""
    }

    // ---------- Guardar / eliminar ----------

    "guardar un proveedor nuevo inserta con los datos recortados" {
        runTest(dispatcher) {
            val r = repo()
            val guardado = slot<ProveedorEntity>()
            coEvery { r.insertar(capture(guardado)) } just Runs
            val vm = viewModel(r)
            vm.onCodigoChange(" P1 "); vm.onNombreChange(" Andes "); vm.onCorreoChange(" a@b.cl ")

            var listo = false
            vm.guardar { listo = true }
            advanceUntilIdle()

            guardado.captured.codigo shouldBe "P1"
            guardado.captured.nombre shouldBe "Andes"
            guardado.captured.correo shouldBe "a@b.cl"
            coVerify(exactly = 0) { r.actualizar(any()) }
            listo shouldBe true
        }
    }

    "guardar un proveedor existente actualiza" {
        runTest(dispatcher) {
            val r = repo()
            val vm = viewModel(r)
            vm.cargar(proveedor(id = 3))

            vm.guardar { }
            advanceUntilIdle()

            coVerify(exactly = 1) { r.actualizar(match { it.id == 3L }) }
            coVerify(exactly = 0) { r.insertar(any()) }
        }
    }

    "eliminar delega en el repositorio" {
        runTest(dispatcher) {
            val r = repo()
            val p = proveedor()
            viewModel(r).eliminar(p)
            advanceUntilIdle()
            coVerify(exactly = 1) { r.eliminar(p) }
        }
    }

    "nombre devuelve el del proveedor o 'Sin proveedor'" {
        val vm = viewModel()
        val lista = listOf(proveedor(id = 1, nombre = "Andes"), proveedor(id = 2, nombre = "Sur"))
        vm.nombre(lista, 2) shouldBe "Sur"
        vm.nombre(lista, 99) shouldBe "Sin proveedor"
        vm.nombre(lista, null) shouldBe "Sin proveedor"
    }

    // ---------- Sincronización con la API ----------

    "sincronizar con éxito informa cuántos son nuevos y cuántos actualizados" {
        runTest(dispatcher) {
            val r = repo()
            coEvery { r.sincronizarDesdeApi() } returns ResultadoSincronizacion(2, 1)
            val vm = viewModel(r)

            vm.sincronizarDesdeApi()
            advanceUntilIdle()

            vm.mensajeApi.value shouldBe "API: 2 nuevos, 1 actualizados"
            vm.sincronizando.value shouldBe false
        }
    }

    "sincronizar sin conexión (IOException) mantiene los datos locales y avisa" {
        runTest(dispatcher) {
            val r = repo()
            coEvery { r.sincronizarDesdeApi() } throws IOException("sin red")
            val vm = viewModel(r)

            vm.sincronizarDesdeApi()
            advanceUntilIdle()

            vm.mensajeApi.value shouldBe "Sin conexión: se mantienen los proveedores locales"
            vm.sincronizando.value shouldBe false
        }
    }

    "sincronizar con otro error informa el mensaje de la excepción" {
        runTest(dispatcher) {
            val r = repo()
            coEvery { r.sincronizarDesdeApi() } throws IllegalStateException("boom")
            val vm = viewModel(r)

            vm.sincronizarDesdeApi()
            advanceUntilIdle()

            vm.mensajeApi.value shouldBe "No se pudo consultar la API (boom)"
            vm.sincronizando.value shouldBe false
        }
    }

    "no se lanza una segunda sincronización mientras hay una en curso" {
        runTest(dispatcher) {
            val r = repo()
            coEvery { r.sincronizarDesdeApi() } coAnswers {
                delay(1_000)
                ResultadoSincronizacion(1, 0)
            }
            val vm = viewModel(r)

            vm.sincronizarDesdeApi()
            runCurrent()
            vm.sincronizando.value shouldBe true

            vm.sincronizarDesdeApi()   // se ignora porque ya está sincronizando
            advanceUntilIdle()

            coVerify(exactly = 1) { r.sincronizarDesdeApi() }
            vm.sincronizando.value shouldBe false
        }
    }

    "mensajeApiMostrado limpia el mensaje" {
        runTest(dispatcher) {
            val r = repo()
            coEvery { r.sincronizarDesdeApi() } returns ResultadoSincronizacion(0, 0)
            val vm = viewModel(r)
            vm.sincronizarDesdeApi()
            advanceUntilIdle()
            vm.mensajeApi.value shouldBe "API: 0 nuevos, 0 actualizados"

            vm.mensajeApiMostrado()

            vm.mensajeApi.value shouldBe null
        }
    }
})
