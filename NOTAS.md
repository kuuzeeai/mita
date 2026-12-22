# Mita
App Android para guardar animes vistos (galería, formulario con portada, buscador, filtros). Todo local.
- Kotlin + Jetpack Compose: MainActivity.kt (UI), Datos.kt (JSON y portadas en filesDir), Estilo.kt (neumorfismo y vidrio).
- APK: Actions publica un Release en cada push. Firma fija en secrets (KEYSTORE_B64, KEYSTORE_PASSWORD).
- 22 dic: falló el build por 429 de Maven Central. Reescrita en Kotlin, sin probar.
