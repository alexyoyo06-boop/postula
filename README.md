# Postula

**Lleva el control de todas tus candidaturas de trabajo en un solo sitio.**
Guarda una oferta en un toque, sabe en qué punto está cada proceso y recibe un aviso cuando toca escribir a la empresa.

![CI](https://github.com/alexyoyo06-boop/postula/actions/workflows/ci.yml/badge.svg)

<p align="center">
  <img src="docs/capturas/inicio.png" alt="Pantalla de inicio" width="800">
</p>

<p align="center">
  <img src="docs/capturas/detalle.png" alt="Detalle de una candidatura" width="395">
  <img src="docs/capturas/datos.png" alt="Estadísticas" width="395">
</p>

<p align="center">
  <img src="docs/capturas/movil.png" alt="Inicio en el móvil" width="200">
  <img src="docs/capturas/movil-detalle.png" alt="Detalle en el móvil" width="200">
  <img src="docs/capturas/login-movil.png" alt="Entrada en el móvil" width="200">
</p>

## Qué hace

- **Guardar ofertas en un toque**: pega el enlace y Postula lee el puesto, la empresa, el sueldo y la ciudad (JSON-LD + heurísticas). También con el botón *Compartir* del móvil (PWA) o con un marcador del navegador.
- **Estados con reglas**: Enviada → Prueba técnica → Entrevista → Oferta… con una máquina de transiciones que impide saltos sin sentido.
- **Avisos de seguimiento**: te recuerda qué empresas llevan días sin contestar y exporta citas a Google Calendar / `.ics`.
- **Estadísticas**: porcentaje de respuesta, entrevistas, tiempo medio de contestación y qué portal te funciona mejor.
- **Importar y buscar**: importa tus candidaturas de LinkedIn (ZIP/CSV), conecta tu cuenta de InfoJobs (OAuth, sincroniza cada 6 h) y busca ofertas en InfoJobs y Adzuna.
- **Sin duplicados**: si guardas la misma oferta dos veces, te lleva a la que ya tenías.

## Tecnología

| Parte | Stack |
|---|---|
| **Backend** | Java 21 · Spring Boot 4 · Spring Security (JWT) · PostgreSQL 17 · Flyway · OpenAPI |
| **Frontend** | Next.js 16 (App Router, Cache Components) · React · TypeScript · Tailwind · SWR · Motion |
| **Tests** | JUnit 5 · Testcontainers (Postgres real) · 89 tests |
| **Infra** | Docker Compose · GitHub Actions |

Detalles de diseño que me parecen interesantes:

- **BFF con cookie `httpOnly`**: el navegador nunca ve el JWT; Next.js hace de proxy (`/api/b/*`) y añade el token en el servidor.
- **Protección anti-SSRF** al leer ofertas por URL: se bloquean IPs privadas, loopback y redirecciones a la red interna.
- **Tokens de InfoJobs cifrados** en base de datos con AES-GCM.
- **Migraciones versionadas** con Flyway y tests de integración contra un Postgres real en contenedor.

## Probarlo en local

Necesitas Docker.

```bash
docker compose up --build
```

Abre <http://localhost:3000> y pulsa **«Ver la demo sin registrarme»** (cuenta de ejemplo: `demo@postula.dev` / `postula-demo`).

La documentación de la API está en <http://localhost:8080/docs>.

### Para desarrollar

```bash
docker compose up -d db                                   # solo la base de datos
cd backend  && SPRING_PROFILES_ACTIVE=demo ./mvnw spring-boot:run
cd frontend && npm install && npm run dev
```

### Claves opcionales

La búsqueda de ofertas y la conexión con InfoJobs funcionan si defines estas variables (son gratuitas):

| Variable | Dónde conseguirla |
|---|---|
| `INFOJOBS_CLIENT_ID`, `INFOJOBS_CLIENT_SECRET` | <https://developer.infojobs.net> |
| `ADZUNA_APP_ID`, `ADZUNA_APP_KEY` | <https://developer.adzuna.com> |
| `JWT_SECRET` | Cualquier texto largo y aleatorio (obligatorio en producción) |

## Estructura

```
postula/
├── backend/     API REST (Spring Boot)
├── frontend/    Web y PWA (Next.js)
├── docs/        Capturas
└── docker-compose.yml
```
