package com.example.camara.data.model

// Perfiles de usuario de la app
enum class Rol(val texto: String) {
    PROPIETARIO("Propietario"),     // Administra todo
    CLIENTE("Cliente")              // Permisos limitados (consulta y registra ventas/consumos/ingresos)
}
