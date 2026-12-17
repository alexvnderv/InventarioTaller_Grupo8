# Inventario Taller – Evaluación Final Transversal (DSY1105 · Caso 006D)

**Nombre de la app:** Inventario Taller

App Android (Kotlin + Jetpack Compose + Material 3) para gestionar el inventario de un taller mecánico. Todos los datos son **ficticios**.

**Integrantes:** Matias Osorio - Alexander Chandia **Equipo N°:** 8
**Trello:** https://trello.com/b/2V5FGdHB  **Repositorio:** https://github.com/alexvnderv/InventarioTaller_Grupo8

## Contenido de la entrega
| Elemento | Ubicación |
|---|---|
| Código fuente de la app móvil | carpeta [`app/`](app/) (raíz del repositorio) |
| Código fuente de los microservicios | **PENDIENTE:** completar con la carpeta del backend (p. ej. `backend/`) |
| APK firmado | **PENDIENTE:** completar con la ruta (p. ej. `release/InventarioTaller.apk`) |
| Archivo `.jks` y configuración de firma | **PENDIENTE:** completar con la ruta del `.jks` y el bloque `signingConfigs` de `app/build.gradle.kts` |
| Evidencia de trabajo colaborativo | Historial de commits por persona: https://github.com/alexvnderv/InventarioTaller_Grupo8/commits/main y tablero de Trello |

## Endpoints usados
**Externos (API pública, consumidos con Retrofit):**
| Método | URL | Uso en la app |
|---|---|---|
| GET | `https://jsonplaceholder.typicode.com/posts` | Módulo Posts (Menú lateral → Posts) |
| GET | `https://raw.githubusercontent.com/alexvnderv/InventarioTaller_Grupo8/main/db.json` | Lista de proveedores (archivo `db.json` de este repositorio) |

**Propios (microservicios del equipo):** **PENDIENTE:** listar aquí los endpoints del backend (método, ruta y qué operación CRUD realiza).

## Funcionalidades
- **Pantalla de inicio**: logo de caja de inventario sobre un círculo del color principal y fondo liso.
- **Login con 2 perfiles** (PIN guardado como hash): `admin` / `1234` (gestiona productos) y `cliente` / `5678` (consulta y registra ventas, consumos e ingresos). El usuario no distingue mayúsculas.
- **Compra (cliente)**: desde el detalle de un producto el cliente ingresa la cantidad, se valida (> 0 y <= stock), confirma en un diálogo y se descuenta el stock en Room; queda un movimiento de VENTA con existencia anterior y resultante.
- **Productos**: listar, buscar por nombre/código, registrar, modificar y eliminar (con confirmación). Indicador "Stock bajo / Agotado" con texto e ícono.
- **Formularios validados**: íconos por campo, mensaje de error bajo el campo e ícono de advertencia. Validación en el `ViewModel` (obligatorios, numéricos >= 0, código único).
- **Gestión de estado**: `UiState` + `StateFlow`; la lista se actualiza sola al registrar (Room + `Flow`).
- **Persistencia local**: Room (`ProductoEntity`, `ProductoDao`, `AppDatabase`), los datos sobreviven al reiniciar.
- **Recursos nativos**: (1) **Cámara**: lectura de QR (CameraX + ML Kit) que muestra el producto; (2) **Notificaciones locales** de stock bajo, solo para el **admin**: aparece un aviso emergente con el nombre y las unidades que quedan (con solicitud de permiso en Android 13+) cuando un movimiento (venta, consumo, etc.) deja un producto activo en su existencia mínima o agotado, y también al iniciar sesión por cada producto que ya esté con poco stock. Al tocar la notificación, la app abre directamente la **edición de ese producto**. El cliente no recibe estos avisos.
- **Animaciones**: transiciones entre pantallas, ítems de lista animados, color animado en stock bajo, barra de progreso al guardar, error de login animado y marco del escáner con pulso.

## Arquitectura (MVVM)
```
data/local        ProductoEntity · ProductoDao · AppDatabase
data/repository   ProductoRepository
ui/producto       ListaProductosScreen · ProductoFormScreen · ProductoViewModel · ProductoUiState
ui/scanner        QrScannerScreen · QrViewModel
ui/login · menu   LoginScreen/ViewModel/Rol · MenuScreen
ui/navigation     AppNavigation
lecturaqr/utils   QrScanner · CameraPermissionHelper
recursos          NotificacionHelper
```

## Cómo ejecutar
1. Android Studio (versión reciente), abrir la carpeta del proyecto y esperar el *Sync*.
2. Ejecutar en un teléfono con depuración USB o en un emulador.
3. Ingresar con `admin` / `1234` o `cliente` / `5678`. Para probar el aviso de stock bajo, entrar como `admin` y aceptar el permiso de notificaciones.
4. Para probar el QR, generar un QR con el texto `LUB-001`, `FIL-001`, `LIQ-001` o `ADI-001`.
5. Tests: `./gradlew test`.

Requisitos: Android Studio reciente, **JDK 21** y conexión a internet (las APIs externas se consumen en línea).

## Módulo Posts (API REST)
Integrado desde AppPosts_Grupo8: consume `GET https://jsonplaceholder.typicode.com/posts` con Retrofit + Gson.
Se accede desde el **Menú principal → Posts (API REST)**. Archivos: `data/model/Post.kt`, `data/remote/*`,
`data/repository/PostRepository.kt`, `ui/posts/PostsViewModel.kt` y `ui/posts/PostScreen.kt`.

## Pruebas automáticas
- `test/.../data/repository/PostRepositoryTest.kt` (Kotest + MockK): repositorio con API simulada.
- `test/.../ui/posts/PostsViewModelTest.kt` (Kotest + MockK + corrutinas): estados de carga, éxito, error y reintento.
- `androidTest/.../ui/posts/PostScreenTest.kt` (Compose UI Test): lista, error y botón Reintentar.

Unitarias: `./gradlew testDebugUnitTest`. De interfaz (requieren emulador/dispositivo): `./gradlew connectedDebugAndroidTest`.

## Módulos integrados desde taller-inventory
Proveedores (API REST + `db.json`), ubicaciones, movimientos e historial, indicadores, reposición con correo,
roles y bloqueo por inactividad, avisos de stock bajo y menú lateral (`view/DrawerMenu.kt`).
Los Posts quedan accesibles desde el menú lateral → **Posts (API REST)**.

## Pruebas unitarias y cobertura (integradas desde taller-inventory)
- Kotest + MockK + kotlinx-coroutines-test + JUnit 5 sobre ViewModels y repositorios
  (Producto, Movimiento, Proveedor, Reposición, Sesión, Ubicación, Indicadores, QR, Login y Posts).
- Los ViewModels reciben sus repositorios por parámetro (valor por defecto = base de datos real) para poder simularlos.
- Ejecutar pruebas: `./gradlew testDebugUnitTest`
- Cobertura (JaCoCo): `./gradlew jacocoTestReport` → `app/build/reports/jacoco/jacocoTestReport/html/index.html`
- Si el build falla por la versión de Java, configurar **JDK 21** en Settings → Build Tools → Gradle → Gradle JDK.
