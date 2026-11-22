package com.example.camara.ui.posts

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.camara.data.model.Post
import com.example.camara.data.repository.PostRepository
import org.junit.Rule
import org.junit.Test

class PostScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val fakePosts = listOf(
        Post(userId = 1, id = 1, title = "Título 1", body = "Contenido 1"),
        Post(userId = 2, id = 2, title = "Título 2", body = "Contenido 2")
    )

    // Repositorio falso: devuelve los posts o falla según los intentos configurados
    private class FakeRepository(
        private val posts: List<Post>,
        private var failuresBeforeSuccess: Int = 0
    ) : PostRepository() {
        override suspend fun getPosts(): List<Post> {
            if (failuresBeforeSuccess > 0) {
                failuresBeforeSuccess--
                throw RuntimeException("Error de red simulado")
            }
            return posts
        }
    }

    @Test
    fun el_titulo_de_post_debe_aparecer_en_pantalla() {
        val vm = PostsViewModel(FakeRepository(fakePosts))

        composeRule.setContent { PostScreen(viewModel = vm, onVolver = {}) }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Listado de Posts").assertIsDisplayed()
        composeRule.onNodeWithText("Título: Título 1").assertIsDisplayed()
        composeRule.onNodeWithText("Título: Título 2").assertIsDisplayed()
        composeRule.onNodeWithText("Contenido 1").assertIsDisplayed()
    }

    @Test
    fun si_hay_error_debe_mostrar_mensaje_y_boton_reintentar() {
        val vm = PostsViewModel(FakeRepository(fakePosts, failuresBeforeSuccess = 1))

        composeRule.setContent { PostScreen(viewModel = vm, onVolver = {}) }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("No se pudieron cargar los posts").assertIsDisplayed()
        composeRule.onNodeWithText("Error de red simulado").assertIsDisplayed()
        composeRule.onNodeWithText("Reintentar").assertIsDisplayed()
    }

    @Test
    fun al_presionar_reintentar_deben_aparecer_los_posts() {
        val vm = PostsViewModel(FakeRepository(fakePosts, failuresBeforeSuccess = 1))

        composeRule.setContent { PostScreen(viewModel = vm, onVolver = {}) }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Reintentar").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Título: Título 1").assertIsDisplayed()
        composeRule.onNodeWithText("Título: Título 2").assertIsDisplayed()
    }
}
