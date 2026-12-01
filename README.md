# 🌱 JARK'A YAPU

<div align="center">
  <img src="app/src/main/res/drawable/jarka_launcher_icon_fg.jpg" alt="Identidad visual de Jark'a Yapu" width="150" />

  ### Tecnología que protege el cultivo y fortalece al productor boliviano

  Plataforma móvil AgTech de apoyo a decisiones agrícolas, con inteligencia artificial multimodal, sanidad vegetal, información agroclimática y conservación de suelos.

  ![Android](https://img.shields.io/badge/Android-API%2024%2B-3DDC84?logo=android&logoColor=white)
  ![Kotlin](https://img.shields.io/badge/Kotlin-Android-7F52FF?logo=kotlin&logoColor=white)
  ![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
  ![Room](https://img.shields.io/badge/Room-SQLite-2D6A4F)
  ![Firebase](https://img.shields.io/badge/Firebase-AI%20Logic-FFCA28?logo=firebase)
  ![Open-Meteo](https://img.shields.io/badge/Open--Meteo-Weather-1D6FA5)
  ![NASA POWER](https://img.shields.io/badge/NASA%20POWER-Agroclimate-1D6FA5)
  ![Status](https://img.shields.io/badge/Estado-MVP%20en%20validaci%C3%B3n-E9A825)

  **Bolivia · Provincia Aroma · AgTech · Offline-first**

  [Funcionalidades](#funcionalidades) · [Arquitectura](#arquitectura) · [Instalación](#instalación) · [Pruebas](#pruebas) · [Hoja de ruta](#hoja-de-ruta)
</div>

---

## Acerca del proyecto

**Jark'a Yapu** nace para acercar herramientas digitales de apoyo agronómico a pequeños y medianos productores, especialmente en contextos rurales con conectividad intermitente. Integra una guía fitosanitaria local, análisis de fotografías con Gemini, pronósticos meteorológicos, información agroclimática histórica, alertas preventivas y un cuaderno agrícola en una aplicación nativa Android.

El proyecto se desarrolla en el marco de **Global Leadership Makers / Action Leaders 2026**, bajo un sprint de 14 días (22 de noviembre al 5 de diciembre de 2026), con proyección hacia competencias de innovación e impacto social como InnovaImpacto.

- **Territorio piloto:** Sica Sica y Patacamaya, con alcance inicial también en Ayo Ayo y Umala, provincia Aroma, La Paz.
- **Cultivos piloto:** quinua, zanahoria y papa.
- **Alcance objetivo:** los nueve departamentos de Bolivia para clima y conservación de suelos.
- **Beneficiarios:** productores, asociaciones rurales, profesionales agrónomos e instituciones agropecuarias.

> Estado: prototipo/MVP avanzado. El código incorpora las funcionalidades descritas; la compilación reproducible, las pruebas en dispositivos, las consultas reales y la validación agronómica de campo requieren comprobación. No es un producto fitosanitario certificado.

## Funcionalidades

| Módulo | Capacidades presentes en el código |
| --- | --- |
| 🌿 Guía fitosanitaria offline | Fichas locales, filtros por cultivo y síntomas, prevención y manejo. |
| 📷 Escáner agrícola IA | Cámara CameraX, galería, contexto territorial, observaciones y análisis multimodal en la nube. |
| 📍 Localización agrícola | Departamento, provincia, municipio, comunidad, parcela, coordenadas manuales/GPS y favoritos. |
| 🌦️ Clima agrícola | Open-Meteo, condiciones actuales, pronóstico horario y diario, gráficas y caché local. |
| ⚠️ Alertas agroclimáticas | Motor de reglas orientativas y notificaciones Android con WorkManager. |
| 🛰️ Conservación de suelos | NASA POWER, series históricas, indicadores regionales y recomendaciones contextuales. |
| 📒 Mi Parcela | Historial local de diagnósticos, ubicación y seguimiento de registros. |
| 💰 Cuaderno de costos | Insumos, jornales y cálculo de gastos en bolivianos. |
| 📄 Reportes | Generación de PDF, exportación, apertura y opciones de compartir. |
| 🎨 Identidad visual | Material 3, logotipo, créditos personalizables y componentes reutilizables. |

### 1. Diagnóstico fitosanitario híbrido

**Modo Campo Offline:** consulta una base de conocimientos integrada sin conexión. Contiene seis fichas de referencia:

| Cultivo | Problema | Nombre científico |
| --- | --- | --- |
| Quinua | Polilla de la quinua | *Eurysacca melanocampta* |
| Quinua | Mildiu | *Peronospora variabilis* |
| Papa | Gorgojo de los Andes | *Premnotrypes spp.* |
| Papa | Tizón tardío | *Phytophthora infestans* |
| Zanahoria | Mosca de la zanahoria | *Psila rosae* |
| Zanahoria | Tizón foliar / Alternaria | *Alternaria dauci* |

**Modo Nube Online:** utiliza Firebase AI Logic y Gemini para analizar fotografías de cámara o galería, incorporando el contexto agrícola seleccionado y las notas de campo. El servicio incluye respuesta JSON estructurada, compresión de imágenes, tiempos de espera y un modelo alternativo. No requiere entrenar un modelo propio desde cero para el MVP.

El resultado se organiza en cinco bloques:

1. Identificación visual: nombres común, local y científico, categoría y síntomas.
2. Urgencia: semáforo de riesgo e impacto potencial en la cosecha.
3. Manejo: opciones orgánicas y químicas, con información de aplicación.
4. Prevención cultural: prácticas de manejo y monitoreo.
5. Ecosistema: alerta climática cruzada, gastos, guardado en parcela y reportes.

**Importante:** el resultado de IA es orientativo, no confirma por sí solo una enfermedad. Los tratamientos, dosis, frecuencias y períodos de carencia requieren revisión profesional y contraste con etiquetas y registros autorizados. El escáner no ha demostrado precisión universal para todos los cultivos.

### 2. Selector territorial nacional

```mermaid
flowchart TD
    A[Bolivia] --> B[Departamento]
    B --> C[Provincia]
    C --> D[Municipio]
    D --> E[Comunidad]
    E --> F[Parcela agricola]
    F --> G[Coordenadas GPS o manuales]
    G --> H[Ubicacion activa compartida]
```

El catálogo offline está en [bolivia_locations.json](app/src/main/assets/bolivia_locations.json).

| Nivel | Registros en el catálogo actual |
| --- | ---: |
| Departamentos | 9 |
| Provincias | 42 |
| Municipios | 108 |
| Comunidades | 22 |
| Comunidades con coordenadas en el catálogo | 7 |

El catálogo es **parcial**: la presencia de los nueve departamentos no implica cobertura completa de todas las localidades. Permite registrar comunidades manualmente y utilizar GPS. Las coordenadas municipales de respaldo son aproximadas y no equivalen a coordenadas de parcela. La procedencia y exactitud de los registros territoriales todavía requieren verificación.

### 3. Open-Meteo: clima agrícola

Endpoint: [api.open-meteo.com/v1/forecast](https://open-meteo.com/en/docs).

La integración Retrofit consulta las coordenadas de la ubicación activa y procesa información actual, horaria y diaria: temperatura, humedad relativa, precipitación, probabilidad de lluvia, viento, ráfagas, códigos meteorológicos y evapotranspiración de referencia, entre otras variables.

- Pronóstico de siete días y zona horaria America/La_Paz.
- Gráficas, indicadores y estado de conexión.
- Caché con Room, fecha de consulta, recuperación offline y estados de error.
- Motor agroclimático para evaluar heladas, viento, lluvia, temperaturas elevadas y posible déficit hídrico.
- Cruce de alertas con el módulo de diagnóstico.

Los avisos son cálculos orientativos de Jark'a Yapu y no alertas oficiales del servicio meteorológico. Un pronóstico tampoco sustituye una medición física en la parcela. Algunos datos faltantes todavía reciben valores predeterminados en el código y deben corregirse antes de operar en campo.

### 4. NASA POWER: conservación de suelos

Endpoint: [power.larc.nasa.gov/api/temporal/daily/point](https://power.larc.nasa.gov/docs/services/api/temporal/daily/).

| Parámetro | Información |
| --- | --- |
| GWETTOP | Fracción relativa de humedad superficial del suelo |
| GWETROOT | Fracción relativa de humedad de la zona radicular |
| TS | Temperatura superficial |
| ALLSKY_SFC_SW_DWN | Radiación solar incidente |
| PRECTOTCORR | Precipitación corregida |
| T2M | Temperatura del aire |
| RH2M | Humedad relativa del aire |

Incluye series históricas, ventanas de consulta, manejo de valores faltantes en el servicio nuevo, conversión de unidades, tendencias, gráficas y caché por celda geográfica y período.

El motor de conservación considera información territorial, cultivo, etapa fenológica, pendiente y observaciones para sugerir prácticas como cobertura, rotación, conservación hídrica y control de erosión.

**Limitación científica:** NASA POWER ofrece estimaciones regionales, no un análisis físico-químico de la parcela. No permite inferir directamente pH, NPK, textura, salinidad o fertilidad. NDVI, MODIS y SMAP no deben presentarse como integraciones reales de NASA POWER sin fuentes independientes implementadas. Existen servicios históricos paralelos con respaldos sintéticos pendientes de consolidación.

### 5. Notificaciones agroclimáticas

WorkManager programa verificaciones periódicas con intervalo solicitado de una hora y restricción de conectividad. Android puede diferir su ejecución según batería, permisos y condiciones del dispositivo. Los avisos se evalúan mediante reglas de riesgo y pueden dirigir al usuario a la información climática.

### 6. Mi Parcela, costos y reportes

El productor puede conservar diagnósticos y observaciones en Room, registrar insumos y mano de obra, y consultar el total de gastos. El cálculo básico de costos es:

```text
Costo total (Bs) = costo de insumos + (jornales × tarifa diaria)
```

El generador PDF integra identificación, fotografías o imágenes de referencia, resultados, recomendaciones, información de ubicación y créditos. Ofrece guardado local y compartición mediante aplicaciones compatibles, incluido WhatsApp si está instalado. Los informes no constituyen certificados agronómicos.

## Arquitectura

Aplicación Android de arquitectura MVVM con repositorios, estados reactivos StateFlow, corrutinas, fuentes remotas y almacenamiento local.

```mermaid
flowchart TD
    UI[Jetpack Compose / Material 3] --> VM[ViewModels]
    VM --> L[LocationRepository]
    VM --> J[JarkaYapuRepository]
    VM --> W[WeatherRepository]
    VM --> S[NasaPowerRepository]
    VM --> AI[GeminiVisionService]
    L --> CAT[Catalogo JSON / GPS]
    L --> DB[(Room SQLite v9)]
    J --> DB
    J --> KB[LocalAgronomyDataset]
    W --> OM[Open-Meteo API]
    W --> DB
    W --> AE[AgroClimateAlertEngine]
    S --> NP[NASA POWER API]
    S --> DB
    S --> SE[SoilConservationEngine]
    AI --> FB[Firebase AI Logic / Gemini]
    VM --> PDF[Generador PDF]
    WM[WorkManager] --> OM
    WM --> NOTIF[Notificaciones Android]
```

Diagrama simplificado de la arquitectura principal; el código conserva servicios anteriores de clima y suelo que deben unificarse.

### Estrategia offline-first

| Operación | Sin internet | Con internet |
| --- | --- | --- |
| Catálogo y guía agronómica | Sí | Sí |
| Guardado de diagnósticos y costos | Sí | Sí |
| Generación PDF | Sí, con recursos disponibles localmente | Sí |
| Escáner Gemini | No | Sí, sujeto a configuración Firebase |
| Pronóstico Open-Meteo | Último dato almacenado, si existe | Actualización |
| NASA POWER | Última serie almacenada, si existe | Actualización |
| Alertas de fondo | Sin nuevas consultas remotas | Sujetas a permisos y programación |

Los datos en caché deben distinguirse de los actuales y mostrar su antigüedad. Una ubicación sin caché no debe mostrar valores ficticios.

### Organización del repositorio

```text
Jarcka-Yapu/
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── assets/bolivia_locations.json
│       │   ├── java/com/example/
│       │   │   ├── MainActivity.kt
│       │   │   ├── app/             # Firebase App Check
│       │   │   ├── data/            # Catálogo, fichas, Room, repositorios
│       │   │   ├── domain/          # Motores de alertas y conservación
│       │   │   ├── model/           # Modelos de dominio y entidades
│       │   │   ├── network/         # Gemini, Open-Meteo, NASA POWER
│       │   │   ├── notifications/   # WorkManager y avisos
│       │   │   ├── pdf/             # Reportes
│       │   │   ├── ui/              # Pantallas, cámara, gráficas, tema
│       │   │   └── viewmodel/       # Estados y lógica de presentación
│       │   └── res/                 # Recursos gráficos y tipografías
│       ├── test/                    # JUnit y Robolectric
│       └── androidTest/             # Pruebas instrumentadas
├── gradle/libs.versions.toml
├── build.gradle.kts
├── settings.gradle.kts
└── .env.example
```

### Stack tecnológico

| Capa | Herramientas |
| --- | --- |
| Desarrollo móvil | Kotlin, Android Studio, Jetpack Compose, Material 3 |
| Arquitectura | MVVM, Repository Pattern, StateFlow, Coroutines |
| Datos | Room 2.7, SQLite, SharedPreferences, JSON |
| Red | Retrofit, OkHttp, Moshi |
| IA | Firebase AI Logic, Gemini, Firebase App Check |
| Multimedia | CameraX, Coil, Android PdfDocument, FileProvider |
| Tareas de fondo | WorkManager |
| Compilación | Gradle Kotlin DSL, KSP |
| Calidad | JUnit, Robolectric, Compose UI Test, Android instrumentation |

Configuración declarada: Android 7.0 (API 24) como mínimo, target SDK 36, versión de aplicación 1.0 y Room v9 con rutas de migración explícitas de v1 a v9. Las versiones exactas están en [libs.versions.toml](gradle/libs.versions.toml).

## Instalación

### Requisitos

- Android Studio y JDK compatibles con el Android Gradle Plugin y Gradle declarados por el proyecto.
- SDK Android 36 con la revisión requerida por [app/build.gradle.kts](app/build.gradle.kts).
- Emulador o dispositivo Android API 24 o superior.
- Proyecto Firebase propio para el modo nube.

### Pasos

```bash
git clone https://github.com/MaxPawer123/Jarcka-Yapu.git
cd Jarcka-Yapu
```

1. Abrir la carpeta en Android Studio y sincronizar Gradle.
2. Revisar la configuración local de SDK y JDK. El repositorio contiene propiedades del wrapper, pero no los scripts ejecutables ni su JAR; si faltan, restaurar un Gradle Wrapper compatible (versión declarada 9.3.1) utilizando una instalación confiable de Gradle.
3. Configurar Firebase para el applicationId `com.aistudio.jarkayapu.aromaq`; habilitar Firebase AI Logic, verificar los modelos disponibles y configurar App Check para el entorno correspondiente.
4. Colocar la configuración Firebase de la aplicación según la documentación oficial, y configurar las variables locales necesarias a partir de `.env.example`. No incluir credenciales privadas ni tokens de depuración en el repositorio.
5. Revisar la firma de debug y release definida en Gradle. En debug se espera un archivo `debug.keystore` local; para release se utilizan las variables de firma correspondientes. No compartir claves privadas.
6. Seleccionar un dispositivo, ejecutar la app y comprobar los permisos de cámara, ubicación y notificaciones según necesidad.

Open-Meteo y NASA POWER se consultan desde sus endpoints públicos según las condiciones de uso de cada proveedor. Verificar límites, atribuciones y licencias antes de cualquier explotación comercial.

Una vez configurado el wrapper, se pueden ejecutar:

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest
```

En Windows usar `gradlew.bat` una vez disponible. Las pruebas instrumentadas requieren un dispositivo o emulador conectado.

## Pruebas

El repositorio incluye pruebas para arranque, navegación, recursos, ubicación, caché, procesamiento de respuestas, alertas, migraciones y PDF.

| Suite | Cobertura prevista |
| --- | --- |
| AppStartupRobolectricTest | Arranque, navegación, flujo integrado y PDF |
| LocationHierarchyRobolectricTest | Catálogo, comunidades, favoritos y persistencia |
| LocationUiFlowRobolectricTest | Flujo del selector territorial |
| OpenMeteoWeatherRobolectricTest | Consultas, parsing, caché, reglas y UI |
| NasaPowerSoilRobolectricTest | Series, unidades, valores faltantes, caché y UI |
| ClimateNotificationServiceRobolectricTest | Evaluación y notificaciones |
| TelemetryCacheRepositoryRobolectricTest | Persistencia y recuperación de telemetría |
| InlineAiResultRobolectricTest | Presentación del resultado de IA |

La existencia de suites no implica ejecución exitosa. No se dispone en esta documentación de resultados de CI ni de pruebas reales de campo verificados.

## Seguridad y uso responsable

- Permisos Android de internet, red, cámara, ubicación y notificaciones.
- Firebase App Check configurado en código; su aplicación efectiva en producción debe verificarse.
- Almacenamiento local de diagnósticos y gastos; las imágenes enviadas a Gemini requieren informar al usuario.
- No subir archivos de firma, tokens, secretos ni datos de productores.
- No usar predicciones o recomendaciones automáticas como sustituto de asesoramiento agronómico profesional.
- Verificar las condiciones y procedencia de las fuentes antes de publicar resultados.

## Hoja de ruta

- [x] Base de aplicación Android con Kotlin y Compose.
- [x] Guía agronómica offline y escáner online Gemini.
- [x] Cámara, galería, Mi Parcela, costos y reportes PDF.
- [x] Selector territorial y registro manual/GPS de ubicación.
- [x] Servicios Open-Meteo y NASA POWER con repositorios y caché.
- [x] Motores de alertas y conservación, notificaciones y pruebas en código.
- [ ] Ejecutar compilación y pruebas en dispositivos reales.
- [ ] Consolidar los servicios meteorológicos y de suelo anteriores y nuevos.
- [ ] Eliminar valores predeterminados engañosos y datos sintéticos de producción.
- [ ] Validar tratamientos, resultados inconclusos y recomendaciones de IA.
- [ ] Asegurar la persistencia de fotografías y verificar migraciones con datos reales.
- [ ] Ampliar y verificar el catálogo nacional con fuentes trazables.
- [ ] Realizar pilotaje agronómico en Sica Sica y Patacamaya.
- [ ] Documentar resultados medidos, licencias y preparar APK de distribución.
- [ ] Evaluar integración futura de índices satelitales independientes e IoT.

Los elementos marcados corresponden a implementaciones encontradas en el código, no a pruebas de aceptación superadas.

## Impacto y proyección

Jark'a Yapu busca contribuir a la agricultura sostenible, la prevención de pérdidas de cultivos y el acceso a información agrícola en áreas rurales. Su enfoque se alinea potencialmente con los ODS 2 (Hambre cero), 9 (Industria, innovación e infraestructura), 12 (Producción y consumo responsables), 13 (Acción por el clima) y 15 (Vida de ecosistemas terrestres).

La evaluación de impacto deberá medir coincidencia diagnóstica con profesionales, tiempos de respuesta, disponibilidad offline, utilidad percibida y resultados del pilotaje. No se afirman mejoras de rendimiento agrícola ni reducciones de pérdidas sin evidencia.

## Fuentes y documentación técnica

- [Open-Meteo — documentación de pronóstico](https://open-meteo.com/en/docs) y [condiciones de uso](https://open-meteo.com/en/terms).
- [NASA POWER — servicios diarios](https://power.larc.nasa.gov/docs/services/api/temporal/daily/).
- [Firebase AI Logic](https://firebase.google.com/docs/ai-logic).
- [Firebase App Check](https://firebase.google.com/docs/app-check).
- [Android — arquitectura de aplicaciones](https://developer.android.com/topic/architecture).
- [Android — Room](https://developer.android.com/training/data-storage/room).
- [INE Bolivia](https://www.ine.gob.bo/) — referencia institucional para verificar el catálogo territorial.

Estas referencias técnicas no constituyen una validación de todas las fichas fitosanitarias.

## Autoría

**Desarrollo: [MaxPawer123](https://github.com/MaxPawer123)**  
Informática — Universidad Mayor de San Andrés (UMSA), mención Seguridad de la Información.  
Proyecto de innovación AgTech en el marco de Global Leadership Makers / Action Leaders 2026.

Las colaboraciones agronómicas y la validación institucional se documentarán cuando estén confirmadas.

## Licencia y contribuciones

Este repositorio todavía no declara una licencia de software en un archivo LICENSE. La publicación del código no concede automáticamente una licencia de reutilización. Para sugerir mejoras, utilizar [Issues](https://github.com/MaxPawer123/Jarcka-Yapu/issues) o consultar al responsable del repositorio.

---

<div align="center">

**JARK'A YAPU — Innovación tecnológica para la agricultura boliviana.**

🌱 Conocimiento local · Inteligencia artificial · Datos agroclimáticos · Desarrollo sostenible

</div>
