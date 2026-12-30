# Mita (en pantalla: 思い出)
App local para guardar animes (galería, buscador, perfil, calendario). Kotlin + Compose M3 Expressive, cristal kyant0/backdrop.
## No romper
- Release en cada push; firma fija en secrets KEYSTORE_B64, KEYSTORE_PASSWORD. TMDB_KEY va dentro del APK.
- Datos y portadas en filesDir; copia en zip (exportar sin comprimir y verificado).
## Código
MainActivity, Inicio, Buscar, Detalle, Formulario, Perfil, Ajustes, Datos, Temporada (AniList), Imdb, Calendario, TrailerActivity, Carga, Recarga.
## Pendiente
- Probar en el celular: casi nada se ha probado (ni días ni burbujas viendo/por ver en Perfil).
- Probar: cantidad de episodios editada a mano se respeta (subido 25 dic).
- Probar: textos de Perfil y barra oculta en vistos/viendo/pendientes.
- Recuperar fotos faltantes de la copia que salió cortada.
- Copia automática en Drive (Nube.kt): sesión OK (28 dic, cliente OAuth en modo Prueba, el permiso puede caducar a los 7 días). Probar avance, "Última copia" y restaurar al reinstalar.
- Series guardadas por separado no se unen solas; horas exactas por minutos reales.
- Episodios nuevos ya no se agregan solos (extra "hay"; burbuja en Perfil). Probar eso y el carrusel al regresar (30 dic).
- Selector de fotos: marcar en orden (1 queda puesta), portadas → atrás (extra "fuera", "orden_*"). Probar compilación, Actualizar, copia y Restaurar.
