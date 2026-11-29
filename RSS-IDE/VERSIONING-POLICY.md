# Política Permanente de Versionado y Distribución — Veylo

**Aplicación:** Veylo  
**Package name / Application ID:** `kg.fs.veylo.rss`  
**Código fuente:** `iloveddev/veloy-rss-seus`  
**Repositorio de distribución:** `iloveddev/veylo-releases`  

---

## 1. Regla Obligatoria de Incremento

Cada nueva APK compilada para Veylo —sin importar si el cambio es un parche mínimo, texto, icono, corrección de estilo, beta o lanzamiento mayor— **DEBE incrementar**:

1. El último componente numérico de `VERSION_NAME` en **+1** (p. ej. `1.1.0` → `1.1.1` → `1.1.2` → `1.1.3` ...).
2. `VERSION_CODE` en **+1** (p. ej. `2` → `3` → `4` → `5` ...).

### Prohibiciones estrictas
- Nunca reutilizar un `VERSION_CODE` o `VERSION_NAME` anterior.
- Nunca decrementar o reiniciar el contador.
- Nunca limitarse a renombrar el archivo `.apk` sin actualizar los metadatos reales compilados en Gradle.

---

## 2. Fuente Única de Verdad (`version.properties`)

Los valores reales se almacenan en `version.properties` en la raíz del proyecto Gradle (`RSS-IDE/version.properties`) y son leídos directamente por `app/build.gradle.kts`:

```properties
VERSION_CODE=3
VERSION_NAME=1.1.1
```

### Cómo incrementar antes de cada compilación
Ejecuta cualquiera de las dos opciones desde `RSS-IDE/`:

- Con Gradle: `./gradlew bumpVersion`
- Con Python: `python3 scripts/bump_version.py`

---

## 3. Verificación Post-Compilación y Nomenclatura de APK

1. Cada APK entregable debe llevar el nombre real de su versión: `Veylo-v<VERSION_NAME>.apk` (por ejemplo `Veylo-v1.1.1.apk`), acompañada de su hash SHA-256 (`Veylo-v1.1.1.apk.sha256`).
2. El flujo `.github/workflows/android-build.yml` verifica automáticamente mediante `aapt2 dump badging` que:
   - `package name` == `kg.fs.veylo.rss`
   - `versionCode` == `VERSION_CODE` de `version.properties`
   - `versionName` == `VERSION_NAME` de `version.properties`
3. Los metadatos también son visibles en Android en **Ajustes → Aplicaciones → Veylo → Información de la aplicación** y dentro de **Veylo → Ajustes → Actualizaciones**.

---

## 4. Política de `unversioned.json` y Releases en GitHub

- Última Release estable: `https://api.github.com/repos/iloveddev/veylo-releases/releases/latest`
- Control de versiones obsoletas: `https://raw.githubusercontent.com/iloveddev/veylo-releases/main/unversioned.json`
- **Nunca modificar `unversioned.json` automáticamente al publicar una nueva Release.** Declarar versiones obsoletas (`minimum_version_code` o `disabled_versions`) es siempre una decisión administrativa explícita e independiente.
- Al publicar una Release autorizada en `iloveddev/veylo-releases`:
  - Usar etiqueta `v<VERSION_NAME>` coincidente con los metadatos de la APK.
  - Adjuntar `Veylo-v<VERSION_NAME>.apk`, el changelog y la huella SHA-256 (`digest`).
  - No sobrescribir Releases anteriores ni publicar APKs de prueba sin autorización explícita.
