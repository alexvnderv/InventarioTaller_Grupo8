package com.example.camara.model

// Modelo que almacena posibles errores del formulario de movimiento
data class MovimientoErrores(
    val cantidad: String? = null,
    val motivo: String? = null
)
