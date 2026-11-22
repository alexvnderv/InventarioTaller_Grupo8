package com.example.camara.ui.posts

import com.example.camara.data.model.Post
import com.example.camara.data.repository.PostRepository
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class PostsViewModelTest : StringSpec({

    val fakePosts = listOf(
        Post(userId = 1, id = 1, title = "Título 1", body = "Contenido 1"),
        Post(userId = 2, id = 2, title = "Título 2", body = "Contenido 2")
    )

    // viewModelScope usa Dispatchers.Main, que no existe en tests JVM: lo reemplazamos.
    val testDispatcher = StandardTestDispatcher()
    beforeTest { Dispatchers.setMain(testDispatcher) }
    afterTest { Dispatchers.resetMain() }

    "al crearse debe estar cargando y sin posts ni error" {
        val repo = mockk<PostRepository>()
        coEvery { repo.getPosts() } returns fakePosts

        val vm = PostsViewModel(repo)

        // La corrutina del init aún no se ejecuta (StandardTestDispatcher)
        vm.isLoading.value shouldBe true
        vm.postList.value.shouldBeEmpty()
        vm.error.value shouldBe null
    }

    "postList debe contener los datos esperados después de fetchPosts()" {
        val repo = mockk<PostRepository>()
        coEvery { repo.getPosts() } returns fakePosts

        runTest(testDispatcher) {
            val vm = PostsViewModel(repo)
            advanceUntilIdle()

            vm.postList.value shouldContainExactly fakePosts
            vm.isLoading.value shouldBe false
            vm.error.value shouldBe null
        }
    }

    "si el repositorio falla debe exponer el mensaje de error y dejar de cargar" {
        val repo = mockk<PostRepository>()
        coEvery { repo.getPosts() } throws IOException("Sin conexión")

        runTest(testDispatcher) {
            val vm = PostsViewModel(repo)
            advanceUntilIdle()

            vm.error.value shouldBe "Sin conexión"
            vm.postList.value.shouldBeEmpty()
            vm.isLoading.value shouldBe false
        }
    }

    "si la excepción no tiene mensaje debe usar 'Error desconocido'" {
        val repo = mockk<PostRepository>()
        coEvery { repo.getPosts() } throws RuntimeException()

        runTest(testDispatcher) {
            val vm = PostsViewModel(repo)
            advanceUntilIdle()

            vm.error.value shouldBe "Error desconocido"
        }
    }

    "fetchPosts() debe permitir reintentar y limpiar el error tras un fallo" {
        val repo = mockk<PostRepository>()
        coEvery { repo.getPosts() } throws IOException("Falla") andThen fakePosts

        runTest(testDispatcher) {
            val vm = PostsViewModel(repo)
            advanceUntilIdle()
            vm.error.value shouldBe "Falla"

            vm.fetchPosts()
            advanceUntilIdle()

            vm.error.value shouldBe null
            vm.postList.value shouldContainExactly fakePosts
            coVerify(exactly = 2) { repo.getPosts() }
        }
    }
})
