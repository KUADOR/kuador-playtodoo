# Cambios a documentos compartidos · PLATODO-148

Pantalla «Ubicaciones» del backoffice (épica PLATODO-97, decisiones D19, D20 y D23).

## docs/architecture.md

En la tabla de aplicaciones, fila `backoffice`, agregar a la responsabilidad: «catálogo de ubicaciones (ciudades y zonas de Ecuador): alta, renombrado, desactivación y reactivación, sin eliminar; requiere la capacidad `LOCATION_CATALOG_MANAGE`».

## contracts/platform-backoffice.openapi.yaml

Sin cambios en esta tarea: el valor `LOCATION_CATALOG_MANAGE` del enum `Capability` lo agrega PLATODO-140. El backoffice ya lo reconoce (tipo `Capability`, texto en «Permisos del operador» y menú).
