# Recorrido en el navegador · perfil público y ubicaciones (corrida 1796135912)

`app` en `http://perfil1796135912.localhost:41000` y backoffice sin mock en `http://admin.localhost:41000`. 2026-12-01T14:38:33Z.

| # | Paso | Resultado |
|---|---|---|
| 1 | app · inicio del complejo sin sesión | OK |
| 2 | app · «Perfil público» pide iniciar sesión en su dirección | OK |
| 3 | app · credenciales incorrectas | OK |
| 4 | app · el propietario entra y ve qué le falta al perfil (CA9) | OK |
| 5 | app · guarda datos, ciudad y zona del catálogo del INEC y el punto (CA8) | OK |
| 6 | app · sube la primera foto y el complejo queda visible (CA9, CA10) | OK |
| 7 | app · cerrar sesión vuelve al inicio | OK |
| 8 | backoffice · inicio de sesión de Kuador | OK |
| 9 | backoffice · «Ubicaciones» con el catálogo real (CA19) | OK |
| 10 | backoffice · zonas de Quito, urbanas y rurales (CA19, CA20) | OK |

Sin errores de red, CORS, 5xx ni de consola.

Después del recorrido, `perfil1796135912` aparece en «Cerca de ti» desde su punto: sí.
