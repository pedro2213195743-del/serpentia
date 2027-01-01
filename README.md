# 🐍 Serpentia — Neon Edition

Un Snake premium para Android con estética neón, escrito en Java nativo con Canvas (sin librerías, APK de ~40 KB).

## 📥 Descargar

👉 **[Descargar el último APK](https://github.com/pedro2213195743-del/serpentia/releases/latest/download/Serpentia.apk)**

Ábrelo en tu móvil y permite *instalar apps de origen desconocido*. Requiere Android 8.0+.

## ✨ Características

- **Movimiento fluido** interpolado a 60/120 fps, cuerpo con degradado, brillo y reflejo; cabeza con volumen, ojos que parpadean y lengua.
- **Efectos:** partículas, ondas expansivas, bulto que recorre el cuerpo al comer, sacudida de pantalla y fondo animado con nebulosas y estrellas.
- **Combos** hasta ×8, **fruta dorada** temporal (50 pts × combo) y velocidad progresiva.
- **Modos:** *Clásico* (muros letales) e *Infinito* (atraviesa los bordes).
- **6 skins desbloqueables:** Aurora, Magma, Esmeralda, Oro Real, Nebulosa y Fantasma.
- **Sonido sintetizado** en tiempo real (sin archivos de audio) y **vibración háptica**.
- Menú animado, cuenta atrás, pausa y pantalla final con estadísticas y récord.

## 🎮 Controles

Desliza en cualquier dirección para girar. Botón de pausa arriba a la derecha (o botón Atrás).

## 🛠️ Compilar

Solo necesitas JDK y el Android SDK (build-tools 35, platform android-35); no usa Gradle:

```bash
./build.sh
```

Genera `Serpentia.apk` firmado (crea un keystore local la primera vez).
