package com.example.camara.viewmodel

import android.app.Application
import com.example.camara.data.repository.MovimientoRepository
import com.example.camara.data.repository.ProductoRepository
import com.example.camara.data.repository.ProveedorRepository
import com.example.camara.data.repository.UbicacionRepository
import com.example.camara.model.ProductoErrores
import com.example.camara.model.data.local.DatosIniciales
import com.example.camara.model.data.local.ProductoEntity
import com.example.camara.producto
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.longs.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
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
class ProductoViewModelTest : StringSpec({

    val dispatcher = StandardTestDispatcher()
    beforeSpec { Dispatchers.setMain(dispatcher) }
    afterSpec { Dispatchers.resetMain() }

    // Los 4 repositorios falsos. Por defecto la base "tiene datos", así que el init no siembra nada
    class Fx(vacia: Boolean = false) {
        val productos = mockk<ProductoRepository>()
        val proveedores = mockk<ProveedorRepository>()
        val ubicaciones = mockk<UbicacionRepository>()
        val movimientos = mockk<MovimientoRepository>()

        init {
            every { productos.productos } returns flowOf(emptyList())
            coEvery { productos.contar() } returns if (vacia) 0 else 5
            coEvery { proveedores.contar() } returns if (vacia) 0 else 2
            coEvery { ubicaciones.contar() } returns if (vacia) 0 else 2
            coEvery { productos.insertar(any()) } just Runs
            coEvery { productos.actualizar(any()) } just Runs
            coEvery { productos.eliminar(any()) } just Runs
            coEvery { productos.existeCodigo(any(), any()) } returns false
            coEvery { proveedores.insertar(any()) } just Runs
            coEvery { ubicaciones.insertar(any()) } just Runs
            coEvery { movimientos.insertar(any()) } just Runs
        }

        fun vm() = ProductoViewModel(
            mockk<Application>(relaxed = true), productos, proveedores, ubicaciones, movimientos
        )
    }

    // Llena el formulario con datos válidos
    fun ProductoViewModel.llenarValido() {
        onCodigoChange(" F9 "); onNombreChange(" Filtro "); onCategoriaChange(" Filtros ")
        onCantidadChange("4"); onExistenciaMinimaChange("2"); onExistenciaObjetivoChange("8")
    }

    // ---------- Carga de datos iniciales (init) ----------

    "con la base vacía carga los datos de ejemplo en los 4 repositorios" {
        runTest(dispatcher) {
            val fx = Fx(vacia = true)
            fx.vm()
            advanceUntilIdle()

            coVerify(exactly = DatosIniciales.proveedores().size) { fx.proveedores.insertar(any()) }
            coVerify(exactly = DatosIniciales.ubicaciones(0).size) { fx.ubicaciones.insertar(any()) }
            coVerify(exactly = DatosIniciales.productos(0).size) { fx.productos.insertar(any()) }
            coVerify(exactly = DatosIniciales.movimientos(0).size) { fx.movimientos.insertar(any()) }
        }
    }

    "si ya hay productos no vuelve a sembrar datos" {
        runTest(dispatcher) {
            val fx = Fx(vacia = false)
            fx.vm()
            advanceUntilIdle()

            coVerify(exactly = 0) { fx.proveedores.insertar(any()) }
            coVerify(exactly = 0) { fx.productos.insertar(any()) }
            coVerify(exactly = 0) { fx.movimientos.insertar(any()) }
        }
    }

    "si solo los productos están vacíos pero hay proveedores tampoco siembra" {
        runTest(dispatcher) {
            val fx = Fx(vacia = true)
            coEvery { fx.proveedores.contar() } returns 1
            fx.vm()
            advanceUntilIdle()

            coVerify(exactly = 0) { fx.productos.insertar(any()) }
        }
    }

    "productos expone el Flow del repositorio" {
        val fx = Fx()
        val flow = flowOf(listOf(producto()))
        every { fx.productos.productos } returns flow
        fx.vm().productos shouldBe flow
    }

    // ---------- Formulario ----------

    "los callbacks onXChange actualizan cada campo" {
        val vm = Fx().vm()
        vm.onCodigoChange("C"); vm.onNombreChange("N"); vm.onDescripcionChange("D")
        vm.onCategoriaChange("Cat"); vm.onMarcaChange("M"); vm.onUnidadMedidaChange("Litro")
        vm.onCantidadChange("1"); vm.onExistenciaMinimaChange("2"); vm.onExistenciaObjetivoChange("3")
        vm.onPrecioCompraChange("4"); vm.onPrecioVentaChange("5"); vm.onEstadoChange("Inactivo")
        vm.onProveedorChange(8); vm.onUbicacionChange(9)
        with(vm.estado.value) {
            codigo shouldBe "C"; nombre shouldBe "N"; descripcion shouldBe "D"; categoria shouldBe "Cat"
            marca shouldBe "M"; unidadMedida shouldBe "Litro"; cantidad shouldBe "1"
            existenciaMinima shouldBe "2"; existenciaObjetivo shouldBe "3"
            precioCompra shouldBe "4"; precioVenta shouldBe "5"; estado shouldBe "Inactivo"
            proveedorId shouldBe 8L; ubicacionId shouldBe 9L
        }
    }

    "nuevo deja el formulario en blanco con valores por defecto" {
        val vm = Fx().vm()
        vm.cargar(producto(id = 3))
        vm.nuevo()
        with(vm.estado.value) {
            id shouldBe 0L; codigo shouldBe ""; unidadMedida shouldBe "Unidad"; estado shouldBe "Activo"
            proveedorId shouldBe null; errores shouldBe ProductoErrores()
        }
    }

    "nuevoConCodigo parte de un formulario nuevo con el código recortado" {
        val vm = Fx().vm()
        vm.cargar(producto(id = 3))
        vm.nuevoConCodigo("  Q77 ")
        vm.estado.value.id shouldBe 0L
        vm.estado.value.codigo shouldBe "Q77"
        vm.estado.value.nombre shouldBe ""
    }

    "cargar copia el producto al formulario convirtiendo los números a texto" {
        val vm = Fx().vm()
        vm.cargar(producto(id = 3, codigo = "X1", cantidad = 7, minima = 2, objetivo = 9, proveedorId = 4, ubicacionId = 5))
        with(vm.estado.value) {
            id shouldBe 3L; codigo shouldBe "X1"; cantidad shouldBe "7"
            existenciaMinima shouldBe "2"; existenciaObjetivo shouldBe "9"
            precioCompra shouldBe "1000"; precioVenta shouldBe "2000"
            proveedorId shouldBe 4L; ubicacionId shouldBe 5L
        }
    }

    // ---------- Validación ----------

    "validarFormulario con todo vacío marca los campos obligatorios y numéricos" {
        val vm = Fx().vm()
        vm.validarFormulario() shouldBe false
        with(vm.estado.value.errores) {
            codigo shouldBe "Campo obligatorio"
            nombre shouldBe "Campo obligatorio"
            categoria shouldBe "Campo obligatorio"
            cantidad shouldBe "Debe ser un número mayor o igual a 0"
            existenciaMinima shouldBe "Debe ser un número mayor o igual a 0"
            existenciaObjetivo shouldBe "Debe ser un número mayor o igual al mínimo"
            precioCompra shouldBe null     // el precio vacío es válido (queda en 0)
            precioVenta shouldBe null
        }
    }

    "validarFormulario con datos válidos pasa y no deja errores" {
        val vm = Fx().vm()
        vm.llenarValido()
        vm.validarFormulario() shouldBe true
        vm.estado.value.errores shouldBe ProductoErrores()
    }

    "validarFormulario rechaza cantidad negativa o no numérica" {
        val vm = Fx().vm()
        vm.llenarValido()
        vm.onCantidadChange("-1")
        vm.validarFormulario() shouldBe false
        vm.estado.value.errores.cantidad shouldNotBe null
        vm.onCantidadChange("abc")
        vm.validarFormulario() shouldBe false
        vm.estado.value.errores.cantidad shouldNotBe null
    }

    "validarFormulario rechaza un objetivo menor que el mínimo pero acepta uno igual" {
        val vm = Fx().vm()
        vm.llenarValido()
        vm.onExistenciaMinimaChange("5"); vm.onExistenciaObjetivoChange("4")
        vm.validarFormulario() shouldBe false
        vm.estado.value.errores.existenciaObjetivo shouldBe "Debe ser un número mayor o igual al mínimo"
        vm.onExistenciaObjetivoChange("5")
        vm.validarFormulario() shouldBe true
    }

    "validarFormulario rechaza mínimo negativo" {
        val vm = Fx().vm()
        vm.llenarValido()
        vm.onExistenciaMinimaChange("-2")
        vm.validarFormulario() shouldBe false
        vm.estado.value.errores.existenciaMinima shouldNotBe null
    }

    "validarFormulario valida los precios: vacío o 0 sí, negativo o texto no" {
        val vm = Fx().vm()
        vm.llenarValido()
        vm.onPrecioCompraChange("0"); vm.onPrecioVentaChange("")
        vm.validarFormulario() shouldBe true
        vm.onPrecioCompraChange("-5")
        vm.validarFormulario() shouldBe false
        vm.estado.value.errores.precioCompra shouldNotBe null
        vm.onPrecioCompraChange("10"); vm.onPrecioVentaChange("abc")
        vm.validarFormulario() shouldBe false
        vm.estado.value.errores.precioVenta shouldNotBe null
    }

    "escribir en un campo borra su error" {
        val vm = Fx().vm()
        vm.validarFormulario()
        vm.onCodigoChange("A"); vm.onNombreChange("B"); vm.onCategoriaChange("C")
        vm.onCantidadChange("1"); vm.onExistenciaMinimaChange("1"); vm.onExistenciaObjetivoChange("1")
        vm.onPrecioCompraChange("1"); vm.onPrecioVentaChange("1")
        vm.estado.value.errores shouldBe ProductoErrores()
    }

    // ---------- Guardar ----------

    "guardar un producto nuevo inserta con datos recortados y fechas correctas" {
        runTest(dispatcher) {
            val fx = Fx()
            val guardado = slot<ProductoEntity>()
            coEvery { fx.productos.insertar(capture(guardado)) } just Runs
            val vm = fx.vm()
            vm.llenarValido()
            vm.onUbicacionChange(3)

            var listo = false
            vm.guardar { listo = true }
            advanceUntilIdle()

            with(guardado.captured) {
                codigo shouldBe "F9"; nombre shouldBe "Filtro"; categoria shouldBe "Filtros"
                cantidad shouldBe 4; existenciaMinima shouldBe 2; existenciaObjetivo shouldBe 8
                precioCompra shouldBe 0; precioVenta shouldBe 0          // precios vacíos -> 0
                (fechaUltimoIngreso ?: 0L) shouldBeGreaterThan 0L        // cantidad inicial > 0
                (fechaCambioUbicacion ?: 0L) shouldBeGreaterThan 0L      // tiene ubicación
            }
            coVerify(exactly = 1) { fx.productos.existeCodigo("F9", 0) }
            vm.estado.value.isLoading shouldBe false
            listo shouldBe true
        }
    }

    "guardar con cantidad inicial 0 y sin ubicación no registra esas fechas" {
        runTest(dispatcher) {
            val fx = Fx()
            val guardado = slot<ProductoEntity>()
            coEvery { fx.productos.insertar(capture(guardado)) } just Runs
            val vm = fx.vm()
            vm.llenarValido()
            vm.onCantidadChange("0")

            vm.guardar { }
            advanceUntilIdle()

            guardado.captured.fechaUltimoIngreso shouldBe null
            guardado.captured.fechaCambioUbicacion shouldBe null
        }
    }

    "guardar con un código repetido no inserta y muestra el error" {
        runTest(dispatcher) {
            val fx = Fx()
            coEvery { fx.productos.existeCodigo("F9", 0) } returns true
            val vm = fx.vm()
            vm.llenarValido()

            var listo = false
            vm.guardar { listo = true }
            advanceUntilIdle()

            coVerify(exactly = 0) { fx.productos.insertar(any()) }
            vm.estado.value.errores.codigo shouldBe "Ya existe un producto con este código"
            vm.estado.value.isLoading shouldBe false
            listo shouldBe false
        }
    }

    "guardar una edición conserva la cantidad y actualiza la fecha solo si cambió la ubicación" {
        runTest(dispatcher) {
            val fx = Fx()
            val anterior = producto(id = 5, cantidad = 20, ubicacionId = 1)
                .copy(fechaCambioUbicacion = 111L, fechaUltimoIngreso = 222L)
            coEvery { fx.productos.obtenerPorId(5) } returns anterior
            val guardado = slot<ProductoEntity>()
            coEvery { fx.productos.actualizar(capture(guardado)) } just Runs
            val vm = fx.vm()
            vm.cargar(anterior)
            vm.onNombreChange("Nombre editado")

            // misma ubicación -> se conserva la fecha anterior
            vm.guardar { }
            advanceUntilIdle()
            guardado.captured.nombre shouldBe "Nombre editado"
            guardado.captured.cantidad shouldBe 20
            guardado.captured.fechaCambioUbicacion shouldBe 111L
            guardado.captured.fechaUltimoIngreso shouldBe 222L

            // otra ubicación -> fecha nueva
            vm.onUbicacionChange(2)
            vm.guardar { }
            advanceUntilIdle()
            (guardado.captured.fechaCambioUbicacion ?: 0L) shouldBeGreaterThan 111L
            guardado.captured.ubicacionId shouldBe 2L
            coVerify(exactly = 0) { fx.productos.insertar(any()) }
        }
    }

    "guardar una edición de un producto que ya no existe no actualiza ni avisa" {
        runTest(dispatcher) {
            val fx = Fx()
            coEvery { fx.productos.obtenerPorId(5) } returns null
            val vm = fx.vm()
            vm.cargar(producto(id = 5))

            var listo = false
            vm.guardar { listo = true }
            advanceUntilIdle()

            coVerify(exactly = 0) { fx.productos.actualizar(any()) }
            vm.estado.value.isLoading shouldBe false   // el botón no queda cargando para siempre
            listo shouldBe false
        }
    }

    "eliminar delega en el repositorio" {
        runTest(dispatcher) {
            val fx = Fx()
            val p = producto()
            fx.vm().eliminar(p)
            advanceUntilIdle()
            coVerify(exactly = 1) { fx.productos.eliminar(p) }
        }
    }

    // ---------- Búsqueda, filtros y utilidades ----------

    "seleccionar y los cambios de búsqueda y filtros actualizan el estado" {
        val vm = Fx().vm()
        vm.seleccionar(9)
        vm.onBusquedaChange("fil")
        vm.onFiltroCategoriaChange("Frenos")
        vm.onFiltroProveedorChange(2)
        with(vm.estado.value) {
            seleccionadoId shouldBe 9L; busqueda shouldBe "fil"
            filtroCategoria shouldBe "Frenos"; filtroProveedorId shouldBe 2L
        }
    }

    "filtrar por texto busca en nombre y código sin distinguir mayúsculas" {
        val vm = Fx().vm()
        val lista = listOf(
            producto(id = 1, codigo = "F001", nombre = "Filtro de aceite"),
            producto(id = 2, codigo = "L002", nombre = "Aceite 5W30")
        )
        vm.onBusquedaChange("  ACEITE ")
        vm.filtrar(lista, vm.estado.value).map { it.id } shouldBe listOf(1L, 2L)
        vm.onBusquedaChange("l002")
        vm.filtrar(lista, vm.estado.value).map { it.id } shouldBe listOf(2L)
    }

    "filtrar por categoría y proveedor, solos o combinados" {
        val vm = Fx().vm()
        val lista = listOf(
            producto(id = 1, categoria = "Filtros", proveedorId = 1),
            producto(id = 2, categoria = "Filtros", proveedorId = 2),
            producto(id = 3, categoria = "Frenos", proveedorId = 2)
        )
        vm.onFiltroCategoriaChange("Filtros")
        vm.filtrar(lista, vm.estado.value).map { it.id } shouldBe listOf(1L, 2L)
        vm.onFiltroProveedorChange(2)
        vm.filtrar(lista, vm.estado.value).map { it.id } shouldBe listOf(2L)
        vm.onFiltroCategoriaChange(null)
        vm.filtrar(lista, vm.estado.value).map { it.id } shouldBe listOf(2L, 3L)
    }

    "sin filtros ni texto, filtrar devuelve toda la lista" {
        val vm = Fx().vm()
        val lista = listOf(producto(id = 1), producto(id = 2))
        vm.filtrar(lista, vm.estado.value).size shouldBe 2
    }

    "categorias devuelve las categorías sin repetir y ordenadas" {
        val lista = listOf(producto(categoria = "Frenos"), producto(categoria = "Filtros"), producto(categoria = "Frenos"))
        Fx().vm().categorias(lista) shouldBe listOf("Filtros", "Frenos")
    }

    "estadoStock distingue Agotado, Bajo el mínimo y Disponible" {
        val vm = Fx().vm()
        vm.estadoStock(producto(cantidad = 0, minima = 3)) shouldBe "Agotado"
        vm.estadoStock(producto(cantidad = 3, minima = 3)) shouldBe "Bajo el mínimo"
        vm.estadoStock(producto(cantidad = 4, minima = 3)) shouldBe "Disponible"
    }

    "contarBajoMinimo cuenta solo productos activos en o bajo su mínimo" {
        val lista = listOf(
            producto(id = 1, cantidad = 1, minima = 3),                       // cuenta
            producto(id = 2, cantidad = 3, minima = 3),                       // cuenta (igual al mínimo)
            producto(id = 3, cantidad = 9, minima = 3),                       // no
            producto(id = 4, cantidad = 0, minima = 3, estado = "Inactivo")   // no: inactivo
        )
        Fx().vm().contarBajoMinimo(lista) shouldBe 2
    }

    "estadosProducto ofrece Activo, Inactivo y Descontinuado" {
        Fx().vm().estadosProducto shouldBe listOf("Activo", "Inactivo", "Descontinuado")
    }
})
