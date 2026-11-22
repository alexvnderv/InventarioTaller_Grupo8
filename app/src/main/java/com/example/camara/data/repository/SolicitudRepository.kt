package com.example.camara.data.repository

import com.example.camara.model.data.local.SolicitudDao
import com.example.camara.model.data.local.SolicitudEntity
import kotlinx.coroutines.flow.Flow

// Repositorio de solicitudes de reposición a proveedores
class SolicitudRepository(private val dao: SolicitudDao) {

    val solicitudes: Flow<List<SolicitudEntity>> = dao.obtenerTodas()

    suspend fun insertar(solicitud: SolicitudEntity) = dao.insertar(solicitud)

    suspend fun actualizar(solicitud: SolicitudEntity) = dao.actualizar(solicitud)

    suspend fun obtenerUltima(proveedorId: Long): SolicitudEntity? = dao.obtenerUltima(proveedorId)
}
