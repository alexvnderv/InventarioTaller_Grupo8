package com.example.camara.data.remote

import com.example.camara.data.model.Post
import retrofit2.http.GET

// Endpoints del servicio REST
interface ApiService {
    @GET("posts")
    suspend fun getPosts(): List<Post>
}
