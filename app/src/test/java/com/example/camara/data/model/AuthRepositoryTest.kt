package com.example.camara.data.model

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class AuthRepositoryTest : StringSpec({

    // Vectores fijos: hash SHA-256 de "taller" + clave, calculados una sola vez
    // con una herramienta externa (sha256sum), NO con el código de la app:
    //   printf '%s' "taller:clave-dueno" | sha256sum
    // Si alguien cambia la sal o el algoritmo en AuthRepository, estos tests fallan.
    val hashClaveDueno = "96537a9d007368883103bb4c27cd34353bc70913ad033a26b734613301125ce6"
    val hashClaveAyudante = "bf12ac4eabba9af8dcf743edfbf6fa83aedc7055109e7f7e09c60052d33ea048"

    val dueno = Credential("dueno", hashClaveDueno, Rol.PROPIETARIO)
    val ayudante = Credential("ayudante", hashClaveAyudante, Rol.CLIENTE)
    val repo = AuthRepository(listOf(dueno, ayudante))

    "login correcto devuelve la cuenta del propietario" {
        repo.login("dueno", "clave-dueno") shouldBe dueno
    }

    "login correcto devuelve la cuenta del cliente con su rol" {
        repo.login("ayudante", "clave-ayudante")?.rol shouldBe Rol.CLIENTE
    }

    "contraseña incorrecta devuelve null" {
        repo.login("dueno", "otra") shouldBe null
    }

    "la contraseña distingue mayúsculas de minúsculas" {
        repo.login("dueno", "CLAVE-DUENO") shouldBe null
    }

    "usuario inexistente devuelve null" {
        repo.login("fantasma", "clave-dueno") shouldBe null
    }

    "la contraseña de un usuario no sirve para otro" {
        repo.login("ayudante", "clave-dueno") shouldBe null
    }

    "sin cuentas registradas nadie puede entrar" {
        AuthRepository(emptyList()).login("dueno", "clave-dueno") shouldBe null
    }

    "con las cuentas por defecto una contraseña incorrecta no entra" {
        AuthRepository().login("admin", "incorrecta") shouldBe null
        AuthRepository().login("cliente", "incorrecta") shouldBe null
    }

    "las cuentas por defecto tienen los roles esperados" {
        Credential.Propietario.rol shouldBe Rol.PROPIETARIO
        Credential.Cliente.rol shouldBe Rol.CLIENTE
        Rol.PROPIETARIO.texto shouldBe "Propietario"
        Rol.CLIENTE.texto shouldBe "Cliente"
    }

    "el cliente entra con el PIN 5678" {
        AuthRepository().login("cliente", "5678") shouldBe Credential.Cliente
    }

    "el cliente no entra con el PIN del administrador ni con un PIN incorrecto" {
        AuthRepository().login("cliente", "1234") shouldBe null
        AuthRepository().login("cliente", "0000") shouldBe null
    }

    "el administrador sigue entrando con su PIN 1234" {
        AuthRepository().login("admin", "1234") shouldBe Credential.Propietario
    }

    "el usuario no distingue mayúsculas de minúsculas" {
        AuthRepository().login("Cliente", "5678") shouldBe Credential.Cliente
        AuthRepository().login("ADMIN", "1234") shouldBe Credential.Propietario
    }
})
