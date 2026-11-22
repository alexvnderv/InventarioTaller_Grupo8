package com.example.camara.data.repository

import com.example.camara.data.model.Post
import com.example.camara.data.remote.ApiService
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException

class PostRepositoryTest : StringSpec({

    val fakePosts = listOf(
        Post(userId = 1, id = 1, title = "Titulo 1", body = "Cuerpo 1"),
        Post(userId = 2, id = 2, title = "Titulo 2", body = "Cuerpo 2")
    )

    "getPosts() debe retornar la lista de posts simulada por la API" {
        // 1. Mock de ApiService
        val mockApi = mockk<ApiService>()
        coEvery { mockApi.getPosts() } returns fakePosts

        // 2. Inyectamos el mock directamente por constructor
        val repo = PostRepository(mockApi)

        // 3. Ejecutamos y validamos
        val result = repo.getPosts()
        result shouldContainExactly fakePosts
        coVerify(exactly = 1) { mockApi.getPosts() }
    }

    "getPosts() debe retornar lista vacía si la API no tiene posts" {
        val mockApi = mockk<ApiService>()
        coEvery { mockApi.getPosts() } returns emptyList()

        PostRepository(mockApi).getPosts().shouldBeEmpty()
    }

    "getPosts() debe propagar la excepción cuando la API falla" {
        val mockApi = mockk<ApiService>()
        coEvery { mockApi.getPosts() } throws IOException("Sin conexión")

        val ex = shouldThrow<IOException> { PostRepository(mockApi).getPosts() }
        ex.message shouldBe "Sin conexión"
    }
})
