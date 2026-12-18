# Pausa

App de Android para usar menos el móvil, con una mascota (Loomy) que se pone triste o contenta según tu tiempo de pantalla.

- Límite de aperturas por app, con una espera en la que Loomy intenta convencerte de no entrar.
- Tiempo de pantalla, desbloqueos, rachas, logros y retos.
- Tienda de semillas, sobres con cartas y objetos combinables (cabeza, cara, cuello y ropa).
- Notificación fija y widget con el estado de Loomy.
- `web/`: versión web para iPhone.

## Compilar

Kotlin + Jetpack Compose. Con el SDK de Android instalado:

```
gradle assembleDebug
```

Para el APK de release firmado, crea un `keystore.properties` (no se sube al repositorio) con `storeFile`, `storePassword`, `keyAlias` y `keyPassword`.
