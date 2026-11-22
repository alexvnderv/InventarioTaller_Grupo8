package com.example.camara.data.repository

import com.example.camara.data.remote.DbJsonDto
import com.example.camara.data.remote.ProveedorApi
import com.example.camara.data.remote.ProveedorDto
import com.example.camara.model.data.local.ProveedorDao
import com.example.camara.model.data.local.ProveedorEntity
import com.example.camara.proveedor
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.Runs
import io.mockk.slot
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import java.io.IOException

class ProveedorRepositoryTest : StringSpec({

    // Cada test crea sus propios mocks para que no se contaminen entre sí
    fun dao(): ProveedorDao = mockk<ProveedorDao>().also {
        every { it.obtenerTodos() } returns flowOf(emptyList())
        coEvery { it.insertar(any()) } just Runs
        coEvery { it.actualizar(any()) } just Runs
        coEvery { it.eliminar(any()) } just Runs
    }

    fun dto(codigo: String, nombre: String = "Nombre") =
        ProveedorDto(codigo = codigo, nombre = nombre, correo = "a@b.cl")

    "proveedores expone el Flow del DAO" {
        val flow = flowOf(listOf(proveedor()))
        val dao = mockk<ProveedorDao>()
        every { dao.obtenerTodos() } returns flow
        ProveedorRepository(dao, mockk()).proveedores shouldBe flow
    }

    "insertar, actualizar y eliminar delegan en el DAO" {
        runTest {
            val dao = dao()
            val repo = ProveedorRepository(dao, mockk())
            val p = proveedor()
            repo.insertar(p)
            repo.actualizar(p)
            repo.eliminar(p)
            coVerify(exactly = 1) { dao.insertar(p) }
            coVerify(exactly = 1) { dao.actualizar(p) }
            coVerify(exactly = 1) { dao.eliminar(p) }
        }
    }

    "obtenerPorId y contar devuelven lo que entrega el DAO" {
        runTest {
            val dao = dao()
            coEvery { dao.obtenerPorId(7) } returns proveedor(id = 7)
            coEvery { dao.obtenerPorId(99) } returns null
            coEvery { dao.contar() } returns 3
            val repo = ProveedorRepository(dao, mockk())
            repo.obtenerPorId(7)?.id shouldBe 7
            repo.obtenerPorId(99) shouldBe null
            repo.contar() shouldBe 3
        }
    }

    "sincronizar inserta los proveedores que no existen localmente" {
        runTest {
            val dao = dao()
            val api = mockk<ProveedorApi>()
            coEvery { api.obtenerDb() } returns DbJsonDto(listOf(dto("P010"), dto("P011")))
            coEvery { dao.obtenerPorCodigo(any()) } returns null

            val r = ProveedorRepository(dao, api).sincronizarDesdeApi()

            r shouldBe ResultadoSincronizacion(nuevos = 2, actualizados = 0)
            coVerify(exactly = 2) { dao.insertar(any()) }
            coVerify(exactly = 0) { dao.actualizar(any()) }
        }
    }

    "sincronizar actualiza los existentes conservando el id local" {
        runTest {
            val dao = dao()
            val api = mockk<ProveedorApi>()
            coEvery { api.obtenerDb() } returns DbJsonDto(listOf(dto("P001", "Nombre nuevo")))
            coEvery { dao.obtenerPorCodigo("P001") } returns proveedor(id = 42, codigo = "P001")
            val guardado = slot<ProveedorEntity>()
            coEvery { dao.actualizar(capture(guardado)) } just Runs

            val r = ProveedorRepository(dao, api).sincronizarDesdeApi()

            r shouldBe ResultadoSincronizacion(nuevos = 0, actualizados = 1)
            guardado.captured.id shouldBe 42
            guardado.captured.nombre shouldBe "Nombre nuevo"
            coVerify(exactly = 0) { dao.insertar(any()) }
        }
    }

    "sincronizar con datos mezclados cuenta nuevos y actualizados" {
        runTest {
            val dao = dao()
            val api = mockk<ProveedorApi>()
            coEvery { api.obtenerDb() } returns DbJsonDto(listOf(dto("P001"), dto("P099")))
            coEvery { dao.obtenerPorCodigo("P001") } returns proveedor(id = 1)
            coEvery { dao.obtenerPorCodigo("P099") } returns null

            ProveedorRepository(dao, api).sincronizarDesdeApi() shouldBe
                ResultadoSincronizacion(nuevos = 1, actualizados = 1)
        }
    }

    "sincronizar ignora los proveedores sin código o sin nombre" {
        runTest {
            val dao = dao()
            val api = mockk<ProveedorApi>()
            coEvery { api.obtenerDb() } returns
                DbJsonDto(listOf(dto(codigo = "  "), dto(codigo = "P5", nombre = ""), dto("P6")))
            coEvery { dao.obtenerPorCodigo(any()) } returns null

            ProveedorRepository(dao, api).sincronizarDesdeApi() shouldBe
                ResultadoSincronizacion(nuevos = 1, actualizados = 0)
        }
    }

    "sincronizar busca por código sin espacios sobrantes" {
        runTest {
            val dao = dao()
            val api = mockk<ProveedorApi>()
            coEvery { api.obtenerDb() } returns DbJsonDto(listOf(dto(" P001 ")))
            coEvery { dao.obtenerPorCodigo("P001") } returns null

            ProveedorRepository(dao, api).sincronizarDesdeApi()

            coVerify(exactly = 1) { dao.obtenerPorCodigo("P001") }
        }
    }

    "si la API falla, la excepción se propaga y no se toca la base local" {
        runTest {
            val dao = dao()
            val api = mockk<ProveedorApi>()
            coEvery { api.obtenerDb() } throws IOException("sin red")

            shouldThrow<IOException> { ProveedorRepository(dao, api).sincronizarDesdeApi() }

            coVerify(exactly = 0) { dao.insertar(any()) }
            coVerify(exactly = 0) { dao.actualizar(any()) }
        }
    }
})
