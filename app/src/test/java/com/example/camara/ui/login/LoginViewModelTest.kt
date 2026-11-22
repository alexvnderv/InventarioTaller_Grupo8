package com.example.camara.ui.login

import com.example.camara.data.model.AuthRepository
import com.example.camara.data.model.Credential
import com.example.camara.data.model.Rol
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify

class LoginViewModelTest : StringSpec({

    val cuenta = Credential("admin", "hash", Rol.PROPIETARIO)

    fun viewModel(repo: AuthRepository = mockk()) = LoginViewModel(repo)

    "el estado inicial está vacío y sin error" {
        viewModel().uiState shouldBe LoginUiState()
    }

    "onUsernameChange y onPasswordChange actualizan los campos" {
        val vm = viewModel()
        vm.onUsernameChange("admin")
        vm.onPasswordChange("1234")
        vm.uiState.username shouldBe "admin"
        vm.uiState.password shouldBe "1234"
    }

    "submit con credenciales válidas llama a onSuccess con la cuenta" {
        val repo = mockk<AuthRepository>()
        every { repo.login("admin", "1234") } returns cuenta
        val vm = viewModel(repo)
        vm.onUsernameChange("admin")
        vm.onPasswordChange("1234")

        var recibida: Credential? = null
        vm.submit { recibida = it }

        recibida shouldBe cuenta
        vm.uiState.error shouldBe null
        vm.uiState.isLoading shouldBe false
    }

    "submit recorta los espacios del usuario pero no toca la contraseña" {
        val repo = mockk<AuthRepository>()
        every { repo.login("admin", " 1234 ") } returns cuenta
        val vm = viewModel(repo)
        vm.onUsernameChange("  admin  ")
        vm.onPasswordChange(" 1234 ")

        vm.submit { }

        verify(exactly = 1) { repo.login("admin", " 1234 ") }
    }

    "submit con credenciales inválidas muestra el error y no llama a onSuccess" {
        val repo = mockk<AuthRepository>()
        every { repo.login(any(), any()) } returns null
        val vm = viewModel(repo)
        vm.onUsernameChange("admin")
        vm.onPasswordChange("mala")

        var llamado = false
        vm.submit { llamado = true }

        llamado shouldBe false
        vm.uiState.error shouldBe "Usuario o contraseña incorrectos"
        vm.uiState.isLoading shouldBe false
    }

    "el error se borra cuando el usuario vuelve a escribir" {
        val repo = mockk<AuthRepository>()
        every { repo.login(any(), any()) } returns null
        val vm = viewModel(repo)
        vm.submit { }
        vm.uiState.error shouldBe "Usuario o contraseña incorrectos"

        vm.onUsernameChange("a")
        vm.uiState.error shouldBe null

        vm.submit { }
        vm.onPasswordChange("b")
        vm.uiState.error shouldBe null
    }
})
