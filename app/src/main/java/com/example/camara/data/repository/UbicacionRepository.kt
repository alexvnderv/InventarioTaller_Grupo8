package com.example.camara.data.repository

import com.example.camara.model.data.local.UbicacionDao
import com.example.camara.model.data.local.UbicacionEntity
import kotlinx.coroutines.flow.Flow

// Repositorio de ubicaciones de la bodega
class UbicacionRepository(private val dao: UbicacionDao) {

    val ubicaciones: Flow<List<UbicacionEntity>> = dao.obtenerTodas()

    suspend fun insertar(ubicacion: UbicacionEntity) = dao.insertar(ubicacion)

    suspend fun actualizar(ubicacion: UbicacionEntity) = dao.actualizar(ubicacion)

    suspend fun eliminar(ubicacion: UbicacionEntity) = dao.eliminar(ubicacion)

    suspend fun contar(): Int = dao.contar()
}
