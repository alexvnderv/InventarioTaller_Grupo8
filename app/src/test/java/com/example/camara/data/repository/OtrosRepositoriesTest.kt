package com.example.camara.data.repository

import com.example.camara.model.data.local.MovimientoDao
import com.example.camara.model.data.local.SolicitudDao
import com.example.camara.model.data.local.UbicacionDao
import com.example.camara.movimiento
import com.example.camara.solicitud
import com.example.camara.ubicacion
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest

// Repositorios que son delegadores simples hacia su DAO: Movimiento, Ubicacion y Solicitud
class OtrosRepositoriesTest : StringSpec({

    // ---------- MovimientoRepository ----------

    "MovimientoRepository expone el Flow del DAO e inserta" {
        runTest {
            val flow = flowOf(listOf(movimiento()))
            val dao = mockk<MovimientoDao>()
            every { dao.obtenerTodos() } returns flow
            coEvery { dao.insertar(any()) } just Runs

            val repo = MovimientoRepository(dao)
            repo.movimientos shouldBe flow
            val m = movimiento()
            repo.insertar(m)
            coVerify(exactly = 1) { dao.insertar(m) }
        }
    }

    // ---------- UbicacionRepository ----------

    "UbicacionRepository expone el Flow del DAO" {
        val flow = flowOf(listOf(ubicacion()))
        val dao = mockk<UbicacionDao>()
        every { dao.obtenerTodas() } returns flow
        UbicacionRepository(dao).ubicaciones shouldBe flow
    }

    "UbicacionRepository inserta, actualiza, elimina y cuenta usando el DAO" {
        runTest {
            val dao = mockk<UbicacionDao>()
            every { dao.obtenerTodas() } returns flowOf(emptyList())
            coEvery { dao.insertar(any()) } just Runs
            coEvery { dao.actualizar(any()) } just Runs
            coEvery { dao.eliminar(any()) } just Runs
            coEvery { dao.contar() } returns 4

            val repo = UbicacionRepository(dao)
            val u = ubicacion()
            repo.insertar(u)
            repo.actualizar(u)
            repo.eliminar(u)
            repo.contar() shouldBe 4
            coVerify(exactly = 1) { dao.insertar(u) }
            coVerify(exactly = 1) { dao.actualizar(u) }
            coVerify(exactly = 1) { dao.eliminar(u) }
        }
    }

    // ---------- SolicitudRepository ----------

    "SolicitudRepository expone el Flow del DAO" {
        val flow = flowOf(listOf(solicitud()))
        val dao = mockk<SolicitudDao>()
        every { dao.obtenerTodas() } returns flow
        SolicitudRepository(dao).solicitudes shouldBe flow
    }

    "SolicitudRepository inserta, actualiza y obtiene la última de un proveedor" {
        runTest {
            val dao = mockk<SolicitudDao>()
            every { dao.obtenerTodas() } returns flowOf(emptyList())
            coEvery { dao.insertar(any()) } just Runs
            coEvery { dao.actualizar(any()) } just Runs
            coEvery { dao.obtenerUltima(1) } returns solicitud(id = 9, proveedorId = 1)
            coEvery { dao.obtenerUltima(2) } returns null

            val repo = SolicitudRepository(dao)
            val s = solicitud()
            repo.insertar(s)
            repo.actualizar(s)
            repo.obtenerUltima(1)?.id shouldBe 9
            repo.obtenerUltima(2) shouldBe null
            coVerify(exactly = 1) { dao.insertar(s) }
            coVerify(exactly = 1) { dao.actualizar(s) }
        }
    }
})
