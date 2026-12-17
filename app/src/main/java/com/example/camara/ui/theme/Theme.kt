package com.example.camara.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = PetroleoClaro,
    onPrimary = Blanco,
    primaryContainer = PetroleoContenedorClaro,
    onPrimaryContainer = SobrePetroleoContenedorClaro,
    inversePrimary = PetroleoOscuro,
    secondary = OxidoClaro,
    onSecondary = Blanco,
    secondaryContainer = OxidoContenedorClaro,
    onSecondaryContainer = SobreOxidoContenedorClaro,
    tertiary = AceroClaro,
    onTertiary = Blanco,
    tertiaryContainer = AceroContenedorClaro,
    onTertiaryContainer = SobreAceroContenedorClaro,
    background = FondoClaro,
    onBackground = TextoClaro,
    surface = FondoClaro,
    onSurface = TextoClaro,
    surfaceVariant = VarianteClaro,
    onSurfaceVariant = TextoVarianteClaro,
    inverseSurface = InversoClaro,
    inverseOnSurface = TextoInversoClaro,
    outline = BordeClaro,
    outlineVariant = BordeSuaveClaro,
    surfaceContainerLowest = SuperficieMinimaClaro,
    surfaceContainerLow = SuperficieBajaClaro,
    surfaceContainer = SuperficieMediaClaro,
    surfaceContainerHigh = SuperficieAltaClaro,
    surfaceContainerHighest = SuperficieMaximaClaro
)

private val DarkColorScheme = darkColorScheme(
    primary = PetroleoOscuro,
    onPrimary = SobrePetroleoOscuro,
    primaryContainer = PetroleoContenedorOscuro,
    onPrimaryContainer = SobrePetroleoContenedorOscuro,
    inversePrimary = PetroleoClaro,
    secondary = OxidoOscuro,
    onSecondary = SobreOxidoOscuro,
    secondaryContainer = OxidoContenedorOscuro,
    onSecondaryContainer = SobreOxidoContenedorOscuro,
    tertiary = AceroOscuro,
    onTertiary = SobreAceroOscuro,
    tertiaryContainer = AceroContenedorOscuro,
    onTertiaryContainer = SobreAceroContenedorOscuro,
    background = FondoOscuro,
    onBackground = TextoOscuro,
    surface = FondoOscuro,
    onSurface = TextoOscuro,
    surfaceVariant = VarianteOscuro,
    onSurfaceVariant = TextoVarianteOscuro,
    inverseSurface = InversoOscuro,
    inverseOnSurface = TextoInversoOscuro,
    outline = BordeOscuro,
    outlineVariant = VarianteOscuro,
    surfaceContainerLowest = SuperficieMinimaOscuro,
    surfaceContainerLow = SuperficieBajaOscuro,
    surfaceContainer = SuperficieMediaOscuro,
    surfaceContainerHigh = SuperficieAltaOscuro,
    surfaceContainerHighest = SuperficieMaximaOscuro
)

// Esquinas más redondeadas para tarjetas, botones y campos de texto
private val FormasTaller = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

// Tema de la app: siempre usa los colores del taller (sin colores dinámicos del sistema)
@Composable
fun GestionMovilTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        shapes = FormasTaller,
        content = content
    )
}
