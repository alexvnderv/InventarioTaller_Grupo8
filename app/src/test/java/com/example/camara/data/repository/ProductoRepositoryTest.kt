package com.example.camara.data.repository

import com.example.camara.model.data.local.ProductoDao
import com.example.camara.producto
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

class ProductoRepositoryTest : StringSpec({

    fun dao(): ProductoDao = mockk<ProductoDao>().also {
        every { it.obtenerTodos() } returns flowOf(emptyList())
        coEvery { it.insertar(any()) } just Runs
        coEvery { it.actualizar(any()) } just Runs
        coEvery { it.eliminar(any()) } just Runs
    }

    "productos expone el Flow del DAO" {
        val flow = flowOf(listOf(producto()))
        val dao = mockk<ProductoDao>()
        every { dao.obtenerTodos() } returns flow
        ProductoRepository(dao).productos shouldBe flow
    }

    "insertar, actualizar y eliminar delegan en el DAO" {
        runTest {
            val dao = dao()
            val repo = ProductoRepository(dao)
            val p = producto()
            repo.insertar(p)
            repo.actualizar(p)
            repo.eliminar(p)
            coVerify(exactly = 1) { dao.insertar(p) }
            coVerify(exactly = 1) { dao.actualizar(p) }
            coVerify(exactly = 1) { dao.eliminar(p) }
        }
    }

    "obtenerPorId devuelve el producto o null" {
        runTest {
            val dao = dao()
            coEvery { dao.obtenerPorId(1) } returns producto(id = 1)
            coEvery { dao.obtenerPorId(2) } returns null
            val repo = ProductoRepository(dao)
            repo.obtenerPorId(1)?.id shouldBe 1
            repo.obtenerPorId(2) shouldBe null
        }
    }

    "existeCodigo es true si otro producto usa el código" {
        runTest {
            val dao = dao()
            coEvery { dao.contarCodigo("F001", 0) } returns 1
            ProductoRepository(dao).existeCodigo("F001", 0) shouldBe true
        }
    }

    "existeCodigo es false si el código está libre" {
        runTest {
            val dao = dao()
            coEvery { dao.contarCodigo("F002", 5) } returns 0
            ProductoRepository(dao).existeCodigo("F002", 5) shouldBe false
        }
    }

    "obtenerBajoMinimoPorProveedor y contar delegan en el DAO" {
        runTest {
            val dao = dao()
            coEvery { dao.obtenerBajoMinimoPorProveedor(3) } returns listOf(producto(proveedorId = 3))
            coEvery { dao.contar() } returns 8
            val repo = ProductoRepository(dao)
            repo.obtenerBajoMinimoPorProveedor(3).size shouldBe 1
            repo.contar() shouldBe 8
        }
    }
})
