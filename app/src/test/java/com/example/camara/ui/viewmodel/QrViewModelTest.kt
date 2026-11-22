package com.example.camara.ui.viewmodel

import androidx.arch.core.executor.ArchTaskExecutor
import androidx.arch.core.executor.TaskExecutor
import com.example.camara.data.model.QrResult
import com.example.camara.data.model.repository.QrRepository
import com.example.camara.producto
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify

class QrViewModelTest : StringSpec({

    // LiveData exige un hilo principal de Android. Este ejecutor falso hace que todo corra
    // en el mismo hilo (es lo que hace InstantTaskExecutorRule de JUnit4, adaptado a Kotest)
    beforeSpec {
        ArchTaskExecutor.getInstance().setDelegate(object : TaskExecutor() {
            override fun executeOnDiskIO(runnable: Runnable) = runnable.run()
            override fun postToMainThread(runnable: Runnable) = runnable.run()
            override fun isMainThread(): Boolean = true
        })
    }
    afterSpec { ArchTaskExecutor.getInstance().setDelegate(null) }

    "al inicio no hay resultado de QR" {
        QrViewModel(mockk()).qrResult.value shouldBe null
    }

    "onQrDetected procesa el contenido con el repositorio y publica el resultado" {
        val repo = mockk<QrRepository>()
        every { repo.processQrContent("F001") } returns QrResult("F001")
        val vm = QrViewModel(repo)

        vm.onQrDetected("F001")

        vm.qrResult.value shouldBe QrResult("F001")
    }

    "clearResult borra el resultado" {
        val vm = QrViewModel(QrRepository())
        vm.onQrDetected("F001")
        vm.qrResult.value shouldBe QrResult("F001")

        vm.clearResult()

        vm.qrResult.value shouldBe null
    }

    "productoDelQr devuelve null si todavía no se leyó ningún QR" {
        val repo = mockk<QrRepository>()
        val vm = QrViewModel(repo)

        vm.productoDelQr(listOf(producto())) shouldBe null

        verify(exactly = 0) { repo.buscarProducto(any(), any()) }
    }

    "productoDelQr busca el producto con el contenido leído" {
        val lista = listOf(producto(id = 1, codigo = "F001"), producto(id = 2, codigo = "L002"))
        val vm = QrViewModel(QrRepository())
        vm.onQrDetected("L002")

        vm.productoDelQr(lista)?.id shouldBe 2
    }

    "productoDelQr devuelve null si el código del QR no está en el inventario" {
        val vm = QrViewModel(QrRepository())
        vm.onQrDetected("NO-EXISTE")

        vm.productoDelQr(listOf(producto())) shouldBe null
    }
})
