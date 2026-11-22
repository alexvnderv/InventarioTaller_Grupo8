package com.example.camara.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.camara.model.CorreoUiState
import com.example.camara.data.repository.ProductoRepository
import com.example.camara.data.repository.ProveedorRepository
import com.example.camara.data.repository.SolicitudRepository
import com.example.camara.model.data.local.GestionDatabase
import com.example.camara.model.data.local.ProductoEntity
import com.example.camara.model.data.local.SolicitudEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch


// Los repositorios se pueden inyectar (para las pruebas); por defecto usan la base de datos real.
// @JvmOverloads mantiene el constructor (Application) que necesita viewModel() de Compose.
class ReposicionViewModel @JvmOverloads constructor(
    app: Application,
    private val productoRepository: ProductoRepository =
        ProductoRepository(GestionDatabase.getDatabase(app).productoDao()),
    private val proveedorRepository: ProveedorRepository =
        ProveedorRepository(GestionDatabase.getDatabase(app).proveedorDao()),
    private val solicitudRepository: SolicitudRepository =
        SolicitudRepository(GestionDatabase.getDatabase(app).solicitudDao())
) : AndroidViewModel(app) {

    val solicitudes: Flow<List<SolicitudEntity>> = solicitudRepository.solicitudes

    private val _correo = MutableStateFlow(CorreoUiState())
    val correo: StateFlow<CorreoUiState> = _correo

    private val estadosSolicitud = listOf("Pendiente", "Preparada", "Enviada", "Atendida")

    private val nombreTaller = "Taller Mecánico Puente Alto (ficticio)"


    fun bajoMinimo(lista: List<ProductoEntity>): List<ProductoEntity> {
        return lista.filter { it.estado == "Activo" && it.cantidad <= it.existenciaMinima }
    }

    fun cantidadSugerida(producto: ProductoEntity): Int {
        return (producto.existenciaObjetivo - producto.cantidad).coerceAtLeast(0)
    }

    fun agruparPorProveedor(lista: List<ProductoEntity>): Map<Long?, List<ProductoEntity>> {
        return bajoMinimo(lista).groupBy { it.proveedorId }
    }

    fun estadoSolicitud(lista: List<SolicitudEntity>, proveedorId: Long): String {
        return lista.filter { it.proveedorId == proveedorId }.maxByOrNull { it.id }?.estado ?: "Pendiente"
    }

    fun cambiarEstado(proveedorId: Long) {
        viewModelScope.launch {
            val ultima = solicitudRepository.obtenerUltima(proveedorId)
            val actual = ultima?.estado ?: "Pendiente"
            val siguiente = estadosSolicitud[(estadosSolicitud.indexOf(actual) + 1) % estadosSolicitud.size]
            guardarEstado(ultima, proveedorId, siguiente)
        }
    }

    private suspend fun guardarEstado(ultima: SolicitudEntity?, proveedorId: Long, estado: String) {
        if (ultima == null || ultima.estado == "Atendida") {
            solicitudRepository.insertar(
                SolicitudEntity(
                    proveedorId = proveedorId,
                    fecha = System.currentTimeMillis(),
                    estado = estado,
                    observaciones = ""
                )
            )
        } else {
            solicitudRepository.actualizar(ultima.copy(estado = estado))
        }
    }


    fun prepararCorreo(proveedorId: Long) {
        viewModelScope.launch {
            val proveedor = proveedorRepository.obtenerPorId(proveedorId) ?: return@launch
            val productos = productoRepository.obtenerBajoMinimoPorProveedor(proveedorId)

            val listado = productos.joinToString("\n") { p ->
                "- ${p.nombre} (código ${p.codigo}): ${cantidadSugerida(p)} ${p.unidadMedida}"
            }

            val saludo = if (proveedor.contacto.isBlank()) "Estimados ${proveedor.nombre}:"
            else "Estimado/a ${proveedor.contacto}:"

            val cuerpo = """
                |$saludo
                |
                |Junto con saludar, solicitamos disponibilidad y cotización de los siguientes productos:
                |
                |$listado
                |
                |Observaciones:
                |
                |Quedamos atentos a su respuesta.
                |
                |Saludos cordiales,
                |$nombreTaller
            """.trimMargin()

            _correo.value = CorreoUiState(
                proveedorId = proveedorId,
                destinatario = proveedor.correo,
                asunto = "Solicitud de cotización - $nombreTaller",
                cuerpo = cuerpo
            )
        }
    }

    fun onDestinatarioChange(valor: String) {
        _correo.update { it.copy(destinatario = valor, error = null) }
    }

    fun onAsuntoChange(valor: String) {
        _correo.update { it.copy(asunto = valor, error = null) }
    }

    fun onCuerpoChange(valor: String) {
        _correo.update { it.copy(cuerpo = valor, error = null) }
    }

    fun validarCorreo(): Boolean {
        val c = _correo.value
        val error = when {
            !c.destinatario.contains("@") -> "Destinatario inválido"
            c.asunto.isBlank() -> "El asunto es obligatorio"
            c.cuerpo.isBlank() -> "El mensaje está vacío"
            else -> null
        }
        _correo.update { it.copy(error = error) }
        return error == null
    }

    fun onErrorCorreo(mensaje: String) {
        _correo.update { it.copy(error = mensaje) }
    }

    fun crearIntentCorreo(): Intent {
        val c = _correo.value
        val mailto = "mailto:" + Uri.encode(c.destinatario) +
                "?subject=" + Uri.encode(c.asunto) +
                "&body=" + Uri.encode(c.cuerpo)
        return Intent(Intent.ACTION_SENDTO, Uri.parse(mailto)).apply {
            putExtra(Intent.EXTRA_EMAIL, arrayOf(c.destinatario))
            putExtra(Intent.EXTRA_SUBJECT, c.asunto)
            putExtra(Intent.EXTRA_TEXT, c.cuerpo)
        }
    }

    fun marcarPreparada() {
        val proveedorId = _correo.value.proveedorId
        viewModelScope.launch {
            val ultima = solicitudRepository.obtenerUltima(proveedorId)
            val actual = ultima?.estado ?: "Pendiente"
            if (actual == "Pendiente" || actual == "Atendida") {
                guardarEstado(ultima, proveedorId, "Preparada")
            }
        }
    }

}
