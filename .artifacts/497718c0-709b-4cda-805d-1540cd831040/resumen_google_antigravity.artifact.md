# JustPlay64 — Resumen Técnico para Google Antigravity

**Fecha de actualización:** Diciembre de 2026
**Identificador de la App:** `com.justplay64.android`
**Objetivo del Proyecto:** Emulador de Nintendo 64 para Android ligero, rápido y eficiente, basado en el motor de referencia **Mupen64Plus Core 2.6.0** y **SDL2**, inspirado en la experiencia simple de N64oid.

---

## 1. Stack Tecnológico y Arquitectura
- **Lenguaje UI:** Kotlin + Jetpack Compose (Material 3).
- **Capa Nativa:** C/C++ a través de JNI (`libjustplay64.so`).
- **Sistema de Compilación:** Android Gradle Plugin, CMake 3.28.3, Android NDK.
- **Arquitectura Objetivo:** `arm64-v8a` con soporte para **Dynarec ARM64** (`NEW_DYNAREC=4`).
- **Dependencias Externas Vendored:**
  - `third_party/SDL2` (enlazado estáticamente como `SDL2-static`).
  - `third_party/mupen64plus-core` (compilado como biblioteca estática `mupen64plus-core`).

---

## 2. Estado Actual de la Implementación

### A. Capa Nativa y CMake (`app/src/main/cpp/CMakeLists.txt` & `third_party/mupen64plus-core/CMakeLists.txt`)
- **Integración de SDL2:** Enlazado de forma estática (`SDL2::SDL2-static`) para evitar problemas de carga de librerías dinámicas (`.so`) en tiempo de ejecución de Android.
- **Integración de Mupen64Plus Core 2.6.0:**
  - Inclusión de subsistemas críticos: `api`, `backends`, `device` (cartuchos, mandos, r4300, RCP, memoria, PIF), `main`, `osal`, `minizip` y `md5`.
  - Configuración del recompilador dinámico ARM64 (`NEW_DYNAREC=4` y `linkage_arm64.S`).
  - **Generación automática de cabeceras ASM:** Configurado un comando personalizado en CMake para compilar `asm_defines.c` y ejecutar el script `gen_asm_script.sh`, generando dinámicamente `asm_defines_gas.h` requerido por el ensamblador de ARM64.
- **Librerías de Sistema Enlazadas:** `log`, `dl`, `m`, `GLESv2`, `EGL`.

### B. Capa de Aplicación Android y UI (`com.justplay64.android`)
- **Actividad Principal (`MainActivity.kt`):** Carga segura de la librería nativa `libjustplay64.so` mediante bloque estático y gestión de pantallas con Jetpack Compose.
- **Pantalla de Inicio (`HomeScreen.kt`):**
  - Interfaz moderna en Material 3.
  - Selector de ROMs de N64 integrado mediante el Storage Access Framework (`ACTION_OPEN_DOCUMENT`).
  - Visualización en tiempo real del estado del motor nativo (`CoreGetAPIVersions()` y revisión de SDL).
- **Pantalla de Emulación (`EmulationScreen.kt`):**
  - Contenedor `SurfaceView` preparado para la renderización gráfica por hardware (OpenGL ES / SDL).
  - Superposición de controles táctiles (D-Pad y botones A, B, Z, C) y selector de velocidad en tiempo real (`1x` a `6x`).

---

## 3. Próximos Pasos Planificados
1. Conectar la ruta del archivo ROM seleccionado en la UI con la función nativa de apertura de ROMs (`M64CMD_ROM_OPEN`).
2. Inicializar el ciclo de ejecución de la emulación (`M64CMD_EXECUTE` en un hilo de trabajo dedicado).
3. Configuración de plugins de video, audio e input de Mupen64Plus.
