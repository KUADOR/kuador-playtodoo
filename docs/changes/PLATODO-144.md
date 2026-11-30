# Cambios a documentos compartidos · PLATODO-144

## docs/architecture.md

En ADR-002 (hosts y proxy), agregar:

- El proxy limita por dirección del cliente las rutas públicas sin sesión (300 solicitudes por minuto por defecto,
  `429` con `Retry-After`). Los valores son una propuesta de DEVOPS pendiente de confirmar por el arquitecto. En
  pruebas (Traefik de Dokploy) todavía no hay límite.
- Las fotos de los complejos viven en un volumen montado en la api (`PLAYTODOO_PHOTOS_STORAGE_PATH`), lo que la ata
  a una sola instancia hasta migrar a almacenamiento de objetos.

## docs/despliegue-dokploy-develop.md

- Sección 4, `api`: agregar `PLAYTODOO_PHOTOS_STORAGE_PATH` (no secreto, obligatoria desde PLATODO-143).
- Sección 4, `app`: agregar `VITE_MAPTILER_API_KEY` (de build; restringida por origen en MapTiler; obligatoria desde
  PLATODO-147).
- Sección 5.4: agregar el paso del `Volume Mount` `platodo-photos` en `/var/lib/platodo/photos`.
- Sección 10: agregar las comprobaciones 3 y 4 de `docs/deployment/changes/PLATODO-144.md`.
- «Fuera de este manual»: el respaldo del volumen de fotos sigue pendiente junto con los demás respaldos.

## AGENTS.md

En «Levantar en local», el primer arranque construye la imagen del proxy:
`docker compose -f infra/local/compose.yaml up -d --wait --build`.
