package com.example.camara.model

// Modelo que almacena posibles errores del formulario de ubicación
data class UbicacionErrores(
    val codigo: String? = null,
    val zona: String? = null,
    val estante: String? = null,
    val repisa: String? = null
)
