package com.example.camara.viewmodel

import androidx.lifecycle.viewModelScope
import com.example.camara.data.model.Credential
import com.example.camara.data.model.Rol
import com.example.camara.model.SesionUiState
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class SesionViewModelTest : StringSpec({

    val dispatcher = StandardTestDispatcher()
    beforeSpec { Dispatchers.setMain(dispatcher) }
    afterSpec { Dispatchers.resetMain() }

    val propietario = Credential("admin", "h1", Rol.PROPIETARIO)
    val operador = Credential("operador", "h2", Rol.OPERADOR)
    val inactividad = SesionViewModel.TIEMPO_INACTIVIDAD_MS

    // Reloj falso que controlamos a mano: así no hay que esperar 2 minutos reales
    class Reloj(var ahora: Long = 1_000L) {
        val lectura: () -> Long = { ahora }
    }

    // SesionViewModel tiene un bucle infinito que revisa la inactividad cada 5 s. Si no se cancela,
    // runTest intentaría ejecutarlo para siempre: por eso cada test lo cancela al terminar (finally).
    fun sesionTest(reloj: Reloj = Reloj(), cuerpo: suspend TestScope.(SesionViewModel) -> Unit) =
        runTest(dispatcher) {
            val vm = SesionViewModel(reloj.lectura)
            try {
                cuerpo(vm)
            } finally {
                vm.viewModelScope.cancel()
            }
        }

    "al inicio nadie ha iniciado sesión" {
        sesionTest { vm -> vm.estado.value shouldBe SesionUiState() }
    }

    "iniciar guarda el usuario, el rol y la hora de la última actividad" {
        sesionTest(Reloj(5_000L)) { vm ->
            vm.iniciar(propietario)
            with(vm.estado.value) {
                usuario shouldBe "admin"
                rol shouldBe Rol.PROPIETARIO
                ultimaActividad shouldBe 5_000L
                bloqueadaPorInactividad shouldBe false
            }
        }
    }

    "cerrar borra la sesión" {
        sesionTest { vm ->
            vm.iniciar(propietario)
            vm.cerrar()
            vm.estado.value shouldBe SesionUiState()
        }
    }

    "registrarActividad actualiza la hora de la última actividad" {
        val reloj = Reloj(1_000L)
        sesionTest(reloj) { vm ->
            vm.iniciar(operador)
            reloj.ahora = 9_000L
            vm.registrarActividad()
            vm.estado.value.ultimaActividad shouldBe 9_000L
        }
    }

    // ---------- Permisos por rol ----------

    "el propietario tiene todos los permisos" {
        sesionTest { vm ->
            vm.iniciar(propietario)
            vm.esPropietario() shouldBe true
            vm.puedeAdministrarProductos() shouldBe true
            vm.puedeVerPrecios() shouldBe true
            vm.puedeAdministrarUbicaciones() shouldBe true
            vm.puedeAdministrarCompras() shouldBe true
        }
    }

    "el operador no puede administrar ni ver precios" {
        sesionTest { vm ->
            vm.iniciar(operador)
            vm.esPropietario() shouldBe false
            vm.puedeAdministrarProductos() shouldBe false
            vm.puedeVerPrecios() shouldBe false
            vm.puedeAdministrarUbicaciones() shouldBe false
            vm.puedeAdministrarCompras() shouldBe false
        }
    }

    "sin sesión iniciada no hay permisos" {
        sesionTest { vm -> vm.esPropietario() shouldBe false }
    }

    "el operador solo puede registrar ingresos, ventas y consumos" {
        sesionTest { vm ->
            val todos = listOf("Ingreso", "Venta", "Consumo en servicio", "Ajuste", "Devolución")
            vm.iniciar(operador)
            vm.tiposMovimientoPermitidos(todos) shouldBe listOf("Ingreso", "Venta", "Consumo en servicio")
            vm.iniciar(propietario)
            vm.tiposMovimientoPermitidos(todos) shouldBe todos
        }
    }

    // ---------- Bloqueo por inactividad ----------

    "tras 2 minutos sin actividad la sesión se bloquea y se limpian los datos" {
        val reloj = Reloj()
        sesionTest(reloj) { vm ->
            vm.iniciar(propietario)

            reloj.ahora += inactividad               // pasan 2 minutos sin tocar nada
            advanceTimeBy(5_001); runCurrent()       // el vigilante revisa cada 5 s

            with(vm.estado.value) {
                bloqueadaPorInactividad shouldBe true
                rol shouldBe null
                usuario shouldBe ""
                mensaje!! shouldContain "inactividad"
            }
        }
    }

    "un milisegundo antes del límite la sesión sigue abierta" {
        val reloj = Reloj()
        sesionTest(reloj) { vm ->
            vm.iniciar(propietario)

            reloj.ahora += inactividad - 1
            advanceTimeBy(5_001); runCurrent()

            vm.estado.value.bloqueadaPorInactividad shouldBe false
            vm.estado.value.rol shouldBe Rol.PROPIETARIO
        }
    }

    "registrar actividad evita el bloqueo" {
        val reloj = Reloj()
        sesionTest(reloj) { vm ->
            vm.iniciar(propietario)

            reloj.ahora += inactividad - 1
            vm.registrarActividad()                  // el usuario tocó la pantalla
            reloj.ahora += inactividad - 1
            advanceTimeBy(5_001); runCurrent()

            vm.estado.value.bloqueadaPorInactividad shouldBe false
        }
    }

    "sin sesión iniciada no se bloquea nada aunque pase el tiempo" {
        val reloj = Reloj()
        sesionTest(reloj) { vm ->
            reloj.ahora += inactividad * 10
            advanceTimeBy(5_001); runCurrent()

            vm.estado.value shouldBe SesionUiState()
        }
    }

    "bloqueoAtendido apaga la bandera y limpiarMensaje borra el mensaje" {
        val reloj = Reloj()
        sesionTest(reloj) { vm ->
            vm.iniciar(propietario)
            reloj.ahora += inactividad
            advanceTimeBy(5_001); runCurrent()
            vm.estado.value.bloqueadaPorInactividad shouldBe true

            vm.bloqueoAtendido()
            vm.estado.value.bloqueadaPorInactividad shouldBe false
            vm.estado.value.mensaje!! shouldContain "inactividad"

            vm.limpiarMensaje()
            vm.estado.value.mensaje shouldBe null
        }
    }
})
