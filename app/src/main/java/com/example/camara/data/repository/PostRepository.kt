package com.example.camara.data.repository

import com.example.camara.data.model.Post
import com.example.camara.data.remote.ApiService
import com.example.camara.data.remote.RetrofitInstance

// Accede a los posts de la API usando Retrofit.
// Recibe el ApiService por constructor para poder inyectar un mock en los tests.
// Es "open" para poder crear repositorios falsos en las pruebas de UI.
open class PostRepository(
    private val api: ApiService = RetrofitInstance.api
) {
    open suspend fun getPosts(): List<Post> = api.getPosts()
}
