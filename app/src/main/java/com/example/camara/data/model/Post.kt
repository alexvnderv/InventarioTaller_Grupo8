package com.example.camara.data.model

// Representa un post obtenido desde la API REST
data class Post(
    val userId: Int,
    val id: Int,
    val title: String,
    val body: String
)
