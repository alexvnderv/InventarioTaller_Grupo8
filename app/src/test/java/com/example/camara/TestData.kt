package com.example.camara

import com.example.camara.model.data.local.MovimientoEntity
import com.example.camara.model.data.local.ProductoEntity
import com.example.camara.model.data.local.ProveedorEntity
import com.example.camara.model.data.local.SolicitudEntity
import com.example.camara.model.data.local.UbicacionEntity

// Constructores de datos de prueba compartidos por todos los tests

fun producto(
    id: Long = 1,
    codigo: String = "F001",
    nombre: String = "Filtro de aceite",
    categoria: String = "Filtros",
    cantidad: Int = 10,
    minima: Int = 3,
    objetivo: Int = 12,
    estado: String = "Activo",
    proveedorId: Long? = 1,
    ubicacionId: Long? = 1,
    unidad: String = "Unidad"
) = ProductoEntity(
    id = id, codigo = codigo, nombre = nombre, descripcion = "", categoria = categoria,
    marca = "", unidadMedida = unidad, cantidad = cantidad, existenciaMinima = minima,
    existenciaObjetivo = objetivo, precioCompra = 1000, precioVenta = 2000, estado = estado,
    proveedorId = proveedorId, ubicacionId = ubicacionId
)

fun proveedor(
    id: Long = 1,
    codigo: String = "P001",
    nombre: String = "Repuestos Andes",
    contacto: String = "Ana",
    correo: String = "ventas@andes.cl"
) = ProveedorEntity(
    id = id, codigo = codigo, nombre = nombre, contacto = contacto, correo = correo,
    telefono = "", categorias = "", activo = true, observaciones = ""
)

fun ubicacion(id: Long = 1, posicion: String = "izquierda") = UbicacionEntity(
    id = id, codigo = "A-2-3", zona = "Bodega A", estante = "2", repisa = "3",
    posicion = posicion, descripcion = "", estado = "Disponible", fechaActualizacion = 0
)

fun solicitud(id: Long = 1, proveedorId: Long = 1, estado: String = "Pendiente") = SolicitudEntity(
    id = id, proveedorId = proveedorId, fecha = 0, estado = estado, observaciones = ""
)

fun movimiento(
    id: Long = 1,
    productoId: Long = 1,
    nombre: String = "Filtro de aceite",
    tipo: String = "Venta",
    cantidad: Int = 1,
    fecha: Long = 0
) = MovimientoEntity(
    id = id, productoId = productoId, productoNombre = nombre, tipo = tipo, cantidad = cantidad,
    fecha = fecha, motivo = "", observacion = "", existenciaAnterior = 0, existenciaResultante = 0,
    usuario = "admin"
)
