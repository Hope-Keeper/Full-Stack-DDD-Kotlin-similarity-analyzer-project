# Hosting the shared Folio demo

The primary deployment is one Spring Boot instance serving both the built React frontend and the API, with a persistent MongoDB database. Every visitor sees the same catalog. A separate personal browser demo is available, but it is not the shared deployment.

## Docker server with HTTPS

1. Provision a Docker-capable server and a hostname you control. Point its DNS A/AAAA records to the server and allow inbound ports 80 and 443. Do not expose MongoDB.
2. Clone this independent public repository on that server.
3. Set `JWT_SECRET` to a random value of at least 32 bytes in your server's secret/environment management. Keep the value stable across restarts; rotating it invalidates existing sessions. Never put it in Git or a frontend `VITE_*` variable.
4. Set `PUBLIC_HOST` to your actual hostname, then launch:

```bash
export JWT_SECRET="$(openssl rand -hex 32)"
export PUBLIC_HOST=folio.your-domain.example
docker compose -f dockers/production/docker-compose.yml --profile https up --build -d
docker compose -f dockers/production/docker-compose.yml logs -f app
```

Replace the example hostname. The command generates a secret for the current shell; use secure persistent environment configuration for subsequent deployments. The Compose HTTPS profile uses Caddy, whose [automatic HTTPS requirements](https://caddyserver.com/docs/automatic-https) include reachable DNS and ports. Certificates and MongoDB data use persistent named volumes. For local HTTP testing, omit the HTTPS profile and open `http://localhost:8080`.

The first startup seeds an empty active catalog with fictional data. Restarting does not reset a populated catalog. `docker compose ... down` retains volumes; do not add `--volumes` unless you deliberately intend to erase the database and certificates. Back up data before changing MongoDB versions. On kernels incompatible with MongoDB 8, select `MONGODB_IMAGE=mongo:7.0` using a new Compose project/volume.

Once reachable, put `https://<your-host>/` on your resume and in the GitHub repository's Website field. Swagger remains at `/swagger-ui/index.html`.

## Container hosting plus managed MongoDB

Any host capable of running the root Dockerfile can serve the complete UI/API container. Configure:

| Setting | Value |
|---|---|
| Build | Root Dockerfile |
| Instances | Exactly one |
| HTTP port | 8080, or set SERVER_PORT to the host's assigned port |
| JWT_SECRET | Secret generated on the server |
| MONGODB_URI | Private managed MongoDB connection URI, stored as a secret |
| DEMO_ENABLED | true, only for a public fictional playground |
| CORS_ALLOWED_ORIGINS | Empty for same-origin UI/API |

Use the provider's HTTPS endpoint and persistent/managed MongoDB. Do not rely on the application container's writable filesystem for database storage. Set database credentials and network allowlists at the provider. The host must support the image's Java 21 runtime and enough memory for Spring Boot; test its cold-start behavior before sharing a resume link. This repository does not provision accounts, select paid plans, or deploy automatically to a provider.

## GitHub Pages and separate frontend hosting

[GitHub Pages serves static HTML/CSS/JavaScript](https://docs.github.com/en/pages/getting-started-with-github-pages/what-is-github-pages); it cannot run this Spring Boot application or MongoDB. For a shared app with a Pages frontend, first host the backend with HTTPS, then build the frontend using `VITE_DEFAULT_MODE=live` and `VITE_API_URL=https://<backend-host>`. Allow exactly `https://<owner>.github.io` in the backend's `CORS_ALLOWED_ORIGINS` (an origin has no repository path).

The included manual **Deploy frontend to Pages** workflow accepts an optional HTTPS backend URL. Supply it for shared mode. Leaving it empty deliberately publishes the separate personal-browser demo, not a shared database. Enable GitHub Pages with GitHub Actions as the source before running the workflow. Relative asset paths and hash navigation support repository subpaths without server-side route rewrites.

`VITE_API_URL` is public configuration. Never include credentials or a signing secret. The UI refuses mixed-content HTTP API connections when served via HTTPS. Browser tokens remain in memory and are reacquired from the public demo endpoint after reload.

## Before sharing publicly

- Use only fictional data. Public personas intentionally allow any visitor to edit, remove and review shared records; this is not secure multi-user identity verification.
- Enable HTTPS, keep MongoDB private, retain secret/database backups, and do not enable public demo access on a real-data deployment.
- Add rate limits and resource limits at your hosting gateway, especially for session creation, writes and manual analysis. The in-process job guard prevents overlap, not request abuse. The analysis catalog cap does not limit stored books or historical revisions.
- Keep one application instance. Multi-instance deployment needs a distributed job lease and coordinated seed initialization.
- Watch storage growth and resource usage. Soft deletion and historical suggestions preserve records, so storage is not automatically reclaimed.
- Verify two browsers see the same edit and that two distinct persona votes finalize a pair. After editing either book, its old suggestion should become outdated.
- If browsers cannot connect, check API health, session expiry, HTTPS and the exact allowed CORS origin. The UI has manual refresh and connection settings.
- Shared resets are intentionally not exposed through the public UI. Restore a reviewed backup or use explicit operator database maintenance if you need to restore your demo.

## Local verification of a hosted instance

With the demo running, from `frontend`:

```bash
LIVE_URL=http://localhost:8080 npm run test:live
```

Set `PLAYWRIGHT_CHANNEL=chrome` if using installed Chrome. This smoke test creates a unique fictional pair, verifies visibility from a second browser, analyzes and approves it with two personas, checks the persisted relation, edits a record to invalidate the relation, and soft-deletes its test records. Run only against a playground you control.
