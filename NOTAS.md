# Mita
App Android para guardar animes vistos (galería, formulario con portada, buscador, filtros). Todo local.
- Kotlin + Compose M3 Expressive, diseño tipo Jikai (cristal con kyant0/backdrop): MainActivity (barra y navegación), Inicio (carrusel, secciones, Mi lista), Buscar (+Search.kt, buscador de animekuze), Detalle, Formulario, Perfil (stats, tema, copia zip), Tema, Datos (JSON y portadas en filesDir).
- APK: Actions publica un Release en cada push. Firma fija en secrets (KEYSTORE_B64, KEYSTORE_PASSWORD).
- 22 dic: falló el build por 429 de Maven Central. Reescrita en Kotlin, sin probar.
- 22 dic: rediseño completo (sin título, + pequeño, animaciones, favoritos, progreso, respaldo). Sin compilar ni probar.
- 22 dic: + solo en Perfil, carnet como Jikai, pestaña Viendo (Viendo+Pendiente), detalle solo info (sin progreso). Sin probar.
- 22 dic: "Pegar de Jikai" (ficha JSON del portapapeles, imágenes descargadas y guardadas), foto de atrás, galería y personajes en detalle. Permiso INTERNET solo para eso. Sin probar.
- 22 dic: foto de atrás permite elegir de la galería traída de Jikai o del celular. Sin probar.
- 22 dic: personajes/reparto redondos como Jikai; galería TMDB original a 1920 px (animes ya guardados: volver a pegar). Sin probar.
- 22 dic: foto de atrás más nítida (1920 px, JPEG 93, menos velo). Volver a elegirla en animes ya guardados. Sin probar.
- 22 dic: portadas traídas de Jikai (elegir una o del celular). Sin probar.
- 22 dic: perfil sin título, carnet tipo Nexos (tocar foto/nombre, engranaje→Ajustes: tema y copia), bola + flotante, horas vistas; la copia incluye nombre, foto, tema y fecha. Sin probar.
- 22 dic: tarjetas sin título/año; foto de atrás se encuadra arrastrando (extra.pos) y en detalle rota con la galería cada 2 s; arreglado el corte al deslizar. Sin probar. Pendiente: horas exactas (Jikai copie minutos reales).
- 22 dic: detalle muestra la foto de atrás entera (16:9, Fit); el encuadre arrastrando solo afecta el carrusel de Inicio. Sin probar.
- 22 dic: revertido "foto entera": detalle vuelve a llenar el alto (recorta), encuadre arrastrando vale para detalle e Inicio. Sin probar.
- 22 dic: Ajustes estilo Gallery (Ajustes.kt): copia, apariencia (tema, color), portadas/fondos (columnas, nota, rotación, carrusel), reportar error. Sin probar.
- 22 dic: temas (4) y 8 paletas de Gallery (Temas.kt), fondo vivo con colores de portadas, miniaturas en ajustes; Información sin repetidos y Emisión corta. Sin compilar ni probar.
- 22 dic: sinopsis con ver más (5 líneas), horas/episodios cuentan Visto+Viendo, filtros estilo Ajustes, teclado al tocar la lupa. Sin probar.
- 22 dic: películas cuentan 1 (filtro Series/Películas); Inicio con Esta/Próxima temporada (Temporada.kt, AniList, Guardar = Pendiente, sin sinopsis). Sin probar.
