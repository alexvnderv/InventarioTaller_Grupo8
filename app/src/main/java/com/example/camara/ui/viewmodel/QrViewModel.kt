package com.example.camara.ui.viewmodel


import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.camara.data.model.QrResult
import com.example.camara.data.model.repository.QrRepository
import com.example.camara.model.data.local.ProductoEntity

// El repositorio se puede inyectar (para las pruebas). Con valor por defecto, Kotlin sigue
// generando el constructor sin argumentos que usa "by viewModels()".
class QrViewModel(
    private val repository: QrRepository = QrRepository()
) : ViewModel() {

    private val _qrResult = MutableLiveData<QrResult?>()
    val qrResult: LiveData<QrResult?> = _qrResult

    fun onQrDetected(content: String) {
        _qrResult.value = repository.processQrContent(content)
    }

    fun clearResult() {
        _qrResult.value = null
    }

    // Producto del inventario asociado al QR leído (null si no existe)
    fun productoDelQr(productos: List<ProductoEntity>): ProductoEntity? {
        val resultado = _qrResult.value ?: return null
        return repository.buscarProducto(resultado.content, productos)
    }
}
